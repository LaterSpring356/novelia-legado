package io.novelia.app.ui.main.novelia.forum

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.data.novelia.api.NoveliaApiConfig
import io.novelia.app.domain.novelia.ForumArticle
import io.novelia.app.domain.novelia.ForumComment
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.config.forumConfig.ForumLayoutConfig
import io.novelia.app.ui.main.novelia.forum.markdown.ForumMarkdownRenderer
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppPullToRefresh
import io.novelia.app.ui.widget.components.AppExtendedFloatingActionButton
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.AnimatedFabSlot
import io.novelia.app.ui.widget.components.AppSmallCircleFab
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.LoadMoreFooter
import io.novelia.app.ui.widget.components.button.series.SmallPlainButton
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.progressIndicator.AppCircularProgressIndicator
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.app.utils.sendToClip
import io.novelia.app.utils.share
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoveliaForumDetailScreen(
    articleId: String,
    onBack: () -> Unit,
    onNavigateToEditor: (String) -> Unit = {},
    onRequireLogin: (String) -> Unit = {},
    isTabletLayout: Boolean = false,
    viewModel: NoveliaForumDetailViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    val composeSheet = state.activeSheet as? ForumDetailSheet.Compose
    val composing = composeSheet != null

    LaunchedEffect(articleId) {
        viewModel.onIntent(NoveliaForumDetailIntent.Load(articleId))
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is NoveliaForumDetailEffect.ShowToast -> context.toastOnUi(effect.message)
                is NoveliaForumDetailEffect.RequireLogin -> onRequireLogin(effect.returnTarget)
                is NoveliaForumDetailEffect.NavigateToEditor -> onNavigateToEditor(effect.articleId)
            }
        }
    }

    val title = state.article?.title?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.forum_post_detail)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val layoutEnabled = ForumLayoutConfig.tabletLayoutEnabled
        val splitEnabled = ForumLayoutConfig.detailTwoPaneEnabled
        val splitLayout = shouldUseForumSplitLayout(
            windowWidthDp = maxWidth.value,
            isTabletLayout = isTabletLayout,
            layoutEnabled = layoutEnabled,
            splitEnabled = splitEnabled,
            minWidthDp = ForumLayoutConfig.detailTwoPaneMinWidthDp,
        )
        val contentWidthDp = (maxWidth.value - 48f).coerceAtLeast(1f)
        val commentPaneWidthDp = resolveCommentPaneWidth(
            windowWidthDp = contentWidthDp,
            preferredWidthDp = ForumLayoutConfig.commentPaneWidthDp,
        )
        val articlePaneWidthDp = (contentWidthDp - commentPaneWidthDp - ForumPaneGapDp)
            .coerceAtLeast(1f)
        val articleMaxWidthDp = resolveArticleMaxWidth(
            availablePaneWidthDp = articlePaneWidthDp,
            preferredWidthDp = ForumLayoutConfig.articleMaxWidthDp,
        )
        val compactListState = rememberLazyListState()
        val articleListState = rememberLazyListState()
        val commentsListState = rememberLazyListState()
        val fabScope = rememberCoroutineScope()
        var composerOverlayHeightPx by remember { mutableIntStateOf(0) }
        val showCompactScrollToTop by remember(compactListState, splitLayout, composing) {
            derivedStateOf {
                !splitLayout &&
                    !composing &&
                    (compactListState.firstVisibleItemIndex > 0 ||
                        compactListState.firstVisibleItemScrollOffset > 240)
            }
        }
        val showCommentFab = state.canComment && !state.loading && state.error == null && !composing

        AppScaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                GlassMediumFlexibleTopAppBar(
                    modifier = Modifier.fillMaxWidth(),
                    title = title,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = { TopBarNavigationButton(onClick = onBack) },
                    actions = {
                        if (state.canEditArticle) {
                            TopBarActionButton(
                                onClick = { viewModel.onIntent(NoveliaForumDetailIntent.EditArticle) },
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(R.string.edit),
                            )
                        }
                    },
                )
            },
            floatingActionButton = {
                Column(
                    modifier = Modifier.padding(bottom = 0.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AnimatedFabSlot(visible = showCompactScrollToTop) {
                        AppSmallCircleFab(
                            onClick = { fabScope.launch { compactListState.animateScrollToItem(0) } },
                            icon = Icons.Default.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.go_to_top),
                        )
                    }
                    AnimatedFabSlot(visible = showCommentFab) {
                        AppExtendedFloatingActionButton(
                            onClick = { viewModel.onIntent(NoveliaForumDetailIntent.OpenTopLevelComment) },
                            icon = Icons.Default.AddComment,
                            text = stringResource(R.string.forum_write_comment),
                        )
                    }
                }
            },
        ) { contentPadding ->
            AppPullToRefresh(
                isRefreshing = false,
                onRefresh = { viewModel.onIntent(NoveliaForumDetailIntent.Refresh) },
                modifier = Modifier.fillMaxSize(),
                topPadding = contentPadding.calculateTopPadding(),
            ) {
                when {
                    state.loading && state.article == null -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            EmptyMessage(
                                message = stringResource(R.string.forum_loading_post),
                                isLoading = true,
                                faceTextSize = 24.sp,
                            )
                        }
                    }
                    !state.error.isNullOrBlank() && state.article == null -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            EmptyMessage(
                                message = state.error.orEmpty(),
                                buttonText = stringResource(R.string.reload),
                                buttonImageVector = Icons.Default.Refresh,
                                onButtonClick = { viewModel.onIntent(NoveliaForumDetailIntent.Refresh) },
                            )
                        }
                    }
                    else -> {
                        ForumDetailBody(
                            contentPadding = contentPadding,
                            splitLayout = splitLayout,
                            compactListState = compactListState,
                            articleListState = articleListState,
                            commentsListState = commentsListState,
                            commentPaneWidth = commentPaneWidthDp.dp,
                            articleMaxWidth = articleMaxWidthDp.dp,
                            state = state,
                            onIntent = viewModel::onIntent,
                            composerOpen = composing,
                            composerOverlayHeightPx = composerOverlayHeightPx,
                            commentFabVisible = showCommentFab,
                        )
                    }
                }
            }
        }

        ForumCommentComposer(
            visible = composing,
            state = state,
            compose = composeSheet,
            onIntent = viewModel::onIntent,
            onDockOverlayHeightChanged = { composerOverlayHeightPx = it },
            tabletLayout = splitLayout,
        )
        AppAlertDialog(
            show = state.pendingDeleteCommentId != null,
            onDismissRequest = {
                viewModel.onIntent(NoveliaForumDetailIntent.CancelDeleteComment)
            },
            title = stringResource(R.string.forum_delete_comment),
            text = stringResource(R.string.forum_delete_comment_confirm),
            confirmText = stringResource(R.string.delete),
            onConfirm = {
                viewModel.onIntent(NoveliaForumDetailIntent.ConfirmDeleteComment)
            },
            dismissText = stringResource(R.string.cancel),
            onDismiss = {
                viewModel.onIntent(NoveliaForumDetailIntent.CancelDeleteComment)
            },
        )
    }
}

