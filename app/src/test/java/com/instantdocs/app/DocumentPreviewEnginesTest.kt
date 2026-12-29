package com.instantdocs.app

import com.instantdocs.app.preview.DocumentFormatResolver
import com.instantdocs.app.preview.DocumentKind
import com.instantdocs.app.preview.DocxBlock
import com.instantdocs.app.preview.DocxParser
import com.instantdocs.app.preview.PlainTextReader
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kxml2.io.KXmlParser
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocumentPreviewEnginesTest {
    @Test
    fun formatResolverClassifiesAllSupportedAndUnsupportedKinds() {
        assertEquals(DocumentKind.Image, DocumentFormatResolver.resolve("image/jpeg", "passport.jpg"))
        assertEquals(DocumentKind.Image, DocumentFormatResolver.resolve("", "photo.HEIC"))
        assertEquals(DocumentKind.Pdf, DocumentFormatResolver.resolve("application/pdf", "transcript.pdf"))
        assertEquals(DocumentKind.Pdf, DocumentFormatResolver.resolve("application/octet-stream", "scan.pdf"))
        assertEquals(
            DocumentKind.Docx,
            DocumentFormatResolver.resolve(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "contract.docx",
            ),
        )
        assertEquals(DocumentKind.Docx, DocumentFormatResolver.resolve("", "letter.docx"))
        assertEquals(DocumentKind.PlainText, DocumentFormatResolver.resolve("text/plain", "notes.txt"))
        assertEquals(DocumentKind.PlainText, DocumentFormatResolver.resolve("application/json", "config.json"))
        assertEquals(DocumentKind.PlainText, DocumentFormatResolver.resolve("", "readme.md"))
        assertEquals(DocumentKind.Unsupported, DocumentFormatResolver.resolve("application/zip", "archive.zip"))
        assertEquals(
            DocumentKind.Unsupported,
            DocumentFormatResolver.resolve(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "budget.xlsx",
            ),
        )
        assertTrue(DocumentFormatResolver.isCodeLikeText("application/json", "data.json"))
        assertFalse(DocumentFormatResolver.isCodeLikeText("text/plain", "letter.txt"))
        assertEquals("1.5 KB", DocumentFormatResolver.formatFileSize(1536))
    }

    @Test
    fun docxParserStreamsHeadingsParagraphsListsTablesAndImages() =
        runTest {
            val previousFactory = DocxParser.pullParserFactory
            DocxParser.pullParserFactory = {
                KXmlParser().apply {
                    setFeature(org.xmlpull.v1.XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                }
            }
            val tempFile = File.createTempFile("test_doc_", ".docx")
            try {
                writeSampleDocx(tempFile)
                val batches = DocxParser.streamBlocks(tempFile, batchSize = 2).toList()
                val blocks = batches.flatten()
                assertTrue("Expected multiple progressive batches", batches.size >= 2)

                val heading = blocks.filterIsInstance<DocxBlock.HeadingBlock>().first()
                assertEquals(1, heading.level)
                assertEquals("Employment Offer", heading.runs.joinToString("") { it.text })

                val styledPara =
                    blocks
                        .filterIsInstance<DocxBlock.ParagraphBlock>()
                        .first { it.listPrefix == null }
                assertTrue(styledPara.runs.any { it.bold && it.text.contains("Welcome") })
                assertTrue(styledPara.runs.any { it.italic && it.text.contains("aboard") })

                val listItem =
                    blocks
                        .filterIsInstance<DocxBlock.ParagraphBlock>()
                        .first { it.listPrefix != null }
                assertEquals("•", listItem.listPrefix)
                assertTrue(listItem.runs.joinToString("") { it.text }.contains("Health coverage"))

                val table = blocks.filterIsInstance<DocxBlock.TableBlock>().first()
                assertEquals(2, table.rows.size)
                assertEquals(2, table.rows.first().size)
                assertEquals("Role", table.rows[0][0].joinToString("") { it.text })

                val image = blocks.filterIsInstance<DocxBlock.ImageBlock>().first()
                assertEquals("word/media/img1.png", image.mediaPath)
                assertTrue(image.bytes.isNotEmpty())

                val plain = DocxParser.extractPlainText(tempFile)
                assertTrue(plain.contains("Employment Offer"))
                assertTrue(plain.contains("Health coverage"))
            } finally {
                DocxParser.pullParserFactory = previousFactory
                tempFile.delete()
            }
        }

    @Test
    fun plainTextReaderStreamsInBatchesAndExtractsText() =
        runTest {
            val tempFile = File.createTempFile("notes_", ".txt")
            try {
                val lines = (1..125).map { "Line $it" }
                tempFile.writeText(lines.joinToString("\n"))
                val batches = PlainTextReader.streamLines(tempFile, batchSize = 60).toList()
                assertEquals(3, batches.size)
                assertEquals(60, batches[0].size)
                assertEquals(60, batches[1].size)
                assertEquals(5, batches[2].size)
                assertEquals("Line 1", PlainTextReader.extractPreviewText(tempFile, maxChars = 6))
            } finally {
                tempFile.delete()
            }
        }

    private fun writeSampleDocx(target: File) {
        val relsXml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/img1.png"/>
            </Relationships>
            """.trimIndent()
        val numberingXml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:abstractNum w:abstractNumId="1">
                <w:lvl w:ilvl="0"><w:numFmt w:val="bullet"/></w:lvl>
              </w:abstractNum>
              <w:num w:numId="1"><w:abstractNumId w:val="1"/></w:num>
            </w:numbering>
            """.trimIndent()
        val docXml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document
              xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
              xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
              xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <w:body>
                <w:p>
                  <w:pPr><w:pStyle w:val="Heading1"/></w:pPr>
                  <w:r><w:t>Employment Offer</w:t></w:r>
                </w:p>
                <w:p>
                  <w:r><w:rPr><w:b/></w:rPr><w:t>Welcome </w:t></w:r>
                  <w:r><w:rPr><w:i/></w:rPr><w:t>aboard</w:t></w:r>
                </w:p>
                <w:p>
                  <w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="1"/></w:numPr></w:pPr>
                  <w:r><w:t>Health coverage included</w:t></w:r>
                </w:p>
                <w:tbl>
                  <w:tr>
                    <w:tc><w:p><w:r><w:t>Role</w:t></w:r></w:p></w:tc>
                    <w:tc><w:p><w:r><w:t>Engineer</w:t></w:r></w:p></w:tc>
                  </w:tr>
                  <w:tr>
                    <w:tc><w:p><w:r><w:t>Start</w:t></w:r></w:p></w:tc>
                    <w:tc><w:p><w:r><w:t>January</w:t></w:r></w:p></w:tc>
                  </w:tr>
                </w:tbl>
                <w:p>
                  <w:r><w:drawing><a:blip r:embed="rId1"/></w:drawing></w:r>
                </w:p>
              </w:body>
            </w:document>
            """.trimIndent()
        val fakePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

        ZipOutputStream(FileOutputStream(target)).use { zip ->
            zip.putNextEntry(ZipEntry("word/_rels/document.xml.rels"))
            zip.write(relsXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/numbering.xml"))
            zip.write(numberingXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/media/img1.png"))
            zip.write(fakePng)
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(docXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }
}
