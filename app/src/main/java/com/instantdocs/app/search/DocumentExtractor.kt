package com.instantdocs.app.search

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.instantdocs.app.ocrBitmapWithBoxes
import com.instantdocs.app.preview.DocumentFormatResolver
import com.instantdocs.app.preview.DocumentKind
import com.instantdocs.app.preview.DocxParser
import com.instantdocs.app.preview.PlainTextReader
import com.instantdocs.app.scanner.decodeOrientedBitmap
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import kotlin.math.roundToInt

/**
 * Multi-page offline content extractor supporting PDF text layers (with per-page
 * OCR fallback for scanned pages), multi-pass image OCR with bounding boxes,
 * native OOXML DOCX text, and plain text files.
 *
 * Lazily initializes PDFBox only when a PDF is actually extracted.
 */
object DocumentExtractor {
    @Volatile
    private var pdfBoxInitialized = false
    private val initLock = Any()

    private fun ensurePdfBox(context: Context) {
        if (pdfBoxInitialized) return
        synchronized(initLock) {
            if (!pdfBoxInitialized) {
                runCatching { PDFBoxResourceLoader.init(context.applicationContext) }
                pdfBoxInitialized = true
            }
        }
    }

    fun sha256Hex(file: File): String {
        if (!file.exists() || file.length() == 0L) return ""
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    digest.update(buf, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrDefault("")
    }

    /**
     * Extracts readable content page-by-page, skipping pages already in [alreadyIndexedPages]
     * so interrupted jobs resume without duplicating work.
     */
    suspend fun extractPages(
        context: Context,
        file: File,
        mime: String,
        alreadyIndexedPages: Set<Int>,
        onPageExtracted: (
            pageNo: Int,
            source: String,
            text: String,
            boxes: List<OcrWordBox>,
            confidence: Float,
        ) -> Unit,
    ): String =
        withContext(Dispatchers.IO) {
            if (!file.exists() || file.length() == 0L) return@withContext IndexStatus.FAILED
            when (DocumentFormatResolver.resolve(mime, file.name)) {
                DocumentKind.Pdf -> extractPdf(context, file, alreadyIndexedPages, onPageExtracted)
                DocumentKind.Image -> extractImage(file, alreadyIndexedPages, onPageExtracted)
                DocumentKind.Docx -> extractDocx(file, alreadyIndexedPages, onPageExtracted)
                DocumentKind.PlainText -> extractPlainText(file, alreadyIndexedPages, onPageExtracted)
                DocumentKind.Unsupported -> IndexStatus.READY
            }
        }

    private suspend fun extractPdf(
        context: Context,
        file: File,
        alreadyIndexedPages: Set<Int>,
        onPageExtracted: (Int, String, String, List<OcrWordBox>, Float) -> Unit,
    ): String {
        ensurePdfBox(context)
        var succeeded = 0
        var failed = 0
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var pdfDoc: PDDocument? = null
        try {
            pdfDoc = runCatching { PDDocument.load(file) }.getOrNull()
            val totalPages = pdfDoc?.numberOfPages ?: 0
            val stripper = PDFTextStripper()

            val effectiveCount =
                if (totalPages > 0) {
                    totalPages
                } else {
                    pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    renderer = PdfRenderer(pfd)
                    renderer.pageCount
                }

            if (effectiveCount <= 0) return IndexStatus.FAILED

            for (pageNo in 1..effectiveCount) {
                if (pageNo in alreadyIndexedPages) {
                    succeeded++
                    continue
                }
                try {
                    val textLayer =
                        if (pdfDoc != null) {
                            stripper.startPage = pageNo
                            stripper.endPage = pageNo
                            runCatching { stripper.getText(pdfDoc).trim() }.getOrDefault("")
                        } else {
                            ""
                        }

                    val alnumCount = textLayer.count { it.isLetterOrDigit() }
                    if (alnumCount >= 24) {
                        onPageExtracted(pageNo, "textlayer", textLayer, emptyList(), 1f)
                        succeeded++
                    } else {
                        // Scanned or outline-only PDF page: rasterize and run offline ML Kit OCR.
                        if (renderer == null) {
                            pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                            renderer = PdfRenderer(pfd)
                        }
                        val bmp = renderPdfPageForOcr(renderer, pageNo - 1)
                        if (bmp != null) {
                            try {
                                val ocr = ocrBitmapWithBoxes(bmp)
                                onPageExtracted(pageNo, "ocr", ocr.text, ocr.boxes, ocr.confidence)
                                succeeded++
                            } finally {
                                bmp.recycle()
                            }
                        } else if (textLayer.isNotBlank()) {
                            onPageExtracted(pageNo, "textlayer", textLayer, emptyList(), 0.7f)
                            succeeded++
                        } else {
                            failed++
                        }
                    }
                } catch (_: Throwable) {
                    failed++
                }
            }
        } catch (_: Throwable) {
            return if (succeeded > 0) IndexStatus.PARTIAL else IndexStatus.FAILED
        } finally {
            runCatching { pdfDoc?.close() }
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
        return when {
            succeeded == 0 && failed > 0 -> IndexStatus.FAILED
            failed > 0 -> IndexStatus.PARTIAL
            else -> IndexStatus.READY
        }
    }

    private fun renderPdfPageForOcr(
        renderer: PdfRenderer,
        zeroBasedIndex: Int,
    ): Bitmap? {
        if (zeroBasedIndex !in 0 until renderer.pageCount) return null
        return try {
            renderer.openPage(zeroBasedIndex).use { page ->
                val targetW = 1600
                val scale = targetW.toFloat() / page.width.coerceAtLeast(1)
                val outH = (page.height * scale).roundToInt().coerceIn(1, 2800)
                val bmp = Bitmap.createBitmap(targetW, outH, Bitmap.Config.ARGB_8888)
                Canvas(bmp).drawColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        } catch (_: Throwable) {
            null
        }
    }

    private suspend fun extractImage(
        file: File,
        alreadyIndexedPages: Set<Int>,
        onPageExtracted: (Int, String, String, List<OcrWordBox>, Float) -> Unit,
    ): String {
        if (1 in alreadyIndexedPages) return IndexStatus.READY
        val bmp = decodeOrientedBitmap(file, maxDim = 2000) ?: return IndexStatus.FAILED
        return try {
            val ocr = ocrBitmapWithBoxes(bmp)
            onPageExtracted(1, "ocr", ocr.text, ocr.boxes, ocr.confidence)
            IndexStatus.READY
        } catch (_: Throwable) {
            IndexStatus.FAILED
        } finally {
            bmp.recycle()
        }
    }

    private fun extractDocx(
        file: File,
        alreadyIndexedPages: Set<Int>,
        onPageExtracted: (Int, String, String, List<OcrWordBox>, Float) -> Unit,
    ): String {
        val full = DocxParser.extractPlainText(file, maxChars = 250_000)
        if (full.isBlank()) return IndexStatus.READY
        val chunks = full.chunked(4000)
        chunks.forEachIndexed { idx, chunk ->
            val pageNo = idx + 1
            if (pageNo !in alreadyIndexedPages) {
                onPageExtracted(pageNo, "textlayer", chunk, emptyList(), 1f)
            }
        }
        return IndexStatus.READY
    }

    private fun extractPlainText(
        file: File,
        alreadyIndexedPages: Set<Int>,
        onPageExtracted: (Int, String, String, List<OcrWordBox>, Float) -> Unit,
    ): String {
        val full = PlainTextReader.extractPreviewText(file, maxChars = 250_000)
        if (full.isBlank()) return IndexStatus.READY
        val chunks = full.chunked(4000)
        chunks.forEachIndexed { idx, chunk ->
            val pageNo = idx + 1
            if (pageNo !in alreadyIndexedPages) {
                onPageExtracted(pageNo, "textlayer", chunk, emptyList(), 1f)
            }
        }
        return IndexStatus.READY
    }
}
