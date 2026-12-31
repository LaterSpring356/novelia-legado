package io.novelia.app.ui.widget.components.text

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.novelia.app.R
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.utils.openUrl
import coil.ImageLoader
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.LeafASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import org.intellij.markdown.parser.MarkdownParser
import org.koin.compose.koinInject
import splitties.systemservices.clipboardManager

/** Tracks revealed Novelia `!!spoiler!!` chips inside [MarkdownBlock]. */
class MarkdownSpoilerController {
    var revealedIds by mutableStateOf(emptySet<String>())
        private set

    fun isRevealed(id: String): Boolean = id in revealedIds

    fun toggle(id: String) {
        revealedIds = if (id in revealedIds) revealedIds - id else revealedIds + id
    }
}

val LocalMarkdownSpoilerController = staticCompositionLocalOf { MarkdownSpoilerController() }

val LocalMarkdownContentUpdateListener = staticCompositionLocalOf<(() -> Unit)?> { null }

private const val NOVELIA_SPOILER_SCHEME = "novelia-spoiler:"

// ---- Markdown parser (lazy singleton) ----

private val flavour by lazy {
    GFMFlavourDescriptor(makeHttpsAutoLinks = true, useSafeLinks = true)
}

private val parser by lazy {
    MarkdownParser(flavour)
}

private data class MarkdownParseResult(
    val content: String,
    val astTree: ASTNode,
)

private fun parseMarkdown(content: String): MarkdownParseResult {
    return MarkdownParseResult(content, parser.buildMarkdownTreeFromString(content))
}

// ---- Main composable ----

/**
 * Markdown renderer using JetBrains intellij-markdown AST parser.
 * Parses on a background thread to avoid blocking the UI during streaming.
 * Uses AppText for proper theme integration.
 */
@Composable
fun MarkdownBlock(
    content: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LegadoTheme.typography.bodyLarge,
    onClickLink: ((String) -> Unit)? = null,
) {
    var data by remember { mutableStateOf<MarkdownParseResult?>(null) }
    val context = LocalContext.current
    val latestOnClickLink by rememberUpdatedState(onClickLink)
    val contentUpdateListener = LocalMarkdownContentUpdateListener.current
    val currentContentUpdateListener by rememberUpdatedState(contentUpdateListener)

    LaunchedEffect(content) {
        val parsed = withContext(Dispatchers.Default) { parseMarkdown(content) }
        val changed = data?.content != parsed.content
        data = parsed
        if (changed) currentContentUpdateListener?.invoke()
    }

    ProvideTextStyle(style) {
        val parsed = data
        if (parsed == null) {
            AppText(
                text = content,
                modifier = modifier.padding(horizontal = 4.dp),
                style = style,
                overflow = TextOverflow.Visible,
            )
        } else {
            Column(modifier = modifier.padding(horizontal = 4.dp)) {
                parsed.astTree.children.fastForEach { child ->
                    MarkdownNode(
                        node = child,
                        content = parsed.content,
                        onClickLink = latestOnClickLink ?: { context.openUrl(it) },
                    )
                }
            }
        }
    }
}

// ---- AST node dispatcher ----

