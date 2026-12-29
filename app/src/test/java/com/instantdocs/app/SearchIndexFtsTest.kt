package com.instantdocs.app

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import com.instantdocs.app.search.IndexStatus
import com.instantdocs.app.search.IndexedDocMeta
import com.instantdocs.app.search.OcrWordBox
import com.instantdocs.app.search.SearchIndexDb
import com.instantdocs.app.search.SearchNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Types

/** Minimal JVM SQLiteDriver adapter over sqlite-jdbc so unit tests run the real FTS5 schema. */
private class JdbcSqliteDriver : SQLiteDriver {
    override fun open(fileName: String): SQLiteConnection {
        val jdbc = DriverManager.getConnection("jdbc:sqlite:$fileName")
        return JdbcSQLiteConnection(jdbc)
    }

    private class JdbcSQLiteConnection(
        private val conn: Connection,
    ) : SQLiteConnection {
        override fun prepare(sql: String): SQLiteStatement = JdbcSQLiteStatement(conn.prepareStatement(sql))

        override fun close() {
            conn.close()
        }
    }

    private class JdbcSQLiteStatement(
        private val ps: PreparedStatement,
    ) : SQLiteStatement {
        private var rs: ResultSet? = null
        private var executed = false

        override fun bindBlob(
            index: Int,
            value: ByteArray,
        ) {
            ps.setBytes(index, value)
        }

        override fun bindDouble(
            index: Int,
            value: Double,
        ) {
            ps.setDouble(index, value)
        }

        override fun bindLong(
            index: Int,
            value: Long,
        ) {
            ps.setLong(index, value)
        }

        override fun bindText(
            index: Int,
            value: String,
        ) {
            ps.setString(index, value)
        }

        override fun bindNull(index: Int) {
            ps.setNull(index, Types.NULL)
        }

        override fun getBlob(index: Int): ByteArray = rs?.getBytes(index + 1) ?: ByteArray(0)

        override fun getDouble(index: Int): Double = rs?.getDouble(index + 1) ?: 0.0

        override fun getLong(index: Int): Long = rs?.getLong(index + 1) ?: 0L

        override fun getText(index: Int): String = rs?.getString(index + 1) ?: ""

        override fun isNull(index: Int): Boolean = rs?.getObject(index + 1) == null

        override fun getColumnCount(): Int = rs?.metaData?.columnCount ?: 0

        override fun getColumnName(index: Int): String = rs?.metaData?.getColumnName(index + 1) ?: ""

        override fun getColumnType(index: Int): Int = rs?.metaData?.getColumnType(index + 1) ?: Types.NULL

        override fun step(): Boolean {
            if (!executed) {
                executed = true
                val hasResultSet = ps.execute()
                if (hasResultSet) {
                    rs = ps.resultSet
                } else {
                    return false
                }
            }
            return rs?.next() ?: false
        }

        override fun reset() {
            rs?.close()
            rs = null
            executed = false
        }

        override fun clearBindings() {
            ps.clearParameters()
        }

        override fun close() {
            rs?.close()
            ps.close()
        }
    }
}

class SearchIndexFtsTest {
    private val now = 1_798_496_522_000L

    private fun withIndex(block: (SearchIndexDb) -> Unit) {
        val tempDb = File.createTempFile("instant_docs_fts_test_", ".db")
        val db = SearchIndexDb(JdbcSqliteDriver(), tempDb.absolutePath)
        try {
            block(db)
        } finally {
            db.close()
            tempDb.delete()
            File("${tempDb.absolutePath}-wal").delete()
            File("${tempDb.absolutePath}-shm").delete()
        }
    }

