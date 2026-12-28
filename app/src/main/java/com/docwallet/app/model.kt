package com.docwallet.app

/** A saved document. Plain data only — no Android types — so the search engine stays unit-testable. */
data class DocItem(
    val id: String,
    var title: String,
    var category: String,
    val fileName: String,
    val mime: String,
    val source: String, // "scan" or "upload"
    val createdAt: Long,
    var lastShownAt: Long = 0L,
    var showCount: Int = 0,
    var ocrText: String = "",
)

object Categories {
    val ALL = listOf("Identity", "School", "Receipt", "Other")

    /** Heuristic category from whatever text we have (title + OCR). */
    fun classify(text: String): String {
        val t = text.lowercase()
        return when {
            containsAny(t, "admission", "student", "university", "college", "school letter", "matric") -> "School"
            containsAny(t, "receipt", "payment", "paid", "total amount", "invoice") -> "Receipt"
            containsAny(
                t,
                "driver's license",
                "drivers license",
                "driving licence",
                "driver licence",
                "national identity",
                "nin",
                "national identification",
                "voter",
                "passport",
                "identity card",
            ) -> "Identity"
            else -> "Other"
        }
    }

    private fun containsAny(
        text: String,
        vararg needles: String,
    ) = needles.any { text.contains(it) }
}