@Composable
private fun MarkdownNode(
    node: ASTNode,
    content: String,
    modifier: Modifier = Modifier,
    onClickLink: ((String) -> Unit)? = null,
    listLevel: Int = 0,
) {
    when (node.type) {
        MarkdownElementTypes.MARKDOWN_FILE -> {
            node.children.fastForEach { child ->
                MarkdownNode(node = child, content = content, modifier = modifier, onClickLink = onClickLink)
            }
        }

        MarkdownElementTypes.PARAGRAPH -> {
            MarkdownParagraph(node = node, content = content, modifier = modifier, onClickLink = onClickLink)
        }

        MarkdownElementTypes.ATX_1, MarkdownElementTypes.ATX_2, MarkdownElementTypes.ATX_3,
        MarkdownElementTypes.ATX_4, MarkdownElementTypes.ATX_5, MarkdownElementTypes.ATX_6 -> {
            MarkdownHeading(node = node, content = content, modifier = modifier, onClickLink = onClickLink)
        }

        MarkdownElementTypes.UNORDERED_LIST -> {
            MarkdownUnorderedList(node = node, content = content, modifier = modifier, onClickLink = onClickLink, level = listLevel)
        }

        MarkdownElementTypes.ORDERED_LIST -> {
            MarkdownOrderedList(node = node, content = content, modifier = modifier, onClickLink = onClickLink, level = listLevel)
        }

        GFMTokenTypes.CHECK_BOX -> {
            val isChecked = node.getTextInNode(content).trim() == "[x]"
            AppText(
                text = if (isChecked) "☑ " else "☐ ",
                color = LegadoTheme.colorScheme.primary,
            )
        }

        MarkdownElementTypes.BLOCK_QUOTE -> {
            MarkdownBlockquote(node = node, content = content, modifier = modifier, onClickLink = onClickLink)
        }

        MarkdownElementTypes.INLINE_LINK -> {
            MarkdownInlineLink(node = node, content = content, modifier = modifier, onClickLink = onClickLink)
        }

        MarkdownElementTypes.EMPH -> {
            ProvideTextStyle(TextStyle(fontStyle = FontStyle.Italic)) {
                node.children.fastForEach { child ->
                    MarkdownNode(node = child, content = content, modifier = modifier, onClickLink = onClickLink)
                }
            }
        }

        MarkdownElementTypes.STRONG -> {
            ProvideTextStyle(TextStyle(fontWeight = FontWeight.SemiBold)) {
                node.children.fastForEach { child ->
                    MarkdownNode(node = child, content = content, modifier = modifier, onClickLink = onClickLink)
                }
            }
        }

        GFMElementTypes.STRIKETHROUGH -> {
            AppText(
                text = node.getTextInNode(content),
                style = LocalTextStyle.current.copy(textDecoration = TextDecoration.LineThrough),
                modifier = modifier,
            )
        }

        GFMElementTypes.TABLE -> {
            MarkdownTable(node = node, content = content, modifier = modifier, onClickLink = onClickLink)
        }

        MarkdownTokenTypes.HORIZONTAL_RULE -> {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 16.dp),
                color = LegadoTheme.colorScheme.outlineVariant,
                thickness = 0.5.dp,
            )
        }

        MarkdownElementTypes.IMAGE -> {
            MarkdownImage(
                node = node,
                content = content,
                modifier = modifier,
                onClickLink = onClickLink,
            )
        }

        GFMElementTypes.INLINE_MATH -> {
            val formula = node.getTextInNode(content)
            AppText(
                text = formula,
                style = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 0.9.em),
                modifier = modifier.padding(horizontal = 1.dp),
            )
        }

        GFMElementTypes.BLOCK_MATH -> {
            val formula = node.getTextInNode(content)
            AppText(
                text = formula,
                style = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(LegadoTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    .padding(8.dp),
            )
        }

        MarkdownElementTypes.CODE_SPAN -> {
            val code = node.getTextInNode(content).trim('`')
            AppText(
                text = code,
                style = LocalTextStyle.current.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 0.9.em,
                ),
                color = LegadoTheme.colorScheme.primary,
            )
        }

        MarkdownElementTypes.CODE_FENCE -> {
            MarkdownCodeFence(node = node, content = content, modifier = modifier)
        }

        MarkdownElementTypes.CODE_BLOCK -> {
            val code = node.getTextInNode(content)
            MarkdownCodeBlock(code = code, language = null, modifier = modifier)
        }

        MarkdownTokenTypes.TEXT -> {
            AppText(text = node.getTextInNode(content), modifier = modifier)
        }

        else -> {
            node.children.fastForEach { child ->
                MarkdownNode(node = child, content = content, modifier = modifier, onClickLink = onClickLink)
            }
        }
    }
}

// ---- Block renderers ----