@Composable
private fun ForumDetailBody(
    contentPadding: PaddingValues,
    splitLayout: Boolean,
    compactListState: LazyListState,
    articleListState: LazyListState,
    commentsListState: LazyListState,
    commentPaneWidth: Dp,
    articleMaxWidth: Dp,
    state: NoveliaForumDetailUiState,
    onIntent: (NoveliaForumDetailIntent) -> Unit,
    composerOpen: Boolean = false,
    composerOverlayHeightPx: Int = 0,
    commentFabVisible: Boolean = false,
) {
    val density = LocalDensity.current
    val composerBottomReserve = with(density) {
        val reservePx = when {
            composerOpen && composerOverlayHeightPx > 0 -> composerOverlayHeightPx
            composerOpen -> COMPOSER_DOCK_FALLBACK_PADDING.roundToPx()
            ThemeConfig.useFloatingBottomBar || ThemeConfig.enableBlur -> 24.dp.roundToPx()
            else -> 16.dp.roundToPx()
        }
        reservePx.toDp()
    }
    val commentFabBottomReserve = if (commentFabVisible) COMMENT_FAB_BOTTOM_RESERVE else 0.dp

    if (splitLayout) {
        ForumSplitDetailBody(
            contentPadding = contentPadding,
            articleListState = articleListState,
            commentsListState = commentsListState,
            commentPaneWidth = commentPaneWidth,
            articleMaxWidth = articleMaxWidth,
            composerBottomReserve = composerBottomReserve,
            commentFabBottomReserve = commentFabBottomReserve,
            state = state,
            onIntent = onIntent,
        )
    } else {
        ForumCompactDetailBody(
            contentPadding = contentPadding,
            listState = compactListState,
            composerBottomReserve = composerBottomReserve,
            commentFabBottomReserve = commentFabBottomReserve,
            state = state,
            onIntent = onIntent,
        )
    }
}

