package com.filelens.commander.domain.usecase

import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.GregorianCalendar
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Replaces the document-property parts of an OOXML package (DOCX/XLSX/PPTX)
 * with valid, empty documents of the right schema:
 *
 *  - core properties (`docProps/core.xml`): author, last modified by, title,
 *    subject, keywords, created/modified dates, revision, ...
 *  - extended properties (`docProps/app.xml`): company, manager, template,
 *    application, editing time, ...
 *  - custom properties (`docProps/custom.xml`)
 *
 * The parts themselves are kept (now empty) rather than deleted, so
 * `[Content_Types].xml` and `_rels/.rels` stay consistent and Office does not
 * show a repair prompt. Every other entry is copied byte-for-byte, in the
 * original order, so `[Content_Types].xml` stays the first entry.
 *
 * Comments, tracked changes and other in-body content are not touched.
 */
internal object OoxmlMetadataStripper {

    val EXTENSIONS = setOf("docx", "xlsx", "pptx")

    private const val REL_SUFFIX_CORE = "/metadata/core-properties"
    private const val REL_SUFFIX_APP = "/extended-properties"
    private const val REL_SUFFIX_CUSTOM = "/custom-properties"

    const val NS_CORE = "http://schemas.openxmlformats.org/package/2006/metadata/core-properties"
    private const val NS_APP = "http://schemas.openxmlformats.org/officeDocument/2006/extended-properties"
    private const val NS_APP_STRICT = "http://purl.oclc.org/ooxml/officeDocument/extendedProperties"
    private const val NS_CUSTOM = "http://schemas.openxmlformats.org/officeDocument/2006/custom-properties"
    private const val NS_CUSTOM_STRICT = "http://purl.oclc.org/ooxml/officeDocument/customProperties"
    private const val NS_VT = "http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes"
    private const val NS_VT_STRICT = "http://purl.oclc.org/ooxml/officeDocument/docPropsVTypes"

    private const val XML_DECL = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""

    private val EMPTY_CORE = (XML_DECL + "\n" +
        """<cp:coreProperties xmlns:cp="$NS_CORE" """ +
        """xmlns:dc="http://purl.org/dc/elements/1.1/" """ +
        """xmlns:dcterms="http://purl.org/dc/terms/" """ +
        """xmlns:dcmitype="http://purl.org/dc/dcmitype/" """ +
        """xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"/>""").toByteArray(Charsets.UTF_8)

    private fun emptyProperties(ns: String, vt: String) =
        (XML_DECL + "\n" + """<Properties xmlns="$ns" xmlns:vt="$vt"/>""").toByteArray(Charsets.UTF_8)

    /** DOS epoch, so entry timestamps do not reveal when the copy was made. */
    private val ZIP_ENTRY_TIME = GregorianCalendar(1980, 0, 1).timeInMillis

    private enum class Kind(val label: String) {
        CORE("Document properties (author, title, dates)"),
        APP("Application properties (company, template)"),
        CUSTOM("Custom properties"),
    }

    /** Writes a cleaned copy of [source] to [target]. Throws on any failure. */
    fun strip(source: File, target: File): List<String> {
        val tmp = File(target.parentFile, ".tmp_${target.name}")
        try {
            val stripped = linkedSetOf<String>()
            ZipFile(source).use { zin ->
                val parts = locatePropertyParts(zin)
                ZipOutputStream(BufferedOutputStream(tmp.outputStream())).use { zout ->
                    for (entry in zin.entries()) {
                        val out = ZipEntry(entry.name).apply { time = ZIP_ENTRY_TIME }
                        zout.putNextEntry(out)
                        val kind = parts[entry.name]
                        if (kind == null || entry.isDirectory) {
                            zin.getInputStream(entry).use { it.copyTo(zout) }
                        } else {
                            val original = zin.getInputStream(entry).use { it.readBytes() }
                            zout.write(replacementFor(kind, original))
                            stripped += kind.label
                        }
                        zout.closeEntry()
                    }
                }
            }
            verify(tmp)
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            return stripped.toList()
        } finally {
            tmp.delete()
        }
    }

    /**
     * Maps entry names to the property part they hold. Uses the package
     * relationships (`_rels/.rels`) and falls back to the conventional paths.
     */
    private fun locatePropertyParts(zip: ZipFile): Map<String, Kind> {
        val parts = mutableMapOf(
            "docProps/core.xml" to Kind.CORE,
            "docProps/app.xml" to Kind.APP,
            "docProps/custom.xml" to Kind.CUSTOM,
        )
        val rels = zip.getEntry("_rels/.rels")?.let { e ->
            zip.getInputStream(e).use { it.readBytes() }
        } ?: return parts.filterKeys { zip.getEntry(it) != null }

        val doc = parseXml(rels)
        val nodes = doc.getElementsByTagNameNS("*", "Relationship")
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as org.w3c.dom.Element
            if (el.getAttribute("TargetMode").equals("External", ignoreCase = true)) continue
            val type = el.getAttribute("Type")
            val kind = when {
                type.endsWith(REL_SUFFIX_CORE) -> Kind.CORE
                type.endsWith(REL_SUFFIX_APP) -> Kind.APP
                type.endsWith(REL_SUFFIX_CUSTOM) -> Kind.CUSTOM
                else -> null
            } ?: continue
            parts[el.getAttribute("Target").removePrefix("/")] = kind
        }
        return parts.filterKeys { zip.getEntry(it) != null }
    }

    private fun replacementFor(kind: Kind, original: ByteArray): ByteArray {
        // Strict OOXML uses different namespaces for app/custom properties;
        // keep whichever flavour the package already uses.
        val strict = String(original, Charsets.UTF_8).contains("purl.oclc.org/ooxml")
        val vt = if (strict) NS_VT_STRICT else NS_VT
        return when (kind) {
            Kind.CORE -> EMPTY_CORE
            Kind.APP -> emptyProperties(if (strict) NS_APP_STRICT else NS_APP, vt)
            Kind.CUSTOM -> emptyProperties(if (strict) NS_CUSTOM_STRICT else NS_CUSTOM, vt)
        }
    }

    /** Re-opens the written package and checks every property part is empty. */
    private fun verify(file: File) {
        ZipFile(file).use { zip ->
            for ((name, _) in locatePropertyParts(zip)) {
                val bytes = zip.getInputStream(zip.getEntry(name)).use { it.readBytes() }
                val root = parseXml(bytes).documentElement
                if (root.hasChildNodes()) throw IOException("Failed to clear $name")
            }
        }
    }

    private fun parseXml(bytes: ByteArray): org.w3c.dom.Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            // Untrusted input: no DTDs, no external entities.
            setFeatureSafely("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeatureSafely("http://xml.org/sax/features/external-general-entities", false)
            setFeatureSafely("http://xml.org/sax/features/external-parameter-entities", false)
            isExpandEntityReferences = false
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    private fun DocumentBuilderFactory.setFeatureSafely(name: String, value: Boolean) {
        try {
            setFeature(name, value)
        } catch (_: Exception) {
            // Not every parser implementation knows every feature.
        }
    }
}