@Composable
private fun MarkdownParagraph(
    node: ASTNode,
    content: String,
    modifier: Modifier = Modifier,
    onClickLink: ((String) -> Unit)? = null,
) {
    val colorScheme = LegadoTheme.colorScheme
    val textStyle = LocalTextStyle.current
    val spoilerController = LocalMarkdownSpoilerController.current
    val revealedIds = spoilerController.revealedIds
    val currentOnClickLink by rememberUpdatedState(onClickLink)

    val bottomPad = if (node.nextSibling() != null) {
        Modifier.padding(bottom = with(LocalDensity.current) { LocalTextStyle.current.fontSize.toDp() })
    } else {
        Modifier
    }
    val segments = remember(content, node.startOffset, node.endOffset) {
        groupMarkdownParagraphChildren(node.children)
    }
    Column(modifier = modifier.then(bottomPad)) {
        segments.fastForEach { segment ->
            val segmentKey = when (segment) {
                is MarkdownParagraphSegment.Image ->
                    "img-${segment.node.startOffset}-${segment.node.endOffset}"
                is MarkdownParagraphSegment.Text ->
                    "txt-${segment.children.firstOrNull()?.startOffset}-${segment.children.lastOrNull()?.endOffset}"
            }
            key(segmentKey) {
                when (segment) {
                    is MarkdownParagraphSegment.Image -> {
                        MarkdownImage(
                            node = segment.node,
                            content = content,
                            onClickLink = onClickLink,
                        )
                    }
                    is MarkdownParagraphSegment.Text -> {
                        val annotatedString = remember(
                            content,
                            segment.children.firstOrNull()?.startOffset,
                            segment.children.lastOrNull()?.endOffset,
                            colorScheme,
                            revealedIds,
                        ) {
                            buildAnnotatedString {
                                segment.children.fastForEach { child ->
                                    appendMarkdownInline(
                                        node = child,
                                        content = content,
                                        colorScheme = colorScheme,
                                        spoilerController = spoilerController,
                                    )
                                }
                            }
                        }
                        if (annotatedString.isNotBlank()) {
                            val linkAnnotations = remember(annotatedString) {
                                annotatedString.getStringAnnotations(
                                    tag = MARKDOWN_LINK_TAG,
                                    start = 0,
                                    end = annotatedString.length,
                                )
                            }
                            var textLayoutResult by remember {
                                mutableStateOf<TextLayoutResult?>(null)
                            }
                            val linkModifier = if (linkAnnotations.isEmpty()) {
                                Modifier
                            } else {
                                Modifier.pointerInput(linkAnnotations) {
                                    detectTapGestures { position ->
                                        val layout = textLayoutResult
                                            ?: return@detectTapGestures
                                        val offset = layout
                                            .getOffsetForPosition(position)
                                            .coerceIn(0, annotatedString.length - 1)
                                        val link = linkAnnotations.firstOrNull {
                                            offset in it.start until it.end
                                        } ?: return@detectTapGestures
                                        if (link.item.startsWith(NOVELIA_SPOILER_SCHEME)) {
                                            spoilerController.toggle(link.item)
                                        } else {
                                            currentOnClickLink?.invoke(link.item)
                                        }
                                    }
                                }
                            }
                            AppText(
                                text = annotatedString,
                                modifier = linkModifier,
                                style = textStyle,
                                overflow = TextOverflow.Visible,
                                onTextLayout = { textLayoutResult = it },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownImage(
    node: ASTNode,
    content: String,
    modifier: Modifier = Modifier,
    onClickLink: ((String) -> Unit)? = null,
) {
    val altText = node.findChildOfTypeRecursive(MarkdownElementTypes.LINK_TEXT)
        ?.getTextInNode(content)
        ?.trim { it == '[' || it == ']' }
        .orEmpty()
    val imageUrl = sanitizeMarkdownImageUrl(
        node.findChildOfTypeRecursive(MarkdownElementTypes.LINK_DESTINATION)
            ?.getTextInNode(content)
            .orEmpty(),
    )
    if (imageUrl.isNullOrBlank()) return
    val openLink = onClickLink
    val imageLoader: ImageLoader = koinInject()
    SubcomposeAsyncImage(
        model = imageUrl,
        imageLoader = imageLoader,
        contentDescription = altText.ifBlank { null },
        contentScale = ContentScale.FillWidth,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 180.dp, max = 480.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = openLink != null) {
                openLink?.invoke(imageUrl)
            },
        loading = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .background(rememberMarkdownShimmerBrush()),
            )
        },
        error = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .background(LegadoTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                AppText(
                                text = altText.ifBlank { stringResource(R.string.ui_image_load_failed) },
                    style = LegadoTheme.typography.bodySmall,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
private fun rememberMarkdownShimmerBrush(): Brush {
    val infiniteTransition = rememberInfiniteTransition(label = "markdownImageShimmer")
    val offset by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "markdownImageShimmerOffset",
    )
    val colorScheme = LegadoTheme.colorScheme
    val colors = remember(colorScheme) {
        listOf(
            colorScheme.surfaceContainerHighest,
            colorScheme.surfaceContainerHigh,
            colorScheme.surfaceContainerHighest,
        )
    }
    return Brush.linearGradient(
        colors = colors,
        start = Offset(offset * 300f, 0f),
        end = Offset(offset * 300f + 300f, 0f),
    )
}

@Composable
private fun MarkdownHeading(
    node: ASTNode,
    content: String,
    modifier: Modifier = Modifier,
    onClickLink: ((String) -> Unit)? = null,
) {
    val level = when (node.type) {
        MarkdownElementTypes.ATX_1 -> 1
        MarkdownElementTypes.ATX_2 -> 2
        MarkdownElementTypes.ATX_3 -> 3
        MarkdownElementTypes.ATX_4 -> 4
        MarkdownElementTypes.ATX_5 -> 5
        else -> 6
    }
    val fontSize = when (level) {
        1 -> 24.sp; 2 -> 22.sp; 3 -> 20.sp; 4 -> 18.sp; 5 -> 16.sp; else -> 14.sp
    }
    val verticalPadding = when (level) {
        1 -> 16.dp; 2 -> 14.dp; 3 -> 12.dp; 4 -> 10.dp; 5 -> 8.dp; else -> 6.dp
    }
    val headingStyle = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = fontSize,
        lineHeight = fontSize * 1.25f,
    )

    ProvideTextStyle(headingStyle) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            node.children.fastForEach { child ->
                if (child.type == MarkdownTokenTypes.ATX_CONTENT) {
                    MarkdownParagraph(
                        node = child,
                        content = content,
                        modifier = modifier.padding(vertical = verticalPadding),
                        onClickLink = onClickLink,
                    )
                }
            }
        }
    }
}

@Composable
private fun MarkdownUnorderedList(
    node: ASTNode,
    content: String,
    modifier: Modifier = Modifier,
    onClickLink: ((String) -> Unit)? = null,
    level: Int = 0,
) {
    val bullet = when (level % 3) {
        0 -> "• "; 1 -> "◦ "; else -> "▪ "
    }
    Column(modifier = modifier.padding(start = (level * 8).dp)) {
        node.children.fastForEach { child ->
            if (child.type == MarkdownElementTypes.LIST_ITEM) {
                MarkdownListItem(
                    node = child,
                    content = content,
                    bulletText = bullet,
                    onClickLink = onClickLink,
                    level = level,
                )
            }
        }
    }
}

@Composable
private fun MarkdownOrderedList(
    node: ASTNode,
    content: String,
    modifier: Modifier = Modifier,
    onClickLink: ((String) -> Unit)? = null,
    level: Int = 0,
) {
    Column(modifier = modifier.padding(start = (level * 8).dp)) {
        var index = 1
        node.children.fastForEach { child ->
            if (child.type == MarkdownElementTypes.LIST_ITEM) {
                val numberText = child.findChildOfTypeRecursive(MarkdownTokenTypes.LIST_NUMBER)
                    ?.getTextInNode(content) ?: "$index. "
                MarkdownListItem(
                    node = child,
                    content = content,
                    bulletText = numberText,
                    onClickLink = onClickLink,
                    level = level,
                )
                index++
            }
        }
    }
}

@Composable
private fun MarkdownListItem(
    node: ASTNode,
    content: String,
    bulletText: String,
    onClickLink: ((String) -> Unit)? = null,
    level: Int,
) {
    Column {
        val (directContent, nestedLists) = separateContentAndLists(node)
        if (directContent.isNotEmpty()) {
            Row {
                AppText(
                    text = bulletText,
                    color = LegadoTheme.colorScheme.primary,
                    modifier = Modifier.alignByBaseline(),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    directContent.fastForEach { contentChild ->
                        MarkdownNode(
                            node = contentChild,
                            content = content,
                            onClickLink = onClickLink,
                            listLevel = level,
                        )
                    }
                }
            }
        }
        nestedLists.fastForEach { nestedList ->
            MarkdownNode(
                node = nestedList,
                content = content,
                onClickLink = onClickLink,
                listLevel = level + 1,
            )
        }
    }
}

private fun separateContentAndLists(listItemNode: ASTNode): Pair<List<ASTNode>, List<ASTNode>> {
    val directContent = mutableListOf<ASTNode>()
    val nestedLists = mutableListOf<ASTNode>()
    listItemNode.children.fastForEach { child ->
        when (child.type) {
            MarkdownElementTypes.UNORDERED_LIST, MarkdownElementTypes.ORDERED_LIST -> nestedLists.add(child)
            else -> directContent.add(child)
        }
    }
    return directContent to nestedLists
}

@Composable
private fun MarkdownBlockquote(
    node: ASTNode,
    content: String,
    modifier: Modifier = Modifier,
    onClickLink: ((String) -> Unit)? = null,
) {
    ProvideTextStyle(LocalTextStyle.current.copy(fontStyle = FontStyle.Italic)) {
        val borderColor = LegadoTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
        val bgColor = LegadoTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
        Column(
            modifier = Modifier
                .drawWithContent {
                    drawRect(color = bgColor, size = size)
                    drawContent()
                    drawRect(color = borderColor, size = Size(10f, size.height))
                }
                .padding(8.dp)
        ) {
            node.children.fastForEach { child ->
                MarkdownNode(node = child, content = content, onClickLink = onClickLink)
            }
        }
    }
}

@Composable
private fun MarkdownInlineLink(
    node: ASTNode,
    content: String,
    modifier: Modifier = Modifier,
    onClickLink: ((String) -> Unit)? = null,
) {
    val linkDest = node.findChildOfTypeRecursive(MarkdownElementTypes.LINK_DESTINATION)
        ?.getTextInNode(content)
        .orEmpty()
    val linkText = node.findChildOfTypeRecursive(MarkdownElementTypes.LINK_TEXT)
        ?.getTextInNode(content)
        ?.trim { it == '[' || it == ']' }
        ?.ifBlank { null }
        ?: linkDest
    if (linkDest.startsWith(NOVELIA_SPOILER_SCHEME)) {
        val spoilerController = LocalMarkdownSpoilerController.current
        val revealed = spoilerController.isRevealed(linkDest)
        val label = linkText.ifBlank {
            android.net.Uri.decode(linkDest.removePrefix(NOVELIA_SPOILER_SCHEME))
        }
        AppText(
            text = label,
            color = if (revealed) {
                LegadoTheme.colorScheme.onSurface
            } else {
                Color.Transparent
            },
            modifier = modifier
                .clip(RoundedCornerShape(4.dp))
                .background(
                    if (revealed) {
                        LegadoTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    } else {
                        LegadoTheme.colorScheme.onSurface
                    },
                )
                .clickable { spoilerController.toggle(linkDest) }
                .padding(horizontal = 4.dp, vertical = 1.dp),
        )
        return
    }
    AppText(
        text = linkText,
        color = LegadoTheme.colorScheme.primary,
        textDecoration = TextDecoration.Underline,
        modifier = modifier.clickable {
            if (linkDest.isNotBlank()) {
                onClickLink?.invoke(linkDest)
            }
        },
    )
}

@Composable
private fun MarkdownCodeFence(
    node: ASTNode,
    content: String,
    modifier: Modifier = Modifier,
) {
    val contentStartIndex = node.children.indexOfFirst { it.type == MarkdownTokenTypes.CODE_FENCE_CONTENT }
    if (contentStartIndex == -1) return
    val eolElement = node.children.subList(0, contentStartIndex).findLast { it.type == MarkdownTokenTypes.EOL } ?: return
    val codeContentStartOffset = eolElement.endOffset
    val codeContentEndOffset = node.children.findLast { it.type == MarkdownTokenTypes.CODE_FENCE_CONTENT }?.endOffset ?: return
    val code = content.substring(codeContentStartOffset, codeContentEndOffset).trimIndent()
    val language = node.findChildOfTypeRecursive(MarkdownTokenTypes.FENCE_LANG)?.getTextInNode(content)

    MarkdownCodeBlock(code = code, language = language, modifier = modifier)
}

@Composable
private fun MarkdownCodeBlock(
    code: String,
    language: String?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val collapsedLines = 10
    val codeLines = remember(code) { code.lines() }
    var isExpanded by remember(code) { mutableStateOf(codeLines.size <= collapsedLines) }
    val canCollapse = codeLines.size > collapsedLines

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(LegadoTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(
                BorderStroke(0.5.dp, LegadoTheme.colorScheme.outlineVariant),
                RoundedCornerShape(8.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LegadoTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!language.isNullOrBlank()) {
                Text(
                    text = language,
                    style = LegadoTheme.typography.labelSmall,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Icon(
                painter = painterResource(R.drawable.ic_copy),
                contentDescription = null,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable {
                        val clip = android.content.ClipData.newPlainText("code", code)
                        clipboardManager.setPrimaryClip(clip)
                    }
                    .padding(4.dp)
                    .size(16.dp),
                tint = LegadoTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            )
        }
        Row(
            modifier = Modifier.then(
                if (true) Modifier else Modifier.horizontalScroll(scrollState)
            )
        ) {
            val displayCode = if (isExpanded) code else codeLines.take(collapsedLines).joinToString("\n")
            AppText(
                text = displayCode,
                style = LegadoTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
        if (canCollapse) {
            Text(
                            text = if (isExpanded) {
                                stringResource(R.string.ui_markdown_collapse)
                            } else {
                                stringResource(R.string.ui_markdown_expand_lines, codeLines.size)
                            },
                style = LegadoTheme.typography.labelSmall,
                color = LegadoTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(vertical = 4.dp)
                    .padding(horizontal = 12.dp),
            )
        }
    }
}

@Composable
private fun MarkdownTable(
    node: ASTNode,
    content: String,
    modifier: Modifier = Modifier,
    onClickLink: ((String) -> Unit)? = null,
) {
    val headerNode = node.children.find { it.type == GFMElementTypes.HEADER }
    val rowNodes = node.children.filter { it.type == GFMElementTypes.ROW }
    val columnCount = headerNode?.children?.count { it.type == GFMTokenTypes.CELL } ?: 0
    if (columnCount == 0) return

    val headerCells = headerNode?.children
        ?.filter { it.type == GFMTokenTypes.CELL }
        ?.map { it.getTextInNode(content).trim() } ?: emptyList()

    val rows = rowNodes.map { rowNode ->
        rowNode.children.filter { it.type == GFMTokenTypes.CELL }.map { it.getTextInNode(content).trim() }
    }

    val naturalColumnWidths = remember(columnCount, headerCells, rows) {
        val allRows = buildList {
            add(headerCells)
            addAll(rows)
        }
        List(columnCount) { column ->
            val visualCharacters = allRows.maxOfOrNull { row ->
                markdownTableCellVisualCharacters(row.getOrElse(column) { "" })
            } ?: 0f
            (72f + visualCharacters * 11f).coerceIn(96f, 360f).dp
        }
    }
    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(BorderStroke(0.5.dp, LegadoTheme.colorScheme.outlineVariant), RoundedCornerShape(8.dp)),
    ) {
        val naturalTableWidth = naturalColumnWidths.fold(0.dp) { width, column -> width + column }
        val extraPerColumn = if (maxWidth > naturalTableWidth) {
            (maxWidth - naturalTableWidth) / columnCount
        } else {
            0.dp
        }
        val columnWidths = naturalColumnWidths.map { it + extraPerColumn }
        val tableWidth = columnWidths.fold(0.dp) { width, column -> width + column }

        Column(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .width(tableWidth)
                .testTag("markdown-table-scroll"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LegadoTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    .padding(vertical = 6.dp),
            ) {
                headerCells.forEachIndexed { index, cell ->
                    AppText(
                        text = cell,
                        style = LegadoTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .width(columnWidths[index])
                            .padding(horizontal = 8.dp),
                        overflow = TextOverflow.Visible,
                    )
                }
            }
            rows.forEachIndexed { index, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (index % 2 == 0) LegadoTheme.colorScheme.surface
                            else LegadoTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)
                        )
                        .padding(vertical = 4.dp),
                ) {
                    row.forEachIndexed { column, cell ->
                        AppText(
                            text = cell,
                            style = LegadoTheme.typography.bodySmall,
                            modifier = Modifier
                                .width(columnWidths[column])
                                .padding(horizontal = 8.dp),
                            overflow = TextOverflow.Visible,
                        )
                    }
                }
            }
        }
    }
}


private fun markdownTableCellVisualCharacters(text: String): Float {
    var width = 0f
    text.forEach { char ->
        width += if (char.code <= 0x7f) 0.58f else 1f
    }
    return width
}

// ---- Inline AnnotatedString builder ----

private const val MARKDOWN_LINK_TAG = "novelia_markdown_link"

private fun androidx.compose.ui.text.AnnotatedString.Builder.appendMarkdownLink(
    url: String,
    text: String,
    colorScheme: io.novelia.app.ui.theme.LegadoColorScheme,
    spoilerController: MarkdownSpoilerController? = null,
) {
    if (url.isBlank()) {
        append(text)
        return
    }
    if (url.startsWith(NOVELIA_SPOILER_SCHEME) && spoilerController != null) {
        val label = text.ifBlank {
            android.net.Uri.decode(url.removePrefix(NOVELIA_SPOILER_SCHEME))
        }
        val revealed = spoilerController.isRevealed(url)
        val hiddenStyle = SpanStyle(
            color = Color.Transparent,
            background = colorScheme.onSurface,
        )
        val revealedStyle = SpanStyle(
            color = colorScheme.onSurface,
            background = colorScheme.surfaceVariant.copy(alpha = 0.55f),
        )
        val hoverStyle = SpanStyle(
            color = colorScheme.onSurface.copy(alpha = 0.92f),
            background = colorScheme.onSurface,
        )
        val start = length
        withStyle(if (revealed) revealedStyle else hiddenStyle) {
            append(label)
        }
        addStringAnnotation(MARKDOWN_LINK_TAG, url, start, length)
        return
    }
    val linkStyle = SpanStyle(
        color = colorScheme.primary,
        textDecoration = TextDecoration.Underline,
    )
    val start = length
    withStyle(linkStyle) {
        append(text.ifBlank { url })
    }
    addStringAnnotation(MARKDOWN_LINK_TAG, url, start, length)
}

private fun androidx.compose.ui.text.AnnotatedString.Builder.appendMarkdownInline(
    node: ASTNode,
    content: String,
    colorScheme: io.novelia.app.ui.theme.LegadoColorScheme,
    spoilerController: MarkdownSpoilerController? = null,
) {
    when {
        node is LeafASTNode -> {
            append(node.getTextInNode(content))
        }

        node.type == MarkdownElementTypes.EMPH -> {
            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                node.children.trimSurrounding(MarkdownTokenTypes.EMPH, 1).fastForEach {
                    appendMarkdownInline(it, content, colorScheme, spoilerController)
                }
            }
        }

        node.type == MarkdownElementTypes.STRONG -> {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                node.children.trimSurrounding(MarkdownTokenTypes.EMPH, 2).fastForEach {
                    appendMarkdownInline(it, content, colorScheme, spoilerController)
                }
            }
        }

        node.type == GFMElementTypes.STRIKETHROUGH -> {
            withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                node.children.trimSurrounding(GFMTokenTypes.TILDE, 2).fastForEach {
                    appendMarkdownInline(it, content, colorScheme, spoilerController)
                }
            }
        }

        node.type == MarkdownElementTypes.INLINE_LINK -> {
            val linkDest = node.findChildOfTypeRecursive(MarkdownElementTypes.LINK_DESTINATION)
                ?.getTextInNode(content)
                .orEmpty()
            val linkText = node.findChildOfTypeRecursive(MarkdownElementTypes.LINK_TEXT)
                ?.getTextInNode(content)
                ?.trim { it == '[' || it == ']' }
                ?.ifBlank { null }
                ?: linkDest
            appendMarkdownLink(
                url = linkDest,
                text = linkText,
                colorScheme = colorScheme,
                spoilerController = spoilerController,
            )
        }

        node.type == MarkdownElementTypes.AUTOLINK -> {
            val link = node.children.trimSurrounding(MarkdownTokenTypes.LT, 1).trimSurrounding(MarkdownTokenTypes.GT, 1)
            link.fastForEach { l ->
                val url = l.getTextInNode(content)
                appendMarkdownLink(
                    url = url,
                    text = url,
                    colorScheme = colorScheme,
                    spoilerController = spoilerController,
                )
            }
        }

        node.type == MarkdownElementTypes.CODE_SPAN -> {
            val code = node.getTextInNode(content).trim('`')
            withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 0.9.em,
                    color = colorScheme.primary,
                )
            ) {
                append(' ')
                append(code)
                append(' ')
            }
        }

        node.type == GFMElementTypes.INLINE_MATH -> {
            val formula = node.getTextInNode(content)
            withStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 0.95.em)) {
                append(formula)
            }
        }

        node.type == GFMTokenTypes.GFM_AUTOLINK -> {
            val link = node.getTextInNode(content)
            appendMarkdownLink(
                url = link,
                text = link,
                colorScheme = colorScheme,
                spoilerController = spoilerController,
            )
        }

        else -> {
            node.children.fastForEach { child ->
                appendMarkdownInline(child, content, colorScheme, spoilerController)
            }
        }
    }
}

