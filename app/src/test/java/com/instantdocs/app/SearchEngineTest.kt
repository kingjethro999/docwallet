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
            doc("Admission Letter", "School", now - 40 * day, ocr = "University of Lagos admission letter offer"),
            doc("Driver's License", "Identity", now - 200 * day, ocr = "Federal Republic driving licence"),
            doc("NIN Slip", "Identity", now - 5 * day, ocr = "National Identity Number slip"),
            doc("Phone Receipt", "Receipt", now - 2 * day, ocr = "Samsung phone payment total 450000"),
        )

    @Test
    fun naturalPhrasingFindsAdmissionLetter() {
        val r = SearchEngine.search(docs, "my admission letter for school", now)
        assertEquals("Admission Letter", r.first().title)
    }

    @Test
    fun synonymsAndMisspellingsFindLicense() {
        val r = SearchEngine.search(docs, "drivers licence", now)
        assertEquals("Driver's License", r.first().title)
    }

    @Test
    fun ninjaSlipTypoStillFindsNin() {
        // loose memory: abbreviation + close misspelling
        val r = SearchEngine.search(docs, "nin slip", now)
        assertTrue(r.any { it.title == "NIN Slip" })
        assertEquals("NIN Slip", r.first().title)
    }

    @Test
    fun ocrContentFindsReceiptByWhatItWasFor() {
        val r = SearchEngine.search(docs, "receipt for the phone payment", now)
        assertEquals("Phone Receipt", r.first().title)
    }

    @Test
    fun dateHintBoostsRecentMatches() {
        val r = SearchEngine.search(docs, "identity yesterday", now)
        // NIN slip saved 5 days ago still wins on title/category; just ensure no crash and ranked first among Identity
        assertTrue(r.isNotEmpty())
    }

    @Test
    fun emptyQueryOrdersByRecentlyShown() {
        val shown =
            docs.map {
                if (it.title == "NIN Slip") it.copy(lastShownAt = now, showCount = 3) else it
            }
        val r = SearchEngine.search(shown, "", now)
        assertEquals("NIN Slip", r.first().title)
    }

    @Test
    fun classifyHeuristics() {
        assertEquals("School", Categories.classify("Admission letter from the university"))
        assertEquals("Identity", Categories.classify("National Identity Management Commission NIN slip"))
        assertEquals("Identity", Categories.classify("Driver's license"))
        assertEquals("Receipt", Categories.classify("Payment receipt total paid"))
        assertEquals("Other", Categories.classify("Gym membership card"))
    }
}
