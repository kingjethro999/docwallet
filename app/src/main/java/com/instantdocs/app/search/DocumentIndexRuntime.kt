package com.instantdocs.app.search

import android.content.Context
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.instantdocs.app.DocItem
import com.instantdocs.app.DocStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Lazy singleton owning the derived SQLite FTS5 search index stored in
 * `context.noBackupFilesDir/search_index.db` (excluded from Android backups).
 */
object SearchRuntime {
    private const val DB_NAME = "search_index.db"
    const val UNIQUE_WORK_NAME = "instant_docs_index_worker"
    const val KEY_PRIORITY_UID = "priority_doc_uid"

    @Volatile
    private var instance: SearchIndexDb? = null
    private val lock = Any()

    private val progressState = MutableStateFlow(IndexingProgress())
    val progressFlow: StateFlow<IndexingProgress> = progressState.asStateFlow()

    fun getIndex(context: Context): SearchIndexDb {
        instance?.let { return it }
        return synchronized(lock) {
            instance ?: run {
                val appCtx = context.applicationContext
                val dbFile = File(appCtx.noBackupFilesDir, DB_NAME)
                dbFile.parentFile?.mkdirs()
                val db = SearchIndexDb(BundledSQLiteDriver(), dbFile.absolutePath)
                instance = db
                db
            }
        }
    }

    fun refreshProgress(context: Context) {
        runCatching {
            progressState.value = getIndex(context).getIndexingProgress()
        }
    }

    /**
     * Ensures every document in [docs] is registered in the index so filenames
     * are searchable immediately, then enqueues background backfill for any unindexed items.
     */
    suspend fun syncAndBackfill(
        context: Context,
        docs: List<DocItem>,
    ) = withContext(Dispatchers.IO) {
        val db = getIndex(context)
        for (doc in docs) {
            db.registerDocument(
                IndexedDocMeta(
                    uid = doc.id,
                    displayName = doc.title,
                    mime = doc.mime,
                    sha256 = "",
                    addedAt = doc.createdAt,
                    lastShownAt = doc.lastShownAt,
                    showCount = doc.showCount,
                    category = doc.category,
                    note = doc.note,
                ),
            )
            // Seed any existing OCR text immediately while full multi-page extraction catches up.
            if (doc.ocrText.isNotBlank() && db.indexedContentPages(doc.id).isEmpty()) {
                db.indexPage(doc.id, 1, "ocr", doc.ocrText)
            }
        }
        val needsWork = db.documentsNeedingIndex(SearchIndexDb.CURRENT_INDEX_VERSION)
        progressState.value = db.getIndexingProgress()
        if (needsWork.isNotEmpty()) {
            enqueueIndexing(context)
        }
    }

    suspend fun registerNewDocument(
        context: Context,
        doc: DocItem,
    ) = withContext(Dispatchers.IO) {
        val db = getIndex(context)
        db.registerDocument(
            IndexedDocMeta(
                uid = doc.id,
                displayName = doc.title,
                mime = doc.mime,
                sha256 = "",
                addedAt = doc.createdAt,
                lastShownAt = doc.lastShownAt,
                showCount = doc.showCount,
                category = doc.category,
                note = doc.note,
            ),
        )
        if (doc.ocrText.isNotBlank()) {
            db.indexPage(doc.id, 1, "ocr", doc.ocrText)
        }
        progressState.value = db.getIndexingProgress()
        enqueueIndexing(context, priorityDocUid = doc.id)
    }

    fun enqueueIndexing(
        context: Context,
        priorityDocUid: String? = null,
    ) {
        val request =
            OneTimeWorkRequestBuilder<DocumentIndexWorker>()
                .setInputData(workDataOf(KEY_PRIORITY_UID to priorityDocUid))
                .build()
        WorkManager
            .getInstance(context.applicationContext)
            .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    suspend fun retryFailed(context: Context) =
        withContext(Dispatchers.IO) {
            val db = getIndex(context)
            db.resetFailedToQueued()
            progressState.value = db.getIndexingProgress()
            enqueueIndexing(context)
        }
}

/** Persistent background worker extracting multi-page text and OCR into SQLite FTS5. */
class DocumentIndexWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val db = SearchRuntime.getIndex(applicationContext)
        val store = DocStore(applicationContext)
        val allDocs = store.loadAll().associateBy { it.id }
        val priorityUid = inputData.getString(SearchRuntime.KEY_PRIORITY_UID)

        val pending = db.documentsNeedingIndex(SearchIndexDb.CURRENT_INDEX_VERSION).toMutableList()
        if (priorityUid != null && priorityUid in pending) {
            pending.remove(priorityUid)
            pending.add(0, priorityUid)
        }

        for (uid in pending) {
            val doc = allDocs[uid]
            if (doc == null) {
                db.removeDocument(uid)
                continue
            }
            val file = store.fileFor(doc)
            if (!file.exists()) {
                db.finishDocument(uid, IndexStatus.FAILED)
                SearchRuntime.refreshProgress(applicationContext)
                continue
            }

            db.setStatus(uid, IndexStatus.EXTRACTING)
            SearchRuntime.refreshProgress(applicationContext)

            val sha = DocumentExtractor.sha256Hex(file)
            if (db.copyIndexedPagesBySha256(sha, uid, SearchIndexDb.CURRENT_INDEX_VERSION)) {
                SearchRuntime.refreshProgress(applicationContext)
                continue
            }

            val alreadyDone = db.indexedContentPages(uid)
            val status =
                DocumentExtractor.extractPages(
                    context = applicationContext,
                    file = file,
                    mime = doc.mime,
                    alreadyIndexedPages = alreadyDone,
                    onPageExtracted = { pageNo, source, text, boxes, confidence ->
                        db.indexPage(uid, pageNo, source, text, boxes, confidence)
                    },
                )
            db.finishDocument(uid, status, SearchIndexDb.CURRENT_INDEX_VERSION, sha)
            SearchRuntime.refreshProgress(applicationContext)
        }

        SearchRuntime.refreshProgress(applicationContext)
        return Result.success()
    }
}