// ---- Utility extensions ----

private fun ASTNode.getTextInNode(text: String): String {
    return text.substring(startOffset, endOffset)
}

private fun ASTNode.nextSibling(): ASTNode? {
    val siblings = this.parent?.children ?: return null
    for (i in siblings.indices) {
        if (siblings[i] == this && i + 1 < siblings.size) {
            return siblings[i + 1]
        }
    }
    return null
}

private fun ASTNode.findChildOfTypeRecursive(vararg types: IElementType): ASTNode? {
    if (this.type in types) return this
    for (child in children) {
        val result = child.findChildOfTypeRecursive(*types)
        if (result != null) return result
    }
    return null
}

private fun List<ASTNode>.trimSurrounding(type: IElementType, size: Int): List<ASTNode> {
    if (isEmpty() || size <= 0) return this
    var start = 0
    var end = this.size
    var trimmed = 0
    while (start < end && trimmed < size && this[start].type == type) { start++; trimmed++ }
    trimmed = 0
    while (end > start && trimmed < size && this[end - 1].type == type) { end--; trimmed++ }
    return this.subList(start, end)
}

/** Fast forEach without inline overhead for List<ASTNode>. */
private inline fun <T> List<T>.fastForEach(action: (T) -> Unit) {
    for (element in this) action(element)
}

