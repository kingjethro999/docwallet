package com.instantdocs.app.preview

import java.util.Locale

enum class DocumentKind {
    Image,
    Pdf,
    Docx,
    PlainText,
    Unsupported,
}

/**
 * Pure Kotlin MIME/extension resolver for unified offline document dispatch,
 * import normalization, and display metadata.
 */
object DocumentFormatResolver {
    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "bmp")
    private val textExtensions =
        setOf("txt", "md", "markdown", "csv", "tsv", "json", "xml", "yaml", "yml", "log", "ini", "conf")
    private val codeLikeExtensions = setOf("json", "xml", "csv", "tsv", "yaml", "yml", "log", "ini", "conf")

    fun extensionFromName(fileName: String): String {
        val clean = fileName.substringAfterLast('/').substringAfterLast('\\')
        val dot = clean.lastIndexOf('.')
        if (dot <= 0 || dot == clean.lastIndex) return ""
        return clean.substring(dot + 1).lowercase(Locale.US)
    }

    fun resolve(
        mime: String,
        fileName: String,
    ): DocumentKind {
        val m = mime.lowercase(Locale.US).substringBefore(';').trim()
        val ext = extensionFromName(fileName)

        return when {
            m == "application/pdf" || ext == "pdf" -> DocumentKind.Pdf
            m == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ||
                ext == "docx" -> DocumentKind.Docx
            m.startsWith("image/") || ext in imageExtensions -> DocumentKind.Image
            m.startsWith("text/") ||
                m == "application/json" ||
                m == "application/xml" ||
                m == "application/csv" ||
                ext in textExtensions -> DocumentKind.PlainText
            else -> DocumentKind.Unsupported
        }
    }

    fun extensionForImport(
        mime: String?,
        displayName: String?,
    ): String {
        val fromName = displayName?.let { extensionFromName(it) }.orEmpty()
        if (fromName.isNotBlank() && fromName.length <= 8 && fromName.all { it.isLetterOrDigit() }) {
            return fromName
        }
        val m =
            mime
                ?.lowercase(Locale.US)
                ?.substringBefore(';')
                ?.trim()
                .orEmpty()
        return when (m) {
            "application/pdf" -> "pdf"
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
            "application/msword" -> "doc"
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xlsx"
            "application/vnd.ms-excel" -> "xls"
            "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "pptx"
            "application/vnd.ms-powerpoint" -> "ppt"
            "application/zip" -> "zip"
            "application/json" -> "json"
            "application/xml", "text/xml" -> "xml"
            "text/markdown" -> "md"
            "text/csv" -> "csv"
            "text/plain" -> "txt"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/heic" -> "heic"
            "image/heif" -> "heif"
            "image/jpeg", "image/jpg" -> "jpg"
            else -> "bin"
        }
    }

    fun mimeForExtension(
        ext: String,
        fallbackMime: String? = null,
    ): String {
        val normalized = ext.lowercase(Locale.US).trimStart('.')
        return when (normalized) {
            "pdf" -> "application/pdf"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "doc" -> "application/msword"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "xls" -> "application/vnd.ms-excel"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "ppt" -> "application/vnd.ms-powerpoint"
            "zip" -> "application/zip"
            "txt", "log", "ini", "conf" -> "text/plain"
            "md", "markdown" -> "text/markdown"
            "csv" -> "text/csv"
            "tsv" -> "text/tab-separated-values"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "yaml", "yml" -> "text/yaml"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "heic" -> "image/heic"
            "heif" -> "image/heif"
            "bmp" -> "image/bmp"
            else -> fallbackMime?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
        }
    }

    fun friendlyTypeLabel(
        mime: String,
        fileName: String,
    ): String {
        val ext = extensionFromName(fileName)
        return when (ext) {
            "pdf" -> "PDF"
            "docx" -> "Word Document"
            "doc" -> "Word 97-2003"
            "xlsx", "xls" -> "Spreadsheet"
            "pptx", "ppt" -> "Presentation"
            "txt" -> "Plain Text"
            "md", "markdown" -> "Markdown"
            "csv" -> "CSV"
            "tsv" -> "TSV"
            "json" -> "JSON"
            "xml" -> "XML"
            "yaml", "yml" -> "YAML"
            "zip" -> "ZIP Archive"
            "jpg", "jpeg" -> "JPEG Image"
            "png" -> "PNG Image"
            "webp" -> "WebP Image"
            "heic", "heif" -> "HEIC Image"
            else ->
                when (resolve(mime, fileName)) {
                    DocumentKind.Pdf -> "PDF"
                    DocumentKind.Docx -> "Word Document"
                    DocumentKind.Image -> "Image"
                    DocumentKind.PlainText -> "Text"
                    DocumentKind.Unsupported -> ext.uppercase(Locale.US).ifBlank { "File" }
                }
        }
    }

    fun shortBadgeLabel(
        mime: String,
        fileName: String,
    ): String {
        val ext = extensionFromName(fileName)
        if (ext.isNotBlank() && ext.length <= 4) {
            return ext.uppercase(Locale.US)
        }
        return when (resolve(mime, fileName)) {
            DocumentKind.Pdf -> "PDF"
            DocumentKind.Docx -> "DOCX"
            DocumentKind.Image -> "IMG"
            DocumentKind.PlainText -> "TXT"
            DocumentKind.Unsupported -> "FILE"
        }
    }

    fun isCodeLikeText(
        mime: String,
        fileName: String,
    ): Boolean {
        val ext = extensionFromName(fileName)
        val m = mime.lowercase(Locale.US)
        return ext in codeLikeExtensions ||
            m == "application/json" ||
            m == "application/xml" ||
            m == "text/csv"
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / kb)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / mb)
            else -> String.format(Locale.US, "%.2f GB", bytes / gb)
        }
    }
}
