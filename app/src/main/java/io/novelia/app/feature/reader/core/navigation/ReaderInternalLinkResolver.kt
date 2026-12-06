// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.feature.reader.core.navigation

import io.novelia.app.data.entities.BookChapter
import java.net.URLDecoder

/** Resolves local-book chapter links without depending on the renderer. */
object ReaderInternalLinkResolver {
    enum class LinkKind { INTERNAL, EXTERNAL, UNSUPPORTED }

    private val schemeRegex = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

    fun classify(link: String): LinkKind {
        val value = link.trim()
        if (value.isEmpty() || value.any { it.code < 0x20 }) return LinkKind.UNSUPPORTED
        if (value.startsWith("//")) return LinkKind.EXTERNAL
        val scheme = schemeRegex.find(value)?.value?.dropLast(1)?.lowercase()
            ?: return LinkKind.INTERNAL
        return when (scheme) {
            "http", "https", "mailto", "tel" -> LinkKind.EXTERNAL
            "filepos", "kindle" -> LinkKind.INTERNAL
            else -> LinkKind.UNSUPPORTED
        }
    }

    fun resolve(
        rawLink: String,
        chapters: List<BookChapter>,
        currentChapterIndex: Int,
    ): Pair<Int, Int>? {
        if (classify(rawLink) != LinkKind.INTERNAL || chapters.isEmpty()) return null
        val decoded = decode(rawLink.removePrefix("/").removePrefix("./"))
        val current = chapters.firstOrNull { it.index == currentChapterIndex }
        val resolved = if (decoded.startsWith("#")) {
            "${canonical(current?.url.orEmpty()).substringBefore('#')}$decoded"
        } else {
            decoded
        }
        val linkBase = resolved.substringBefore('#')
        val fragment = resolved.substringAfter('#', "")
        val candidates = chapters.filterNot(BookChapter::isVolume)

        fun matches(candidate: BookChapter): Boolean {
            val url = canonical(candidate.url)
            return url.equals(resolved, ignoreCase = true) ||
                url.substringBefore('#').equals(linkBase, ignoreCase = true) ||
                url.substringBefore('#').endsWith("/$linkBase", ignoreCase = true)
        }

        val matching = candidates.filter(::matches)
        if (matching.isEmpty()) return null
        if (fragment.isNotBlank()) {
            matching.firstOrNull {
                it.startFragmentId.equals(fragment, ignoreCase = true) ||
                    canonical(it.url).substringAfter('#', "").equals(fragment, ignoreCase = true)
            }?.let { return it.index to 0 }
            matching.firstOrNull { it.index == currentChapterIndex }?.let { return it.index to 0 }
        }
        val exact = matching.filter { canonical(it.url).equals(resolved, ignoreCase = true) }
            .ifEmpty { matching }
        return exact.singleOrNull()?.index?.let { it to 0 }
            ?: matching.firstOrNull { it.index == currentChapterIndex }?.index?.let { it to 0 }
            ?: exact.firstOrNull()?.index?.let { it to 0 }
    }

    private fun canonical(url: String): String =
        decode(url.substringBefore(",{").removePrefix("/").removePrefix("./"))

    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value, Charsets.UTF_8.name()) }.getOrDefault(value)
}