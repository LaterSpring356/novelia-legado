package io.novelia.app.help.book

import io.novelia.app.constant.AppPattern

/** Each part is a single directory name, including when metadata contains slashes or dots. */
internal fun bookExportFolderNames(author: String, title: String): Array<String> {
    fun safePart(value: String): String = value.trim()
        .replace(AppPattern.fileNameRegex2, "_")
        .replace(Regex("[\\x00-\\x1F]"), "_")
        .trimEnd('.', ' ')
        .ifBlank { "_" }
    return arrayOf(safePart(author), safePart(title))
}
