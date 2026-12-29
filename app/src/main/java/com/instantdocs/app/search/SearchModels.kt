package com.instantdocs.app.search

/** Normalized [0f..1f] OCR bounding box for highlighting matched words in viewers. */
data class OcrWordBox(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    companion object {
        /**
         * Pure-Kotlin compact serialization (`escapedText\tleft\ttop\tright\tbottom` per line).
         * Avoids Android `org.json` stubs so JVM unit tests run the exact production encoder.
         */
        fun encodeList(boxes: List<OcrWordBox>): String {
            if (boxes.isEmpty()) return ""
            val sb = StringBuilder(boxes.size * 32)
            for ((idx, b) in boxes.withIndex()) {
                if (idx > 0) sb.append('\n')
                sb.append(escapeField(b.text))
                sb.append('\t')
                sb.append(b.left)
                sb.append('\t')
                sb.append(b.top)
                sb.append('\t')
                sb.append(b.right)
                sb.append('\t')
                sb.append(b.bottom)
            }
            return sb.toString()
        }

        fun decodeList(encoded: String): List<OcrWordBox> {
            if (encoded.isBlank()) return emptyList()
            val out = ArrayList<OcrWordBox>()
            for (line in encoded.lineSequence()) {
                if (line.isEmpty()) continue
                val parts = line.split('\t')
                if (parts.size != 5) continue
                val l = parts[1].toFloatOrNull() ?: continue
                val t = parts[2].toFloatOrNull() ?: continue
                val r = parts[3].toFloatOrNull() ?: continue
                val b = parts[4].toFloatOrNull() ?: continue
                out.add(OcrWordBox(unescapeField(parts[0]), l, t, r, b))
            }
            return out
        }

        private fun escapeField(raw: String): String =
            raw
                .replace("\\", "\\\\")
                .replace("\t", "\\t")
                .replace("\n", "\\n")
                .replace("\r", "\\r")

        private fun unescapeField(raw: String): String {
            if ('\\' !in raw) return raw
            val sb = StringBuilder(raw.length)
            var i = 0
            while (i < raw.length) {
                val ch = raw[i]
                if (ch == '\\' && i + 1 < raw.length) {
                    val next = raw[i + 1]
                    when (next) {
                        't' -> sb.append('\t')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        '\\' -> sb.append('\\')
                        else -> sb.append(next)
                    }
                    i += 2
                } else {
                    sb.append(ch)
                    i++
                }
            }
            return sb.toString()
        }
    }
}

/** Exact money amount stored in integer minor units (e.g. kobo/cents), never floats. */
data class ExtractedAmount(
    val minor: Long,
    val currency: String?,
    val raw: String,
)

data class IndexedDocMeta(
    val uid: String,
    val displayName: String,
    val mime: String,
    val sha256: String,
    val addedAt: Long,
    val lastShownAt: Long = 0L,
    val showCount: Int = 0,
    val category: String = "Other",
    val note: String = "",
)

enum class SearchMatchKind {
    Exact,
    Prefix,
    Substring,
    Synonym,
    Typo,
    Amount,
    DocType,
}

data class SearchHit(
    val docUid: String,
    val bestPageNo: Int,
    val score: Double,
    val snippet: String,
    val highlightRanges: List<IntRange>,
    val titleHighlightRanges: List<IntRange>,
    val matchedAmount: String?,
    val matchKinds: Set<SearchMatchKind>,
    val matchBoxes: List<OcrWordBox>,
)

data class SearchResponse(
    val hits: List<SearchHit>,
    val suggestedCorrection: String? = null,
)

data class IndexingProgress(
    val total: Int = 0,
    val pending: Int = 0,
    val extracting: Int = 0,
    val ready: Int = 0,
    val failed: Int = 0,
) {
    val activeCount: Int get() = pending + extracting
    val isActive: Boolean get() = activeCount > 0
}

object IndexStatus {
    const val QUEUED = "queued"
    const val EXTRACTING = "extracting"
    const val READY = "ready"
    const val PARTIAL = "partial"
    const val FAILED = "failed"
}
