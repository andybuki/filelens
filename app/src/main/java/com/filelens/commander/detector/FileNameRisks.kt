package com.filelens.commander.detector

import com.filelens.commander.domain.model.FileCategory
import com.filelens.commander.domain.model.RiskItem
import com.filelens.commander.domain.model.Risks

/**
 * Risks that come from comparing a file's name with what its bytes really are:
 * a type mismatch (dangerous when the content is an app or program), a double
 * extension such as bill.pdf.apk, and invisible right-to-left characters that
 * make "gpj.apk" display as "kpa.jpg".
 */
object FileNameRisks {

    /** Unicode bidi embedding/override (U+202A to U+202E) and isolate (U+2066 to U+2069) controls. */
    private fun isBidiControl(c: Char): Boolean =
        c.code in 0x202A..0x202E || c.code in 0x2066..0x2069

    private val PROGRAM_CATEGORIES = setOf(FileCategory.APK, FileCategory.EXECUTABLE)

    private val PROGRAM_EXTENSIONS = setOf(
        "apk", "apks", "xapk", "apkm", "exe", "scr", "com", "msi", "bat", "cmd", "vbs", "js", "jar", "ps1"
    )

    /** Extensions a scam pretends to be, used to spot the inner half of a double extension. */
    private val HARMLESS_LOOKING = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "heic", "bmp",
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "rtf", "csv",
        "mp3", "mp4", "m4a", "mov", "avi", "wav", "opus", "zip", "rar", "html", "htm"
    )

    fun check(fileName: String, detection: DetectionResult): List<RiskItem> = buildList {
        val clean = fileName.filterNot(::isBidiControl)
        if (clean != fileName) add(Risks.hiddenNameCharacters())

        val isProgram = detection.category in PROGRAM_CATEGORIES
        if (detection.extensionMismatch) {
            add(
                if (isProgram) Risks.disguisedExecutable(detection.declaredExtension, detection.detectedType)
                else Risks.extensionMismatch(detection.declaredExtension, detection.detectedType)
            )
        }

        val parts = clean.lowercase().split('.')
        if (parts.size > 2) {
            val ext = parts.last()
            val inner = parts[parts.size - 2]
            if ((isProgram || ext in PROGRAM_EXTENSIONS) && inner in HARMLESS_LOOKING && inner != ext) {
                add(Risks.doubleExtension(inner, ext))
            }
        }
    }
}
