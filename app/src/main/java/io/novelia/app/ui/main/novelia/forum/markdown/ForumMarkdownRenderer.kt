package io.novelia.app.ui.main.novelia.forum.markdown

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StarHalf
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.text.LocalMarkdownSpoilerController
import io.novelia.app.ui.widget.components.text.MarkdownBlock
import io.novelia.app.ui.widget.components.text.MarkdownSpoilerController
import io.novelia.app.utils.isPublicHttpUrl
import io.novelia.app.utils.openUrl
import io.novelia.app.data.novelia.NoveliaLinkMetadataResolver
import io.novelia.app.domain.novelia.NoveliaLinkParser
import org.koin.compose.koinInject

private const val FORUM_SITE_ORIGIN = "https://forum.novelia.cc"
/** Matches website MarkdownView.vue NRate color. */
private val NoveliaStarColor = Color(0xFF4FB233)

/**
 * Forum article / comment markdown via shared [MarkdownBlock] (intellij-markdown GFM),
 * plus Novelia website extensions: `!!spoiler!!`, `::: details`, and `::: star`.
 */
@Composable
fun ForumMarkdownRenderer(
    markdown: String,
    modifier: Modifier = Modifier,
) {
    val segments = remember(markdown) { splitNoveliaMarkdownSegments(markdown) }
    val spoilerController = remember { MarkdownSpoilerController() }
    CompositionLocalProvider(LocalMarkdownSpoilerController provides spoilerController) {
        ForumMarkdownSegments(segments = segments, modifier = modifier)
    }
}

@Composable
fun ForumMarkdownSegments(
    segments: List<NoveliaMarkdownSegment>,
    modifier: Modifier = Modifier,
) {
    if (segments.isEmpty()) return
    val context = LocalContext.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        segments.forEach { segment ->
            when (segment) {
                is NoveliaMarkdownSegment.Body -> {
                    ResolvedMarkdownBody(
                        markdown = segment.markdown,
                        resolver = koinInject(),
                        onOpenUrl = { raw ->
                            val url = resolveForumMarkdownUrl(raw)
                            if (url.isNotBlank() && !isNoveliaSpoilerUrl(url)) {
                                context.openUrl(url)
                            }
                        },
                    )
                }
                is NoveliaMarkdownSegment.Details -> {
                    NoveliaDetailsBlock(
                        title = segment.title,
                        body = segment.body,
                        resolver = koinInject(),
                        onOpenUrl = { raw ->
                            val url = resolveForumMarkdownUrl(raw)
                            if (url.isNotBlank() && !isNoveliaSpoilerUrl(url)) {
                                context.openUrl(url)
                            }
                        },
                    )
                }
                is NoveliaMarkdownSegment.Star -> {
                    NoveliaStarRating(value = segment.value)
                }
            }
        }
    }
}

