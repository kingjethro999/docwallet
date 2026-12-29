package com.instantdocs.app

/** A saved document. Plain data with no Android types, so the search engine stays unit-testable. */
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
    var note: String = "",
)

object Categories {
    val ALL = listOf("Identity", "Education", "Work", "Receipts", "Other")

    /** Maps legacy category names to the current global taxonomy. */
    fun normalize(category: String): String =
        when (category.trim()) {
            "School" -> "Education"
            "Receipt" -> "Receipts"
            in ALL -> category.trim()
            else -> "Other"
        }

    /** Heuristic category from whatever text we have (title + OCR). */
    fun classify(text: String): String {
        val t = text.lowercase()
        return when {
            containsAny(
                t,
                "receipt",
                "payment",
                "paid",
                "total amount",
                "invoice",
                "billing",
                "transaction",
                "warranty",
                "tuition receipt",
                "fee receipt",
            ) -> "Receipts"
            containsAny(
                t,
                "admission",
                "student",
                "university",
                "college",
                "school",
                "diploma",
                "degree",
                "graduation",
                "transcript",
                "course registration",
                "enrollment",
                "exam",
                "certificate of completion",
                "high school",
                "matric",
            ) -> "Education"
            containsAny(
                t,
                "employment",
                "offer letter",
                "contract",
                "agreement",
                "acquisition",
                "appointment",
                "promotion",
                "resume",
                "work permit",
                "nda",
                "employer",
                "payroll",
                "company",
            ) -> "Work"
            containsAny(
                t,
                "passport",
                "visa",
                "driver's license",
                "drivers license",
                "driving licence",
                "driver licence",
                "national identity",
                "national identification",
                "identity card",
                "birth certificate",
                "voter",
                "nin",
            ) -> "Identity"
            else -> "Other"
        }
    }

    private fun containsAny(
        text: String,
        vararg needles: String,
    ) = needles.any { text.contains(it) }
}
