package com.instantdocs.app.search

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import java.io.Closeable
import java.util.Locale
import kotlin.math.min

/**
 * Offline SQLite FTS5 inverted index with WAL mode, trigram substring matching,
 * fts5vocab typo recovery, integer minor-unit amounts table, and pure-Kotlin
 * multi-signal document ranking.
 *
 * Accepts any [SQLiteDriver] so Android uses `BundledSQLiteDriver` and JVM tests
 * run the exact same SQL schema through `sqlite-jdbc`.
 */
class SearchIndexDb(
    driver: SQLiteDriver,
    dbPath: String,
) : Closeable {
    private val writer: SQLiteConnection = driver.open(dbPath)
    private val reader: SQLiteConnection = driver.open(dbPath)
    private val writeLock = Any()
    private val readLock = Any()
    private var inOuterTx = false

    init {
        configureConnection(writer)
        configureConnection(reader)
        synchronized(writeLock) {
            createSchema(writer)
        }
    }

    private fun configureConnection(conn: SQLiteConnection) {
        exec(conn, "PRAGMA journal_mode=WAL;")
        exec(conn, "PRAGMA synchronous=NORMAL;")
        exec(conn, "PRAGMA foreign_keys=ON;")
        exec(conn, "PRAGMA temp_store=MEMORY;")
        exec(conn, "PRAGMA cache_size=-16000;")
        exec(conn, "PRAGMA mmap_size=67108864;")
        exec(conn, "PRAGMA busy_timeout=5000;")
    }

    private fun createSchema(conn: SQLiteConnection) {
        exec(
            conn,
            """
            CREATE TABLE IF NOT EXISTS documents (
              id            INTEGER PRIMARY KEY,
              uid           TEXT NOT NULL UNIQUE,
              display_name  TEXT NOT NULL,
              mime          TEXT NOT NULL,
              sha256        TEXT NOT NULL DEFAULT '',
              added_at      INTEGER NOT NULL,
              last_shown_at INTEGER NOT NULL DEFAULT 0,
              show_count    INTEGER NOT NULL DEFAULT 0,
              category      TEXT NOT NULL DEFAULT 'Other',
              doc_type      TEXT,
              tags          TEXT NOT NULL DEFAULT '',
              note          TEXT NOT NULL DEFAULT '',
              status        TEXT NOT NULL DEFAULT 'queued',
              index_version INTEGER NOT NULL DEFAULT 0
            );
            """.trimIndent(),
        )
        exec(
            conn,
            """
            CREATE TABLE IF NOT EXISTS pages (
              id         INTEGER PRIMARY KEY,
              doc_id     INTEGER NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
              page_no    INTEGER NOT NULL,
              source     TEXT NOT NULL,
              text       TEXT NOT NULL,
              norm       TEXT NOT NULL DEFAULT '',
              boxes_json TEXT NOT NULL DEFAULT '',
              confidence REAL NOT NULL DEFAULT 0,
              UNIQUE(doc_id, page_no)
            );
            """.trimIndent(),
        )
        exec(
            conn,
            """
            CREATE TABLE IF NOT EXISTS amounts (
              doc_id   INTEGER NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
              page_no  INTEGER NOT NULL,
              minor    INTEGER NOT NULL,
              currency TEXT,
              raw      TEXT NOT NULL
            );
            """.trimIndent(),
        )
        exec(conn, "CREATE INDEX IF NOT EXISTS idx_amounts_minor ON amounts(minor);")
        exec(conn, "CREATE INDEX IF NOT EXISTS idx_documents_sha256 ON documents(sha256);")
        exec(conn, "CREATE INDEX IF NOT EXISTS idx_pages_doc_id ON pages(doc_id);")
        exec(
            conn,
            """
            CREATE VIRTUAL TABLE IF NOT EXISTS page_fts USING fts5(
              title, note, tags, body, norm,
              tokenize = 'unicode61 remove_diacritics 2',
              prefix = '2 3'
            );
            """.trimIndent(),
        )
        exec(
            conn,
            """
            CREATE VIRTUAL TABLE IF NOT EXISTS page_tri USING fts5(
              title, body,
              tokenize = 'trigram'
            );
            """.trimIndent(),
        )
        exec(
            conn,
            """
            CREATE VIRTUAL TABLE IF NOT EXISTS page_vocab USING fts5vocab(page_fts, row);
            """.trimIndent(),
        )
    }

    /** Registers or updates metadata immediately so the file is searchable by name in < 5ms. */
    fun registerDocument(meta: IndexedDocMeta): Long =
        synchronized(writeLock) {
            inTransaction(writer) {
                val existingId = queryDocId(writer, meta.uid)
                val docId =
                    if (existingId != null) {
                        writer
                            .prepare(
                                """
                                UPDATE documents
                                SET display_name = ?, mime = ?, category = ?, last_shown_at = ?, show_count = ?,
                                    note = ?, sha256 = CASE WHEN ? != '' THEN ? ELSE sha256 END
                                WHERE id = ?;
                                """.trimIndent(),
                            ).use { st ->
                                st.bindText(1, meta.displayName)
                                st.bindText(2, meta.mime)
                                st.bindText(3, meta.category)
                                st.bindLong(4, meta.lastShownAt)
                                st.bindLong(5, meta.showCount.toLong())
                                st.bindText(6, meta.note)
                                st.bindText(7, meta.sha256)
                                st.bindText(8, meta.sha256)
                                st.bindLong(9, existingId)
                                st.step()
                            }
                        existingId
                    } else {
                        writer
                            .prepare(
                                """
                                INSERT INTO documents (
                                  uid, display_name, mime, sha256, added_at, last_shown_at,
                                  show_count, category, note, status, index_version
                                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0);
                                """.trimIndent(),
                            ).use { st ->
                                st.bindText(1, meta.uid)
                                st.bindText(2, meta.displayName)
                                st.bindText(3, meta.mime)
                                st.bindText(4, meta.sha256)
                                st.bindLong(5, meta.addedAt)
                                st.bindLong(6, meta.lastShownAt)
                                st.bindLong(7, meta.showCount.toLong())
                                st.bindText(8, meta.category)
                                st.bindText(9, meta.note)
                                st.bindText(10, IndexStatus.QUEUED)
                                st.step()
                            }
                        lastInsertRowId(writer)
                    }

                // Ensure page 0 ("name") exists so filename/note search works instantly.
                val titleTokens = SearchNormalizer.tokenizeTitle(meta.displayName)
                val noteNorm = SearchNormalizer.normalizeForIndex(meta.note)
                val categoryTags = meta.category.lowercase(Locale.US)
                upsertPageRowLocked(
                    docId = docId,
                    pageNo = 0,
                    source = "name",
                    text = meta.displayName,
                    norm = "$titleTokens $noteNorm".trim(),
                    boxesJson = "",
                    confidence = 1f,
                    titleTokens = titleTokens,
                    noteText = meta.note,
                    tagsText = categoryTags,
                )
                docId
            }
        }

    /** Idempotent per-page insert/update so killed indexing jobs resume with zero duplicates. */
    fun indexPage(
        docUid: String,
        pageNo: Int,
        source: String,
        text: String,
        boxes: List<OcrWordBox> = emptyList(),
        confidence: Float = 1f,
    ) {
        synchronized(writeLock) {
            inTransaction(writer) {
                val doc = queryDocRow(writer, docUid) ?: return@inTransaction
                val titleTokens = SearchNormalizer.tokenizeTitle(doc.displayName)
                val norm = SearchNormalizer.normalizeForIndex(text)
                val boxesJson = OcrWordBox.encodeList(boxes)
                upsertPageRowLocked(
                    docId = doc.id,
                    pageNo = pageNo,
                    source = source,
                    text = text,
                    norm = norm,
                    boxesJson = boxesJson,
                    confidence = confidence,
                    titleTokens = titleTokens,
                    noteText = doc.note,
                    tagsText = "${doc.category.lowercase(Locale.US)} ${doc.tags}".trim(),
                )
            }
        }
    }

    /** Returns the set of content page numbers already indexed for crash-safe resumption. */
    fun indexedContentPages(docUid: String): Set<Int> =
        synchronized(readLock) {
            val docId = queryDocId(reader, docUid) ?: return emptySet()
            val out = HashSet<Int>()
            reader.prepare("SELECT page_no FROM pages WHERE doc_id = ? AND page_no > 0;").use { st ->
                st.bindLong(1, docId)
                while (st.step()) {
                    out.add(st.getLong(0).toInt())
                }
            }
            out
        }

    /** Finalizes a document: extracts integer minor-unit amounts, classifies type tags, updates FTS. */
    fun finishDocument(
        docUid: String,
        status: String,
        indexVersion: Int = CURRENT_INDEX_VERSION,
        sha256: String? = null,
    ) {
        synchronized(writeLock) {
            inTransaction(writer) {
                val doc = queryDocRow(writer, docUid) ?: return@inTransaction
                val pageTexts = mutableListOf<Pair<Int, String>>()
                writer
                    .prepare(
                        "SELECT page_no, text FROM pages WHERE doc_id = ? AND page_no > 0 ORDER BY page_no;",
                    ).use { st ->
                        st.bindLong(1, doc.id)
                        while (st.step()) {
                            pageTexts.add(st.getLong(0).toInt() to st.getText(1))
                        }
                    }

                // Clear old amounts for idempotency.
                writer.prepare("DELETE FROM amounts WHERE doc_id = ?;").use { st ->
                    st.bindLong(1, doc.id)
                    st.step()
                }

                val allAmounts = mutableListOf<ExtractedAmount>()
                val combinedText = StringBuilder()
                for ((pNo, text) in pageTexts) {
                    if (combinedText.length < 32_000) combinedText.append('\n').append(text)
                    val pageAmounts = SearchNormalizer.extractAmounts(text)
                    allAmounts.addAll(pageAmounts)
                    for (amt in pageAmounts) {
                        writer
                            .prepare(
                                "INSERT INTO amounts (doc_id, page_no, minor, currency, raw) VALUES (?, ?, ?, ?, ?);",
                            ).use { st ->
                                st.bindLong(1, doc.id)
                                st.bindLong(2, pNo.toLong())
                                st.bindLong(3, amt.minor)
                                if (amt.currency != null) st.bindText(4, amt.currency) else st.bindNull(4)
                                st.bindText(5, amt.raw)
                                st.step()
                            }
                    }
                }

                val (docType, autoTags) =
                    SearchNormalizer.classifyDocTypeTags(doc.displayName, combinedText.toString(), allAmounts)
                val combinedTags = "${doc.category.lowercase(Locale.US)} $autoTags".trim()

                writer
                    .prepare(
                        """
                        UPDATE documents
                        SET doc_type = ?, tags = ?, status = ?, index_version = ?,
                            sha256 = CASE WHEN ? != '' THEN ? ELSE sha256 END
                        WHERE id = ?;
                        """.trimIndent(),
                    ).use { st ->
                        if (docType != null) st.bindText(1, docType) else st.bindNull(1)
                        st.bindText(2, combinedTags)
                        st.bindText(3, status)
                        st.bindLong(4, indexVersion.toLong())
                        val hash = sha256.orEmpty()
                        st.bindText(5, hash)
                        st.bindText(6, hash)
                        st.bindLong(7, doc.id)
                        st.step()
                    }

                // Refresh FTS tags column across all rows for this document inside the same transaction.
                refreshFtsMetadataLocked(
                    doc.id,
                    SearchNormalizer.tokenizeTitle(doc.displayName),
                    doc.note,
                    combinedTags,
                )
            }
        }
    }

    /** Marks a document status (e.g. extracting, queued, failed). */
    fun setStatus(
        docUid: String,
        status: String,
    ) {
        synchronized(writeLock) {
            writer.prepare("UPDATE documents SET status = ? WHERE uid = ?;").use { st ->
                st.bindText(1, status)
                st.bindText(2, docUid)
                st.step()
            }
        }
    }

    /** Copies already-extracted content pages when an identical SHA-256 file already exists. */
    fun copyIndexedPagesBySha256(
        sha256: String,
        targetDocUid: String,
        indexVersion: Int = CURRENT_INDEX_VERSION,
    ): Boolean {
        if (sha256.isBlank()) return false
        return synchronized(writeLock) {
            inTransaction(writer) {
                val target = queryDocRow(writer, targetDocUid) ?: return@inTransaction false
                val sourceId =
                    writer
                        .prepare(
                            """
                            SELECT id FROM documents
                            WHERE sha256 = ? AND id != ? AND status = ? AND index_version >= ?
                            LIMIT 1;
                            """.trimIndent(),
                        ).use { st ->
                            st.bindText(1, sha256)
                            st.bindLong(2, target.id)
                            st.bindText(3, IndexStatus.READY)
                            st.bindLong(4, indexVersion.toLong())
                            if (st.step()) st.getLong(0) else null
                        } ?: return@inTransaction false

                val copied = mutableListOf<Triple<Int, String, Triple<String, String, Float>>>()
                writer
                    .prepare(
                        """
                        SELECT page_no, source, text, boxes_json, confidence
                        FROM pages
                        WHERE doc_id = ? AND page_no > 0;
                        """.trimIndent(),
                    ).use { st ->
                        st.bindLong(1, sourceId)
                        while (st.step()) {
                            copied.add(
                                Triple(
                                    st.getLong(0).toInt(),
                                    st.getText(1),
                                    Triple(st.getText(2), st.getText(3), st.getDouble(4).toFloat()),
                                ),
                            )
                        }
                    }
                if (copied.isEmpty()) return@inTransaction false

                val titleTokens = SearchNormalizer.tokenizeTitle(target.displayName)
                val baseTags = "${target.category.lowercase(Locale.US)} ${target.tags}".trim()
                for ((pNo, source, payload) in copied) {
                    val (text, boxesJson, conf) = payload
                    upsertPageRowLocked(
                        docId = target.id,
                        pageNo = pNo,
                        source = source,
                        text = text,
                        norm = SearchNormalizer.normalizeForIndex(text),
                        boxesJson = boxesJson,
                        confidence = conf,
                        titleTokens = titleTokens,
                        noteText = target.note,
                        tagsText = baseTags,
                    )
                }
                true
            }
        }.also { copied ->
            if (copied) {
                finishDocument(targetDocUid, IndexStatus.READY, indexVersion, sha256)
            }
        }
    }

    fun setNote(
        docUid: String,
        note: String,
    ) {
        synchronized(writeLock) {
            inTransaction(writer) {
                val doc = queryDocRow(writer, docUid) ?: return@inTransaction
                writer.prepare("UPDATE documents SET note = ? WHERE id = ?;").use { st ->
                    st.bindText(1, note)
                    st.bindLong(2, doc.id)
                    st.step()
                }
                refreshFtsMetadataLocked(
                    doc.id,
                    SearchNormalizer.tokenizeTitle(doc.displayName),
                    note,
                    "${doc.category.lowercase(Locale.US)} ${doc.tags}".trim(),
                )
            }
        }
    }

    fun updateTitleAndCategory(
        docUid: String,
        newTitle: String,
        newCategory: String,
        newNote: String? = null,
    ) {
        synchronized(writeLock) {
            inTransaction(writer) {
                val doc = queryDocRow(writer, docUid) ?: return@inTransaction
                val effectiveNote = newNote ?: doc.note
                writer
                    .prepare(
                        """
                        UPDATE documents
                        SET display_name = ?, category = ?, note = ?
                        WHERE id = ?;
                        """.trimIndent(),
                    ).use { st ->
                        st.bindText(1, newTitle)
                        st.bindText(2, newCategory)
                        st.bindText(3, effectiveNote)
                        st.bindLong(4, doc.id)
                        st.step()
                    }
                val tags = "${newCategory.lowercase(Locale.US)} ${doc.tags}".trim()
                val titleTokens = SearchNormalizer.tokenizeTitle(newTitle)
                writer.prepare("UPDATE pages SET text = ?, norm = ? WHERE doc_id = ? AND page_no = 0;").use { st ->
                    st.bindText(1, newTitle)
                    st.bindText(2, "$titleTokens ${SearchNormalizer.normalizeForIndex(effectiveNote)}".trim())
                    st.bindLong(3, doc.id)
                    st.step()
                }
                refreshFtsMetadataLocked(doc.id, titleTokens, effectiveNote, tags)
            }
        }
    }

    fun updateShown(
        docUid: String,
        lastShownAt: Long,
        showCount: Int,
    ) {
        synchronized(writeLock) {
            writer.prepare("UPDATE documents SET last_shown_at = ?, show_count = ? WHERE uid = ?;").use { st ->
                st.bindLong(1, lastShownAt)
                st.bindLong(2, showCount.toLong())
                st.bindText(3, docUid)
                st.step()
            }
        }
    }

    fun removeDocument(docUid: String) {
        synchronized(writeLock) {
            inTransaction(writer) {
                val docId = queryDocId(writer, docUid) ?: return@inTransaction
                val pageIds = queryPageIdsLocked(writer, docId)
                for (pid in pageIds) {
                    deleteFtsRowLocked(pid)
                }
                writer.prepare("DELETE FROM documents WHERE id = ?;").use { st ->
                    st.bindLong(1, docId)
                    st.step()
                }
            }
        }
    }

    fun clearContentPagesForReindex(docUid: String) {
        synchronized(writeLock) {
            inTransaction(writer) {
                val docId = queryDocId(writer, docUid) ?: return@inTransaction
                val ids = mutableListOf<Long>()
                writer.prepare("SELECT id FROM pages WHERE doc_id = ? AND page_no > 0;").use { st ->
                    st.bindLong(1, docId)
                    while (st.step()) ids.add(st.getLong(0))
                }
                for (pid in ids) deleteFtsRowLocked(pid)
                writer.prepare("DELETE FROM pages WHERE doc_id = ? AND page_no > 0;").use { st ->
                    st.bindLong(1, docId)
                    st.step()
                }
                writer.prepare("DELETE FROM amounts WHERE doc_id = ?;").use { st ->
                    st.bindLong(1, docId)
                    st.step()
                }
                writer.prepare("UPDATE documents SET status = ?, index_version = 0 WHERE id = ?;").use { st ->
                    st.bindText(1, IndexStatus.QUEUED)
                    st.bindLong(2, docId)
                    st.step()
                }
            }
        }
    }

    fun documentsNeedingIndex(currentVersion: Int = CURRENT_INDEX_VERSION): List<String> =
        synchronized(readLock) {
            val out = mutableListOf<String>()
            reader
                .prepare(
                    """
                    SELECT uid FROM documents
                    WHERE status IN ('queued', 'extracting') OR index_version < ?
                    ORDER BY added_at DESC;
                    """.trimIndent(),
                ).use { st ->
                    st.bindLong(1, currentVersion.toLong())
                    while (st.step()) out.add(st.getText(0))
                }
            out
        }

    fun failedDocumentUids(): List<String> =
        synchronized(readLock) {
            val out = mutableListOf<String>()
            reader.prepare("SELECT uid FROM documents WHERE status = ?;").use { st ->
                st.bindText(1, IndexStatus.FAILED)
                while (st.step()) out.add(st.getText(0))
            }
            out
        }

    fun resetFailedToQueued() {
        synchronized(writeLock) {
            writer.prepare("UPDATE documents SET status = ? WHERE status = ?;").use { st ->
                st.bindText(1, IndexStatus.QUEUED)
                st.bindText(2, IndexStatus.FAILED)
                st.step()
            }
        }
    }

    fun getIndexingProgress(): IndexingProgress =
        synchronized(readLock) {
            var total = 0
            var pending = 0
            var extracting = 0
            var ready = 0
            var failed = 0
            reader.prepare("SELECT status, COUNT(*) FROM documents GROUP BY status;").use { st ->
                while (st.step()) {
                    val status = st.getText(0)
                    val count = st.getLong(1).toInt()
                    total += count
                    when (status) {
                        IndexStatus.QUEUED -> pending += count
                        IndexStatus.EXTRACTING -> extracting += count
                        IndexStatus.READY, IndexStatus.PARTIAL -> ready += count
                        IndexStatus.FAILED -> failed += count
                    }
                }
            }
            IndexingProgress(total = total, pending = pending, extracting = extracting, ready = ready, failed = failed)
        }

    /**
     * Executes an instant offline query across FTS5 (`page_fts`), trigram (`page_tri`),
     * exact integer `amounts`, and OCR-weighted `fts5vocab` typo fallback.
     * Aggregates per-document coverage across all pages and returns highlighted snippets.
     */
    fun search(
        rawQuery: String,
        limit: Int = 50,
        now: Long = System.currentTimeMillis(),
    ): SearchResponse =
        synchronized(readLock) {
            val parsed = SearchNormalizer.parseQuery(rawQuery, now)
            if (parsed.isEmpty) return@synchronized SearchResponse(emptyList())

            val candidates = LinkedHashMap<Long, DocCandidate>()
            val queryLimit = maxOf(limit, 30)
            val ftsFetchLimit = maxOf(limit + 15, 45)

            // Stage A1: Primary-only conjunctive FTS5 query when 2+ concepts are present.
            var stageAHits = 0
            if (parsed.concepts.size >= 2) {
                val primaryAndExpr =
                    parsed.concepts
                        .mapIndexed { idx, concept ->
                            val usePrefix = !concept.isNumeric && idx == parsed.concepts.lastIndex
                            SearchNormalizer.escapeFtsToken(concept.primary, prefix = usePrefix)
                        }.joinToString(" AND ")
                val primaryConjHits = runFtsQuery(primaryAndExpr, ftsFetchLimit)
                stageAHits = primaryConjHits.size
                for (hit in primaryConjHits) {
                    val dc = candidates.getOrPut(hit.docId) { DocCandidate(hit.docId) }
                    dc.allConceptsBonus = 500.0
                    dc.bm25Score = maxOf(dc.bm25Score, (-hit.rankScore).coerceAtLeast(0.1) * 20.0)
                    dc.matchKinds.add(SearchMatchKind.Exact)
                    val prev = dc.pageScores[hit.pageId]?.second ?: 0.0
                    dc.pageScores[hit.pageId] =
                        hit.pageNo to
                        maxOf(
                            prev,
                            (-hit.rankScore).coerceAtLeast(0.1) * 30.0 + if (hit.pageNo == 0) 10.0 else 0.0,
                        )
                    dc.coveredCount = maxOf(dc.coveredCount, parsed.concepts.size)
                }

                // Stage A2: Exact-token synonym AND only when primary-only AND returned 0 hits.
                if (stageAHits == 0 && parsed.concepts.any { !it.isNumeric && it.synonyms.isNotEmpty() }) {
                    val synAndExpr =
                        parsed.concepts.joinToString(" AND ") { concept ->
                            val terms =
                                buildList {
                                    add(SearchNormalizer.escapeFtsToken(concept.primary, prefix = false))
                                    if (!concept.isNumeric) {
                                        for (syn in concept.synonyms.take(3)) {
                                            add(SearchNormalizer.escapeFtsToken(syn, prefix = false))
                                        }
                                    }
                                }
                            if (terms.size == 1) terms.first() else "(${terms.joinToString(" OR ")})"
                        }
                    val synConjHits = runFtsQuery(synAndExpr, ftsFetchLimit)
                    stageAHits = synConjHits.size
                    for (hit in synConjHits) {
                        val dc = candidates.getOrPut(hit.docId) { DocCandidate(hit.docId) }
                        dc.allConceptsBonus = maxOf(dc.allConceptsBonus, 300.0)
                        dc.bm25Score = maxOf(dc.bm25Score, (-hit.rankScore).coerceAtLeast(0.1) * 14.0)
                        dc.matchKinds.add(SearchMatchKind.Synonym)
                        val prev = dc.pageScores[hit.pageId]?.second ?: 0.0
                        dc.pageScores[hit.pageId] =
                            hit.pageNo to maxOf(prev, (-hit.rankScore).coerceAtLeast(0.1) * 20.0)
                        dc.coveredCount = maxOf(dc.coveredCount, parsed.concepts.size)
                    }
                }
            }

            // Stage B: Single OR query for primary terms when single-concept or Stage A had zero hits.
            var primaryHitCount = stageAHits
            if (parsed.concepts.isNotEmpty() && (parsed.concepts.size == 1 || stageAHits == 0)) {
                val primaryOrExpr =
                    parsed.concepts.joinToString(" OR ") { concept ->
                        SearchNormalizer.escapeFtsToken(concept.primary, prefix = !concept.isNumeric)
                    }
                val orHits = runFtsQuery(primaryOrExpr, ftsFetchLimit)
                primaryHitCount += orHits.size
                for (hit in orHits) {
                    val dc = candidates.getOrPut(hit.docId) { DocCandidate(hit.docId) }
                    val scoreBoost = (-hit.rankScore).coerceAtLeast(0.1) * 14.0
                    dc.bm25Score = maxOf(dc.bm25Score, scoreBoost)
                    dc.coveredCount = maxOf(dc.coveredCount, 1)
                    dc.matchKinds.add(SearchMatchKind.Prefix)
                    val prev = dc.pageScores[hit.pageId]?.second ?: 0.0
                    dc.pageScores[hit.pageId] =
                        hit.pageNo to maxOf(prev, scoreBoost + if (hit.pageNo == 0) 6.0 else 0.0)
                }

                // Single synonym OR pass ONLY when primary hits are sparse.
                if (parsed.concepts.size == 1 && orHits.size < queryLimit) {
                    val syns = parsed.concepts.first().synonyms
                    if (syns.isNotEmpty()) {
                        val synExpr =
                            syns
                                .take(
                                    6,
                                ).joinToString(" OR ") { SearchNormalizer.escapeFtsToken(it, prefix = false) }
                        val synHits = runFtsQuery(synExpr, 60)
                        for (hit in synHits) {
                            val dc = candidates.getOrPut(hit.docId) { DocCandidate(hit.docId) }
                            val synBoost = (-hit.rankScore).coerceAtLeast(0.1) * 8.0
                            dc.bm25Score = maxOf(dc.bm25Score, synBoost)
                            dc.coveredCount = maxOf(dc.coveredCount, 1)
                            dc.matchKinds.add(SearchMatchKind.Synonym)
                            val prev = dc.pageScores[hit.pageId]?.second ?: 0.0
                            dc.pageScores[hit.pageId] = hit.pageNo to maxOf(prev, synBoost)
                        }
                    }
                }
            }

            // Stage C: Trigram substring search ONLY when Stage A missed and primary FTS found < 5 hits.
            if (stageAHits == 0 && primaryHitCount < 5) {
                for (concept in parsed.concepts) {
                    if (!concept.isNumeric && concept.primary.length >= 3) {
                        val triHits = runTrigramSearch(concept.primary, limit = 60)
                        for (hit in triHits) {
                            val dc = candidates.getOrPut(hit.docId) { DocCandidate(hit.docId) }
                            dc.bm25Score = maxOf(dc.bm25Score, 14.0)
                            dc.coveredCount = maxOf(dc.coveredCount, 1)
                            dc.matchKinds.add(SearchMatchKind.Substring)
                            val prev = dc.pageScores[hit.pageId]?.second ?: 0.0
                            dc.pageScores[hit.pageId] =
                                hit.pageNo to maxOf(prev, 14.0 + if (hit.pageNo == 0) 6.0 else 0.0)
                        }
                    }
                }
            }

            // Stage D: Exact integer minor-unit amount B-tree lookup (never fuzzy on numbers).
            for (minor in parsed.amountMinorTargets) {
                val amountHits = runAmountSearch(minor, limit = 60)
                for (hit in amountHits) {
                    val dc = candidates.getOrPut(hit.docId) { DocCandidate(hit.docId) }
                    dc.amountMatched = true
                    dc.matchedAmountLabel = hit.amountLabel
                    dc.matchKinds.add(SearchMatchKind.Amount)
                    dc.coveredCount += 1
                    dc.bm25Score += 36.0
                }
            }

            // Stage E: OCR-weighted typo recovery ONLY when Stage A missed and candidates are very sparse (< 3).
            var suggestedTokens: MutableList<String>? = null
            if (stageAHits == 0 && candidates.size < 3) {
                val wordConcepts = parsed.concepts.filter { !it.isNumeric && it.primary.length >= 4 }
                if (wordConcepts.isNotEmpty()) {
                    val corrections = findVocabCorrections(wordConcepts.map { it.primary })
                    if (corrections.isNotEmpty()) {
                        val correctedMap = corrections.toMap()
                        suggestedTokens =
                            parsed.concepts.map { c -> correctedMap[c.primary] ?: c.primary }.toMutableList()
                        val typoExpr =
                            corrections.joinToString(" OR ") { (_, corr) ->
                                SearchNormalizer.escapeFtsToken(corr, prefix = false)
                            }
                        val typoHits = runFtsQuery(typoExpr, 60)
                        for (hit in typoHits) {
                            val dc = candidates.getOrPut(hit.docId) { DocCandidate(hit.docId) }
                            dc.bm25Score = maxOf(dc.bm25Score, (-hit.rankScore).coerceAtLeast(0.1) * 10.0)
                            dc.coveredCount = maxOf(dc.coveredCount, 1)
                            dc.matchKinds.add(SearchMatchKind.Typo)
                            val prev = dc.pageScores[hit.pageId]?.second ?: 0.0
                            dc.pageScores[hit.pageId] = hit.pageNo to maxOf(prev, 10.0)
                        }
                    }
                }
            }

            if (candidates.isEmpty()) {
                val suggestion = suggestedTokens?.joinToString(" ")?.takeIf { it != rawQuery.trim() }
                return@synchronized SearchResponse(emptyList(), suggestedCorrection = suggestion)
            }

            // Pre-rank candidates cheaply before loading any page text (eliminates N+1 queries).
            val preTop =
                candidates.values
                    .sortedWith(
                        compareByDescending<DocCandidate> { it.allConceptsBonus }
                            .thenByDescending { it.coveredCount }
                            .thenByDescending { if (it.amountMatched) 1 else 0 }
                            .thenByDescending { it.bm25Score },
                    ).take(maxOf(limit, 32))

            val bestPageIdByDoc = HashMap<Long, Pair<Long, Int>>(preTop.size)
            for (dc in preTop) {
                val bestEntry =
                    dc.pageScores.entries
                        .sortedWith(
                            compareByDescending<Map.Entry<Long, Pair<Int, Double>>> { it.value.second }
                                .thenBy { if (it.value.first == 0) Int.MAX_VALUE else it.value.first },
                        ).firstOrNull()
                if (bestEntry != null) {
                    bestPageIdByDoc[dc.docId] = bestEntry.key to bestEntry.value.first
                }
            }

            // ONE joined SQL query for winning pages' text, OCR boxes, and document metadata.
            val (pageContentMap, joinedDocMap) =
                loadPageAndDocBatch(bestPageIdByDoc.values.map { it.first }.toSet())
            val missingDocIds = preTop.map { it.docId }.filterNot { it in joinedDocMap }.toSet()
            val docMetaMap =
                if (missingDocIds.isEmpty()) {
                    joinedDocMap
                } else {
                    HashMap<Long, DocRow>(joinedDocMap.size + missingDocIds.size).apply {
                        putAll(joinedDocMap)
                        putAll(loadDocMetaMap(missingDocIds))
                    }
                }

            val baseHighlightTerms =
                buildList {
                    addAll(parsed.rawHighlightTerms)
                    suggestedTokens?.let { addAll(it) }
                }.distinct()
            val synHighlightTerms =
                buildList {
                    addAll(baseHighlightTerms)
                    for (c in parsed.concepts) addAll(c.synonyms.take(3))
                }.distinct()
            val lowerBaseHighlightTerms = baseHighlightTerms.map { it.lowercase(Locale.US) }
            val lowerSynHighlightTerms = synHighlightTerms.map { it.lowercase(Locale.US) }

            val phraseQuery =
                parsed.concepts
                    .filter { !it.isNumeric && it.primary.length >= 2 }
                    .map { it.primary }

            val scored =
                preTop
                    .mapNotNull { dc ->
                        val meta = docMetaMap[dc.docId] ?: return@mapNotNull null
                        val pagePair = bestPageIdByDoc[dc.docId]
                        val bestPageId = pagePair?.first
                        val bestPageNo = pagePair?.second ?: 0
                        val pageContent = bestPageId?.let { pageContentMap[it] } ?: PageContent("", emptyList())

                        val contentLower = pageContent.text.lowercase(Locale.US)
                        val titleLower = meta.displayName.lowercase(Locale.US)
                        val exactCount =
                            parsed.concepts.count { c ->
                                titleLower.contains(c.primary) || contentLower.contains(c.primary)
                            }
                        val exactBonus = exactCount * 45.0
                        val titleBonus =
                            if (parsed.concepts.any { titleLower.contains(it.primary) }) 35.0 else 0.0
                        val noteBonus =
                            if (meta.note.isNotBlank() &&
                                parsed.concepts.any { meta.note.lowercase(Locale.US).contains(it.primary) }
                            ) {
                                40.0
                            } else {
                                0.0
                            }
                        val proximityScore = computeProximityBonus(phraseQuery, pageContent.text, meta.displayName)
                        val amountBonus = if (dc.amountMatched) 60.0 else 0.0
                        val dateBoost =
                            if (parsed.dateHintRange != null && meta.addedAt in parsed.dateHintRange) 25.0 else 0.0

                        val finalScore =
                            dc.allConceptsBonus +
                                dc.coveredCount * 90.0 +
                                dc.bm25Score +
                                exactBonus +
                                titleBonus +
                                noteBonus +
                                proximityScore +
                                amountBonus +
                                dateBoost

                        Triple(dc, meta, Triple(bestPageNo, pageContent, finalScore))
                    }.sortedWith(
                        compareByDescending<Triple<DocCandidate, DocRow, Triple<Int, PageContent, Double>>> {
                            it.third.third
                        }.thenByDescending { it.second.lastShownAt }
                            .thenByDescending { it.second.addedAt },
                    ).take(limit)

            val ranked =
                scored.map { (dc, meta, payload) ->
                    val (bestPageNo, pageContent, finalScore) = payload
                    val snippetSource =
                        when {
                            bestPageNo == 0 && meta.note.isNotBlank() -> meta.note
                            bestPageNo > 0 -> pageContent.text
                            else -> ""
                        }

                    val useSynTerms = SearchMatchKind.Synonym in dc.matchKinds
                    val activeHighlightTerms = if (useSynTerms) synHighlightTerms else baseHighlightTerms
                    val activeLowerTerms = if (useSynTerms) lowerSynHighlightTerms else lowerBaseHighlightTerms

                    val (snippet, snippetHighlights) =
                        if (snippetSource.isNotBlank()) {
                            SearchNormalizer.buildContextualSnippet(snippetSource, activeHighlightTerms, maxLen = 135)
                        } else {
                            "" to emptyList()
                        }

                    val titleHighlights = SearchNormalizer.findHighlightRanges(meta.displayName, activeHighlightTerms)
                    val matchBoxes =
                        if (pageContent.boxes.isNotEmpty()) {
                            pageContent.boxes.filter { box ->
                                val normBox = box.text.lowercase(Locale.US).replace(",", "")
                                normBox.isNotBlank() &&
                                    activeLowerTerms.any { t ->
                                        normBox.contains(t) || (t.contains(normBox) && normBox.length >= 3)
                                    }
                            }
                        } else {
                            emptyList()
                        }

                    SearchHit(
                        docUid = meta.uid,
                        bestPageNo = if (bestPageNo == 0) 1 else bestPageNo,
                        score = finalScore,
                        snippet = snippet,
                        highlightRanges = snippetHighlights,
                        titleHighlightRanges = titleHighlights,
                        matchedAmount = dc.matchedAmountLabel,
                        matchKinds = dc.matchKinds,
                        matchBoxes = matchBoxes,
                    )
                }

            val suggestion =
                suggestedTokens?.joinToString(" ")?.takeIf { s ->
                    !s.equals(rawQuery.trim(), ignoreCase = true)
                }
            SearchResponse(hits = ranked, suggestedCorrection = suggestion)
        }

    private fun computeProximityBonus(
        phraseTerms: List<String>,
        pageText: String,
        displayName: String,
    ): Double {
        if (phraseTerms.size < 2) return 0.0
        val phrase = phraseTerms.joinToString(" ")
        val lowerBody = pageText.lowercase(Locale.US).replace(SearchNormalizer.whitespaceRegex, " ")
        val lowerTitle = displayName.lowercase(Locale.US).replace(SearchNormalizer.nonAlnumRegex, " ")
        return when {
            lowerTitle.contains(phrase) -> 32.0
            lowerBody.contains(phrase) -> 24.0
            else -> 0.0
        }
    }

    private fun runFtsQuery(
        matchExpr: String,
        limit: Int,
    ): List<RawFtsRow> {
        val out = mutableListOf<RawFtsRow>()
        return try {
            reader
                .prepare(
                    """
                    SELECT p.id, p.doc_id, p.page_no
                    FROM (
                      SELECT rowid
                      FROM page_fts
                      WHERE page_fts MATCH ?
                      ORDER BY rowid DESC
                      LIMIT ?
                    ) m
                    JOIN pages p ON p.id = m.rowid;
                    """.trimIndent(),
                ).use { st ->
                    st.bindText(1, matchExpr)
                    st.bindLong(2, limit.toLong())
                    while (st.step()) {
                        out.add(
                            RawFtsRow(
                                pageId = st.getLong(0),
                                docId = st.getLong(1),
                                pageNo = st.getLong(2).toInt(),
                                rankScore = -1.0,
                            ),
                        )
                    }
                }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun runTrigramSearch(
        token: String,
        limit: Int,
    ): List<RawFtsRow> {
        val escaped = SearchNormalizer.escapeFtsToken(token, prefix = false)
        val out = mutableListOf<RawFtsRow>()
        return try {
            reader
                .prepare(
                    """
                    SELECT p.id, p.doc_id, p.page_no, 0.0
                    FROM (
                      SELECT rowid FROM page_tri WHERE page_tri MATCH ? LIMIT ?
                    ) m
                    JOIN pages p ON p.id = m.rowid;
                    """.trimIndent(),
                ).use { st ->
                    st.bindText(1, escaped)
                    st.bindLong(2, limit.toLong())
                    while (st.step()) {
                        out.add(
                            RawFtsRow(
                                pageId = st.getLong(0),
                                docId = st.getLong(1),
                                pageNo = st.getLong(2).toInt(),
                                rankScore = -1.0,
                            ),
                        )
                    }
                }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun runAmountSearch(
        minor: Long,
        limit: Int,
    ): List<RawAmountHit> {
        val out = mutableListOf<RawAmountHit>()
        return try {
            reader
                .prepare(
                    """
                    SELECT doc_id, page_no, minor, currency, raw
                    FROM amounts
                    WHERE minor = ?
                    LIMIT ?;
                    """.trimIndent(),
                ).use { st ->
                    st.bindLong(1, minor)
                    st.bindLong(2, limit.toLong())
                    while (st.step()) {
                        val amt =
                            ExtractedAmount(
                                minor = st.getLong(2),
                                currency = if (st.isNull(3)) null else st.getText(3),
                                raw = st.getText(4),
                            )
                        out.add(
                            RawAmountHit(
                                docId = st.getLong(0),
                                pageNo = st.getLong(1).toInt(),
                                amountLabel = SearchNormalizer.formatAmountLabel(amt),
                            ),
                        )
                    }
                }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadPageAndDocBatch(pageIds: Set<Long>): Pair<Map<Long, PageContent>, Map<Long, DocRow>> {
        if (pageIds.isEmpty()) return emptyMap<Long, PageContent>() to emptyMap()
        val placeholders = pageIds.joinToString(",") { "?" }
        val pages = HashMap<Long, PageContent>(pageIds.size)
        val docs = HashMap<Long, DocRow>(pageIds.size)
        reader
            .prepare(
                """
                SELECT p.id, p.text, p.boxes_json,
                       d.id, d.uid, d.display_name, d.category, d.tags, d.note, d.added_at, d.last_shown_at
                FROM pages p
                JOIN documents d ON d.id = p.doc_id
                WHERE p.id IN ($placeholders);
                """.trimIndent(),
            ).use { st ->
                pageIds.forEachIndexed { idx, id -> st.bindLong(idx + 1, id) }
                while (st.step()) {
                    pages[st.getLong(0)] =
                        PageContent(
                            text = st.getText(1),
                            boxes = OcrWordBox.decodeList(st.getText(2)),
                        )
                    val docId = st.getLong(3)
                    if (!docs.containsKey(docId)) {
                        docs[docId] =
                            DocRow(
                                id = docId,
                                uid = st.getText(4),
                                displayName = st.getText(5),
                                category = st.getText(6),
                                tags = st.getText(7),
                                note = st.getText(8),
                                addedAt = st.getLong(9),
                                lastShownAt = st.getLong(10),
                            )
                    }
                }
            }
        return pages to docs
    }

    private fun findVocabCorrections(missedTerms: List<String>): List<Pair<String, String>> {
        if (missedTerms.isEmpty()) return emptyList()
        val corrections = mutableListOf<Pair<String, String>>()
        val vocabTerms = HashSet<String>()

        try {
            for (term in missedTerms) {
                val firstChar = term.first()
                val minLen = (term.length - 2).coerceAtLeast(3)
                val maxLen = term.length + 2
                vocabTerms.clear()

                reader
                    .prepare(
                        """
                        SELECT DISTINCT term FROM page_vocab
                        WHERE term >= ? AND term < ?
                        LIMIT 400;
                        """.trimIndent(),
                    ).use { st ->
                        st.bindText(1, firstChar.toString())
                        st.bindText(2, (firstChar + 1).toString())
                        while (st.step()) {
                            val candidate = st.getText(0)
                            if (candidate.length in minLen..maxLen && candidate.none { it.isDigit() }) {
                                vocabTerms.add(candidate)
                            }
                        }
                    }

                var bestTerm: String? = null
                var bestDist = 99.0
                for (cand in vocabTerms) {
                    if (SearchNormalizer.isAcceptableTypo(term, cand)) {
                        val d = SearchNormalizer.ocrEditDistance(term, cand)
                        if (d < bestDist) {
                            bestDist = d
                            bestTerm = cand
                        }
                    }
                }
                if (bestTerm != null) {
                    corrections.add(term to bestTerm)
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return corrections
    }

    private fun upsertPageRowLocked(
        docId: Long,
        pageNo: Int,
        source: String,
        text: String,
        norm: String,
        boxesJson: String,
        confidence: Float,
        titleTokens: String,
        noteText: String,
        tagsText: String,
    ) {
        val existingPageId =
            writer.prepare("SELECT id FROM pages WHERE doc_id = ? AND page_no = ?;").use { st ->
                st.bindLong(1, docId)
                st.bindLong(2, pageNo.toLong())
                if (st.step()) st.getLong(0) else null
            }

        val pageId =
            if (existingPageId != null) {
                deleteFtsRowLocked(existingPageId)
                writer
                    .prepare(
                        "UPDATE pages SET source = ?, text = ?, norm = ?, boxes_json = ?, confidence = ? WHERE id = ?;",
                    ).use { st ->
                        st.bindText(1, source)
                        st.bindText(2, text)
                        st.bindText(3, norm)
                        st.bindText(4, boxesJson)
                        st.bindDouble(5, confidence.toDouble())
                        st.bindLong(6, existingPageId)
                        st.step()
                    }
                existingPageId
            } else {
                writer
                    .prepare(
                        """
                        INSERT INTO pages (
                          doc_id, page_no, source, text, norm, boxes_json, confidence
                        ) VALUES (?, ?, ?, ?, ?, ?, ?);
                        """.trimIndent(),
                    ).use { st ->
                        st.bindLong(1, docId)
                        st.bindLong(2, pageNo.toLong())
                        st.bindText(3, source)
                        st.bindText(4, text)
                        st.bindText(5, norm)
                        st.bindText(6, boxesJson)
                        st.bindDouble(7, confidence.toDouble())
                        st.step()
                    }
                lastInsertRowId(writer)
            }

        val ftsBody = if (pageNo == 0) "" else text
        val ftsTriTitle = if (pageNo == 0) "$titleTokens $text" else ""
        val ftsTriBody = if (pageNo == 0) noteText else text

        writer
            .prepare(
                "INSERT INTO page_fts(rowid, title, note, tags, body, norm) VALUES (?, ?, ?, ?, ?, ?);",
            ).use { st ->
                st.bindLong(1, pageId)
                st.bindText(2, titleTokens)
                st.bindText(3, noteText)
                st.bindText(4, tagsText)
                st.bindText(5, ftsBody)
                st.bindText(6, norm)
                st.step()
            }
        writer.prepare("INSERT INTO page_tri(rowid, title, body) VALUES (?, ?, ?);").use { st ->
            st.bindLong(1, pageId)
            st.bindText(2, ftsTriTitle)
            st.bindText(3, ftsTriBody)
            st.step()
        }
    }

    private fun refreshFtsMetadataLocked(
        docId: Long,
        titleTokens: String,
        noteText: String,
        tagsText: String,
    ) {
        val rows = mutableListOf<Triple<Long, Int, Pair<String, String>>>()
        writer.prepare("SELECT id, page_no, text, norm FROM pages WHERE doc_id = ?;").use { st ->
            st.bindLong(1, docId)
            while (st.step()) {
                rows.add(Triple(st.getLong(0), st.getLong(1).toInt(), st.getText(2) to st.getText(3)))
            }
        }
        for ((pageId, pageNo, content) in rows) {
            deleteFtsRowLocked(pageId)
            val ftsBody = if (pageNo == 0) "" else content.first
            val ftsTriTitle = if (pageNo == 0) "$titleTokens ${content.first}" else ""
            val ftsTriBody = if (pageNo == 0) noteText else content.first
            writer
                .prepare(
                    "INSERT INTO page_fts(rowid, title, note, tags, body, norm) VALUES (?, ?, ?, ?, ?, ?);",
                ).use { st ->
                    st.bindLong(1, pageId)
                    st.bindText(2, titleTokens)
                    st.bindText(3, noteText)
                    st.bindText(4, tagsText)
                    st.bindText(5, ftsBody)
                    st.bindText(6, content.second)
                    st.step()
                }
            writer.prepare("INSERT INTO page_tri(rowid, title, body) VALUES (?, ?, ?);").use { st ->
                st.bindLong(1, pageId)
                st.bindText(2, ftsTriTitle)
                st.bindText(3, ftsTriBody)
                st.step()
            }
        }
    }

    private fun deleteFtsRowLocked(pageId: Long) {
        writer.prepare("DELETE FROM page_fts WHERE rowid = ?;").use { st ->
            st.bindLong(1, pageId)
            st.step()
        }
        writer.prepare("DELETE FROM page_tri WHERE rowid = ?;").use { st ->
            st.bindLong(1, pageId)
            st.step()
        }
    }

    private fun queryDocId(
        conn: SQLiteConnection,
        uid: String,
    ): Long? =
        conn.prepare("SELECT id FROM documents WHERE uid = ? LIMIT 1;").use { st ->
            st.bindText(1, uid)
            if (st.step()) st.getLong(0) else null
        }

    private fun queryDocRow(
        conn: SQLiteConnection,
        uid: String,
    ): DocRow? =
        conn
            .prepare(
                """
                SELECT id, uid, display_name, category, tags, note, added_at, last_shown_at
                FROM documents
                WHERE uid = ?
                LIMIT 1;
                """.trimIndent(),
            ).use { st ->
                st.bindText(1, uid)
                if (st.step()) {
                    DocRow(
                        id = st.getLong(0),
                        uid = st.getText(1),
                        displayName = st.getText(2),
                        category = st.getText(3),
                        tags = st.getText(4),
                        note = st.getText(5),
                        addedAt = st.getLong(6),
                        lastShownAt = st.getLong(7),
                    )
                } else {
                    null
                }
            }

    private fun queryPageIdsLocked(
        conn: SQLiteConnection,
        docId: Long,
    ): List<Long> {
        val ids = mutableListOf<Long>()
        conn.prepare("SELECT id FROM pages WHERE doc_id = ?;").use { st ->
            st.bindLong(1, docId)
            while (st.step()) ids.add(st.getLong(0))
        }
        return ids
    }

    private fun loadDocMetaMap(ids: Set<Long>): Map<Long, DocRow> {
        if (ids.isEmpty()) return emptyMap()
        val placeholders = ids.joinToString(",") { "?" }
        val out = HashMap<Long, DocRow>(ids.size)
        reader
            .prepare(
                """
                SELECT id, uid, display_name, category, tags, note, added_at, last_shown_at
                FROM documents
                WHERE id IN ($placeholders);
                """.trimIndent(),
            ).use { st ->
                ids.forEachIndexed { i, id -> st.bindLong(i + 1, id) }
                while (st.step()) {
                    val row =
                        DocRow(
                            id = st.getLong(0),
                            uid = st.getText(1),
                            displayName = st.getText(2),
                            category = st.getText(3),
                            tags = st.getText(4),
                            note = st.getText(5),
                            addedAt = st.getLong(6),
                            lastShownAt = st.getLong(7),
                        )
                    out[row.id] = row
                }
            }
        return out
    }

    private fun lastInsertRowId(conn: SQLiteConnection): Long =
        conn.prepare("SELECT last_insert_rowid();").use { st ->
            if (st.step()) st.getLong(0) else 0L
        }

    private fun exec(
        conn: SQLiteConnection,
        sql: String,
    ) {
        conn.prepare(sql).use { it.step() }
    }

    internal fun runBatch(block: SearchIndexDb.() -> Unit) {
        synchronized(writeLock) {
            inTransaction(writer) {
                block()
            }
        }
    }

    private inline fun <T> inTransaction(
        conn: SQLiteConnection,
        block: () -> T,
    ): T {
        if (inOuterTx) {
            return block()
        }
        exec(conn, "BEGIN IMMEDIATE;")
        inOuterTx = true
        return try {
            val result = block()
            exec(conn, "COMMIT;")
            result
        } catch (t: Throwable) {
            runCatching { exec(conn, "ROLLBACK;") }
            throw t
        } finally {
            inOuterTx = false
        }
    }

    override fun close() {
        synchronized(writeLock) {
            synchronized(readLock) {
                runCatching { reader.close() }
                runCatching { writer.close() }
            }
        }
    }

    private data class DocRow(
        val id: Long,
        val uid: String,
        val displayName: String,
        val category: String,
        val tags: String,
        val note: String,
        val addedAt: Long,
        val lastShownAt: Long,
    )

    private data class PageContent(
        val text: String,
        val boxes: List<OcrWordBox>,
    )

    private data class RawFtsRow(
        val pageId: Long,
        val docId: Long,
        val pageNo: Int,
        val rankScore: Double,
    )

    private data class RawAmountHit(
        val docId: Long,
        val pageNo: Int,
        val amountLabel: String,
    )

    private class DocCandidate(
        val docId: Long,
        var allConceptsBonus: Double = 0.0,
        var coveredCount: Int = 0,
        var bm25Score: Double = 0.0,
        val matchKinds: MutableSet<SearchMatchKind> = HashSet(),
        val pageScores: MutableMap<Long, Pair<Int, Double>> = HashMap(),
        var amountMatched: Boolean = false,
        var matchedAmountLabel: String? = null,
    )

    companion object {
        const val CURRENT_INDEX_VERSION = 1

        internal fun percentile(
            sortedMs: List<Double>,
            p: Double,
        ): Double {
            if (sortedMs.isEmpty()) return 0.0
            val idx = min(sortedMs.lastIndex, ((sortedMs.size - 1) * p).toInt())
            return sortedMs[idx]
        }
    }
}
