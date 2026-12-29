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
import com.instantdocs.app.search.OcrHeuristics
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
 * word bounding boxes [0f..1f] in upright 0-degree image space, and average
 * confidence. Checks 0 degrees first and falls back to 90/270/180 degrees for
 * sideways captures, plus an inverted-contrast pass for dark stylized graphics.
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
        val pass0 = runSingleOcrPass(prepared, rotationDegrees = 0)
        if (OcrHeuristics.isStrongOrientationRead(pass0.text, pass0.confidence)) {
            return pass0
        }

        var best = pass0
        var bestScore = OcrHeuristics.readabilityScore(pass0.text, pass0.confidence)

        for (deg in intArrayOf(90, 270, 180)) {
            val candidate = runSingleOcrPass(prepared, rotationDegrees = deg)
            val score = OcrHeuristics.readabilityScore(candidate.text, candidate.confidence)
            if (score > bestScore) {
                best = candidate
                bestScore = score
            }
            if (OcrHeuristics.isStrongOrientationRead(candidate.text, candidate.confidence)) {
                return candidate
            }
        }

        if (best.text.length >= 24 && best.confidence >= 0.65f) {
            return best
        }

        // Retry with inverted + contrast-boosted grayscale for dark thumbnails or stylized banners.
        val inverted = createInvertedContrastBitmap(prepared)
        if (inverted != null) {
            try {
                val invPass = runSingleOcrPass(inverted, rotationDegrees = 0)
                val invScore = OcrHeuristics.readabilityScore(invPass.text, invPass.confidence)
                if (invScore > bestScore && invPass.text.length > best.text.length + 4) {
                    return mergeOcrResults(invPass, best)
                }
                if (best.text.isNotBlank() && invPass.text.isNotBlank() && invScore >= bestScore * 0.6f) {
                    return mergeOcrResults(best, invPass)
                }
            } finally {
                inverted.recycle()
            }
        }
        best
    } finally {
        if (recyclePrepared) prepared.recycle()
    }
}

private suspend fun runSingleOcrPass(
    bitmap: Bitmap,
    rotationDegrees: Int = 0,
): OcrPageResult =
    suspendCancellableCoroutine { cont ->
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val isQuarterTurn = (rotationDegrees % 180) != 0
        val w = (if (isQuarterTurn) bitmap.height else bitmap.width).coerceAtLeast(1).toFloat()
        val h = (if (isQuarterTurn) bitmap.width else bitmap.height).coerceAtLeast(1).toFloat()
        client
            .process(InputImage.fromBitmap(bitmap, rotationDegrees))
            .addOnSuccessListener { result ->
                client.close()
                if (cont.isActive) cont.resume(parseMlKitResult(result, w, h, rotationDegrees))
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
    rotationDegrees: Int = 0,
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
                val rawBox =
                    OcrWordBox(
                        text = el.text,
                        left = (rect.left / imgW).coerceIn(0f, 1f),
                        top = (rect.top / imgH).coerceIn(0f, 1f),
                        right = (rect.right / imgW).coerceIn(0f, 1f),
                        bottom = (rect.bottom / imgH).coerceIn(0f, 1f),
                    )
                boxes.add(OcrHeuristics.unrotateBox(rawBox, rotationDegrees))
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

/** A clean, language-safe title from OCR output, falling back to category or filename. */
fun suggestTitle(
    ocr: String,
    fallback: String,
    category: String = "Other",
    confidence: Float = 0.75f,
): String = OcrHeuristics.suggestTitle(ocr = ocr, fallback = fallback, category = category, confidence = confidence)
