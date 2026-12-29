package com.instantdocs.app.preview

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

data class DocxTextRun(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
)

sealed interface DocxBlock {
    data class HeadingBlock(
        val level: Int,
        val runs: List<DocxTextRun>,
    ) : DocxBlock

    data class ParagraphBlock(
        val runs: List<DocxTextRun>,
        val listPrefix: String? = null,
        val indentLevel: Int = 0,
    ) : DocxBlock

    data class TableBlock(
        val rows: List<List<List<DocxTextRun>>>,
    ) : DocxBlock

    data class ImageBlock(
        val mediaPath: String,
        val bytes: ByteArray,
        val contentDescription: String = "Embedded image",
    ) : DocxBlock
}

/**
 * 100% native, offline, streaming OOXML (.docx) parser with zero WebView usage.
 * Reads ZIP entries directly via ZipInputStream and XmlPullParser, emitting
 * block batches progressively over Kotlin Flow so initial content appears fast.
 */
object DocxParser {
    private const val MAX_MEDIA_ENTRY_BYTES = 4 * 1024 * 1024
    private const val MAX_TOTAL_MEDIA_BYTES = 16 * 1024 * 1024

    @Volatile
    internal var pullParserFactory: () -> XmlPullParser = { Xml.newPullParser() }

    /**
     * Streams parsed document blocks in batches of [batchSize] on Dispatchers.IO.
     * Each emission contains only the newly parsed batch so the UI can append
     * progressively without stalling on large documents.
     */
    fun streamBlocks(
        file: File,
        batchSize: Int = 12,
    ): Flow<List<DocxBlock>> =
        flow {
            if (!file.exists() || file.length() == 0L) return@flow

            val metadata = readArchiveMetadata(file)
            val batch = mutableListOf<DocxBlock>()

            ZipInputStream(BufferedInputStream(FileInputStream(file))).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        parseDocumentXml(
                            input = zip,
                            rels = metadata.rels,
                            numFormats = metadata.numFormats,
                            media = metadata.media,
                            onBlock = { block ->
                                batch.add(block)
                                if (batch.size >= batchSize) {
                                    emit(batch.toList())
                                    batch.clear()
                                }
                            },
                        )
                        break
                    }
                    entry = zip.nextEntry
                }
            }

            if (batch.isNotEmpty()) {
                emit(batch.toList())
            }
        }.flowOn(Dispatchers.IO)

    /** Fast offline text extractor for search indexing and title/category suggestions. */
    fun extractPlainText(
        file: File,
        maxChars: Int = 8000,
    ): String {
        if (!file.exists() || file.length() == 0L) return ""
        return runCatching {
            val sb = StringBuilder()
            ZipInputStream(BufferedInputStream(FileInputStream(file))).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        val parser = pullParserFactory()
                        parser.setInput(zip, "UTF-8")
                        var event = parser.eventType
                        var inText = false
                        while (event != XmlPullParser.END_DOCUMENT && sb.length < maxChars) {
                            when (event) {
                                XmlPullParser.START_TAG -> {
                                    val name = localName(parser.name)
                                    if (name == "t") inText = true
                                    if (name == "tab") sb.append(' ')
                                    if (name == "br") sb.append('\n')
                                }
                                XmlPullParser.TEXT -> {
                                    if (inText && !parser.text.isNullOrEmpty()) {
                                        sb.append(parser.text)
                                    }
                                }
                                XmlPullParser.END_TAG -> {
                                    val name = localName(parser.name)
                                    if (name == "t") inText = false
                                    if (name == "p" || name == "tr") {
                                        if (sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
                                    }
                                }
                            }
                            event = parser.next()
                        }
                        break
                    }
                    entry = zip.nextEntry
                }
            }
            sb.toString().trim().take(maxChars)
        }.getOrDefault("")
    }

    private data class ArchiveMetadata(
        val rels: Map<String, String>,
        val numFormats: Map<String, String>,
        val media: Map<String, ByteArray>,
    )

    private fun readArchiveMetadata(file: File): ArchiveMetadata {
        val rels = mutableMapOf<String, String>()
        val numFormats = mutableMapOf<String, String>()
        val media = mutableMapOf<String, ByteArray>()
        var totalMediaBytes = 0

        ZipInputStream(BufferedInputStream(FileInputStream(file))).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                when {
                    name == "word/_rels/document.xml.rels" -> {
                        rels.putAll(parseRelationships(zip))
                    }
                    name == "word/numbering.xml" -> {
                        numFormats.putAll(parseNumbering(zip))
                    }
                    name.startsWith("word/media/") && !entry.isDirectory -> {
                        if (totalMediaBytes < MAX_TOTAL_MEDIA_BYTES) {
                            val bytes = readBoundedBytes(zip, MAX_MEDIA_ENTRY_BYTES)
                            if (bytes != null) {
                                media[name] = bytes
                                totalMediaBytes += bytes.size
                            }
                        }
                    }
                }
                entry = zip.nextEntry
            }
        }
        return ArchiveMetadata(rels, numFormats, media)
    }

    private fun readBoundedBytes(
        input: InputStream,
        maxBytes: Int,
    ): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun parseRelationships(input: InputStream): Map<String, String> {
        val map = mutableMapOf<String, String>()
        runCatching {
            val parser = pullParserFactory()
            parser.setInput(input, "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && localName(parser.name) == "Relationship") {
                    val id = parser.getAttributeValue(null, "Id")
                    val target = parser.getAttributeValue(null, "Target")
                    if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                        val normalized =
                            when {
                                target.startsWith("/") -> target.trimStart('/')
                                target.startsWith("word/") -> target
                                else -> "word/$target"
                            }
                        map[id] = normalized
                    }
                }
                event = parser.next()
            }
        }
        return map
    }

    private fun parseNumbering(input: InputStream): Map<String, String> {
        val abstractFmt = mutableMapOf<String, String>()
        val numToAbstract = mutableMapOf<String, String>()
        runCatching {
            val parser = pullParserFactory()
            parser.setInput(input, "UTF-8")
            var currentAbstractId: String? = null
            var currentNumId: String? = null
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (localName(parser.name)) {
                            "abstractNum" -> currentAbstractId = attrByLocalName(parser, "abstractNumId")
                            "numFmt" -> {
                                val fmt = attrByLocalName(parser, "val")
                                if (currentAbstractId != null && fmt != null && currentAbstractId !in abstractFmt) {
                                    abstractFmt[currentAbstractId] = fmt
                                }
                            }
                            "num" -> currentNumId = attrByLocalName(parser, "numId")
                            "abstractNumId" -> {
                                val ref = attrByLocalName(parser, "val")
                                if (currentNumId != null && ref != null) {
                                    numToAbstract[currentNumId] = ref
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        when (localName(parser.name)) {
                            "abstractNum" -> currentAbstractId = null
                            "num" -> currentNumId = null
                        }
                    }
                }
                event = parser.next()
            }
        }
        return numToAbstract
            .mapNotNull { (numId, absId) ->
                abstractFmt[absId]?.let { fmt -> numId to fmt }
            }.toMap()
    }

    private suspend fun parseDocumentXml(
        input: InputStream,
        rels: Map<String, String>,
        numFormats: Map<String, String>,
        media: Map<String, ByteArray>,
        onBlock: suspend (DocxBlock) -> Unit,
    ) {
        val parser = pullParserFactory()
        parser.setInput(input, "UTF-8")

        val listCounters = mutableMapOf<String, Int>()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (localName(parser.name)) {
                    "p" -> {
                        val blocks = parseParagraph(parser, rels, numFormats, media, listCounters)
                        for (b in blocks) onBlock(b)
                    }
                    "tbl" -> {
                        val table = parseTable(parser)
                        if (table != null) onBlock(table)
                    }
                }
            }
            event = parser.next()
        }
    }

    private fun parseParagraph(
        parser: XmlPullParser,
        rels: Map<String, String>,
        numFormats: Map<String, String>,
        media: Map<String, ByteArray>,
        listCounters: MutableMap<String, Int>,
    ): List<DocxBlock> {
        var styleId = ""
        var numId: String? = null
        var ilvl = 0
        var inPPr = false
        var inRun = false
        var inRPr = false
        var inText = false

        var bold = false
        var italic = false
        var underline = false
        val runs = mutableListOf<DocxTextRun>()
        val embeddedBlocks = mutableListOf<DocxBlock.ImageBlock>()

        fun appendText(chunk: String) {
            if (chunk.isEmpty()) return
            val prev = runs.lastOrNull()
            if (prev != null && prev.bold == bold && prev.italic == italic && prev.underline == underline) {
                runs[runs.lastIndex] = prev.copy(text = prev.text + chunk)
            } else {
                runs.add(DocxTextRun(chunk, bold = bold, italic = italic, underline = underline))
            }
        }

        var event = parser.next()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (localName(parser.name)) {
                        "pPr" -> inPPr = true
                        "pStyle" -> if (inPPr) styleId = attrByLocalName(parser, "val").orEmpty()
                        "numId" -> if (inPPr) numId = attrByLocalName(parser, "val")
                        "ilvl" -> if (inPPr) ilvl = attrByLocalName(parser, "val")?.toIntOrNull() ?: 0
                        "r" -> {
                            inRun = true
                            bold = false
                            italic = false
                            underline = false
                        }
                        "rPr" -> if (inRun) inRPr = true
                        "b" ->
                            if (inRPr) {
                                bold =
                                    attrByLocalName(parser, "val") != "0" &&
                                    attrByLocalName(parser, "val") != "false"
                            }
                        "i" ->
                            if (inRPr) {
                                italic =
                                    attrByLocalName(parser, "val") != "0" &&
                                    attrByLocalName(parser, "val") != "false"
                            }
                        "u" -> if (inRPr) underline = attrByLocalName(parser, "val") != "none"
                        "t" -> if (inRun) inText = true
                        "tab" -> if (inRun) appendText("\t")
                        "br" -> if (inRun) appendText("\n")
                        "blip" -> {
                            val relId = attrByLocalName(parser, "embed")
                            val target = relId?.let { rels[it] }
                            val bytes = target?.let { media[it] }
                            if (target != null && bytes != null) {
                                embeddedBlocks.add(DocxBlock.ImageBlock(target, bytes))
                            }
                        }
                        "imagedata" -> {
                            val relId = attrByLocalName(parser, "id")
                            val target = relId?.let { rels[it] }
                            val bytes = target?.let { media[it] }
                            if (target != null && bytes != null) {
                                embeddedBlocks.add(DocxBlock.ImageBlock(target, bytes))
                            }
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inText && !parser.text.isNullOrEmpty()) {
                        appendText(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (localName(parser.name)) {
                        "pPr" -> inPPr = false
                        "rPr" -> inRPr = false
                        "t" -> inText = false
                        "r" -> {
                            inRun = false
                            inRPr = false
                            inText = false
                        }
                        "p" -> break
                    }
                }
            }
            event = parser.next()
        }

        val result = mutableListOf<DocxBlock>()
        val hasText = runs.any { it.text.isNotBlank() }
        if (hasText) {
            val headingLevel = headingLevelFromStyle(styleId)
            if (headingLevel != null) {
                result.add(DocxBlock.HeadingBlock(headingLevel, runs))
            } else {
                val listPrefix =
                    if (!numId.isNullOrBlank() && numId != "0") {
                        val fmt = numFormats[numId] ?: "bullet"
                        if (fmt == "decimal" || fmt == "lowerLetter" || fmt == "upperLetter" || fmt == "lowerRoman") {
                            val key = "$numId:$ilvl"
                            val next = (listCounters[key] ?: 0) + 1
                            listCounters[key] = next
                            "$next."
                        } else {
                            "•"
                        }
                    } else {
                        null
                    }
                result.add(DocxBlock.ParagraphBlock(runs, listPrefix = listPrefix, indentLevel = ilvl))
            }
        }
        result.addAll(embeddedBlocks)
        return result
    }

    private fun parseTable(parser: XmlPullParser): DocxBlock.TableBlock? {
        val rows = mutableListOf<List<List<DocxTextRun>>>()
        var currentRow: MutableList<List<DocxTextRun>>? = null
        var currentCell: MutableList<DocxTextRun>? = null
        var inRun = false
        var inRPr = false
        var inText = false
        var bold = false
        var italic = false
        var underline = false

        fun appendCellText(chunk: String) {
            val cell = currentCell ?: return
            if (chunk.isEmpty()) return
            val prev = cell.lastOrNull()
            if (prev != null && prev.bold == bold && prev.italic == italic && prev.underline == underline) {
                cell[cell.lastIndex] = prev.copy(text = prev.text + chunk)
            } else {
                cell.add(DocxTextRun(chunk, bold = bold, italic = italic, underline = underline))
            }
        }

        var event = parser.next()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (localName(parser.name)) {
                        "tr" -> currentRow = mutableListOf()
                        "tc" -> currentCell = mutableListOf()
                        "r" -> {
                            inRun = true
                            bold = false
                            italic = false
                            underline = false
                        }
                        "rPr" -> if (inRun) inRPr = true
                        "b" -> if (inRPr) bold = attrByLocalName(parser, "val") != "0"
                        "i" -> if (inRPr) italic = attrByLocalName(parser, "val") != "0"
                        "u" -> if (inRPr) underline = attrByLocalName(parser, "val") != "none"
                        "t" -> if (inRun) inText = true
                        "br" -> if (inRun) appendCellText("\n")
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inText && !parser.text.isNullOrEmpty()) {
                        appendCellText(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (localName(parser.name)) {
                        "t" -> inText = false
                        "rPr" -> inRPr = false
                        "r" -> {
                            inRun = false
                            inRPr = false
                            inText = false
                        }
                        "p" -> {
                            val cell = currentCell
                            if (cell != null && cell.isNotEmpty() && !cell.last().text.endsWith("\n")) {
                                appendCellText("\n")
                            }
                        }
                        "tc" -> {
                            val cleaned =
                                currentCell
                                    ?.mapIndexed { idx, run ->
                                        if (idx == currentCell!!.lastIndex) {
                                            run.copy(text = run.text.trimEnd('\n'))
                                        } else {
                                            run
                                        }
                                    }.orEmpty()
                            currentRow?.add(cleaned)
                            currentCell = null
                        }
                        "tr" -> {
                            currentRow?.takeIf { it.isNotEmpty() }?.let { rows.add(it) }
                            currentRow = null
                        }
                        "tbl" -> break
                    }
                }
            }
            event = parser.next()
        }

        return if (rows.isEmpty()) null else DocxBlock.TableBlock(rows)
    }

    private fun headingLevelFromStyle(styleId: String): Int? {
        val lower = styleId.lowercase()
        return when {
            lower == "title" -> 1
            lower == "subtitle" -> 2
            lower.startsWith("heading") ->
                lower
                    .removePrefix("heading")
                    .trim()
                    .toIntOrNull()
                    ?.coerceIn(1, 4)
            else -> null
        }
    }

    private fun localName(rawName: String?): String = rawName?.substringAfter(':') ?: ""

    private fun attrByLocalName(
        parser: XmlPullParser,
        name: String,
    ): String? {
        for (i in 0 until parser.attributeCount) {
            if (localName(parser.getAttributeName(i)) == name) {
                return parser.getAttributeValue(i)
            }
        }
        return null
    }
}
