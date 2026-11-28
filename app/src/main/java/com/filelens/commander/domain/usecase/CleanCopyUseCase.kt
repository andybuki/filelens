package com.filelens.commander.domain.usecase

import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Creates a copy of a file with identifying metadata removed, for Safe Share.
 *
 * Contract: [CleanResult.Success] is only returned when the copy was actually
 * cleaned (or the format has nothing we know how to clean). Any failure while
 * cleaning returns [CleanResult.Error] and deletes the partially written copy,
 * so the caller never shares an uncleaned file believing it is clean.
 */
@Singleton
class CleanCopyUseCase @Inject constructor() {

    suspend fun createCleanedCopy(sourcePath: String, targetDir: String): CleanResult = withContext(Dispatchers.IO) {
        val source = File(sourcePath)
        val ext = source.extension.lowercase()
        val target = File(targetDir, "${source.nameWithoutExtension}_clean.${source.extension}")
        try {
            val stripped = when (ext) {
                in EXIF_WRITABLE_EXTENSIONS -> {
                    source.copyTo(target, overwrite = true)
                    stripExif(target)
                }
                // ExifInterface can read but not rewrite TIFF; refuse rather
                // than hand back an untouched copy labelled "cleaned".
                "tiff", "tif" -> throw IOException("Removing metadata from TIFF images is not supported yet")
                in OoxmlMetadataStripper.EXTENSIONS -> OoxmlMetadataStripper.strip(source, target)
                in PdfMetadataStripper.EXTENSIONS -> PdfMetadataStripper.strip(source, target)
                else -> {
                    source.copyTo(target, overwrite = true)
                    emptyList()
                }
            }
            CleanResult.Success(target.absolutePath, stripped)
        } catch (e: Exception) {
            target.delete()
            CleanResult.Error(e.message ?: "Failed to create cleaned copy")
        }
    }

    /**
     * Removes only location data in place, leaving camera, date and
     * orientation intact. Returns true if any location data was found.
     */
    fun stripLocation(file: File): Boolean {
        val exif = ExifInterface(file.absolutePath)
        var found = false
        for (tag in GPS_TAGS) {
            if (exif.getAttribute(tag) != null) {
                exif.setAttribute(tag, null)
                found = true
            }
        }
        // XMP can carry its own copy of the coordinates.
        val xmp = exif.getAttribute(ExifInterface.TAG_XMP)
        if (xmp != null && xmp.contains("GPS", ignoreCase = true)) {
            exif.setAttribute(ExifInterface.TAG_XMP, null)
            found = true
        }
        if (found) exif.saveAttributes()
        return found
    }

    /** Throws if the EXIF block cannot be rewritten. */
    private fun stripExif(file: File): List<String> {
        val exif = ExifInterface(file.absolutePath)
        val stripped = linkedSetOf<String>()
        for (tag in GPS_TAGS) {
            if (exif.getAttribute(tag) != null) {
                exif.setAttribute(tag, null)
                stripped += "GPS data"
            }
        }
        for (tag in PERSONAL_EXIF_TAGS) {
            if (exif.getAttribute(tag) != null) {
                exif.setAttribute(tag, null)
                stripped += tag
            }
        }
        exif.saveAttributes()
        return stripped.toList()
    }

    companion object {
        /** Formats whose EXIF block ExifInterface can rewrite in place. */
        val EXIF_WRITABLE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")

        /** Every extension [createCleanedCopy] actually removes metadata from. */
        val CLEANABLE_EXTENSIONS: Set<String> =
            EXIF_WRITABLE_EXTENSIONS + OoxmlMetadataStripper.EXTENSIONS + PdfMetadataStripper.EXTENSIONS

        private val PERSONAL_EXIF_TAGS = listOf(
            ExifInterface.TAG_ARTIST, ExifInterface.TAG_COPYRIGHT,
            ExifInterface.TAG_SOFTWARE, ExifInterface.TAG_CAMERA_OWNER_NAME,
            ExifInterface.TAG_BODY_SERIAL_NUMBER, ExifInterface.TAG_LENS_SERIAL_NUMBER
        )

        val GPS_TAGS = listOf(
            ExifInterface.TAG_GPS_VERSION_ID,
            ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF,
            ExifInterface.TAG_GPS_LONGITUDE, ExifInterface.TAG_GPS_LONGITUDE_REF,
            ExifInterface.TAG_GPS_ALTITUDE, ExifInterface.TAG_GPS_ALTITUDE_REF,
            ExifInterface.TAG_GPS_TIMESTAMP, ExifInterface.TAG_GPS_DATESTAMP,
            ExifInterface.TAG_GPS_SATELLITES, ExifInterface.TAG_GPS_STATUS,
            ExifInterface.TAG_GPS_MEASURE_MODE, ExifInterface.TAG_GPS_DOP,
            ExifInterface.TAG_GPS_SPEED, ExifInterface.TAG_GPS_SPEED_REF,
            ExifInterface.TAG_GPS_TRACK, ExifInterface.TAG_GPS_TRACK_REF,
            ExifInterface.TAG_GPS_IMG_DIRECTION, ExifInterface.TAG_GPS_IMG_DIRECTION_REF,
            ExifInterface.TAG_GPS_MAP_DATUM,
            ExifInterface.TAG_GPS_DEST_LATITUDE, ExifInterface.TAG_GPS_DEST_LATITUDE_REF,
            ExifInterface.TAG_GPS_DEST_LONGITUDE, ExifInterface.TAG_GPS_DEST_LONGITUDE_REF,
            ExifInterface.TAG_GPS_DEST_BEARING, ExifInterface.TAG_GPS_DEST_BEARING_REF,
            ExifInterface.TAG_GPS_DEST_DISTANCE, ExifInterface.TAG_GPS_DEST_DISTANCE_REF,
            ExifInterface.TAG_GPS_PROCESSING_METHOD, ExifInterface.TAG_GPS_AREA_INFORMATION,
            ExifInterface.TAG_GPS_DIFFERENTIAL, ExifInterface.TAG_GPS_H_POSITIONING_ERROR
        )
    }

    sealed class CleanResult {
        data class Success(val cleanPath: String, val strippedFields: List<String>) : CleanResult()
        data class Error(val message: String) : CleanResult()
    }
}
