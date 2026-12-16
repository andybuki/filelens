package com.filelens.commander.ui.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import app.com.filelens.R
import java.io.File

/** Opens the system share sheet for local files, one or many. */
object ShareFiles {

    fun share(context: Context, paths: List<String>): Boolean {
        val files = paths.map(::File).filter { it.isFile }
        if (files.isEmpty()) return false
        val uris = files.map { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", it) }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
        intent.type = mimeTypeOf(files)
        // ClipData carries the read grant to every file, not only the first.
        intent.clipData = ClipData.newRawUri(null, uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return runCatching {
            context.startActivity(Intent.createChooser(intent, context.getString(R.string.action_share)))
        }.isSuccess
    }

    /** The shared type, or the shared family with any subtype (e.g. image), or any type. */
    internal fun commonMimeType(types: List<String>): String {
        val distinct = types.distinct()
        if (distinct.size == 1) return distinct[0]
        val families = distinct.map { it.substringBefore('/') }.distinct()
        return if (families.size == 1) "${families[0]}/*" else "*/*"
    }

    private fun mimeTypeOf(files: List<File>): String = commonMimeType(
        files.map {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(it.extension.lowercase()) ?: "application/octet-stream"
        }
    )
}
