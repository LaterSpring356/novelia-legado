package io.novelia.app.ui.book.info.comment

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.novelia.app.R
import io.novelia.app.ui.main.novelia.forum.CommentInviteHint
import io.novelia.app.ui.main.novelia.forum.ForumCommentThread
import io.novelia.app.ui.main.novelia.forum.canEditComment
import io.novelia.app.ui.main.novelia.forum.ForumSectionHeader
import io.novelia.app.ui.main.novelia.forum.ForumSurfaceCard
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AnimatedFabSlot
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.LoadMoreFooter
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton

@Composable
fun WebNovelCommentHeader(
    state: WebNovelCommentUiState,
    onIntent: (WebNovelCommentIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentHorizontalPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    fillSurface: Boolean = false,
    showScrollToTop: Boolean = false,
    onScrollToTop: () -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (fillSurface) Modifier.background(LegadoTheme.colorScheme.surface)
                else Modifier
            )
            .padding(contentHorizontalPadding),
    ) {
        ForumSectionHeader(
            title = stringResource(R.string.novelia_comment_section_title),
            count = state.comments.size,
            titleStyle = LegadoTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnimatedFabSlot(visible = showScrollToTop) {
                        SmallTonalButton(
                            onClick = onScrollToTop,
                            icon = Icons.Default.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.book_info_scroll_comments_to_top),
                        )
                    }
                    SmallTonalButton(
                        onClick = { onIntent(WebNovelCommentIntent.OpenComment) },
                        icon = Icons.Default.AddComment,
                        text = stringResource(R.string.novelia_comment_section_title),
                    )
                }
            },
        )
    }
}
fun LazyListScope.webNovelCommentItems(
    state: WebNovelCommentUiState,
    onIntent: (WebNovelCommentIntent) -> Unit,
    contentHorizontalPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    /** Opaque fill so BookInfo backdrop cannot bleed through comment rows. */
    fillSurface: Boolean = false,
    includeHeader: Boolean = true,
) {
    if (includeHeader) {
        item(key = "web-comments-header") {
            WebNovelCommentHeader(
                state = state,
                onIntent = onIntent,
                contentHorizontalPadding = contentHorizontalPadding,
                fillSurface = fillSurface,
            )
        }
    }

    when {
        state.loading && state.comments.isEmpty() -> {
            item(key = "web-comments-loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (fillSurface) Modifier.background(LegadoTheme.colorScheme.surface)
                            else Modifier
                        )
                        .padding(contentHorizontalPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    ForumSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        // Match the rendered comment card instead of exposing a raw pane edge.
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyMessage(
                                message = stringResource(R.string.novelia_comment_loading),
                                isLoading = true,
                                faceTextSize = 24.sp,
                            )
                        }
                    }
                }
            }
        }
        !state.error.isNullOrBlank() && state.comments.isEmpty() -> {
            item(key = "web-comments-error") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (fillSurface) Modifier.background(LegadoTheme.colorScheme.surface)
                            else Modifier
                        )
                        .padding(contentHorizontalPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyMessage(
                        message = state.error.orEmpty(),
                        buttonText = stringResource(R.string.reload),
                        buttonImageVector = Icons.Default.Refresh,
                        onButtonClick = { onIntent(WebNovelCommentIntent.Refresh) },
                    )
                }
            }
        }
        state.comments.isEmpty() -> {
            item(key = "web-comments-empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (fillSurface) Modifier.background(LegadoTheme.colorScheme.surface)
                            else Modifier
                        )
                        .padding(contentHorizontalPadding),
                ) {
                    CommentInviteHint(
                        empty = true,
                        enabled = true,
                        onClick = { onIntent(WebNovelCommentIntent.OpenComment) },
                    )
                }
            }
        }
        else -> {
            items(
                items = state.comments,
                key = { "web-comment-${it.id}" },
            ) { comment ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (fillSurface) Modifier.background(LegadoTheme.colorScheme.surface)
                            else Modifier
                        )
                        .padding(contentHorizontalPadding)
                        .padding(bottom = 8.dp),
                ) {
                    ForumCommentThread(
                        comment = comment,
                        blacklist = state.blacklist,
                        canReply = true,
                        onReply = { commentId, authorName ->
                            onIntent(WebNovelCommentIntent.OpenReply(commentId, authorName))
                        },
                        onBlock = { _, username -> onIntent(WebNovelCommentIntent.BlockUser(username)) },
                        onUnblock = { _, username -> onIntent(WebNovelCommentIntent.UnblockUser(username)) },
                        canEdit = { target ->
                            canEditComment(
                                comment = target,
                                currentUserId = state.currentUserId,
                                currentUsername = state.currentUsername,
                                isAdmin = state.isAdmin,
                                now = System.currentTimeMillis(),
                            )
                        },
                        onEdit = { target -> onIntent(WebNovelCommentIntent.EditComment(target.id)) },
                        onDelete = { target -> onIntent(WebNovelCommentIntent.DeleteComment(target.id)) },
                    )
                }
            }
        }
    }

    // Load-more footer is only meaningful when comments exist; with an empty list the
    // section's single loading/error state above already covers the whole area.
    // 到底了的状态由 CommentInviteHint 大卡片表达，脚注只负责加载中/错误重试。
    if (state.comments.isNotEmpty() &&
        (state.loadingMore || state.appendError != null)
    ) {
        item(key = "web-comments-load-more-footer") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (fillSurface) Modifier.background(LegadoTheme.colorScheme.surface)
                        else Modifier
                    )
                    .padding(contentHorizontalPadding)
                    .padding(vertical = 8.dp),
            ) {
                LoadMoreFooter(
                    isLoading = state.loadingMore,
                    errorMsg = state.appendError,
                    isEnd = false,
                    onRetry = { onIntent(WebNovelCommentIntent.LoadMore) },
                    autoLoad = false,
                )
            }
        }
    }
    if (state.comments.isNotEmpty()) {
        item(key = "web-comments-invite") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (fillSurface) Modifier.background(LegadoTheme.colorScheme.surface)
                        else Modifier
                    )
                    .padding(contentHorizontalPadding)
                    .padding(top = 4.dp),
            ) {
                CommentInviteHint(
                    empty = false,
                    enabled = true,
                    onClick = { onIntent(WebNovelCommentIntent.OpenComment) },
                )
            }
        }
    }
}
