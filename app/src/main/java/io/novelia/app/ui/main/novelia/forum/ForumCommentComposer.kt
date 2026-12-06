package io.novelia.app.ui.main.novelia.forum

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Send
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.main.novelia.editor.MarkdownPaletteBar
import io.novelia.app.ui.main.novelia.editor.PaletteProfile
import io.novelia.app.ui.main.novelia.forum.markdown.ForumMarkdownRenderer
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.button.series.SmallPlainButton
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.progressIndicator.AppContainedLoadingIndicator
import io.novelia.app.ui.widget.components.tabRow.AppTabRow
import io.novelia.app.ui.widget.components.text.AppText

private val TabletComposerMaxWidth = 560.dp
private val TabletComposerMaxHeight = 720.dp

/**
 * Dedicated forum comment composer — docked compact bar or in-place full editor.
 * On tablets the compact bar is centered at the bottom and the expanded editor becomes a
 * centered, size-bounded dialog. Phones retain the full-width and full-screen forms.
 */
@Composable
fun ForumCommentComposer(
    visible: Boolean,
    state: NoveliaForumDetailUiState,
    compose: ForumDetailSheet.Compose?,
    onIntent: (NoveliaForumDetailIntent) -> Unit,
    modifier: Modifier = Modifier,
    /** Centers and size-bounds the composer as a tablet dialog. */
    tabletLayout: Boolean = false,
    /** Measured height of the docked bar including IME / nav / outer padding. 0 when hidden or expanded. */
    onDockOverlayHeightChanged: (Int) -> Unit = {},
) {
    // 预测性返回：手势期间用进度驱动位移/透明度，松手后走与点击遮罩一致的收起/关闭逻辑。
    var backProgress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler(enabled = visible) { progress ->
        try {
            progress.collect { event ->
                backProgress = event.progress
            }
            when {
                state.replyComposerExpanded -> {
                    onIntent(NoveliaForumDetailIntent.SetReplyComposerExpanded(false))
                }
                else -> onIntent(NoveliaForumDetailIntent.DismissSheet)
            }
        } finally {
            backProgress = 0f
        }
    }

    DisposableEffect(visible, state.replyComposerExpanded) {
        if (!visible || state.replyComposerExpanded) {
            onDockOverlayHeightChanged(0)
        }
        onDispose {
            onDockOverlayHeightChanged(0)
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 4 },
        exit = fadeOut() + slideOutVertically { it / 4 },
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = backProgress * size.height / 6
                alpha = 1f - backProgress * 0.35f
            },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Color.Black.copy(
                            alpha = if (state.replyComposerExpanded) 0.45f else 0.22f
                        )
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        if (state.replyComposerExpanded) {
                            onIntent(NoveliaForumDetailIntent.SetReplyComposerExpanded(false))
                        } else {
                            onIntent(NoveliaForumDetailIntent.DismissSheet)
                        }
                    },
            )

            AnimatedContent(
                targetState = state.replyComposerExpanded,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    (fadeIn() + slideInVertically { it / 6 }) togetherWith
                        (fadeOut() + slideOutVertically { it / 6 })
                },
                label = "forumCommentComposerMode",
            ) { expanded ->
                if (expanded) {
                    if (tabletLayout) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .imePadding()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ForumCommentExpandedEditor(
                                state = state,
                                compose = compose,
                                onIntent = onIntent,
                                modifier = Modifier
                                    .widthIn(max = TabletComposerMaxWidth)
                                    .fillMaxWidth()
                                    .heightIn(max = TabletComposerMaxHeight)
                                    .fillMaxHeight(),
                            )
                        }
                    } else {
                        ForumCommentExpandedEditor(
                            state = state,
                            compose = compose,
                            onIntent = onIntent,
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .imePadding()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ForumCommentDockBar(
                            state = state,
                            compose = compose,
                            onIntent = onIntent,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .then(
                                    if (tabletLayout) {
                                        Modifier
                                            .widthIn(max = TabletComposerMaxWidth)
                                            .fillMaxWidth()
                                    } else {
                                        Modifier.fillMaxWidth()
                                    }
                                )
                                .onSizeChanged { onDockOverlayHeightChanged(it.height) }
                                .imePadding()
                                .navigationBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ForumCommentDockBar(
    state: NoveliaForumDetailUiState,
    compose: ForumDetailSheet.Compose?,
    onIntent: (NoveliaForumDetailIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LegadoTheme.colorScheme
    val replyTarget = compose?.replyToName?.trim().orEmpty()
    val focusRequester = remember { FocusRequester() }
    val shape = RoundedCornerShape(22.dp)

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ForumReplyQuoteCard(compose = compose)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(10.dp, shape, clip = false)
                .clip(shape)
                .background(colors.surfaceContainerHighest)
                .border(1.dp, colors.outlineVariant.copy(alpha = 0.45f), shape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(
                    text = when {
                        compose?.quotingArticle == true -> stringResource(R.string.forum_write_comment)
                        replyTarget.isNotEmpty() -> stringResource(R.string.forum_reply_to, replyTarget)
                        else -> stringResource(R.string.forum_write_comment)
                    },
                    style = LegadoTheme.typography.labelLarge,
                    color = if (replyTarget.isNotEmpty() || compose?.quotingArticle == true) {
                        colors.primary
                    } else {
                        colors.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                SmallPlainButton(
                    onClick = { onIntent(NoveliaForumDetailIntent.DismissSheet) },
                    icon = Icons.Default.Close,
                    contentDescription = stringResource(R.string.forum_close),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ForumCommentTextField(
                    value = state.replyField,
                    onValueChange = { onIntent(NoveliaForumDetailIntent.ReplyTextChanged(it)) },
                    placeholder = if (compose?.parentId != null) {
                        stringResource(R.string.forum_reply_hint)
                    } else {
                        stringResource(R.string.forum_comment_hint)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    minLines = 3,
                    maxLines = 5,
                    backgroundColor = colors.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SmallTonalButton(
                        onClick = {
                            onIntent(NoveliaForumDetailIntent.SetReplyComposerExpanded(true))
                        },
                        icon = Icons.Default.OpenInFull,
                        contentDescription = stringResource(R.string.forum_expand_editor),
                    )
                    ComposerSendButton(
                        enabled = state.canSubmitReply,
                        submitting = state.replySubmitting,
                        onClick = { onIntent(NoveliaForumDetailIntent.SubmitCompose) },
                    )
                }
            }

            state.replyError?.let { error ->
                AppText(
                    text = error.asText(),
                    color = colors.error,
                    style = LegadoTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun ForumCommentTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    minLines: Int = 1,
    maxLines: Int = Int.MAX_VALUE,
    fillAvailableHeight: Boolean = false,
    backgroundColor: Color,
    shape: Shape,
) {
    val colors = LegadoTheme.colorScheme
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        textStyle = LegadoTheme.typography.bodyMedium.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        minLines = minLines,
        maxLines = maxLines,
        decorationBox = { innerTextField ->
            Column(
                modifier = Modifier
                    .then(
                        if (fillAvailableHeight) Modifier.fillMaxSize()
                        else Modifier.fillMaxWidth()
                    )
                    .clip(shape)
                    .background(backgroundColor)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                label?.let {
                    AppText(
                        text = it,
                        style = LegadoTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillAvailableHeight) Modifier.weight(1f) else Modifier),
                ) {
                    if (value.text.isEmpty()) {
                        AppText(
                            text = placeholder,
                            color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                            style = LegadoTheme.typography.bodyMedium,
                        )
                    }
                    innerTextField()
                }
            }
        },
    )
}

@Composable
private fun ForumReplyQuoteCard(
    compose: ForumDetailSheet.Compose?,
    expanded: Boolean = false,
    compact: Boolean = false,
) {
    if (compose == null) return
    val title = compose.replyToTitle?.trim().orEmpty()
    val content = compose.replyToContent?.trim().orEmpty()
    val name = compose.replyToName?.trim().orEmpty()
    if (title.isEmpty() && content.isEmpty() && name.isEmpty()) return

    val colors = LegadoTheme.colorScheme
    val shape = RoundedCornerShape(if (compact) 12.dp else 18.dp)

    if (compact) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surfaceContainerHigh)
                .border(1.dp, colors.outlineVariant.copy(alpha = 0.35f), shape)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (name.isNotEmpty()) {
                ForumAvatar(name = name, size = 22.dp)
            }
            AppText(
                text = buildString {
                    append(stringResource(if (compose.quotingArticle) R.string.forum_quote_article else R.string.forum_reply))
                    if (name.isNotEmpty()) append(" @$name")
                    val preview = content.replace(Regex("\\s+"), " ").ifBlank { title }
                    if (preview.isNotEmpty()) append(" · $preview")
                },
                style = LegadoTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, shape, clip = false)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.35f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (name.isNotEmpty()) {
                ForumAvatar(name = name, size = if (expanded) ForumAvatarDefaults.Size else 28.dp)
            }
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = stringResource(
                        if (compose.quotingArticle) R.string.forum_quote_article else R.string.forum_reply_target
                    ),
                    style = LegadoTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                AppText(
                    text = name.ifBlank { stringResource(R.string.forum_anonymous) },
                    style = LegadoTheme.typography.titleSmallEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (title.isNotEmpty()) {
            AppText(
                text = title,
                style = LegadoTheme.typography.titleSmallEmphasized,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (content.isNotEmpty()) {
            if (expanded) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 160.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceContainerLow)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                ) {
                    ForumMarkdownRenderer(markdown = content)
                }
            } else {
                AppText(
                    text = content.replace(Regex("\\s+"), " "),
                    style = LegadoTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ForumCommentExpandedEditor(
    state: NoveliaForumDetailUiState,
    compose: ForumDetailSheet.Compose?,
    onIntent: (NoveliaForumDetailIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LegadoTheme.colorScheme
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val replyTarget = compose?.replyToName?.trim().orEmpty()
    val editTabTitle = stringResource(R.string.edit)
    val previewTabTitle = stringResource(R.string.forum_preview)
    val tabTitles = remember(editTabTitle, previewTabTitle) { listOf(editTabTitle, previewTabTitle) }
    val selectedTab = when (state.replyComposeMode) {
        ForumReplyComposeMode.Edit -> 0
        ForumReplyComposeMode.Preview -> 1
    }
    val shape = RoundedCornerShape(if (imeVisible) 20.dp else 28.dp)
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(state.replyComposeMode) {
        if (state.replyComposeMode == ForumReplyComposeMode.Edit) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Column(
        modifier = modifier
            .shadow(16.dp, shape, clip = false)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.4f), shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .padding(
                horizontal = 12.dp,
                vertical = if (imeVisible) 8.dp else 12.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(if (imeVisible) 6.dp else 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AppText(
                    text = when {
                        compose?.quotingArticle == true -> stringResource(R.string.forum_editor_title)
                        replyTarget.isNotEmpty() -> stringResource(R.string.forum_reply_to, replyTarget)
                        else -> stringResource(R.string.forum_editor_title)
                    },
                    style = if (imeVisible) {
                        LegadoTheme.typography.titleSmallEmphasized
                    } else {
                        LegadoTheme.typography.titleMediumEmphasized
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!imeVisible) {
                    AppText(
                        text = stringResource(R.string.forum_draft_status, state.replyText.trim().length),
                        style = LegadoTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            SmallPlainButton(
                onClick = {
                    onIntent(NoveliaForumDetailIntent.SetReplyComposerExpanded(false))
                },
                icon = Icons.Default.CloseFullscreen,
                text = if (imeVisible) null else stringResource(R.string.forum_collapse),
                contentDescription = stringResource(R.string.forum_collapse),
            )
            SmallPlainButton(
                onClick = { onIntent(NoveliaForumDetailIntent.DismissSheet) },
                icon = Icons.Default.Close,
                contentDescription = stringResource(R.string.forum_close),
            )
        }

        AppTabRow(
            tabTitles = tabTitles,
            selectedTabIndex = selectedTab,
            onTabSelected = { index ->
                onIntent(
                    NoveliaForumDetailIntent.SetComposeMode(
                        if (index == 0) ForumReplyComposeMode.Edit else ForumReplyComposeMode.Preview
                    )
                )
            },
            modifier = Modifier.fillMaxWidth(),
            isScrollable = false,
        )

        when (state.replyComposeMode) {
            ForumReplyComposeMode.Edit -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MarkdownPaletteBar(
                        profile = PaletteProfile.Comment,
                        onAction = { id ->
                            onIntent(NoveliaForumDetailIntent.ApplyPalette(id))
                        },
                        embedded = true,
                    )
                    ForumCommentTextField(
                        value = state.replyField,
                        onValueChange = {
                            onIntent(NoveliaForumDetailIntent.ReplyTextChanged(it))
                        },
                        label = if (imeVisible) null else "Markdown",
                        placeholder = "Markdown…",
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = true)
                            .focusRequester(focusRequester),
                        minLines = 1,
                        maxLines = Int.MAX_VALUE,
                        fillAvailableHeight = true,
                        backgroundColor = colors.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                    )
                }
            }
            ForumReplyComposeMode.Preview -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceContainerHigh)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    if (state.replyText.isBlank()) {
                        AppText(
                            text = stringResource(R.string.forum_preview_empty),
                            color = colors.onSurfaceVariant,
                            style = LegadoTheme.typography.bodyMedium,
                        )
                    } else {
                        ForumMarkdownRenderer(markdown = state.replyText)
                    }
                }
            }
        }

        state.replyError?.let { error ->
            AppText(
                text = error.asText(),
                color = colors.error,
                style = LegadoTheme.typography.bodySmall,
            )
        }

        ComposerSendButton(
            enabled = state.canSubmitReply,
            submitting = state.replySubmitting,
            onClick = { onIntent(NoveliaForumDetailIntent.SubmitCompose) },
            wide = true,
            compact = imeVisible,
        )
    }
}

@Composable
private fun ComposerSendButton(
    enabled: Boolean,
    submitting: Boolean,
    onClick: () -> Unit,
    wide: Boolean = false,
    compact: Boolean = false,
) {
    val colors = LegadoTheme.colorScheme
    if (submitting) {
        AppContainedLoadingIndicator(modifier = Modifier.size(if (compact) 32.dp else 36.dp))
        return
    }
    val shape = if (wide) RoundedCornerShape(if (compact) 12.dp else 14.dp) else CircleShape
    val height = if (compact) 36.dp else 40.dp
    Row(
        modifier = Modifier
            .then(if (wide) Modifier.fillMaxWidth() else Modifier)
            .height(height)
            .widthIn(min = height)
            .clip(shape)
            .background(
                if (enabled) colors.primary else colors.surfaceVariant
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (wide) 16.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        AppIcon(
            imageVector = Icons.Default.Send,
            contentDescription = stringResource(R.string.menu_send),
            tint = if (enabled) colors.onPrimary else colors.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        if (wide) {
            Spacer(modifier = Modifier.size(8.dp))
            AppText(
                text = stringResource(R.string.menu_send),
                color = if (enabled) colors.onPrimary else colors.onSurfaceVariant,
                style = LegadoTheme.typography.labelLarge,
            )
        }
    }
}

