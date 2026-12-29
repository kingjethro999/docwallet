package com.instantdocs.app.preview

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader

/**
 * Progressive offline text streamer for TXT, MD, CSV, JSON, XML, and logs.
 * Emits the first visible batch immediately over Flow so content appears fast.
 */
object PlainTextReader {
    fun streamLines(
        file: File,
        batchSize: Int = 60,
        maxLines: Int = 10_000,
    ): Flow<List<String>> =
        flow {
            if (!file.exists() || file.length() == 0L) return@flow
            val batch = ArrayList<String>(batchSize)
            var count = 0
            BufferedReader(InputStreamReader(FileInputStream(file), Charsets.UTF_8)).use { reader ->
                while (count < maxLines) {
                    val line = reader.readLine() ?: break
                    batch.add(line)
                    count++
                    if (batch.size >= batchSize) {
                        emit(batch.toList())
                        batch.clear()
                    }
                }
            }
            if (batch.isNotEmpty()) {
                emit(batch.toList())
            }
        }.flowOn(Dispatchers.IO)

    fun extractPreviewText(
        file: File,
        maxChars: Int = 8000,
    ): String {
        if (!file.exists() || file.length() == 0L) return ""
        return runCatching {
            val sb = StringBuilder()
            BufferedReader(InputStreamReader(FileInputStream(file), Charsets.UTF_8)).use { reader ->
                while (sb.length < maxChars) {
                    val line = reader.readLine() ?: break
                    if (sb.isNotEmpty()) sb.append('\n')
                    sb.append(line)
                }
            }
            sb.toString().take(maxChars)
        }.getOrDefault("")
    }
}
