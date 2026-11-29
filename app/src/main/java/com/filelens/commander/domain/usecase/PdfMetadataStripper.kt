package com.filelens.commander.domain.usecase

import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Removes document metadata from a PDF:
 *
 *  - the trailer `/Info` dictionary (Author, Title, Subject, Keywords,
 *    Creator, Producer, CreationDate, ModDate and any custom keys)
 *  - the catalog `/Metadata` XMP stream
 *  - per-page `/Metadata` streams and `/PieceInfo` (private app data, e.g.
 *    Illustrator/Acrobat editing state)
 *
 * The file is fully rewritten rather than incrementally updated: an
 * incremental update only appends, so the old Info dictionary (and every
 * earlier revision of it) would still be readable in the bytes. A full save
 * writes only objects reachable from the new trailer.
 *
 * Encrypted PDFs are refused: rewriting them would either drop the
 * encryption or require the owner password.
 */
internal object PdfMetadataStripper {

    val EXTENSIONS = setOf("pdf")

    private val INFO_LABELS = linkedMapOf(
        "Author" to "PDF Author",
        "Title" to "PDF Title",
        "Subject" to "PDF Subject",
        "Keywords" to "PDF Keywords",
        "Creator" to "PDF Creator",
        "Producer" to "PDF Producer",
        "CreationDate" to "PDF creation date",
        "ModDate" to "PDF modification date",
    )

    /** Writes a cleaned copy of [source] to [target]. Throws on any failure. */
    fun strip(source: File, target: File): List<String> {
        val tmp = File(target.parentFile, ".tmp_${target.name}")
        try {
            val stripped = linkedSetOf<String>()
            PDDocument.load(source).use { doc ->
                if (doc.isEncrypted) {
                    throw IOException("Encrypted PDFs can't be cleaned. Remove the password first.")
                }
                val trailer = doc.document.trailer
                trailer.getCOSDictionary(COSName.INFO)?.let { info ->
                    for (key in info.keySet()) {
                        stripped += INFO_LABELS[key.name] ?: "PDF custom property (${key.name})"
                    }
                    trailer.removeItem(COSName.INFO)
                }

                val catalog = doc.documentCatalog.cosObject
                if (catalog.removeIfPresent(COSName.METADATA)) stripped += "XMP metadata"
                if (catalog.removeIfPresent(COSName.PIECE_INFO)) stripped += "Application data (PieceInfo)"

                for (page in doc.pages) {
                    val dict = page.cosObject
                    if (dict.removeIfPresent(COSName.METADATA)) stripped += "Page XMP metadata"
                    if (dict.removeIfPresent(COSName.PIECE_INFO)) stripped += "Application data (PieceInfo)"
                }

                doc.save(tmp)
            }
            verify(tmp)
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            return stripped.toList()
        } finally {
            tmp.delete()
        }
    }

    private fun COSDictionary.removeIfPresent(key: COSName): Boolean {
        if (!containsKey(key)) return false
        removeItem(key)
        return true
    }

    /** Re-opens the written file and checks the metadata is really gone. */
    private fun verify(file: File) {
        PDDocument.load(file).use { doc ->
            val info = doc.document.trailer.getCOSDictionary(COSName.INFO)
            if (info != null && info.size() > 0) throw IOException("Failed to clear PDF Info dictionary")
            if (doc.documentCatalog.cosObject.containsKey(COSName.METADATA)) {
                throw IOException("Failed to clear PDF XMP metadata")
            }
        }
    }
}