@Composable
private fun ForumCompactDetailBody(
    contentPadding: PaddingValues,
    listState: LazyListState,
    composerBottomReserve: Dp,
    commentFabBottomReserve: Dp,
    state: NoveliaForumDetailUiState,
    onIntent: (NoveliaForumDetailIntent) -> Unit,
) {
    ObserveCommentsPagination(listState = listState, state = state, onIntent = onIntent)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() +
                composerBottomReserve +
                commentFabBottomReserve,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        forumArticleItem(state = state, onIntent = onIntent)
        forumCommentItems(state = state, onIntent = onIntent, includeHeader = true)
    }
}

@Composable
private fun ForumSplitDetailBody(
    contentPadding: PaddingValues,
    articleListState: LazyListState,
    commentsListState: LazyListState,
    commentPaneWidth: Dp,
    articleMaxWidth: Dp,
    composerBottomReserve: Dp,
    commentFabBottomReserve: Dp,
    state: NoveliaForumDetailUiState,
    onIntent: (NoveliaForumDetailIntent) -> Unit,
) {
    val commentCount = state.article?.commentCount?.takeIf { it > 0 } ?: state.comments.size
    val paneScope = rememberCoroutineScope()
    val showArticleToTop by remember(articleListState) {
        derivedStateOf {
            articleListState.firstVisibleItemIndex > 0 ||
                articleListState.firstVisibleItemScrollOffset > 240
        }
    }
    val showCommentsToTop by remember(commentsListState) {
        derivedStateOf {
            commentsListState.firstVisibleItemIndex > 0 ||
                commentsListState.firstVisibleItemScrollOffset > 240
        }
    }
    ObserveCommentsPagination(listState = commentsListState, state = state, onIntent = onIntent)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = 24.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                end = 24.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(ForumPaneGapDp.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            LazyColumn(
                state = articleListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    bottom = contentPadding.calculateBottomPadding(),
                ),
            ) {
                item(key = "article") {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        ForumArticleContent(
                            state = state,
                            onIntent = onIntent,
                            modifier = Modifier
                                .widthIn(max = articleMaxWidth)
                                .fillMaxWidth(),
                        )
                    }
                }
            }
            AnimatedFabSlot(
                visible = showArticleToTop,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
            ) {
                SmallTonalButton(
                    onClick = {
                        paneScope.launch { articleListState.animateScrollToItem(0) }
                    },
                    icon = Icons.Default.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.forum_scroll_article_to_top),
                )
            }
        }

        Column(
            modifier = Modifier
                .width(commentPaneWidth)
                .fillMaxHeight(),
        ) {
            ForumSectionHeader(
                title = stringResource(R.string.forum_comments),
                count = commentCount,
                trailing = {
                    AnimatedFabSlot(visible = showCommentsToTop) {
                        SmallTonalButton(
                            onClick = {
                                paneScope.launch { commentsListState.animateScrollToItem(0) }
                            },
                            icon = Icons.Default.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.forum_scroll_comments_to_top),
                        )
                    }
                },
            )
            LazyColumn(
                state = commentsListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    top = 4.dp,
                    bottom = contentPadding.calculateBottomPadding() +
                        composerBottomReserve +
                        commentFabBottomReserve,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                forumCommentItems(
                    state = state,
                    onIntent = onIntent,
                    includeHeader = false,
                )
            }
        }
    }
}