    @Test
    fun acceptanceSuiteCoversRandomFilenamesAmountsSynonymsTyposAndSafety() =
        withIndex { db ->
            // Import CV, Pitch Deck, and Thumbnail under RANDOM names so filenames cannot help.
            db.registerDocument(IndexedDocMeta("cv", "scan_0001.pdf", "application/pdf", "h1", now))
            db.indexPage(
                "cv",
                1,
                "textlayer",
                "King Jethro Jerry. Profile. Experience: witty software engineer. Skills: Kotlin, Compose.",
            )
            db.indexPage(
                "cv",
                2,
                "textlayer",
                "Education: BSc Computer Science. Built rough prototypes into production apps.",
            )
            db.finishDocument("cv", IndexStatus.READY)

            db.registerDocument(IndexedDocMeta("deck", "doc_9f2a.pdf", "application/pdf", "h2", now))
            db.indexPage("deck", 1, "textlayer", "Zelthia. Problem and Solution overview.")
            db.indexPage("deck", 8, "textlayer", "Business Model and Revenue projections for market traction.")
            db.indexPage("deck", 17, "textlayer", "Team note with witty tagline for investors.")
            db.finishDocument("deck", IndexStatus.READY)

            db.registerDocument(IndexedDocMeta("thumb", "IMG_4471.png", "image/png", "h3", now))
            db.indexPage(
                "thumb",
                1,
                "ocr",
                "PromptDock Mini. ROUGH IDEA. BETTER PROMPT.",
                boxes = listOf(OcrWordBox("ROUGH", 0.05f, 0.30f, 0.28f, 0.40f)),
            )
            db.finishDocument("thumb", IndexStatus.READY)

            // Generate 1 Lincoln College receipt + 30 decoy 30,000 receipts + 3,000 and 300,000 decoys.
            db.registerDocument(IndexedDocMeta("lincoln", "RCP_000.jpg", "image/jpeg", "hl", now))
            db.indexPage(
                "lincoln",
                1,
                "ocr",
                "Transaction Successful. Beneficiary: Lincoln College application fee. " +
                    "Amount: ₦30,000.00. Reference: 12345678901",
            )
            db.finishDocument("lincoln", IndexStatus.READY)

            for (i in 1..30) {
                val uid = "decoy_$i"
                val fmt =
                    when (i % 4) {
                        0 -> "₦30,000"
                        1 -> "N30,000.00"
                        2 -> "NGN30000"
                        else -> "30k"
                    }
                db.registerDocument(IndexedDocMeta(uid, "RCP_$i.jpg", "image/jpeg", "hd$i", now))
                db.indexPage(uid, 1, "ocr", "Payment receipt. Paid to Vendor $i. Amount $fmt.")
                db.finishDocument(uid, IndexStatus.READY)
            }

            db.registerDocument(IndexedDocMeta("d3k", "RCP_3K.jpg", "image/jpeg", "h3k", now))
            db.indexPage("d3k", 1, "ocr", "Receipt paid amount ₦3,000.00")
            db.finishDocument("d3k", IndexStatus.READY)

            db.registerDocument(IndexedDocMeta("d300k", "RCP_300K.jpg", "image/jpeg", "h300k", now))
            db.indexPage("d300k", 1, "ocr", "Receipt paid amount ₦300,000.00")
            db.finishDocument("d300k", IndexStatus.READY)

            // 1. "my resume", "cv", "curriculum vitae" -> CV first
            assertEquals(
                "cv",
                db
                    .search("my resume")
                    .hits
                    .first()
                    .docUid,
            )
            assertEquals(
                "cv",
                db
                    .search("cv")
                    .hits
                    .first()
                    .docUid,
            )
            assertEquals(
                "cv",
                db
                    .search("curriculum vitae")
                    .hits
                    .first()
                    .docUid,
            )

            // 2. "king jethro" -> CV first
            assertEquals(
                "cv",
                db
                    .search("king jethro")
                    .hits
                    .first()
                    .docUid,
            )

            // 3. "revenue" -> Deck appears on Page 8
            val revHit = db.search("revenue").hits.first { it.docUid == "deck" }
            assertEquals(8, revHit.bestPageNo)

            // 4. "pitch deck" -> Deck first
            assertEquals(
                "deck",
                db
                    .search("pitch deck")
                    .hits
                    .first()
                    .docUid,
            )

            // 5. "witty" -> both CV and Deck
            val wittyUids =
                db
                    .search("witty")
                    .hits
                    .map { it.docUid }
                    .toSet()
            assertTrue("Expected cv in witty hits", "cv" in wittyUids)
            assertTrue("Expected deck in witty hits", "deck" in wittyUids)

            // 6. "rough" -> Thumbnail appears with OCR box highlight
            val roughThumb = db.search("rough").hits.first { it.docUid == "thumb" }
            assertTrue(roughThumb.highlightRanges.isNotEmpty())
            assertTrue(roughThumb.matchBoxes.any { it.text == "ROUGH" })

            // 7. "prompt dock" and "promptdock" -> Thumbnail
            assertEquals(
                "thumb",
                db
                    .search("prompt dock")
                    .hits
                    .first()
                    .docUid,
            )
            assertEquals(
                "thumb",
                db
                    .search("promptdock")
                    .hits
                    .first()
                    .docUid,
            )
            assertEquals(
                "thumb",
                db
                    .search("dock")
                    .hits
                    .first()
                    .docUid,
            )

            // 8 & 9. Lincoln College amount variations -> Lincoln receipt first
            assertEquals(
                "lincoln",
                db
                    .search("lincoln college 30,000")
                    .hits
                    .first()
                    .docUid,
            )
            assertEquals(
                "lincoln",
                db
                    .search("lincoln 30k")
                    .hits
                    .first()
                    .docUid,
            )
            assertEquals(
                "lincoln",
                db
                    .search("30000 lincoln")
                    .hits
                    .first()
                    .docUid,
            )
            assertEquals(
                "lincoln",
                db
                    .search("lincoln ₦30,000")
                    .hits
                    .first()
                    .docUid,
            )

            // 10. Typo recovery: "linclon colege" -> Lincoln first
            val typoResp = db.search("linclon colege")
            assertEquals("lincoln", typoResp.hits.first().docUid)

            // 11. Exact number match: "30,000" excludes 3,000 and 300,000
            val thirtyK =
                db
                    .search("30,000")
                    .hits
                    .map { it.docUid }
                    .toSet()
            assertTrue("lincoln" in thirtyK)
            assertFalse("d3k" in thirtyK)
            assertFalse("d300k" in thirtyK)

            // 12. Nonsense query -> no results
            assertTrue(db.search("zzqxv").hits.isEmpty())

            // 13. Special characters & emoji -> no crash
            db.search("\"lincoln\" (college) - [30k]* 🚀")

            // 15. Idempotent re-indexing creates zero duplicates.
            db.indexPage(
                "deck",
                8,
                "textlayer",
                "Business Model and Revenue projections for market traction.",
            )
            assertEquals(1, db.search("revenue").hits.count { it.docUid == "deck" })

            // 16. Delete removes document from both table and FTS
            db.removeDocument("lincoln")
            assertFalse(db.search("lincoln").hits.any { it.docUid == "lincoln" })

            // 17. Backfill detection returns docs below the next index version.
            assertTrue(
                db.documentsNeedingIndex(SearchIndexDb.CURRENT_INDEX_VERSION + 1).contains("deck"),
            )

            // 17b. User note is searchable at title weight
            db.setNote("deck", "Special board review copy")
            assertEquals(
                "deck",
                db
                    .search("board review")
                    .hits
                    .first()
                    .docUid,
            )
        }

