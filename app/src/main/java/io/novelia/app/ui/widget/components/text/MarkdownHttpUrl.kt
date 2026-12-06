package io.novelia.app.ui.widget.components.text

import io.novelia.app.utils.isPublicHttpUrl

internal fun sanitizeMarkdownImageUrl(raw: String): String? {
    val dest = stripMarkdownDestination(raw)
    if (dest.isEmpty()) return null
    val resolved = when {
        dest.startsWith("https://", ignoreCase = true) ||
            dest.startsWith("http://", ignoreCase = true) -> dest
        dest.startsWith("//") -> "https:$dest"
        else -> dest
    }
    return resolved.takeIf(::isPublicHttpUrl)
}

internal fun stripMarkdownDestination(raw: String): String {
    val dest = raw.trim()
    if (dest.startsWith('<')) {
        val end = dest.indexOf('>')
        if (end > 0) return dest.substring(1, end).trim()
    }
    if (dest.startsWith('"') || dest.startsWith('\'')) return ""
    val firstSpace = dest.indexOfFirst { it.isWhitespace() }
    return if (firstSpace < 0) dest else dest.substring(0, firstSpace)
}