@Composable
private fun ForumArticleContent(
    state: NoveliaForumDetailUiState,
    onIntent: (NoveliaForumDetailIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val article = state.article ?: return
    val author = article.authorName?.trim().orEmpty()
    ArticleHeaderCard(
        article = article,
        content = state.content,
        favoritePending = state.favoritePending,
        onToggleFavorite = { onIntent(NoveliaForumDetailIntent.ToggleFavorite) },
        onBlock = if (author.isNotBlank() && !article.authorId.isNullOrBlank()) {
            { onIntent(NoveliaForumDetailIntent.BlockUser(article.authorId, author)) }
        } else {
            null
        },
        onUnblock = if (author.isNotBlank() && !article.authorId.isNullOrBlank()) {
            { onIntent(NoveliaForumDetailIntent.UnblockUser(article.authorId, author)) }
        } else {
            null
        },
        modifier = modifier,
    )
}

private fun LazyListScope.forumArticleItem(
    state: NoveliaForumDetailUiState,
    onIntent: (NoveliaForumDetailIntent) -> Unit,
) {
    item(key = "article") {
        ForumArticleContent(state = state, onIntent = onIntent)
    }
}

private fun LazyListScope.forumCommentItems(
    state: NoveliaForumDetailUiState,
    onIntent: (NoveliaForumDetailIntent) -> Unit,
    includeHeader: Boolean,
) {
    val commentCount = state.article?.commentCount?.takeIf { it > 0 } ?: state.comments.size
    if (includeHeader) {
        item(key = "comments-header") {
            ForumSectionHeader(title = stringResource(R.string.forum_comments), count = commentCount)
        }
    }
    if (state.comments.isEmpty() && !state.loading) {
        item(key = "comments-empty") {
            CommentInviteHint(
                empty = true,
                enabled = state.canComment,
                onClick = { onIntent(NoveliaForumDetailIntent.OpenTopLevelComment) },
            )
        }
    }
    items(state.comments, key = { it.id }) { comment ->
        ForumCommentThread(
            comment = comment,
            blacklist = state.blacklist,
            canReply = state.canComment,
            onReply = { commentId, authorName ->
                onIntent(
                    NoveliaForumDetailIntent.OpenReply(
                        commentId = commentId,
                        authorName = authorName,
                    )
                )
            },
            onBlock = if (!comment.authorId.isNullOrBlank()) {
                { userId, username ->
                    onIntent(NoveliaForumDetailIntent.BlockUser(userId, username))
                }
            } else {
                null
            },
            onUnblock = if (!comment.authorId.isNullOrBlank()) {
                { userId, username ->
                    onIntent(NoveliaForumDetailIntent.UnblockUser(userId, username))
                }
            } else {
                null
            },
            canEdit = { target ->
                canEditComment(
                    comment = target,
                    currentUserId = state.currentUserId,
                    currentUsername = state.currentUsername,
                    isAdmin = state.isAdmin,
                    now = System.currentTimeMillis(),
                )
            },
            onEdit = { target -> onIntent(NoveliaForumDetailIntent.EditComment(target.id)) },
            onDelete = { target -> onIntent(NoveliaForumDetailIntent.DeleteComment(target.id)) },
            onLoadMoreReplies = {
                onIntent(NoveliaForumDetailIntent.LoadMoreReplies(rootId = it))
            },
        )
    }
    // 到底了的状态由 CommentInviteHint 大卡片表达，脚注只负责加载中/错误重试
    if (state.commentsLoadingMore || state.commentsAppendError != null) {
        item(key = "comments-load-more-footer") {
            LoadMoreFooter(
                isLoading = state.commentsLoadingMore,
                errorMsg = state.commentsAppendError,
                isEnd = false,
                onRetry = { onIntent(NoveliaForumDetailIntent.LoadMoreComments) },
                autoLoad = false,
            )
        }
    }
    // 「已经到底了」只在真正没有下一页时出现；还有更多时靠滚动自动加载
    if (state.comments.isNotEmpty() && !state.commentsHasMore) {
        item(key = "comments-invite") {
            CommentInviteHint(
                empty = false,
                enabled = state.canComment,
                onClick = { onIntent(NoveliaForumDetailIntent.OpenTopLevelComment) },
            )
        }
    }
}

@Composable
private fun ObserveCommentsPagination(
    listState: LazyListState,
    state: NoveliaForumDetailUiState,
    onIntent: (NoveliaForumDetailIntent) -> Unit,
) {
    LaunchedEffect(
        listState,
        state.comments.size,
        state.commentsLoadingMore,
        state.commentsAppendError,
    ) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = info.totalItemsCount
            total > 0 && last >= total - 3
        }
            .distinctUntilChanged()
            .collect { nearEnd ->
                if (nearEnd && !state.commentsLoadingMore && state.commentsAppendError == null) {
                    onIntent(NoveliaForumDetailIntent.LoadMoreComments)
                }
            }
    }
}
private val COMPOSER_DOCK_FALLBACK_PADDING = 220.dp
private val COMMENT_FAB_BOTTOM_RESERVE = 96.dp

