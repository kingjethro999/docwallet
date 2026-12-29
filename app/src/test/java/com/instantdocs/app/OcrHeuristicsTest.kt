package com.instantdocs.app

import com.instantdocs.app.search.OcrHeuristics
import com.instantdocs.app.search.OcrWordBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrHeuristicsTest {
    @Test
    fun suggestTitleRejectsGarbledOcrAndUsesCategoryFallback() {
        val title =
            OcrHeuristics.suggestTitle(
                ocr = "Yol be nculied weour aal dentiy",
                fallback = "Scanned Document",
                category = "Identity",
                confidence = 0.55f,
            )
        assertEquals("Identity Document", title)
    }

    @Test
    fun suggestTitlePicksReadableHeadingOverNoiseAndDisclaimers() {
        val ocr =
            """
            12/09/2026
            You will be notified upon verification
            Yol be nculied weour aal dentiy
            National Identification Number Slip (NINS)
            www.example.gov/verify
            """.trimIndent()
        val title =
            OcrHeuristics.suggestTitle(
                ocr = ocr,
                fallback = "Scanned Document",
                category = "Identity",
                confidence = 0.85f,
            )
        assertEquals("National Identification Number Slip (NINS)", title)
    }

    @Test
    fun suggestTitleHandlesReceiptsOfferLettersAndCvsAndFormatsAllCaps() {
        assertEquals(
            "Lincoln College Tuition Fee Receipt",
            OcrHeuristics.suggestTitle(
                ocr = "LINCOLN COLLEGE TUITION FEE RECEIPT\nAmount Paid: 30,000.00",
                fallback = "Scanned Document",
                category = "Receipts",
                confidence = 0.90f,
            ),
        )
        assertEquals(
            "Employment Offer Letter",
            OcrHeuristics.suggestTitle(
                ocr = "EMPLOYMENT OFFER LETTER\nDear Candidate,",
                fallback = "Uploaded Document",
                category = "Work",
                confidence = 0.92f,
            ),
        )
        assertEquals(
            "Curriculum Vitae",
            OcrHeuristics.suggestTitle(
                ocr = "CURRICULUM VITAE\nExperience\nSkills",
                fallback = "Uploaded Document",
                category = "Work",
                confidence = 0.92f,
            ),
        )
    }

    @Test
    fun readabilityAndOrientationStrengthDistinguishEnglishFromGibberish() {
        assertFalse(
            OcrHeuristics.isStrongOrientationRead(
                "Yol be nculied weour aal dentiy",
                confidence = 0.80f,
            ),
        )
        assertTrue(
            OcrHeuristics.isStrongOrientationRead(
                "National Identity Management System Federal Republic",
                confidence = 0.85f,
            ),
        )
        val goodScore =
            OcrHeuristics.readabilityScore("Lincoln College Tuition Receipt Amount Paid", 0.88f)
        val badScore =
            OcrHeuristics.readabilityScore("Yol be nculied weour aal dentiy", 0.65f)
        assertTrue("Expected readable score ($goodScore) > garbled score ($badScore)", goodScore > badScore)
    }

    @Test
    fun unrotateBoxMapsAllQuarterTurnsAccurately() {
        val box = OcrWordBox("ID", left = 0.1f, top = 0.2f, right = 0.3f, bottom = 0.4f)
        assertEquals(box, OcrHeuristics.unrotateBox(box, 0))

        val r90 = OcrHeuristics.unrotateBox(box, 90)
        assertEquals(0.2f, r90.left, 0.001f)
        assertEquals(0.7f, r90.top, 0.001f)
        assertEquals(0.4f, r90.right, 0.001f)
        assertEquals(0.9f, r90.bottom, 0.001f)

        val r180 = OcrHeuristics.unrotateBox(box, 180)
        assertEquals(0.7f, r180.left, 0.001f)
        assertEquals(0.6f, r180.top, 0.001f)
        assertEquals(0.9f, r180.right, 0.001f)
        assertEquals(0.8f, r180.bottom, 0.001f)

        val r270 = OcrHeuristics.unrotateBox(box, 270)
        assertEquals(0.6f, r270.left, 0.001f)
        assertEquals(0.1f, r270.top, 0.001f)
        assertEquals(0.8f, r270.right, 0.001f)
        assertEquals(0.3f, r270.bottom, 0.001f)
    }
}
