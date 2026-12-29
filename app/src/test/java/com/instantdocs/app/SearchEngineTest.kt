package com.instantdocs.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEngineTest {
    private val now = 1_700_000_000_000L
    private val day = 24L * 60 * 60 * 1000

    private fun doc(
        title: String,
        category: String,
        createdAt: Long,
        ocr: String = "",
        lastShownAt: Long = 0,
    ) = DocItem(
        id = title,
        title = title,
        category = category,
        fileName = "f.jpg",
        mime = "image/jpeg",
        source = "scan",
        createdAt = createdAt,
        lastShownAt = lastShownAt,
        ocrText = ocr,
    )

    private val docs =
        listOf(
            doc(
                "Graduation Certificate",
                "Education",
                now - 40 * day,
                ocr = "Bachelor of Science graduation diploma university",
            ),
            doc(
                "Employment Contract",
                "Work",
                now - 20 * day,
                ocr = "Offer of employment agreement and compensation terms",
            ),
            doc(
                "Passport Copy",
                "Identity",
                now - 5 * day,
                ocr = "International passport identity travel document",
            ),
            doc(
                "Tuition Fee Receipt",
                "Receipts",
                now - 2 * day,
                ocr = "University tuition payment paid total amount 2400",
            ),
            doc(
                "Course Registration",
                "Education",
                now - 1 * day,
                ocr = "Fall semester student enrollment and exam registration",
            ),
        )

    @Test
    fun naturalPhrasingFindsGraduationCertificate() {
        val r = SearchEngine.search(docs, "my graduation diploma", now)
        assertEquals("Graduation Certificate", r.first().title)
    }

    @Test
    fun synonymsFindEmploymentContract() {
        val r = SearchEngine.search(docs, "job agreement", now)
        assertEquals("Employment Contract", r.first().title)
    }

    @Test
    fun identitySearchFindsPassport() {
        val r = SearchEngine.search(docs, "passport id", now)
        assertTrue(r.any { it.title == "Passport Copy" })
        assertEquals("Passport Copy", r.first().title)
    }

    @Test
    fun ocrContentFindsReceiptByWhatItWasFor() {
        val r = SearchEngine.search(docs, "receipt for the tuition payment", now)
        assertEquals("Tuition Fee Receipt", r.first().title)
    }

    @Test
    fun dateHintBoostsRecentMatches() {
        val r = SearchEngine.search(docs, "registration yesterday", now)
        assertTrue(r.isNotEmpty())
        assertEquals("Course Registration", r.first().title)
    }

    @Test
    fun emptyQueryOrdersByRecentlyShown() {
        val shown =
            docs.map {
                if (it.title == "Passport Copy") it.copy(lastShownAt = now, showCount = 3) else it
            }
        val r = SearchEngine.search(shown, "", now)
        assertEquals("Passport Copy", r.first().title)
    }

    @Test
    fun classifyHeuristicsCoverGlobalCategories() {
        assertEquals("Education", Categories.classify("Admission letter from the university"))
        assertEquals("Education", Categories.classify("High school graduation diploma"))
        assertEquals("Work", Categories.classify("Employment contract and offer letter"))
        assertEquals("Work", Categories.classify("Company acquisition agreement"))
        assertEquals("Identity", Categories.classify("International passport identity card"))
        assertEquals("Identity", Categories.classify("Driver's license"))
        assertEquals("Receipts", Categories.classify("Exam fee payment receipt total paid"))
        assertEquals("Other", Categories.classify("Gym membership card"))
    }

    @Test
    fun normalizeMigratesLegacyCategories() {
        assertEquals("Education", Categories.normalize("School"))
        assertEquals("Receipts", Categories.normalize("Receipt"))
        assertEquals("Work", Categories.normalize("Work"))
        assertEquals("Other", Categories.normalize("Unknown"))
    }
}
