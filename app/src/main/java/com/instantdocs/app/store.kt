package com.instantdocs.app

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Local-first storage: document files in internal storage plus one small
 * JSON metadata index. Everything loads into memory at launch so opening
 * and searching never wait on a network or a database query.
 */
class DocStore(
    private val context: Context,
) {
    private val docsDir: File get() = File(context.filesDir, "docs").apply { mkdirs() }
    private val metaFile: File get() = File(context.filesDir, "docs_index.json")

    fun fileFor(doc: DocItem): File = File(docsDir, doc.fileName)

    fun loadAll(): List<DocItem> {
        if (!metaFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(metaFile.readText())
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                DocItem(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    category = Categories.normalize(o.optString("category", "Other")),
                    fileName = o.getString("fileName"),
                    mime = o.optString("mime", "image/jpeg"),
                    source = o.optString("source", "scan"),
                    createdAt = o.getLong("createdAt"),
                    lastShownAt = o.optLong("lastShownAt", 0L),
                    showCount = o.optInt("showCount", 0),
                    ocrText = o.optString("ocrText", ""),
                    note = o.optString("note", ""),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun persist(docs: List<DocItem>) {
        val arr = JSONArray()
        for (d in docs) {
            arr.put(
                JSONObject()
                    .put("id", d.id)
                    .put("title", d.title)
                    .put("category", d.category)
                    .put("fileName", d.fileName)
                    .put("mime", d.mime)
                    .put("source", d.source)
                    .put("createdAt", d.createdAt)
                    .put("lastShownAt", d.lastShownAt)
                    .put("showCount", d.showCount)
                    .put("ocrText", d.ocrText.take(8000))
                    .put("note", d.note.take(500)),
            )
        }
        metaFile.writeText(arr.toString())
    }

    /** Copies [bytes] into the vault and returns the new item (already persisted). */
    fun save(
        existing: List<DocItem>,
        bytes: ByteArray,
        ext: String,
        mime: String,
        title: String,
        category: String,
        source: String,
        ocrText: String,
        note: String = "",
    ): DocItem {
        val id = UUID.randomUUID().toString()
        val fileName = "$id.$ext"
        File(docsDir, fileName).writeBytes(bytes)
        val doc =
            DocItem(
                id = id,
                title = title.ifBlank { "Untitled document" },
                category = category,
                fileName = fileName,
                mime = mime,
                source = source,
                createdAt = System.currentTimeMillis(),
                ocrText = ocrText,
                note = note.trim(),
            )
        persist(listOf(doc) + existing)
        return doc
    }

    fun markShown(
        docs: List<DocItem>,
        docId: String,
    ) {
        val updated =
            docs.map {
                if (it.id == docId) {
                    it.copy(
                        lastShownAt = System.currentTimeMillis(),
                        showCount = it.showCount + 1,
                    )
                } else {
                    it
                }
            }
        persist(updated)
    }

    fun delete(
        docs: List<DocItem>,
        docId: String,
    ): List<DocItem> {
        docs.firstOrNull { it.id == docId }?.let { runCatching { fileFor(it).delete() } }
        val remaining = docs.filterNot { it.id == docId }
        persist(remaining)
        return remaining
    }

    fun rename(
        docs: List<DocItem>,
        docId: String,
        newTitle: String,
        newCategory: String,
        newNote: String? = null,
    ): List<DocItem> {
        val updated =
            docs.map {
                if (it.id == docId) {
                    it.copy(
                        title = newTitle,
                        category = newCategory,
                        note = newNote?.trim() ?: it.note,
                    )
                } else {
                    it
                }
            }
        persist(updated)
        return updated
    }

    fun replaceFile(
        docs: List<DocItem>,
        docId: String,
        bytes: ByteArray,
        ext: String,
        mime: String,
        ocrText: String,
    ): List<DocItem> {
        val existingDoc = docs.firstOrNull { it.id == docId } ?: return docs
        val newFileName = "$docId.$ext"
        if (existingDoc.fileName != newFileName) {
            runCatching { fileFor(existingDoc).delete() }
        }
        File(docsDir, newFileName).writeBytes(bytes)
        val updated =
            docs.map {
                if (it.id == docId) {
                    it.copy(
                        fileName = newFileName,
                        mime = mime,
                        ocrText = ocrText,
                    )
                } else {
                    it
                }
            }
        persist(updated)
        return updated
    }

    fun fileSizeBytes(doc: DocItem): Long =
        runCatching { fileFor(doc).takeIf { it.exists() }?.length() ?: 0L }.getOrDefault(0L)
}

fun shareDocument(
    context: Context,
    store: DocStore,
    doc: DocItem,
): Boolean {
    val file = store.fileFor(doc)
    if (!file.exists()) return false
    return runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val sendIntent =
            Intent(Intent.ACTION_SEND).apply {
                type = doc.mime.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, doc.title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        val chooser =
            Intent.createChooser(sendIntent, "Share ${doc.title}").apply {
                if (context.findActivity() == null) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        context.startActivity(chooser)
    }.isSuccess
}

fun openDocumentExternally(
    context: Context,
    store: DocStore,
    doc: DocItem,
): Boolean {
    val file = store.fileFor(doc)
    if (!file.exists()) return false
    return runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val viewIntent =
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, doc.mime.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        val chooser =
            Intent.createChooser(viewIntent, "Open ${doc.title}").apply {
                if (context.findActivity() == null) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        context.startActivity(chooser)
    }.isSuccess
}
