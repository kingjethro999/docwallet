package com.instantdocs.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.instantdocs.app.scanner.decodeOrientedBitmap
import com.instantdocs.app.search.OcrWordBox
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.max

data class OcrPageResult(
    val text: String,
    val boxes: List<OcrWordBox>,
    val confidence: Float,
)

/** Downsampled EXIF-aware decode so previews stay upright, fast, and memory-safe. */
fun decodeSampled(
    file: File,
    maxDim: Int = 1600,
): Bitmap? = decodeOrientedBitmap(file, maxDim)

/** Renders the first page of a PDF to a bitmap (for preview, thumbnail and OCR). */
fun renderPdfFirstPage(
    file: File,
    widthPx: Int = 1200,
): Bitmap? =
    try {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount == 0) {
                    null
                } else {
                    renderer.openPage(0).use { page ->
                        val scale = widthPx.toFloat() / maxOf(1, page.width)
                        val bmp =
                            Bitmap.createBitmap(
                                (page.width * scale).toInt().coerceAtLeast(1),
                                (page.height * scale).toInt().coerceAtLeast(1),
                                Bitmap.Config.ARGB_8888,
                            )
                        Canvas(bmp).apply { drawColor(Color.WHITE) }
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }
    } catch (e: Exception) {
        null
    }

fun previewBitmap(
    file: File,
    isPdf: Boolean,
    maxDim: Int = 1600,
): Bitmap? = if (isPdf) renderPdfFirstPage(file, maxDim) else decodeSampled(file, maxDim)

/** On-device OCR via ML Kit (bundled model, works offline). Returns "" on any failure. */
suspend fun ocrText(bitmap: Bitmap): String = ocrBitmapWithBoxes(bitmap).text

/**
 * Multi-pass on-device OCR via bundled ML Kit returning sorted text, normalized
 * word bounding boxes [0f..1f], and average confidence. Retries stylized or
 * dark-background images with contrast-boosted grayscale/inversion when pass 1
 * returns sparse text or low confidence.
 */
suspend fun ocrBitmapWithBoxes(bitmap: Bitmap): OcrPageResult {
    val prepared =
        if (max(bitmap.width, bitmap.height) < 800 && bitmap.width > 0 && bitmap.height > 0) {
            runCatching {
                Bitmap.createScaledBitmap(bitmap, bitmap.width * 2, bitmap.height * 2, true)
            }.getOrNull() ?: bitmap
        } else {
            bitmap
        }
    val recyclePrepared = prepared !== bitmap

    return try {
        val pass1 = runSingleOcrPass(prepared)
        if (pass1.text.length >= 24 && pass1.confidence >= 0.65f) {
            return pass1
        }

        // Retry with inverted + contrast-boosted grayscale for dark thumbnails or stylized banners.
        val inverted = createInvertedContrastBitmap(prepared)
        if (inverted != null) {
            try {
                val pass2 = runSingleOcrPass(inverted)
                if (pass2.text.length > pass1.text.length + 6) {
                    return mergeOcrResults(pass2, pass1)
                }
                if (pass1.text.isNotBlank() && pass2.text.isNotBlank()) {
                    return mergeOcrResults(pass1, pass2)
                }
            } finally {
                inverted.recycle()
            }
        }
        pass1
    } finally {
        if (recyclePrepared) prepared.recycle()
    }
}

private suspend fun runSingleOcrPass(bitmap: Bitmap): OcrPageResult =
    suspendCancellableCoroutine { cont ->
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val w = bitmap.width.coerceAtLeast(1).toFloat()
        val h = bitmap.height.coerceAtLeast(1).toFloat()
        client
            .process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                client.close()
                if (cont.isActive) cont.resume(parseMlKitResult(result, w, h))
            }.addOnFailureListener {
                client.close()
                if (cont.isActive) cont.resume(OcrPageResult("", emptyList(), 0f))
            }
        cont.invokeOnCancellation { client.close() }
    }

private fun parseMlKitResult(
    result: Text,
    imgW: Float,
    imgH: Float,
): OcrPageResult {
    val lines =
        result.textBlocks
            .flatMap { it.lines }
            .sortedWith(
                compareBy<Text.Line> { (it.boundingBox?.top ?: 0) / 16 }
                    .thenBy { it.boundingBox?.left ?: 0 },
            )
    if (lines.isEmpty()) {
        return OcrPageResult(result.text.trim(), emptyList(), 0f)
    }
    val textBuilder = StringBuilder()
    val boxes = ArrayList<OcrWordBox>()
    var confSum = 0f
    var confCount = 0

    for (line in lines) {
        val t = line.text.trim()
        if (t.isNotEmpty()) {
            if (textBuilder.isNotEmpty()) textBuilder.append('\n')
            textBuilder.append(t)
        }
        for (el in line.elements) {
            val rect = el.boundingBox
            if (rect != null && el.text.isNotBlank()) {
                boxes.add(
                    OcrWordBox(
                        text = el.text,
                        left = (rect.left / imgW).coerceIn(0f, 1f),
                        top = (rect.top / imgH).coerceIn(0f, 1f),
                        right = (rect.right / imgW).coerceIn(0f, 1f),
                        bottom = (rect.bottom / imgH).coerceIn(0f, 1f),
                    ),
                )
            }
            val c = el.confidence
            if (c > 0f) {
                confSum += c
                confCount++
            }
        }
    }
    val avgConf = if (confCount > 0) confSum / confCount else 0.75f
    return OcrPageResult(textBuilder.toString(), boxes, avgConf)
}

private fun mergeOcrResults(
    primary: OcrPageResult,
    secondary: OcrPageResult,
): OcrPageResult {
    val seenLines =
        primary.text
            .lines()
            .map { it.trim().lowercase() }
            .toMutableSet()
    val extraLines =
        secondary.text
            .lines()
            .map { it.trim() }
            .filter { it.length >= 3 && seenLines.add(it.lowercase()) }
    val mergedText =
        if (extraLines.isEmpty()) {
            primary.text
        } else {
            "${primary.text}\n${extraLines.joinToString("\n")}".trim()
        }
    return OcrPageResult(
        text = mergedText,
        boxes =
            primary.boxes + secondary.boxes.filter { b -> extraLines.any { it.contains(b.text, ignoreCase = true) } },
        confidence = max(primary.confidence, secondary.confidence),
    )
}

private fun createInvertedContrastBitmap(source: Bitmap): Bitmap? =
    try {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val matrix =
            ColorMatrix(
                floatArrayOf(
                    -1.25f,
                    0f,
                    0f,
                    0f,
                    255f,
                    0f,
                    -1.25f,
                    0f,
                    0f,
                    255f,
                    0f,
                    0f,
                    -1.25f,
                    0f,
                    255f,
                    0f,
                    0f,
                    0f,
                    1f,
                    0f,
                ),
            )
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
        canvas.drawBitmap(source, 0f, 0f, paint)
        out
    } catch (_: OutOfMemoryError) {
        null
    }

/** A sensible first title from OCR: the first substantial line, trimmed. */
fun suggestTitle(
    ocr: String,
    fallback: String,
): String {
    val line =
        ocr
            .lines()
            .map { it.trim() }
            .firstOrNull { it.length >= 4 }
            ?.take(60)
    return line?.takeIf { it.isNotBlank() } ?: fallback
}
