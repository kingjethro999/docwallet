package com.instantdocs.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

/** Downsampled decode so previews stay fast and never blow memory, even on mid-range phones. */
fun decodeSampled(
    file: File,
    maxDim: Int = 1600,
): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var sample = 1
    var w = bounds.outWidth
    var h = bounds.outHeight
    while (w / 2 >= maxDim && h / 2 >= maxDim && sample < 16) {
        w /= 2
        h /= 2
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeFile(file.absolutePath, opts)
}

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
suspend fun ocrText(bitmap: Bitmap): String =
    suspendCancellableCoroutine { cont ->
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        client
            .process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                client.close()
                if (cont.isActive) cont.resume(result.text)
            }.addOnFailureListener {
                client.close()
                if (cont.isActive) cont.resume("")
            }
        cont.invokeOnCancellation { client.close() }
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
