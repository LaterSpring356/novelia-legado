// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository

import java.io.File

/**
 * 孤立章节缓存导出工具（上游 47f7082849 行为移植）：
 * 将选中的孤立 `.nb` 章节缓存按序号/名称整理导出为可读 TXT 文件，
 * 过滤非法文件名并保留原始章节分段。
 */
object OrphanCacheTxtExporter {

    private val illegalFileChars = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]+")

    fun sanitizeExportFileName(bookName: String): String {
        val cleaned = bookName.trim().replace(illegalFileChars, "_").trim('.', '_')
        val base = cleaned.ifBlank { "orphan_recovered" }
        return "${base}_recovered.txt"
    }

    fun exportFilesToTxt(
        bookName: String,
        chapterFiles: List<File>,
        outputFile: File,
    ): Int {
        val readable = chapterFiles
            .filter { it.isFile && it.name.endsWith(".nb") }
            .sortedBy { it.name }
        if (readable.isEmpty()) return 0
        outputFile.parentFile?.mkdirs()
        outputFile.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.appendLine(bookName.ifBlank { "Recovered Book" })
            writer.appendLine()
            readable.forEachIndexed { index, file ->
                val text = file.readText(Charsets.UTF_8).trim()
                if (text.isNotEmpty()) {
                    writer.appendLine("### ${index + 1}. ${file.nameWithoutExtension}")
                    writer.appendLine()
                    writer.appendLine(text)
                    writer.appendLine()
                }
            }
        }
        return readable.size
    }
}