    @Test
    fun normalizerHandlesOcrSpacingAndRejectsPhoneNumbersAsAmounts() {
        val amounts = SearchNormalizer.extractAmounts("Total paid: ₦30, 000.00. Call 08012345678.")
        assertEquals(1, amounts.size)
        assertEquals(3_000_000L, amounts.first().minor)
        assertEquals("NGN", amounts.first().currency)
        assertEquals(1_500_000_00L, SearchNormalizer.parseToMinorUnits("1.5m"))
    }

    @Test
    fun tenThousandDocumentBenchmarkMeetsLatencyBudget() =
        withIndex { db ->
            val words =
                listOf(
                    "contract",
                    "university",
                    "tuition",
                    "receipt",
                    "passport",
                    "license",
                    "revenue",
                    "engineering",
                    "design",
                    "budget",
                )
            db.runBatch {
                for (i in 1..10_000) {
                    val uid = "doc_$i"
                    val w1 = words[i % words.size]
                    val w2 = words[(i * 7) % words.size]
                    registerDocument(IndexedDocMeta(uid, "file_${i}_$w1.pdf", "application/pdf", "sha$i", now - i))
                    indexPage(
                        uid,
                        1,
                        "textlayer",
                        "Document $i about $w1 and $w2. Total paid ₦${(i % 50 + 1) * 1000}.00",
                    )
                }
                // Add one unique needle for selective lookup.
                registerDocument(IndexedDocMeta("needle", "scan_needle.jpg", "image/jpeg", "shan", now))
                indexPage("needle", 1, "ocr", "Lincoln College application fee ₦30,000.00")
                finishDocument("needle", IndexStatus.READY)
            }

            val queries =
                listOf("lincoln college 30,000", "revenue", "tuition receipt", "passport", "engineering budget", "30k")
            val timingsMs = mutableListOf<Double>()
            val perQuery = linkedMapOf<String, MutableList<Double>>()
            // Warm index pages and JIT across query shapes before measuring steady-state latency.
            for (q in queries) {
                db.search(q, limit = 30)
            }
            repeat(60) { idx ->
                val q = queries[idx % queries.size]
                val startNs = System.nanoTime()
                val res = db.search(q, limit = 30)
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
                timingsMs.add(elapsedMs)
                perQuery.getOrPut(q) { mutableListOf() }.add(elapsedMs)
                if (q.contains("lincoln")) {
                    assertEquals("needle", res.hits.first().docUid)
                }
            }
            val sorted = timingsMs.sorted()
            val p50 = SearchIndexDb.percentile(sorted, 0.50)
            val p95 = SearchIndexDb.percentile(sorted, 0.95)
            println("BENCHMARK 10k docs: p50=${"%.2f".format(p50)}ms p95=${"%.2f".format(p95)}ms")
            for ((q, times) in perQuery) {
                val qSorted = times.sorted()
                println(
                    "  query='$q' avg=${"%.2f".format(times.average())}ms " +
                        "p95=${"%.2f".format(SearchIndexDb.percentile(qSorted, 0.95))}ms",
                )
            }
            assertTrue("Expected p50 < 100ms, got ${p50}ms", p50 < 100.0)
            assertTrue("Expected p95 < 250ms on JVM test runner, got ${p95}ms", p95 < 250.0)
        }
}
