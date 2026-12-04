package io.novelia.app.ui.main.novelia.forum

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.ui.main.novelia.editor.MarkdownPaletteBar
import io.novelia.app.ui.main.novelia.editor.PaletteProfile
import io.novelia.app.ui.main.novelia.forum.markdown.ForumMarkdownRenderer
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.button.PrimaryButton
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.progressIndicator.AppContainedLoadingIndicator
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBar
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoveliaForumEditorScreen(
    articleId: String? = null,
    onSaved: () -> Unit,
    onBack: () -> Unit,
    viewModel: NoveliaForumEditorViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = LegadoTheme.colorScheme
    val isEdit = state.composeMode == ForumReplyComposeMode.Edit
    val charCount = state.body.trim().length
    val titleCount = state.title.trim().length

    LaunchedEffect(articleId) {
        viewModel.onIntent(NoveliaForumEditorIntent.Load(articleId))
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is NoveliaForumEditorEffect.Saved -> onSaved()
                is NoveliaForumEditorEffect.ShowToastRes ->
                    context.toastOnUi(context.getString(effect.messageRes))
                is NoveliaForumEditorEffect.ShowToastText -> context.toastOnUi(effect.message)
            }
        }
    }

    AppScaffold(
        topBar = {
            GlassTopAppBar(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(
                    if (state.articleId != null) R.string.forum_edit_post else R.string.forum_new_post
                ),
                navigationIcon = { TopBarNavigationButton(onClick = onBack) },
            )
        },
    ) { contentPadding ->
        if (state.loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentAlignment = Alignment.Center,
            ) {
                EmptyMessage(
                    message = stringResource(R.string.forum_loading),
                    isLoading = true,
                )
            }
            return@AppScaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (state.articleId == null) {
                    EditorCategoryRow(
                        selected = state.category,
                        canPostAnnouncements = state.canPostAnnouncements,
                        onSelect = {
                            viewModel.onIntent(NoveliaForumEditorIntent.ChangeCategory(it))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    )
                }
                // Title
                AppTextField(
                    value = state.title,
                    onValueChange = { viewModel.onIntent(NoveliaForumEditorIntent.ChangeTitle(it)) },
                    label = null,
                    placeholder = {
                        AppText(
                            text = stringResource(R.string.forum_title_hint),
                            style = LegadoTheme.typography.titleMedium,
                            color = colors.onSurfaceVariant.copy(alpha = 0.55f),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    backgroundColor = Color.Transparent,
                    shape = RoundedCornerShape(0.dp),
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = colors.outlineVariant.copy(alpha = 0.35f),
                )

                // Mode + meta
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EditorModeSegment(
                        isEdit = isEdit,
                        onEdit = {
                            viewModel.onIntent(
                                NoveliaForumEditorIntent.SetComposeMode(ForumReplyComposeMode.Edit),
                            )
                        },
                        onPreview = {
                            viewModel.onIntent(
                                NoveliaForumEditorIntent.SetComposeMode(ForumReplyComposeMode.Preview),
                            )
                        },
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    AppText(
                        text = draftStatusText(
                            charCount = charCount,
                            hasContent = titleCount > 0 || charCount > 0,
                            draftSavedAt = state.draftSavedAt,
                        ),
                        style = LegadoTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                AnimatedContent(
                    targetState = isEdit,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "forumEditorMode",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true),
                ) { editMode ->
                    if (editMode) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MarkdownPaletteBar(
                                profile = PaletteProfile.Post,
                                onAction = { id ->
                                    viewModel.onIntent(NoveliaForumEditorIntent.ApplyPalette(id))
                                },
                                modifier = Modifier.padding(horizontal = 16.dp),
                                embedded = true,
                            )
                            AppTextField(
                                value = state.bodyField,
                                onValueChange = {
                                    viewModel.onIntent(NoveliaForumEditorIntent.ChangeBody(it))
                                },
                                label = null,
                                placeholder = {
                                    AppText(
                                        text = stringResource(R.string.forum_markdown_hint),
                                        style = LegadoTheme.typography.bodyMedium,
                                        color = colors.onSurfaceVariant.copy(alpha = 0.55f),
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = true)
                                    .heightIn(min = 200.dp),
                                singleLine = false,
                                minLines = 10,
                                maxLines = Int.MAX_VALUE,
                                backgroundColor = Color.Transparent,
                                shape = RoundedCornerShape(0.dp),
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (state.body.isBlank()) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                ) {
                                    AppIcon(
                                        imageVector = Icons.Outlined.AutoStories,
                                        contentDescription = null,
                                        tint = colors.onSurfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.size(36.dp),
                                    )
                                    AppText(
                                        text = stringResource(R.string.forum_no_content),
                                        style = LegadoTheme.typography.titleSmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                    AppText(
                                        text = stringResource(R.string.forum_switch_to_edit),
                                        style = LegadoTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                                    )
                                }
                            } else {
                                if (state.title.isNotBlank()) {
                                    AppText(
                                        text = state.title,
                                        style = LegadoTheme.typography.titleLargeEmphasized,
                                        color = colors.surface,
                                    )
                                    HorizontalDivider(
                                        color = colors.outlineVariant.copy(alpha = 0.35f),
                                    )
                                }
                                ForumMarkdownRenderer(markdown = state.body)
                            }
                        }
                    }
                }
            }

            val errorMessage = state.error ?: state.errorRes?.let { stringResource(it) }
            errorMessage?.let { err ->
                AppText(
                    text = err,
                    color = colors.error,
                    style = LegadoTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }

            if (state.submitting) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppContainedLoadingIndicator(modifier = Modifier.size(24.dp))
                }
            } else {
                PrimaryButton(
                    onClick = { viewModel.onIntent(NoveliaForumEditorIntent.Submit) },
                    text = stringResource(
                        if (state.articleId != null) R.string.forum_save_changes else R.string.forum_publish
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .navigationBarsPadding(),
                )
            }
        }
    }
}

