package io.novelia.app.ui.main.novelia.forum.markdown

import android.net.Uri
import io.novelia.app.R
import splitties.init.appCtx

/**
 * Novelia (auto-novel) markdown extensions used on the website:
 * - Inline spoiler: `!!剧透!!` ([@mdit/plugin-spoiler](https://mdit-plugins.github.io/zh/spoiler.html))
 * - Collapsible block: `::: details 标题` … `:::` ([@mdit/plugin-container](https://mdit-plugins.github.io/zh/container.html))
 * - Star rating: `::: star 4` / `::: star 4.5` (optional closing `:::`;
 *   website toolbar inserts a single line — see MarkdownView.vue `container` name `star`)
 */
internal const val NOVELIA_SPOILER_SCHEME = "novelia-spoiler:"

sealed interface NoveliaMarkdownSegment {
    data class Body(val markdown: String) : NoveliaMarkdownSegment
    data class Details(val title: String, val body: String) : NoveliaMarkdownSegment
    data class Star(val value: Float) : NoveliaMarkdownSegment
}

private val whitespaceHtmlEntityRegex = Regex(
    """&(?:nbsp|#0*160|#x0*a0);""",
    RegexOption.IGNORE_CASE,
)

/** Markdown-it decodes HTML whitespace entities; intellij-markdown would show them literally. */
internal fun normalizeForumMarkdownWhitespaceEntities(markdown: String): String =
    if (markdown.indexOf('&') < 0) markdown else whitespaceHtmlEntityRegex.replace(markdown, " ")

private val markdownBlockPrefixRegex = Regex(
    """(?m)^ {0,3}(?:[-+]\s|\d+\.\s|>|#{1,6}\s|```|:::)""",
)

/**
 * Conservative fast path for ordinary forum comment text. Any construct that could
 * change rendering or interaction stays on the full Markdown parser.
 */
internal fun isNoveliaPlainTextMarkdown(markdown: String): Boolean {
    if (markdown.isBlank()) return true
    if (markdown.contains("http://", ignoreCase = true) ||
        markdown.contains("https://", ignoreCase = true) ||
        markdown.contains("www.", ignoreCase = true) ||
        markdown.contains("!!") ||
        markdown.contains(":::") ||
        markdown.contains("](")
    ) {
        return false
    }
    if (markdown.any { it in charArrayOf('[', ']', '*', '_', '`', '#', '|', '~', '!', '\\', '<', '>') }) {
        return false
    }
    return !markdownBlockPrefixRegex.containsMatchIn(markdown)
}

private val inlineSpoilerRegex = Regex("""!!(.+?)!!""")
private val detailsOpenRegex = Regex("""^:::\s*details(?:[ \t]+(.*))?$""", RegexOption.IGNORE_CASE)
private val starOpenRegex = Regex("""^:::\s*star(?:[ \t]+(.*))?$""", RegexOption.IGNORE_CASE)

fun splitNoveliaDetailsBlocks(markdown: String): List<NoveliaMarkdownSegment> =
    splitNoveliaMarkdownSegments(markdown)

fun splitNoveliaMarkdownSegments(markdown: String): List<NoveliaMarkdownSegment> {
    val normalizedMarkdown = normalizeForumMarkdownWhitespaceEntities(markdown)
    if (normalizedMarkdown.isBlank()) {
        return listOf(NoveliaMarkdownSegment.Body(normalizedMarkdown))
    }
    val lines = normalizedMarkdown.replace("\r\n", "\n").split('\n')
    val segments = ArrayList<NoveliaMarkdownSegment>()
    val bodyBuffer = StringBuilder()

    fun flushBody() {
        val body = bodyBuffer.toString().trimEnd()
        bodyBuffer.clear()
        if (body.isNotBlank()) {
            segments += NoveliaMarkdownSegment.Body(body)
        }
    }

    var index = 0
    while (index < lines.size) {
        val line = lines[index].trimEnd()
        val starOpen = starOpenRegex.matchEntire(line)
        if (starOpen != null) {
            flushBody()
            val raw = starOpen.groupValues.getOrNull(1)?.trim().orEmpty()
            val value = raw.toFloatOrNull()?.coerceIn(0f, 5f) ?: 0f
            index++
            val inner = StringBuilder()
            while (index < lines.size && lines[index].trim() != ":::") {
                if (inner.isNotEmpty()) inner.append('\n')
                inner.append(lines[index])
                index++
            }
            if (index < lines.size && lines[index].trim() == ":::") {
                index++
            }
            segments += NoveliaMarkdownSegment.Star(value)
            val innerText = inner.toString().trimEnd()
            if (innerText.isNotBlank()) {
                // Unclosed star (website toolbar style) swallows following lines until EOF
                // or closing :::; re-split so nested details/stars still work.
                segments += splitNoveliaMarkdownSegments(innerText)
            }
            continue
        }

        val detailsOpen = detailsOpenRegex.matchEntire(line)
        if (detailsOpen == null) {
            if (bodyBuffer.isNotEmpty()) bodyBuffer.append('\n')
            bodyBuffer.append(lines[index])
            index++
            continue
        }
        flushBody()
        // 标题缺省时才取资源（惰性）：没给标题的 `::: details` 才会走到这里。
        val title = detailsOpen.groupValues.getOrNull(1)?.trim().orEmpty()
            .ifBlank { appCtx.getString(R.string.forum_markdown_click_to_expand) }
        index++
        val detailBody = StringBuilder()
        while (index < lines.size && lines[index].trim() != ":::") {
            if (detailBody.isNotEmpty()) detailBody.append('\n')
            detailBody.append(lines[index])
            index++
        }
        if (index < lines.size && lines[index].trim() == ":::") {
            index++
        }
        segments += NoveliaMarkdownSegment.Details(
            title = title,
            body = detailBody.toString().trimEnd(),
        )
    }
    flushBody()
    return segments.ifEmpty { listOf(NoveliaMarkdownSegment.Body(normalizedMarkdown)) }
}

/**
 * Rewrites `!!text!!` into markdown links that [MarkdownBlock] can render as spoilers.
 */
fun rewriteInlineSpoilers(markdown: String): String {
    if (!markdown.contains("!!")) return markdown
    return inlineSpoilerRegex.replace(markdown) { match ->
        val text = match.groupValues[1]
        if (text.isBlank()) return@replace match.value
        val encoded = Uri.encode(text)
        val safeLabel = text
            .replace("\\", "\\\\")
            .replace("[", "\\[")
            .replace("]", "\\]")
        "[$safeLabel]($NOVELIA_SPOILER_SCHEME$encoded)"
    }
}

fun isNoveliaSpoilerUrl(url: String): Boolean =
    url.startsWith(NOVELIA_SPOILER_SCHEME)

fun decodeNoveliaSpoilerUrl(url: String): String {
    if (!isNoveliaSpoilerUrl(url)) return ""
    return Uri.decode(url.removePrefix(NOVELIA_SPOILER_SCHEME))
}