@Composable
private fun ArticleHeaderCard(
    article: ForumArticle,
    content: String,
    favoritePending: Boolean,
    onToggleFavorite: () -> Unit,
    onBlock: (() -> Unit)?,
    onUnblock: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showMore by remember { mutableStateOf(false) }
    val author = article.authorName?.trim().orEmpty()
    val body = content.trim()

    ForumSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        contentColor = LegadoTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ForumStatusChipRow(pinned = article.pinned, locked = article.locked)
            AppText(
                text = article.title.ifBlank { stringResource(R.string.forum_no_title) },
                style = LegadoTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ForumAvatar(name = article.authorName, size = ForumAvatarDefaults.LargeSize)
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = author.ifBlank { stringResource(R.string.forum_anonymous) },
                        style = LegadoTheme.typography.titleSmallEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    AppText(
                        text = formatForumActionTime(article),
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                        style = LegadoTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                ForumStatPair(
                    viewCount = article.viewCount,
                    commentCount = article.commentCount,
                )
            }
            if (content.isNotBlank()) {
                ForumDivider()
                SelectionContainer {
                    ForumMarkdownRenderer(markdown = content)
                }
            }
            ForumDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                Box {
                    SmallPlainButton(
                        onClick = { showMore = true },
                        icon = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.forum_more),
                    )
                    RoundDropdownMenu(
                        expanded = showMore,
                        onDismissRequest = { showMore = false },
                    ) {
                        RoundDropdownMenuItem(
                            text = stringResource(
                                if (article.favorited) R.string.forum_unfavorite else R.string.forum_favorite,
                            ),
                            isSelected = article.favorited,
                            enabled = !favoritePending,
                            leadingIcon = {
                                ForumMenuIcon(
                                    icon = if (article.favorited) {
                                        Icons.Filled.Star
                                    } else {
                                        Icons.Outlined.StarBorder
                                    },
                                    tint = if (article.favorited) {
                                        LegadoTheme.colorScheme.primary
                                    } else {
                                        LegadoTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            },
                            onClick = {
                                showMore = false
                                onToggleFavorite()
                            },
                        )
                        RoundDropdownMenuItem(
                            text = stringResource(R.string.forum_copy_body),
                            leadingIcon = { ForumMenuIcon(Icons.Default.ContentCopy) },
                            enabled = body.isNotBlank(),
                            onClick = {
                                showMore = false
                                context.sendToClip(body)
                            },
                        )
                        val shareTitle = article.title.trim().ifBlank {
                            stringResource(R.string.forum_no_title)
                        }
                        RoundDropdownMenuItem(
                            text = stringResource(R.string.share),
                            leadingIcon = { ForumMenuIcon(Icons.Default.Share) },
                            onClick = {
                                showMore = false
                                // 与网页分享一致：标题 + /p/{id} 规范链接
                                context.share("$shareTitle\n${NoveliaApiConfig.ForumOrigin}/p/${article.id}")
                            },
                        )
                        if (onBlock != null || onUnblock != null) {
                            // 服务端对被拉黑作者打 authorBlocked 标：菜单据此翻成解除拉黑
                            val authorBlocked = article.authorBlocked
                            RoundDropdownMenuItem(
                                text = stringResource(
                                    if (authorBlocked) R.string.forum_unblock else R.string.forum_block_user
                                ),
                                color = LegadoTheme.colorScheme.error,
                                leadingIcon = {
                                    ForumMenuIcon(
                                        icon = Icons.Outlined.Block,
                                        tint = LegadoTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    showMore = false
                                    if (authorBlocked) onUnblock?.invoke() else onBlock?.invoke()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForumMenuIcon(
    icon: ImageVector,
    tint: androidx.compose.ui.graphics.Color = LegadoTheme.colorScheme.onSurfaceVariant,
) {
    AppIcon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
        tint = tint,
    )
}