/**
 * Status line for local draft: word count + last save time (device clock).
 * 只在这里拼文案：草稿状态本身只持有 [DraftTime] 形状。
 */
@Composable
private fun draftStatusText(
    charCount: Int,
    hasContent: Boolean,
    draftSavedAt: Long?,
): String {
    val timeLabel = draftSavedAt
        ?.takeIf { it > 0L }
        ?.let { draftTimeLabel(draftTimeOf(it)) }
    return when {
        !hasContent -> timeLabel
            ?.let { stringResource(R.string.forum_draft_with_time, it) }
            ?: stringResource(R.string.forum_draft_local)
        else -> timeLabel
            ?.let { stringResource(R.string.forum_draft_chars_with_time, charCount, it) }
            ?: stringResource(R.string.forum_draft_chars, charCount)
    }
}

@Composable
private fun draftTimeLabel(time: DraftTime): String = when (time) {
    DraftTime.JustNow -> stringResource(R.string.forum_saved_just_now)
    is DraftTime.Minutes -> stringResource(R.string.forum_saved_minutes_ago, time.minutes)
    is DraftTime.Hours -> stringResource(R.string.forum_saved_hours_ago, time.hours)
    is DraftTime.Clock -> time.text
}

@Composable
private fun EditorCategoryRow(
    selected: String,
    canPostAnnouncements: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppText(
            text = stringResource(R.string.forum_category),
            style = LegadoTheme.typography.labelSmall,
            color = LegadoTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(end = 2.dp),
        )
        // 上游规定 announcements 仅管理员可发布（可见可读）：非管理员不给该选项。
        ForumCategory.entries
            .filter { it != ForumCategory.Announcements || canPostAnnouncements }
            .forEach { category ->
                SmallTonalButton(
                    onClick = { onSelect(category.apiValue) },
                    text = stringResource(category.labelRes),
                    selected = selected == category.apiValue,
                )
            }
    }
}

@Composable
private fun EditorModeSegment(
    isEdit: Boolean,
    onEdit: () -> Unit,
    onPreview: () -> Unit,
) {
    val colors = LegadoTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.35f), shape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SegmentButton(
            selected = isEdit,
            icon = Icons.Outlined.EditNote,
            label = stringResource(R.string.edit),
            onClick = onEdit,
        )
        SegmentButton(
            selected = !isEdit,
            icon = Icons.Outlined.Visibility,
            label = stringResource(R.string.forum_preview),
            onClick = onPreview,
        )
    }
}

@Composable
private fun SegmentButton(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    SmallTonalButton(
        onClick = onClick,
        icon = icon,
        text = label,
        selected = selected,
        contentDescription = label,
    )
}