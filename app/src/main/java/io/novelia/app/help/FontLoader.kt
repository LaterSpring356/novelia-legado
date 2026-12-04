package io.novelia.app.help

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import io.novelia.app.utils.FileDoc
import io.novelia.app.utils.isContentScheme
import io.novelia.app.utils.listFileDocs
import java.io.File

fun loadFontFiles(context: Context, folderUri: Uri?): List<FileDoc> {
    val fontRegex = Regex("(?i).*\\.[ot]tf")
    if (folderUri != null) {
        try {
            if (folderUri.isContentScheme()) {
                val documentFile = DocumentFile.fromTreeUri(context, folderUri)
                return documentFile?.listFileDocs { it.name.matches(fontRegex) } ?: emptyList()
            } else {
                val path = folderUri.path ?: folderUri.toString()
                val file = File(path)
                if (file.exists()) {
                    return file.listFileDocs { it.name.matches(fontRegex) }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    val fontPath = "${context.getExternalFilesDir(null)?.absolutePath}/font"
    return File(fontPath).listFileDocs { it.name.matches(fontRegex) }
}

