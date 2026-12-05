// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.model.localBook

import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import io.novelia.app.ui.main.bookshelf.BookShelfItem
import splitties.init.appCtx
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** Measures local book files and keeps the process-local sort metric. */
object LocalBookFileSize {
    private const val UNKNOWN = -1L
    private val cache = ConcurrentHashMap<String, Long>()

    fun sizeOf(item: BookShelfItem): Long? {
        if (!item.isLocal) return null
        item.localFileSize?.let { return it.takeIf { size -> size >= 0 } }
        val cached = cache[item.bookUrl] ?: cache.computeIfAbsent(item.bookUrl) {
            measure(item.bookUrl)
        }
        return cached.takeIf { it >= 0 }
    }

    fun invalidate(bookUrl: String? = null) {
        if (bookUrl == null) cache.clear() else cache.remove(bookUrl)
    }

    private fun measure(rawBookUrl: String): Long {
        val raw = rawBookUrl.substringBefore(",{")
        val uri = runCatching { raw.toUri() }.getOrNull() ?: return UNKNOWN
        return runCatching {
            when {
                uri.scheme.equals("content", ignoreCase = true) -> {
                    DocumentFile.fromSingleUri(appCtx, uri)?.length() ?: 0L
                }
                uri.scheme.equals("file", ignoreCase = true) -> {
                    uri.path?.let(::File)?.takeIf(File::exists)?.length() ?: 0L
                }
                uri.scheme.isNullOrBlank() -> {
                    File(raw.substringBefore('#')).takeIf(File::exists)?.length() ?: 0L
                }
                else -> 0L
            }
        }.getOrDefault(UNKNOWN)
    }
}