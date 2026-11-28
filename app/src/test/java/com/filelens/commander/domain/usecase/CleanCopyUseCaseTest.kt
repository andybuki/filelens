package com.filelens.commander.domain.usecase

import android.app.Application
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Fixtures in src/test/resources/cleancopy carry the author name [AUTHOR] in
 * their document properties (and, for the PDF, in the Info dictionary, the XMP
 * stream and an older Info dictionary left behind by an incremental update).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class CleanCopyUseCaseTest {

    @Rule @JvmField val tmp = TemporaryFolder()

    private val useCase = CleanCopyUseCase()

    @Test fun docxLosesAuthorAndCustomPropertiesAndStaysValid() =
        assertOoxmlCleaned("author.docx", "word/document.xml", expectCustom = true)

    @Test fun xlsxLosesAuthorAndStaysValid() =
        assertOoxmlCleaned("author.xlsx", "xl/workbook.xml", expectCustom = false)

    @Test fun pptxLosesAuthorAndStaysValid() =
        assertOoxmlCleaned("author.pptx", "ppt/presentation.xml", expectCustom = false)

    @Test fun pdfLosesInfoXmpAndOldRevisions() = runBlocking {
        val source = fixture("author.pdf")
        assertTrue("fixture sanity", source.readBytes().containsAscii(AUTHOR))

        val result = useCase.createCleanedCopy(source.absolutePath, tmp.newFolder("out").absolutePath)
        val success = result as? CleanCopyUseCase.CleanResult.Success
            ?: fail("expected success, got $result") as Nothing
        val cleaned = File(success.cleanPath)

        val bytes = cleaned.readBytes()
        for (leak in listOf(AUTHOR, "SecretWriter", "SecretPDF", "Old title", "New title", "D:2024")) {
            assertFalse("cleaned PDF still contains '$leak'", bytes.containsAscii(leak))
        }
        assertTrue(success.strippedFields.contains("PDF Author"))
        assertTrue(success.strippedFields.contains("XMP metadata"))

        PDDocument.load(cleaned).use { doc ->
            assertEquals(1, doc.numberOfPages)
            assertNull(doc.document.trailer.getCOSDictionary(COSName.INFO))
            assertNull(doc.documentCatalog.metadata)
            assertNull(doc.documentInformation.author)
        }
    }

    @Test fun encryptedPdfIsRefusedAndNoCopyIsLeftBehind() = runBlocking {
        // RC4-128 with an empty user password: opens without a prompt, but a
        // rewrite would silently drop or need the owner password.
        val source = fixture("encrypted.pdf")
        val outDir = tmp.newFolder("out")
        val result = useCase.createCleanedCopy(source.absolutePath, outDir.absolutePath)
        val error = result as? CleanCopyUseCase.CleanResult.Error
            ?: fail("expected error, got $result") as Nothing
        assertTrue(error.message, error.message.contains("Encrypted"))
        assertTrue(outDir.listFiles().isNullOrEmpty())
    }

    @Test fun corruptOfficeFileReturnsErrorAndDeletesCopy() = runBlocking {
        val source = tmp.newFile("broken.docx").apply { writeText("definitely not a zip") }
        val outDir = tmp.newFolder("out")
        val result = useCase.createCleanedCopy(source.absolutePath, outDir.absolutePath)
        assertTrue("expected error, got $result", result is CleanCopyUseCase.CleanResult.Error)
        assertTrue("no partial copy may be left to share", outDir.listFiles().isNullOrEmpty())
    }

    @Test fun corruptPdfReturnsErrorAndDeletesCopy() = runBlocking {
        val source = tmp.newFile("broken.pdf").apply { writeText("%PDF-1.4\nAuthor (Jane)\n") }
        val outDir = tmp.newFolder("out")
        val result = useCase.createCleanedCopy(source.absolutePath, outDir.absolutePath)
        assertTrue("expected error, got $result", result is CleanCopyUseCase.CleanResult.Error)
        assertTrue(outDir.listFiles().isNullOrEmpty())
    }

    @Test fun nonStandardCorePropertiesPathFromRelsIsCleaned() = runBlocking {
        val source = tmp.newFile("odd.docx")
        ZipOutputStream(source.outputStream()).use { z ->
            z.put("[Content_Types].xml", """<?xml version="1.0"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Override PartName="/meta/props.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/></Types>""")
            z.put("_rels/.rels", """<?xml version="1.0"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="r1" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="/meta/props.xml"/></Relationships>""")
            z.put("meta/props.xml", """<?xml version="1.0"?><cp:coreProperties xmlns:cp="${OoxmlMetadataStripper.NS_CORE}" xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:creator>$AUTHOR</dc:creator></cp:coreProperties>""")
        }
        val result = useCase.createCleanedCopy(source.absolutePath, tmp.newFolder("out").absolutePath)
        val cleaned = File((result as CleanCopyUseCase.CleanResult.Success).cleanPath)
        ZipFile(cleaned).use { zip ->
            assertFalse(zip.text("meta/props.xml").contains(AUTHOR))
        }
    }

    private fun assertOoxmlCleaned(name: String, mainPart: String, expectCustom: Boolean) = runBlocking {
        val source = fixture(name)
        ZipFile(source).use { assertTrue("fixture sanity", it.text("docProps/core.xml").contains(AUTHOR)) }

        val result = useCase.createCleanedCopy(source.absolutePath, tmp.newFolder("out").absolutePath)
        val success = result as? CleanCopyUseCase.CleanResult.Success
            ?: fail("expected success, got $result") as Nothing
        val cleaned = File(success.cleanPath)

        ZipFile(source).use { orig ->
            ZipFile(cleaned).use { zip ->
                // Same entries in the same order (so [Content_Types].xml keeps
                // its position) and the content types are byte-identical.
                val origNames = orig.entries().toList().map { it.name }
                val names = zip.entries().toList().map { it.name }
                assertEquals(origNames, names)
                assertEquals(orig.text("[Content_Types].xml"), zip.text("[Content_Types].xml"))
                assertEquals(orig.text("_rels/.rels"), zip.text("_rels/.rels"))
                assertEquals(orig.text(mainPart), zip.text(mainPart))

                // No entry anywhere still mentions the author.
                for (entry in zip.entries()) {
                    assertFalse("${entry.name} leaks the author", zip.text(entry.name).contains(AUTHOR))
                }

                val core = parse(zip.text("docProps/core.xml")).documentElement
                assertEquals("coreProperties", core.localName)
                assertEquals(OoxmlMetadataStripper.NS_CORE, core.namespaceURI)
                assertFalse(core.hasChildNodes())

                val app = parse(zip.text("docProps/app.xml")).documentElement
                assertEquals("Properties", app.localName)
                assertEquals(
                    "http://schemas.openxmlformats.org/officeDocument/2006/extended-properties",
                    app.namespaceURI
                )

                if (expectCustom) {
                    val custom = parse(zip.text("docProps/custom.xml")).documentElement
                    assertEquals(
                        "http://schemas.openxmlformats.org/officeDocument/2006/custom-properties",
                        custom.namespaceURI
                    )
                    assertFalse(custom.hasChildNodes())
                }

                // Every XML part still parses.
                for (entry in zip.entries()) {
                    if (entry.name.endsWith(".xml") || entry.name.endsWith(".rels")) parse(zip.text(entry.name))
                }
            }
        }
        assertTrue(success.strippedFields.isNotEmpty())
    }

    private fun fixture(name: String): File {
        val stream = javaClass.classLoader!!.getResourceAsStream("cleancopy/$name")
            ?: error("missing fixture $name")
        return File(tmp.root, name).apply { outputStream().use { stream.copyTo(it) } }
    }

    private fun ZipFile.text(name: String): String =
        getInputStream(getEntry(name) ?: error("missing $name")).use { it.readBytes().toString(Charsets.UTF_8) }

    private fun ZipOutputStream.put(name: String, content: String) {
        putNextEntry(ZipEntry(name)); write(content.toByteArray()); closeEntry()
    }

    private fun parse(xml: String) = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(xml.byteInputStream())

    private fun ByteArray.containsAscii(needle: String): Boolean =
        String(this, Charsets.ISO_8859_1).contains(needle)

    private companion object {
        const val AUTHOR = "Jane Secret-Author"
    }
}