@Composable
internal fun NoveliaStarRating(
    value: Float,
    modifier: Modifier = Modifier,
) {
    val clamped = value.coerceIn(0f, 5f)
    Row(
        modifier = modifier.padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 1..5) {
            val icon = when {
                clamped >= index -> Icons.Filled.Star
                clamped >= index - 0.5f -> Icons.AutoMirrored.Filled.StarHalf
                else -> Icons.Outlined.Star
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (clamped >= index - 0.5f) {
                    NoveliaStarColor
                } else {
                    LegadoTheme.colorScheme.outlineVariant
                },
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun MarkdownBody(
    markdown: String,
    onOpenUrl: (String) -> Unit,
) {
    val rewritten = remember(markdown) {
        resolveForumMarkdownImages(rewriteInlineSpoilers(markdown))
    }
    if (rewritten.isBlank()) return
    MarkdownBlock(
        content = rewritten,
        style = LegadoTheme.typography.bodyLarge.copy(color = LegadoTheme.colorScheme.onSurface),
        onClickLink = onOpenUrl,
    )
}

internal fun resolveForumMarkdownImages(markdown: String): String {
    val unwrapped = unwrapForumImageLineBreaks(markdown)
    val imagePattern = Regex("""!\[([^]]*)]\(([^)]+)\)""")
    val standard = imagePattern.replace(unwrapped) { match ->
        val resolved = resolveForumMarkdownUrl(match.groupValues[2])
        if (resolved.isBlank()) match.value else "![${match.groupValues[1]}]($resolved)"
    }

    val aggressiveImagePattern = Regex(
        """!?((?:https?:)?//[^\s<>]+?\.(?:png|jpe?g|gif|webp|bmp|avif)(?:\?[^\s<>]*)?)""",
        RegexOption.IGNORE_CASE,
    )
    val rewritten = StringBuilder()
    var lastIndex = 0
    for (match in aggressiveImagePattern.findAll(standard)) {
        if (isInsideMarkdownDestination(standard, match.range.first)) continue
        rewritten.append(standard, lastIndex, match.range.first)
        val rawUrl = match.groupValues[1].trim()
        val resolvedUrl = parseAggressiveImageUrl(rawUrl)
        if (resolvedUrl.isNotBlank() && isPublicHttpUrl(resolvedUrl)) {
            rewritten.append("![]($resolvedUrl)")
        } else {
            rewritten.append(match.value)
        }
        lastIndex = match.range.last + 1
    }
    rewritten.append(standard, lastIndex, standard.length)
    return rewritten.toString()
}

private val wrappedImageUrlRegex = Regex(
    """!?(?:https?:)?//[^\s<>\n]+(?:\n[^\S\n]*/[^\s<>\n]+)+""",
    RegexOption.IGNORE_CASE,
)

internal fun unwrapForumImageLineBreaks(markdown: String): String {
    return wrappedImageUrlRegex.replace(markdown) { match ->
        val joined = match.value.replace(Regex("""\n[^\S\n]*"""), "")
        val url = joined.removePrefix("!")
        if (url.contains(Regex("""\.(?:png|jpe?g|gif|webp|bmp|avif)(?:\?|$|\s)""", RegexOption.IGNORE_CASE))) {
            joined
        } else {
            match.value
        }
    }
}

private fun isInsideMarkdownDestination(markdown: String, index: Int): Boolean {
    if (index <= 0) return false
    val open = markdown.lastIndexOf("](", startIndex = index - 1)
    if (open < 0) return false
    val close = markdown.indexOf(')', startIndex = open + 2)
    return close >= index
}

private fun parseAggressiveImageUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return when {
        trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed
        trimmed.startsWith("//") -> "https:$trimmed"
        trimmed.startsWith("/") -> "$FORUM_SITE_ORIGIN$trimmed"
        trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
        else -> trimmed
    }
}

@Composable
private fun ResolvedMarkdownBody(
    markdown: String,
    resolver: NoveliaLinkMetadataResolver,
    onOpenUrl: (String) -> Unit,
) {
    // 含可解析链接时先进入"解析中"态：半透明显示裸链接 + 底部细进度条，
    // 书名解析完成后淡入，避免裸链接→书名链接的瞬间跳变无法察觉
    val hasResolvableLinks = remember(markdown) { hasResolvableNoveliaLinks(markdown) }
    var resolved by remember(markdown) { mutableStateOf(if (hasResolvableLinks) null else markdown) }
    val resolving = resolved == null
    val bodyAlpha by animateFloatAsState(
        targetValue = if (resolving) 0.45f else 1f,
        animationSpec = tween(250),
        label = "linkResolveAlpha",
    )
    LaunchedEffect(markdown) {
        resolved = resolveNoveliaTitles(markdown, resolver)
    }
    Column {
        Box(modifier = Modifier.alpha(bodyAlpha)) {
            MarkdownBody(markdown = resolved ?: markdown, onOpenUrl = onOpenUrl)
        }
        AnimatedVisibility(visible = resolving) {
            Row(
                modifier = Modifier.padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                )
            }
        }
    }
}

private val resolvableLinkRegex = Regex(
    "https?://[^\\s<>]+|/(?:api/)?(?:p/[^\\s<>/]+|c/[^\\s<>/]+|forum/(?:article/)?[^\\s<>/]+|article/[^\\s<>/]+|novel/[^\\s<>/]+/[^\\s<>/]+|wenku/[^\\s<>/]+)",
    RegexOption.IGNORE_CASE,
)

internal fun hasResolvableNoveliaLinks(markdown: String): Boolean =
    resolvableLinkRegex.findAll(markdown).any { match ->
        val raw = match.value.trimEnd('.', ',', ')', ']', '、', '。')
        if (match.range.first > 1 &&
            markdown.substring(maxOf(0, match.range.first - 2), match.range.first) == "]("
        ) {
            false
        } else {
            NoveliaLinkParser.parse(raw) != null
        }
    }

@Composable
private fun NoveliaDetailsBlock(
    title: String,
    body: String,
    resolver: NoveliaLinkMetadataResolver,
    onOpenUrl: (String) -> Unit,
) {
    var expanded by rememberSaveable(title, body) { mutableStateOf(false) }
    val colors = LegadoTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceContainer)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppText(
                text = title,
                style = LegadoTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) {
                    stringResource(R.string.forum_collapse)
                } else {
                    stringResource(R.string.forum_expand)
                },
                tint = colors.onSurfaceVariant,
            )
        }
        if (expanded && body.isNotBlank()) {
            ResolvedMarkdownBody(markdown = body, resolver = resolver, onOpenUrl = onOpenUrl)
        }
    }
}

private suspend fun resolveNoveliaTitles(
    markdown: String,
    resolver: NoveliaLinkMetadataResolver,
): String {
    val matches = resolvableLinkRegex.findAll(markdown).toList()
    if (matches.isEmpty()) return markdown
    var result = markdown
    matches.asReversed().forEach { match ->
        val raw = match.value.trimEnd('.', ',', ')', ']', '、', '。')
        if (match.range.first > 1 && markdown.substring(maxOf(0, match.range.first - 2), match.range.first) == "](") {
            return@forEach
        }
        val link = NoveliaLinkParser.parse(raw) ?: return@forEach
        val title = resolver.title(link)?.takeIf { it.isNotBlank() } ?: return@forEach
        val label = title.replace('\n', ' ').replace("\\", "\\\\").replace("[", "\\[").replace("]", "\\]")
        val replacement = "[$label]($raw)" + match.value.removePrefix(raw)
        val isAutoLink = match.range.first > 0 &&
            match.range.last + 1 < markdown.length &&
            markdown[match.range.first - 1] == '<' && markdown[match.range.last + 1] == '>'
        val range = if (isAutoLink) match.range.first - 1..match.range.last + 1 else match.range
        result = result.replaceRange(range, replacement)
    }
    return result
}

internal fun resolveForumMarkdownUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.startsWith("#")) return ""
    if (isNoveliaSpoilerUrl(trimmed)) return trimmed
    return when {
        trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("mailto:", ignoreCase = true) ||
            trimmed.startsWith("tel:", ignoreCase = true) -> trimmed
        trimmed.startsWith("//") -> "https:$trimmed"
        trimmed.startsWith("/") -> "$FORUM_SITE_ORIGIN$trimmed"
        trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
        else -> trimmed
    }
}

