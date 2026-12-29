package com.instantdocs.app.scanner

import android.content.ContentValues
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * Bundles one or more processed image files into a crisp offline PDF using
 * Android's native PdfDocument API, and exports saved vault files to Downloads.
 */
object PdfBundler {
    fun exportImageFilesToPdf(
        pageFiles: List<File>,
        outputPdf: File,
        maxPageDim: Int = 2000,
    ): Boolean {
        if (pageFiles.isEmpty()) return false
        val document = PdfDocument()
        return try {
            var pagesWritten = 0
            pageFiles.forEachIndexed { index, file ->
                val bmp = decodeOrientedBitmap(file, maxPageDim) ?: return@forEachIndexed
                try {
                    val isLandscape = bmp.width > bmp.height
                    val targetW = if (isLandscape) 1684 else 1190
                    val scale = targetW.toFloat() / bmp.width.coerceAtLeast(1)
                    val targetH = (bmp.height * scale).roundToInt().coerceAtLeast(1)
                    val pageInfo = PdfDocument.PageInfo.Builder(targetW, targetH, index + 1).create()
                    val page = document.startPage(pageInfo)
                    page.canvas.drawColor(Color.WHITE)
                    page.canvas.drawBitmap(
                        bmp,
                        null,
                        Rect(0, 0, targetW, targetH),
                        null,
                    )
                    document.finishPage(page)
                    pagesWritten++
                } finally {
                    bmp.recycle()
                }
            }
            if (pagesWritten == 0) return false
            outputPdf.parentFile?.mkdirs()
            FileOutputStream(outputPdf).use { out ->
                document.writeTo(out)
            }
            outputPdf.exists() && outputPdf.length() > 0L
        } catch (_: Exception) {
            false
        } finally {
            runCatching { document.close() }
        }
    }

    /** Copies a vault document into the user's Downloads folder offline. */
    fun exportFileToDownloads(
        context: Context,
        sourceFile: File,
        displayName: String,
        mime: String,
    ): Boolean {
        if (!sourceFile.exists()) return false
        val safeName = displayName.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "document" }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values =
                    ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                        put(MediaStore.Downloads.MIME_TYPE, mime.ifBlank { "application/octet-stream" })
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: return false
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            }.getOrDefault(false)
        } else {
            exportToLegacyDownloads(sourceFile, safeName)
        }
    }

    @Suppress("DEPRECATION")
    private fun exportToLegacyDownloads(
        sourceFile: File,
        safeName: String,
    ): Boolean =
        runCatching {
            val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            downloads.mkdirs()
            val target = File(downloads, safeName)
            sourceFile.copyTo(target, overwrite = true)
            target.exists()
        }.getOrDefault(false)
}
