package io.novelia.app.ui.book.info

import android.os.Build
import android.util.Log
import io.novelia.app.ui.widget.components.image.cover.DefaultCoverAspectRatio
import io.novelia.app.ui.widget.components.image.cover.boundedCoverAspectRatio
import io.novelia.app.ui.widget.components.image.cover.rememberCoverAspectRatio
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.novelia.app.BuildConfig
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.ImageLoader
import coil.size.Size
import io.novelia.app.R
import io.novelia.app.constant.BookType
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.help.book.pinnedFromVariable
import io.novelia.app.help.config.AppConfig
import io.novelia.app.ui.main.LocalDetailPaneBounds
import io.novelia.app.domain.model.ConflictBookSummary
import io.novelia.app.ui.book.info.comment.WebNovelCommentComposer
import io.novelia.app.ui.book.info.comment.WebNovelCommentIntent
import io.novelia.app.ui.book.info.comment.WebNovelCommentUiState
import io.novelia.app.ui.book.info.comment.WebNovelCommentHeader
import io.novelia.app.ui.book.info.comment.webNovelCommentItems
import io.novelia.app.ui.config.coverConfig.CoverConfig
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.main.bookshelf.RemoveFavoriteConfirmDialog
import io.novelia.app.ui.main.isBookWebSharedElementKey
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.LocalHazeState
import io.novelia.app.ui.theme.ProvideThemeOverride
import io.novelia.app.ui.theme.ThemeOverrideState
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.theme.fadingEdge
import io.novelia.app.ui.theme.rememberImageSeedColor
import io.novelia.app.ui.theme.rememberThemeOverride
import io.novelia.app.ui.theme.responsiveHazeEffectFixedStyle
import io.novelia.app.ui.widget.components.AppPullToRefresh
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.AnimatedFabSlot
import io.novelia.app.ui.widget.components.AppSmallCircleFab
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton
import io.novelia.app.ui.widget.components.card.GlassCard
import io.novelia.app.ui.widget.components.card.HighlightTagRow
import io.novelia.app.ui.widget.components.card.TextCard
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.image.cover.BookCoverImage
import io.novelia.app.ui.widget.components.image.cover.CoilBookCover
import io.novelia.app.ui.widget.components.log.AppLogSheet
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.progressIndicator.AppCircularProgressIndicator
import io.novelia.app.ui.widget.components.text.AnimatedTextLine
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarScrollBehavior
import io.novelia.app.ui.widget.components.topbar.M3GlassScrollBehavior
import io.novelia.app.ui.widget.components.topbar.MiuixGlassScrollBehavior
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.app.ui.widget.components.topbar.TopBarActionsRow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import androidx.compose.runtime.snapshotFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookInfoScreen(
    state: BookInfoUiState,
    onIntent: (BookInfoIntent) -> Unit,
    onBack: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    sharedCoverKey: String? = null,
    /** Route cover — theme before VM book state lands (list → detail). */
    coverPathHint: String? = null,
    originHint: String? = null,
    commentState: WebNovelCommentUiState? = null,
    onCommentIntent: (WebNovelCommentIntent) -> Unit = {},
    isTabletLayout: Boolean = false,
    /** 「书架操作」Sheet 里点其他副本：跳到该副本的详情页。 */
    onOpenCopy: (ConflictBookSummary) -> Unit = {},
) {
    val bookColorTheme = rememberBookInfoColorTheme(
        book = state.book,
        coverPathHint = coverPathHint,
        originHint = originHint,
    )

    BookInfoColorTheme(theme = bookColorTheme) {
        BookInfoScreenContent(
            state = state,
            onIntent = onIntent,
            onBack = onBack,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            sharedCoverKey = sharedCoverKey,
            commentState = commentState,
            onCommentIntent = onCommentIntent,
            isTabletLayout = isTabletLayout,
            onOpenCopy = onOpenCopy,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
private fun BookInfoScreenContent(
    state: BookInfoUiState,
    onIntent: (BookInfoIntent) -> Unit,
    onBack: () -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    sharedCoverKey: String?,
    commentState: WebNovelCommentUiState?,
    onCommentIntent: (WebNovelCommentIntent) -> Unit,
    isTabletLayout: Boolean,
    onOpenCopy: (ConflictBookSummary) -> Unit = {},
) {
    val isMiuix = ThemeResolver.isMiuixEngine(LegadoTheme.composeEngine)
    val scrollBehavior = if (isMiuix) {
        MiuixGlassScrollBehavior(MiuixScrollBehavior())
    } else {
        M3GlassScrollBehavior(TopAppBarDefaults.exitUntilCollapsedScrollBehavior())
    }
    val compactListState = rememberLazyListState()
    val primaryListState = rememberLazyListState()
    val commentsListState = rememberLazyListState()
    var showMenu by rememberSaveable { mutableStateOf(false) }

    val isNoveliaWeb = state.isNoveliaWebDetail
    val isNoveliaWenku = state.isNoveliaWenkuDetail
    val isNoveliaCloud = state.isNoveliaCloudDetail
    // 暂时废弃：本地书链路停用，webFile 书不再显示阅读 FAB 与操作行
    // （其「阅读/加入书架」原本的出口是下载导入 sheet）
    val isWebFileBook = (state.book?.type ?: 0) and BookType.webFile > 0
    val windowWidthDp = LocalConfiguration.current.screenWidthDp.toFloat()
    val detailPaneBounds = LocalDetailPaneBounds.current
    val availableWidthDp = detailPaneBounds?.widthDp ?: windowWidthDp
    val hostedInOuterPane = detailPaneBounds != null
    val splitLayout = shouldUseBookInfoSplitLayout(
        availableWidthDp = availableWidthDp,
        isTabletLayout = isTabletLayout,
        hasComments = isNoveliaCloud && commentState != null,
        hostedInOuterPane = hostedInOuterPane,
    )
    val commentsPaneWidthDp = resolveBookInfoCommentsPaneWidth(availableWidthDp)
    val webBottomBarWidthDp = resolveBookInfoWebBottomBarWidthDp(
        availableWidthDp = availableWidthDp,
        isTabletLayout = isTabletLayout,
        splitLayout = splitLayout,
        commentsPaneWidthDp = commentsPaneWidthDp,
    )
    val webBottomBarStartPaddingDp = resolveBookInfoWebBottomBarStartPaddingDp(
        availableWidthDp = availableWidthDp,
        isTabletLayout = isTabletLayout,
        splitLayout = splitLayout,
        commentsPaneWidthDp = commentsPaneWidthDp,
        paneLeftDp = detailPaneBounds?.leftDp ?: 0f,
    )
    val navigationBarsBottomDp = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
        .value
    val webBottomContentClearanceDp =
        resolveBookInfoWebBottomContentClearanceDp(navigationBarsBottomDp)
    val centerWideSingleColumn = isTabletLayout &&
        availableWidthDp >= BookInfoSplitMinWidthDp &&
        !splitLayout
    BackHandler(enabled = state.focusedVolumeAsin != null) {
        onIntent(BookInfoIntent.WenkuGalleryDismiss)
    }
    LaunchedEffect(
        if (splitLayout) commentsListState else compactListState,
        commentState?.comments?.size,
        commentState?.loading,
        commentState?.loadingMore,
        commentState?.appendError,
        commentState?.hasMore,
    ) {
        if (commentState == null || !isNoveliaCloud) return@LaunchedEffect
        snapshotFlow {
            val info = if (splitLayout) commentsListState.layoutInfo else compactListState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = info.totalItemsCount
            total > 0 && last >= total - 3
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd &&
                commentState.hasMore &&
                !commentState.loadingMore &&
                commentState.appendError == null &&
                !commentState.loading
            ) {
                onCommentIntent(WebNovelCommentIntent.LoadMore)
            }
        }
    }

    // Composer overlays the whole screen (including top bar), matching forum detail.
    Box(modifier = Modifier.fillMaxSize()) {
    AppScaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            BookInfoTransparentTopAppBar(
                state = state,
                showMenu = showMenu,
                onShowMenuChange = { showMenu = it },
                onMenuAction = { action ->
                    onIntent(BookInfoIntent.MenuAction(action))
                    if (isNoveliaCloud && action == BookInfoMenuAction.Refresh) {
                        onCommentIntent(WebNovelCommentIntent.Refresh)
                    }
                },
                onBackPressed = onBack,
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            if (!splitLayout) {
                val composing = commentState?.composing == true
                val showReadFab =
                    !isNoveliaWeb && !isWebFileBook && state.focusedVolumeAsin == null && !composing
                val showFavoriteFab = isNoveliaWenku && !composing
                val showScrollToTop by remember(compactListState, isNoveliaCloud, commentState, composing) {
                    derivedStateOf {
                        isNoveliaCloud &&
                            commentState != null &&
                            !composing &&
                            (compactListState.firstVisibleItemIndex > 0 ||
                                compactListState.firstVisibleItemScrollOffset > 240)
                    }
                }
                val fabScope = rememberCoroutineScope()
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AnimatedFabSlot(
                        visible = showScrollToTop,
                        modifier = Modifier.padding(bottom = if (isNoveliaWeb) 72.dp else 0.dp),
                    ) {
                        AppSmallCircleFab(
                            onClick = { fabScope.launch { compactListState.animateScrollToItem(0) } },
                            icon = Icons.Default.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.go_to_top),
                        )
                    }
                    AnimatedFabSlot(visible = showFavoriteFab) {
                        AppSmallCircleFab(
                            onClick = { onIntent(BookInfoIntent.ShelfClick) },
                            onLongClick = { onIntent(BookInfoIntent.GroupClick) },
                            icon = if (state.inBookshelf) Icons.Filled.Flag else Icons.Outlined.Flag,
                            contentDescription = stringResource(
                                if (state.inBookshelf) R.string.in_favorites else R.string.favorite,
                            ),
                        )
                    }
                    AnimatedFabSlot(visible = showReadFab) {
                        val readLabel = if (isNoveliaWenku) {
                            stringResource(
                                if (state.focusedVolumeAsin.isNullOrBlank()) {
                                    R.string.start_read
                                } else {
                                    R.string.read_this_volume
                                }
                            )
                        } else {
                            stringResource(R.string.reading)
                        }
                        ExtendedFloatingActionButton(
                            onClick = { onIntent(BookInfoIntent.ReadClick) },
                            containerColor = LegadoTheme.colorScheme.primaryContainer,
                            contentColor = LegadoTheme.colorScheme.onPrimaryContainer,
                            icon = { Icon(Icons.Default.Book, null) },
                            text = { Text(readLabel) },
                        )
                    }
                }
            }
        },
        alwaysDrawBehindBars = true,
    ) { paddingValues ->
        val book = state.book
        if (book == null) {
            Box(modifier = Modifier.fillMaxSize())
        } else {
            val floatingBarSurfaceColor = LegadoTheme.colorScheme.surface
            val floatingBarBackdrop = rememberLayerBackdrop {
                drawRect(floatingBarSurfaceColor)
                drawContent()
            }
            val useBottomBarLiquidGlass = ThemeConfig.useFloatingBottomBar &&
                ThemeConfig.useFloatingBottomBarLiquidGlass &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            Box(modifier = Modifier.fillMaxSize()) {
                if (!isNoveliaWeb) {
                    BookInfoBackdrop(
                        book = book,
                        commentsPaneWidth = if (splitLayout) commentsPaneWidthDp.dp else null,
                    )
                }
                AppPullToRefresh(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (useBottomBarLiquidGlass) {
                                Modifier.layerBackdrop(floatingBarBackdrop)
                            } else {
                                Modifier
                            }
                        ),
                    isRefreshing = state.isTocLoading,
                    onRefresh = {
                        onIntent(BookInfoIntent.MenuAction(BookInfoMenuAction.Refresh))
                        if (isNoveliaCloud) {
                            onCommentIntent(WebNovelCommentIntent.Refresh)
                        }
                    },
                    topPadding = paddingValues.calculateTopPadding()
                ) {
                    if (splitLayout && commentState != null) {
                        val paneFabScope = rememberCoroutineScope()
                        val composing = commentState.composing
                        val showPrimaryScrollToTop by remember(primaryListState) {
                            derivedStateOf {
                                primaryListState.firstVisibleItemIndex > 0 ||
                                    primaryListState.firstVisibleItemScrollOffset > 240
                            }
                        }
                        val showCommentsScrollToTop by remember(commentsListState) {
                            derivedStateOf {
                                commentsListState.firstVisibleItemIndex > 0 ||
                                    commentsListState.firstVisibleItemScrollOffset > 240
                            }
                        }
                        val showFavoriteFab = isNoveliaWenku && !composing
                        val showReadFab = !isNoveliaWeb &&
                            !isWebFileBook &&
                            state.focusedVolumeAsin == null &&
                            !composing
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    start = 24.dp,
                                    top = paddingValues.calculateTopPadding() + 8.dp,
                                    end = 24.dp,
                                ),
                            horizontalArrangement = Arrangement.spacedBy(BookInfoPaneGapDp.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            ) {
                                LazyColumn(
                                    state = primaryListState,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxHeight()
                                        .widthIn(max = BookInfoMaxContentWidthDp.dp)
                                        .fillMaxWidth(),
                                    contentPadding = PaddingValues(
                                        bottom = if (isNoveliaWeb) {
                                            webBottomContentClearanceDp.dp
                                        } else {
                                            paddingValues.calculateBottomPadding() +
                                                if (isNoveliaWenku) 168.dp else 88.dp
                                        },
                                    ),
                                ) {
                                    bookInfoPrimaryItems(
                                        state = state,
                                        book = book,
                                        onIntent = onIntent,
                                        commentState = commentState,
                                        onCommentIntent = onCommentIntent,
                                        includeComments = false,
                                        sharedTransitionScope = sharedTransitionScope,
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        sharedCoverKey = sharedCoverKey,
                                        isNoveliaWeb = isNoveliaWeb,
                                        isNoveliaWenku = isNoveliaWenku,
                                        isWebFileBook = isWebFileBook,
                                    )
                                }
                                AnimatedFabSlot(
                                    visible = showPrimaryScrollToTop,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp),
                                ) {
                                    SmallTonalButton(
                                        onClick = {
                                            paneFabScope.launch {
                                                primaryListState.animateScrollToItem(0)
                                            }
                                        },
                                        icon = Icons.Default.KeyboardArrowUp,
                                        contentDescription = stringResource(
                                            R.string.book_info_scroll_primary_to_top,
                                        ),
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(
                                            end = 8.dp,
                                            bottom = paddingValues.calculateBottomPadding() + 16.dp,
                                        ),
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    AnimatedFabSlot(visible = showFavoriteFab) {
                                        AppSmallCircleFab(
                                            onClick = { onIntent(BookInfoIntent.ShelfClick) },
                                            onLongClick = { onIntent(BookInfoIntent.GroupClick) },
                                            icon = if (state.inBookshelf) {
                                                Icons.Filled.Flag
                                            } else {
                                                Icons.Outlined.Flag
                                            },
                                            contentDescription = stringResource(
                                                if (state.inBookshelf) {
                                                    R.string.in_favorites
                                                } else {
                                                    R.string.favorite
                                                },
                                            ),
                                        )
                                    }
                                    AnimatedFabSlot(visible = showReadFab) {
                                        val readLabel = stringResource(
                                            if (state.focusedVolumeAsin.isNullOrBlank()) {
                                                if (isNoveliaWenku) {
                                                    R.string.start_read
                                                } else {
                                                    R.string.reading
                                                }
                                            } else {
                                                R.string.read_this_volume
                                            },
                                        )
                                        ExtendedFloatingActionButton(
                                            onClick = { onIntent(BookInfoIntent.ReadClick) },
                                            containerColor = LegadoTheme.colorScheme.primaryContainer,
                                            contentColor = LegadoTheme.colorScheme.onPrimaryContainer,
                                            icon = { Icon(Icons.Default.Book, null) },
                                            text = { Text(readLabel) },
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .width(commentsPaneWidthDp.dp)
                                    .fillMaxHeight()
                                    .background(LegadoTheme.colorScheme.surface),
                            ) {
                                WebNovelCommentHeader(
                                    state = commentState,
                                    onIntent = onCommentIntent,
                                    fillSurface = true,
                                    showScrollToTop = showCommentsScrollToTop,
                                    onScrollToTop = {
                                        paneFabScope.launch {
                                            commentsListState.animateScrollToItem(0)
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
                                        bottom = paddingValues.calculateBottomPadding() +
                                            if (isNoveliaWeb) 96.dp else 88.dp,
                                    ),
                                ) {
                                    webNovelCommentItems(
                                        state = commentState,
                                        onIntent = onCommentIntent,
                                        fillSurface = true,
                                        includeHeader = false,
                                    )
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            LazyColumn(
                                state = compactListState,
                                modifier = if (centerWideSingleColumn) {
                                    Modifier
                                        .fillMaxHeight()
                                        .widthIn(max = BookInfoMaxContentWidthDp.dp)
                                        .fillMaxWidth()
                                } else {
                                    Modifier.fillMaxSize()
                                },
                                contentPadding = PaddingValues(
                                    top = paddingValues.calculateTopPadding() + 8.dp,
                                    bottom = when {
                                        isNoveliaWeb -> webBottomContentClearanceDp.dp
                                        isNoveliaWenku -> paddingValues.calculateBottomPadding() + 168.dp
                                        else -> paddingValues.calculateBottomPadding() + 88.dp
                                    },
                                ),
                            ) {
                                bookInfoPrimaryItems(
                                    state = state,
                                    book = book,
                                    onIntent = onIntent,
                                    commentState = commentState,
                                    onCommentIntent = onCommentIntent,
                                    includeComments = true,
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    sharedCoverKey = sharedCoverKey,
                                    isNoveliaWeb = isNoveliaWeb,
                                    isNoveliaWenku = isNoveliaWenku,
                                    isWebFileBook = isWebFileBook,
                                )
                            }
                        }
                    }
                }
                // The detail page owns its actions in both presentations. In a split pane this
                // composable is already inside the right Scene graphics layer; publishing a
                // second snapshot to the host was the source of the missing/twitching bar.
                AnimatedVisibility(
                        visible = isNoveliaWeb && commentState?.composing != true,
                        enter = if (hostedInOuterPane) {
                            EnterTransition.None
                        } else {
                            fadeIn() + scaleIn(initialScale = 0.96f)
                        },
                        exit = if (hostedInOuterPane) {
                            ExitTransition.None
                        } else {
                            fadeOut() + scaleOut(targetScale = 0.96f)
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            NoveliaWebBookInfoBottomBar(
                                inBookshelf = state.inBookshelf,
                                canContinueRead = (state.book?.durChapterIndex ?: 0) > 0,
                                onReadClick = { onIntent(BookInfoIntent.ReadClick) },
                                onTocClick = { onIntent(BookInfoIntent.TocClick) },
                                onShelfClick = { onIntent(BookInfoIntent.ShelfClick) },
                                onShelfLongClick = { onIntent(BookInfoIntent.GroupClick) },
                                backdrop = floatingBarBackdrop,
                                splitPane = hostedInOuterPane,
                                modifier = if (hostedInOuterPane) {
                                    Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                } else if (webBottomBarWidthDp != null) {
                                    Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(start = webBottomBarStartPaddingDp.dp)
                                        .requiredWidth(webBottomBarWidthDp.dp)
                                } else {
                                    Modifier.align(Alignment.BottomCenter)
                                },
                            )
                        }
                }
            }
        }
    }

        if (isNoveliaCloud && commentState != null) {
            WebNovelCommentComposer(
                state = commentState,
                onIntent = onCommentIntent,
                modifier = Modifier.fillMaxSize(),
                tabletLayout = splitLayout,
            )
            AppAlertDialog(
                show = commentState.pendingDeleteCommentId != null,
                onDismissRequest = {
                    onCommentIntent(WebNovelCommentIntent.CancelDeleteComment)
                },
                title = stringResource(R.string.forum_delete_comment),
                text = stringResource(R.string.forum_delete_comment_confirm),
                confirmText = stringResource(R.string.delete),
                onConfirm = {
                    onCommentIntent(WebNovelCommentIntent.ConfirmDeleteComment)
                },
                dismissText = stringResource(R.string.cancel),
                onDismiss = {
                    onCommentIntent(WebNovelCommentIntent.CancelDeleteComment)
                },
            )
        }
    }

    val currentSheet = state.sheet
    var renderedSheet by remember { mutableStateOf<BookInfoSheet>(BookInfoSheet.None) }

    LaunchedEffect(currentSheet) {
        if (currentSheet == BookInfoSheet.None) {
            delay(300)
            renderedSheet = BookInfoSheet.None
        } else {
            renderedSheet = currentSheet
        }
    }

    when (val sheet = renderedSheet) {
        BookInfoSheet.None -> Unit
        BookInfoSheet.CoverPicker -> ChangeCoverSheet(
            show = currentSheet == BookInfoSheet.CoverPicker,
            name = state.book?.name.orEmpty(),
            author = state.book?.author.orEmpty(),
            onDismissRequest = { onIntent(BookInfoIntent.DismissSheet) },
            onSelect = { onIntent(BookInfoIntent.SelectCover(it)) },
        )
        BookInfoSheet.GroupPicker -> {
            val groups by koinInject<io.novelia.app.data.repository.BookGroupRepository>().flowSelect().collectAsStateWithLifecycle(initialValue = emptyList())
            GroupSelectSheet(
                show = currentSheet == BookInfoSheet.GroupPicker,
                groups = groups,
                currentGroupId = state.book?.group ?: 0L,
                onDismissRequest = { onIntent(BookInfoIntent.DismissSheet) },
                onConfirm = { onIntent(BookInfoIntent.SelectGroup(it)) },
            )
        }
        BookInfoSheet.FavoredFolderPicker -> {
            val book = state.book
            val kind = when (book?.origin) {
                NoveliaBookMirror.ORIGIN_WENKU ->
                    io.novelia.app.domain.novelia.NoveliaContentKind.Wenku
                else ->
                    io.novelia.app.domain.novelia.NoveliaContentKind.Web
            }
            io.novelia.app.ui.main.bookshelf.FavoredFolderPickerSheet(
                show = currentSheet == BookInfoSheet.FavoredFolderPicker,
                kind = kind,
                currentFavoredId = book?.favoredId,
                title = stringResource(
                    if (state.inBookshelf) R.string.bookshelf_move_to_favored
                    else R.string.bookshelf_select_favored
                ),
                onDismissRequest = { onIntent(BookInfoIntent.DismissSheet) },
                onConfirm = {
                    onIntent(BookInfoIntent.SelectFavoredFolder(it))
                },
                isLoggedIn = state.isLoggedIn,
                onCreate = { title, onCreated ->
                    onIntent(BookInfoIntent.CreateFavoredFolder(title, onCreated))
                },
                onDelete = { id ->
                    onIntent(BookInfoIntent.DeleteFavoredFolder(id))
                },
            )
        }
        BookInfoSheet.ShelfActions -> {
            ShelfActionsSheet(
                show = currentSheet == BookInfoSheet.ShelfActions,
                copies = state.shelfCopies,
                onOpenCopy = { copy ->
                    onIntent(BookInfoIntent.DismissSheet)
                    onOpenCopy(copy)
                },
                onGroup = {
                    onIntent(BookInfoIntent.DismissSheet)
                    onIntent(BookInfoIntent.GroupClick)
                },
                onDelete = {
                    onIntent(BookInfoIntent.DismissSheet)
                    onIntent(BookInfoIntent.DeleteCurrentBook)
                },
                onDismissRequest = { onIntent(BookInfoIntent.DismissSheet) },
            )
        }
        BookInfoSheet.ReadRecord -> BookReadRecordSheet(
            show = currentSheet == BookInfoSheet.ReadRecord,
            totalReadTime = state.readRecordTotalTime,
            timelineDays = state.readRecordTimelineDays,
            onDismissRequest = { onIntent(BookInfoIntent.DismissSheet) },
        )
        is BookInfoSheet.WebFiles -> WebFileSheet(
            show = currentSheet is BookInfoSheet.WebFiles,
            files = state.webFiles,
            title = stringResource(R.string.download_and_import_file),
            onDismissRequest = { onIntent(BookInfoIntent.DismissSheet) },
            onSelect = { onIntent(BookInfoIntent.SelectWebFile(it, sheet.openAfterImport)) },
        )
        is BookInfoSheet.ArchiveEntries -> WebFileSheet(
            show = currentSheet is BookInfoSheet.ArchiveEntries,
            files = sheet.entries.map { BookInfoWebFile(it, it) },
            title = stringResource(R.string.import_select_book),
            onDismissRequest = { onIntent(BookInfoIntent.DismissSheet) },
            onSelect = {
                onIntent(
                    BookInfoIntent.SelectArchiveEntry(
                        archiveUri = sheet.archiveUri,
                        entryName = it.name,
                        openAfterImport = sheet.openAfterImport,
                    )
                )
            },
        )
    }

    BookInfoDialogs(state = state, onIntent = onIntent)
}

@Composable
private fun BookInfoColorTheme(
    theme: ThemeOverrideState?,
    content: @Composable () -> Unit,
) {
    ProvideThemeOverride(theme = theme, content = content)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BookInfoTransparentTopAppBar(
    state: BookInfoUiState,
    showMenu: Boolean,
    onShowMenuChange: (Boolean) -> Unit,
    onMenuAction: (BookInfoMenuAction) -> Unit,
    onBackPressed: () -> Unit,
    scrollBehavior: GlassTopAppBarScrollBehavior,
) {
    val hazeState = LocalHazeState.current
    val isMiuix = ThemeResolver.isMiuixEngine(LegadoTheme.composeEngine)
    val collapsedColor = if (isMiuix) {
        GlassTopAppBarDefaults.getMiuixAppBarColor()
    } else {
        GlassTopAppBarDefaults.scrolledContainerColor()
    }
    val collapsedFraction = scrollBehavior.collapsedFraction.coerceIn(0f, 1f)
    val isAtTop = collapsedFraction <= 0.001f
    // Fade title in as the bar collapses / page scrolls down.
    val titleAlpha = ((collapsedFraction - 0.12f) / 0.45f).coerceIn(0f, 1f)
    val bookTitle = state.noveliaWenkuDetail?.titlePrimary
        ?.takeIf { it.isNotBlank() }
        ?: state.noveliaWebDetail?.titlePrimary
            ?.takeIf { it.isNotBlank() }
        ?: state.book?.name.orEmpty()
    val resolvedColor = if (isAtTop) Color.Transparent else collapsedColor
    val topBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = resolvedColor,
        scrolledContainerColor = resolvedColor,
    )

    if (isMiuix) {
        MiuixTopAppBar(
            modifier = hazeState?.let { Modifier.responsiveHazeEffectFixedStyle(it) } ?: Modifier,
            title = if (titleAlpha > 0.01f) bookTitle else "",
            subtitle = "",
            navigationIcon = {
                TopBarNavigationButton(onClick = onBackPressed)
            },
            actions = {
                BookInfoTopBarActions(
                    state = state,
                    showMenu = showMenu,
                    onShowMenuChange = onShowMenuChange,
                    onMenuAction = onMenuAction,
                )
            },
            color = resolvedColor,
            scrollBehavior = (scrollBehavior as? MiuixGlassScrollBehavior)?.miuixBehavior,
        )
    } else {
        MediumFlexibleTopAppBar(
            modifier = hazeState?.let { Modifier.responsiveHazeEffectFixedStyle(it) } ?: Modifier,
            title = {
                Text(
                    text = bookTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer { alpha = titleAlpha },
                )
            },
            navigationIcon = {
                TopBarNavigationButton(onClick = onBackPressed)
            },
            actions = {
                Box(modifier = Modifier.padding(end = 12.dp)) {
                    TopBarActionsRow {
                        BookInfoTopBarActions(
                            state = state,
                            showMenu = showMenu,
                            onShowMenuChange = onShowMenuChange,
                            onMenuAction = onMenuAction,
                        )
                    }
                }
            },
            scrollBehavior = (scrollBehavior as? M3GlassScrollBehavior)?.m3Behavior,
            colors = topBarColors,
        )
    }
}

@Composable
private fun rememberBookInfoColorTheme(
    book: BookInfoBookUi?,
    coverPathHint: String? = null,
    originHint: String? = null,
): ThemeOverrideState? {
    // Prefer live book cover; fall back to nav arg so theme is ready on first detail frame.
    val coverPath = book?.coverPath?.takeIf { it.isNotBlank() } ?: coverPathHint
    if (BuildConfig.DEBUG) {
        Log.d("WenkuSeedDiag", "rememberBookInfoColorTheme: bookCover=${book?.coverPath}, hint=$coverPathHint, resolved=$coverPath, origin=${book?.origin ?: originHint}")
    }
    val useDefaultCover = AppConfig.useDefaultCover || coverPath == "use_default_cover"
    if (useDefaultCover || coverPath.isNullOrBlank()) return null

    val imageLoader = koinInject<ImageLoader>()
    val sourceOrigin = book?.origin ?: originHint
    val loadOnlyWifi = CoverConfig.loadCoverOnlyWifi
    val requestKey = remember(coverPath, sourceOrigin, loadOnlyWifi) {
        listOf(coverPath, sourceOrigin, loadOnlyWifi)
    }

    val seedColor = rememberImageSeedColor(
        imageLoader = imageLoader,
        data = coverPath,
        requestKey = requestKey,
    ) {
        setParameter("sourceOrigin", sourceOrigin)
        setParameter("loadOnlyWifi", loadOnlyWifi)
    }

    return rememberThemeOverride(seedColor)
}

private fun LazyListScope.bookInfoPrimaryItems(
    state: BookInfoUiState,
    book: BookInfoBookUi,
    onIntent: (BookInfoIntent) -> Unit,
    commentState: WebNovelCommentUiState?,
    onCommentIntent: (WebNovelCommentIntent) -> Unit,
    includeComments: Boolean,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    sharedCoverKey: String?,
    isNoveliaWeb: Boolean,
    isNoveliaWenku: Boolean,
    isWebFileBook: Boolean,
) {
    if (isNoveliaWeb) {
        val webDetail = state.noveliaWebDetail
        if (webDetail != null) {
            item(key = "web-detail") {
                NoveliaWebBookInfoBody(
                    detail = webDetail,
                    isDetailLoading = state.isDetailLoading,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    sharedCardKey = sharedCoverKey
                        ?.takeIf { isBookWebSharedElementKey(it) },
                    onAuthorClick = { author ->
                        onIntent(BookInfoIntent.AuthorClick(author = author))
                    },
                    onTagClick = {
                        onIntent(BookInfoIntent.SearchTagClick(it))
                    },
                )
            }
        }
        if (includeComments && commentState != null) {
            webNovelCommentItems(
                state = commentState,
                onIntent = onCommentIntent,
            )
        }
    } else {
        item {
            BookInfoHeader(
                book = book,
                highlightedTags = state.highlightedTags,
                kindLabels = state.kindLabels,
                groupNames = state.groupNames,
                titlePrimary = state.noveliaWenkuDetail?.titlePrimary,
                titleSecondary = state.noveliaWenkuDetail?.titleSecondary,
                artistLabel = state.noveliaWenkuDetail?.artist,
                publisherLabel = state.noveliaWenkuDetail?.publisherLabel,
                authorWithLabel = isNoveliaWenku,
                hideOrigin = isNoveliaWenku,
                compactWenkuHeader = isNoveliaWenku,
                wrapKindLabels = isNoveliaWenku,
                onCoverClick = { onIntent(BookInfoIntent.CoverClick) },
                onCoverLongClick = { onIntent(BookInfoIntent.CoverLongClick) },
                onAuthorClick = { author, longClick ->
                    onIntent(
                        BookInfoIntent.AuthorClick(
                            author = author,
                            longClick = longClick,
                        ),
                    )
                },
                onBookNameClick = { onIntent(BookInfoIntent.BookNameClick(it)) },
                onTagClick = { onIntent(BookInfoIntent.SearchTagClick(it)) },
                onArtistClick = { onIntent(BookInfoIntent.SearchArtistClick(it)) },
                onPublisherClick = {
                    onIntent(BookInfoIntent.SearchPublisherClick(it))
                },
                onOriginClick = { onIntent(BookInfoIntent.OriginClick) },
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                // Web card keys belong to web detail body; cover only for real cover shared.
                sharedCoverKey = sharedCoverKey
                    ?.takeUnless { isBookWebSharedElementKey(it) },
            )
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(color = LegadoTheme.colorScheme.surface)
                    .padding(bottom = if (isNoveliaWenku) 8.dp else 24.dp),
            ) {
                if (!isNoveliaWenku) {
                    BookInfoActions(
                        inBookshelf = state.inBookshelf,
                        // 暂时废弃：未加架的 webFile 书其加架按钮=下载导入入口，不显示
                        showShelfAction = !(isWebFileBook && !state.inBookshelf),
                        onShelfClick = { onIntent(BookInfoIntent.ShelfClick) },
                        onTocClick = { onIntent(BookInfoIntent.TocClick) },
                        onGroupClick = { onIntent(BookInfoIntent.GroupClick) },
                        onReadRecordClick = { onIntent(BookInfoIntent.ReadRecordClick) },
                    )
                }
                BookInfoSummary(
                    book = book,
                    isDetailLoading = state.isDetailLoading,
                    hasChapters = state.hasChapters,
                    onRemarkClick = { onIntent(BookInfoIntent.RemarkClick) },
                    bottomPadding = if (isNoveliaWenku) 8.dp else 120.dp,
                    showReadingProgress = !isNoveliaWenku,
                )
                val wenkuDetail = state.noveliaWenkuDetail
                if (isNoveliaWenku && wenkuDetail != null) {
                    NoveliaWenkuBookInfoExtras(
                        detail = wenkuDetail,
                        readerSettings = state.noveliaWenkuReaderSettings,
                        availableEngines = state.noveliaWenkuAvailableEngines,
                        loadingVolumeAsin = state.loadingVolumeAsin,
                        focusedVolumeAsin = state.focusedVolumeAsin,
                        volumeProgress = state.volumeProgress,
                        onReadClick = {
                            onIntent(BookInfoIntent.ReadClick)
                        },
                        onGalleryDismiss = {
                            onIntent(BookInfoIntent.WenkuGalleryDismiss)
                        },
                        onReaderSettingsChange = { settings ->
                            onIntent(
                                BookInfoIntent.UpdateWenkuReaderSettings(settings),
                            )
                        },
                        onWebNovelClick = {
                            onIntent(BookInfoIntent.WenkuWebNovelClick)
                        },
                        onVolumeClick = { asin ->
                            onIntent(BookInfoIntent.WenkuVolumeClick(asin))
                        },
                        onVolumeCoverLongClick = { cover ->
                            onIntent(BookInfoIntent.WenkuVolumeCoverLongClick(cover))
                        },
                    )
                }
            }
        }
        if (includeComments && isNoveliaWenku && commentState != null) {
            webNovelCommentItems(
                state = commentState,
                onIntent = onCommentIntent,
                fillSurface = true,
            )
        }
    }
}

@Composable
private fun BookInfoTopBarActions(
    state: BookInfoUiState,
    showMenu: Boolean,
    onShowMenuChange: (Boolean) -> Unit,
    onMenuAction: (BookInfoMenuAction) -> Unit,
) {
    if (state.inBookshelf && !state.isNoveliaCloudDetail) {
        TopBarActionButton(
            onClick = { onMenuAction(BookInfoMenuAction.Edit) },
            imageVector = Icons.Default.Edit,
        contentDescription = stringResource(R.string.edit)
        )
    }
    TopBarActionButton(
        onClick = { onMenuAction(BookInfoMenuAction.Share) },
        imageVector = Icons.Default.Share,
        contentDescription = stringResource(R.string.share)
    )
    TopBarActionButton(
        onClick = { onShowMenuChange(true) },
        imageVector = Icons.Default.MoreVert,
        contentDescription = stringResource(R.string.more_setting)
    )
    BookInfoOverflowMenu(
        expanded = showMenu,
        onDismissRequest = { onShowMenuChange(false) },
        state = state,
        onMenuAction = {
            onShowMenuChange(false)
            onMenuAction(it)
        }
    )
}

@Composable
private fun BookInfoBackdrop(
    book: BookInfoBookUi,
    commentsPaneWidth: Dp? = null,
) {
    val seedOverlay = lerp(
        LegadoTheme.colorScheme.secondaryContainer,
        LegadoTheme.seedColor,
        0.42f
    )
    val surface = LegadoTheme.colorScheme.surface
    val verticalFadeEnd = if (commentsPaneWidth != null) {
        with(LocalDensity.current) { 480.dp.toPx() }
    } else {
        Float.POSITIVE_INFINITY
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (commentsPaneWidth != null) {
                    Modifier.drawWithCache {
                        // Reach the comment surface before the gap, so neither pane has a hard edge.
                        val fadeEnd = size.width -
                            (commentsPaneWidth + 24.dp + BookInfoPaneGapDp.dp).toPx()
                        val fadeStart = (fadeEnd - 160.dp.toPx()).coerceAtLeast(0f)
                        val fade = if (layoutDirection == LayoutDirection.Ltr) {
                            Brush.horizontalGradient(
                                colors = listOf(surface.copy(alpha = 0f), surface),
                                startX = fadeStart,
                                endX = fadeEnd,
                            )
                        } else {
                            Brush.horizontalGradient(
                                colors = listOf(surface, surface.copy(alpha = 0f)),
                                startX = size.width - fadeEnd,
                                endX = size.width - fadeStart,
                            )
                        }
                        onDrawWithContent {
                            drawContent()
                            drawRect(fade)
                        }
                    }
                } else {
                    Modifier
                }
            ),
    ) {
        BookCoverImage(
            name = book.name,
            author = book.author,
            path = book.coverPath,
            sourceOrigin = book.origin,
            memoryCacheKey = book.coverPath?.let { "$it#book-info-backdrop" },
            modifier = Modifier
                .fillMaxWidth()
                .height(480.dp)
                .blur(24.dp),
            contentScale = ContentScale.Crop,
            showLoadingPlaceholder = false,
            warmSeedColor = true,
            requestBuilder = {
                size(Size(384, 384))
            },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(seedOverlay.copy(alpha = 0.34f))
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.20f to seedOverlay.copy(alpha = 0.10f),
                            0.40f to seedOverlay.copy(alpha = 0.18f),
                            0.60f to LegadoTheme.colorScheme.surface.copy(alpha = 0.85f),
                            0.80f to LegadoTheme.colorScheme.surface,
                            1f to LegadoTheme.colorScheme.surface,
                        ),
                        endY = verticalFadeEnd,
                    )
                )
        )
    }
}

@Composable
private fun BookInfoOverflowMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    state: BookInfoUiState,
    onMenuAction: (BookInfoMenuAction) -> Unit,
) {
    val book = state.book
    RoundDropdownMenu(expanded = expanded, onDismissRequest = onDismissRequest) {
        if (state.inBookshelf && !state.isNoveliaCloudDetail) {
            RoundDropdownMenuItem(
                text = stringResource(R.string.edit),
                onClick = { onMenuAction(BookInfoMenuAction.Edit) }
            )
        }
        RoundDropdownMenuItem(
            text = stringResource(R.string.refresh),
            onClick = { onMenuAction(BookInfoMenuAction.Refresh) }
        )
        RoundDropdownMenuItem(
            text = stringResource(R.string.read_record),
            onClick = { onMenuAction(BookInfoMenuAction.ReadRecord) }
        )
        if (state.inBookshelf && book != null) {
            RoundDropdownMenuItem(
                text = stringResource(R.string.book_disable_read_record),
                onClick = { onMenuAction(BookInfoMenuAction.ToggleReadRecordDisabled) },
                isSelected = book.disableReadRecord,
            )
        }
        RoundDropdownMenuItem(
            text = stringResource(R.string.to_top),
            onClick = { onMenuAction(BookInfoMenuAction.Top) },
            isSelected = book?.variable?.let { pinnedFromVariable(it) } == true
        )
        if (book?.isLocal == false && !NoveliaBookMirror.isNoveliaOrigin(book.origin)){
            RoundDropdownMenuItem(
                text = stringResource(R.string.allow_update),
                onClick = { onMenuAction(BookInfoMenuAction.ToggleCanUpdate) },
                isSelected = book.canUpdate
            )
        }
        if (book?.isLocal == true && book.type and BookType.text > 0) {
            RoundDropdownMenuItem(
                text = stringResource(R.string.split_long_chapter),
                onClick = { onMenuAction(BookInfoMenuAction.ToggleSplitLongChapter) },
                isSelected = book.splitLongChapter
            )
        }
        RoundDropdownMenuItem(
            text = stringResource(R.string.delete_alert),
            onClick = { onMenuAction(BookInfoMenuAction.ToggleDeleteAlert) },
            isSelected = state.deleteAlertEnabled
        )
        RoundDropdownMenuItem(
            text = stringResource(R.string.clear_cache),
            onClick = { onMenuAction(BookInfoMenuAction.ClearCache) }
        )
        RoundDropdownMenuItem(
            text = stringResource(R.string.log),
            onClick = { onMenuAction(BookInfoMenuAction.ShowLog) }
        )
    }
}

@Composable
private fun BookInfoHeader(
    book: BookInfoBookUi,
    highlightedTags: List<HighlightedTag>,
    kindLabels: List<String>,
    groupNames: String?,
    titlePrimary: String? = null,
    titleSecondary: String? = null,
    artistLabel: String? = null,
    publisherLabel: String? = null,
    authorWithLabel: Boolean = false,
    hideOrigin: Boolean = false,
    compactWenkuHeader: Boolean = false,
    wrapKindLabels: Boolean = false,
    onCoverClick: () -> Unit,
    onCoverLongClick: () -> Unit,
    onAuthorClick: (author: String, longClick: Boolean) -> Unit,
    onBookNameClick: (Boolean) -> Unit,
    onTagClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onPublisherClick: (String) -> Unit,
    onOriginClick: () -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    sharedCoverKey: String?,
) {
    val displayTitlePrimary = titlePrimary?.takeIf { it.isNotBlank() } ?: book.name
    val displayTitleSecondary = titleSecondary?.takeIf { it.isNotBlank() && it != displayTitlePrimary }
    val bilingualTitle = displayTitleSecondary != null
    val coverWidth = if (compactWenkuHeader) 128.dp else 112.dp
    val adapt = !CoverConfig.restrictCoverRatio && !CoverConfig.useDefaultCover
    val coverRatio = rememberCoverAspectRatio(book.coverPath, adapt)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        lerp(LegadoTheme.colorScheme.surface, LegadoTheme.seedColor, 0.08f)
                            .copy(alpha = 0.5f),
                        LegadoTheme.colorScheme.surface,
                    )
                )
            )
            .padding(top = 16.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .width(coverWidth)
                        .combinedClickable(onClick = onCoverClick, onLongClick = onCoverLongClick)
                ) {
                    CoilBookCover(
                        name = displayTitlePrimary,
                        author = book.author,
                        path = book.coverPath,
                        sourceOrigin = book.origin,
                        modifier = Modifier
                            .width(coverWidth),
                        aspectRatio = if (adapt) boundedCoverAspectRatio(coverRatio.floatValue) else DefaultCoverAspectRatio,
                        onImageAspectRatio = if (adapt) { value -> coverRatio.floatValue = value } else null,
                        showLoadingPlaceholder = sharedCoverKey == null,
                        warmSeedColor = true,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        sharedCoverKey = sharedCoverKey
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (bilingualTitle || compactWenkuHeader) {
                                Modifier
                            } else {
                                Modifier
                                    .align(Alignment.CenterVertically)
                                    .padding(top = 8.dp, bottom = 8.dp)
                            }
                        ),
                    verticalArrangement = Arrangement.spacedBy(if (compactWenkuHeader) 8.dp else 4.dp)
                ) {
                    var showTitleMenu by remember { mutableStateOf(false) }
                    var isTitleExpanded by rememberSaveable { mutableStateOf(false) }
                    var primaryTitleOverflow by remember(displayTitlePrimary) { mutableStateOf(false) }
                    var secondaryTitleOverflow by remember(displayTitleSecondary) { mutableStateOf(false) }
                    val collapsedPrimaryLines = when {
                        compactWenkuHeader && bilingualTitle -> 3
                        bilingualTitle -> 4
                        else -> 2
                    }
                    val collapsedSecondaryLines = if (compactWenkuHeader) 2 else 3
                    val canToggleTitle =
                        isTitleExpanded || primaryTitleOverflow || secondaryTitleOverflow
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box {
                            AnimatedTextLine(
                                text = displayTitlePrimary,
                                style = if (compactWenkuHeader) {
                                    LegadoTheme.typography.titleLarge
                                } else {
                                    LegadoTheme.typography.headlineSmall
                                },
                                fontWeight = FontWeight.Bold,
                                maxLines = if (isTitleExpanded) Int.MAX_VALUE else collapsedPrimaryLines,
                                overflow = if (isTitleExpanded) {
                                    TextOverflow.Clip
                                } else {
                                    TextOverflow.Ellipsis
                                },
                                onTextLayout = { result ->
                                    if (!isTitleExpanded) {
                                        primaryTitleOverflow = result.hasVisualOverflow
                                    }
                                },
                                modifier = Modifier.combinedClickable(
                                    onClick = {
                                        if (canToggleTitle) {
                                            isTitleExpanded = !isTitleExpanded
                                        }
                                    },
                                    onLongClick = { showTitleMenu = true }
                                )
                            )
                            RoundDropdownMenu(
                                expanded = showTitleMenu,
                                onDismissRequest = { showTitleMenu = false }
                            ) {
                                RoundDropdownMenuItem(
                                    text = stringResource(R.string.search),
                                    onClick = {
                                        showTitleMenu = false
                                        onBookNameClick(true)
                                    }
                                )
                            }
                        }
                        if (displayTitleSecondary != null) {
                            AnimatedTextLine(
                                text = displayTitleSecondary,
                                style = if (compactWenkuHeader) {
                                    LegadoTheme.typography.bodyMedium
                                } else {
                                    LegadoTheme.typography.titleMedium
                                },
                                color = LegadoTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (isTitleExpanded) Int.MAX_VALUE else collapsedSecondaryLines,
                                overflow = if (isTitleExpanded) {
                                    TextOverflow.Clip
                                } else {
                                    TextOverflow.Ellipsis
                                },
                                onTextLayout = { result ->
                                    if (!isTitleExpanded) {
                                        secondaryTitleOverflow = result.hasVisualOverflow
                                    }
                                },
                                modifier = Modifier.combinedClickable(
                                    onClick = {
                                        if (canToggleTitle) {
                                            isTitleExpanded = !isTitleExpanded
                                        }
                                    },
                                    onLongClick = { showTitleMenu = true }
                                )
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val authorNames = splitMetaLabels(book.realAuthor)
                        if (authorWithLabel && authorNames.isNotEmpty()) {
                            InlineMetaNameRow(
                prefix = stringResource(R.string.ui_label_author_prefix),
                                values = authorNames,
                                prefixStyle = if (compactWenkuHeader) {
                                    LegadoTheme.typography.labelLarge
                                } else {
                                    LegadoTheme.typography.bodyLarge
                                },
                                onValueClick = { onAuthorClick(it, false) },
                            )
                        } else {
                            AnimatedTextLine(
                                text = stringResource(R.string.author_show, book.realAuthor),
                                style = if (compactWenkuHeader) {
                                    LegadoTheme.typography.labelLarge
                                } else {
                                    LegadoTheme.typography.bodyLarge
                                },
                                color = LegadoTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.combinedClickable(
                                    onClick = { onAuthorClick(book.realAuthor, false) },
                                    onLongClick = { onAuthorClick(book.realAuthor, true) },
                                ),
                            )
                        }
                        val artists = artistLabel?.let(::splitMetaLabels).orEmpty()
                        if (artists.isNotEmpty()) {
                            InlineMetaNameRow(
                prefix = stringResource(R.string.ui_label_illustrator_prefix),
                                values = artists,
                                prefixStyle = LegadoTheme.typography.labelMedium,
                                onValueClick = onArtistClick,
                            )
                        }
                        val publishers = publisherLabel?.let(::splitMetaLabels).orEmpty()
                        if (publishers.isNotEmpty()) {
                            InlineMetaNameRow(
                prefix = stringResource(R.string.ui_label_publisher_prefix),
                                values = publishers,
                                prefixStyle = LegadoTheme.typography.labelMedium,
                                onValueClick = onPublisherClick,
                            )
                        }
                        if (!hideOrigin) {
                            AnimatedTextLine(
                                text = stringResource(R.string.origin_show, book.originName),
                                style = LegadoTheme.typography.labelMedium,
                                color = LegadoTheme.colorScheme.primary,
                                modifier = Modifier.clickable(onClick = onOriginClick)
                            )
                        }
                    }
                }
            }
            if (highlightedTags.isNotEmpty()) {
                HighlightTagRow(
                    tags = highlightedTags,
                    onTagClick = onTagClick,
                )
            }
            if (kindLabels.isNotEmpty() || !groupNames.isNullOrBlank()) {
                if (wrapKindLabels) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        groupNames?.takeIf { it.isNotBlank() }?.let {
                            TextCard(
                                text = stringResource(R.string.group_s, it),
                                textStyle = LegadoTheme.typography.labelLargeEmphasized,
                                backgroundColor = LegadoTheme.colorScheme.surfaceContainer,
                                contentColor = LegadoTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        kindLabels.forEach { label ->
                            TextCard(
                                text = label,
                                textStyle = LegadoTheme.typography.labelLargeEmphasized,
                                backgroundColor = LegadoTheme.colorScheme.surfaceContainer,
                                contentColor = LegadoTheme.colorScheme.onSurfaceVariant,
                                onClick = { onTagClick(label) },
                            )
                        }
                    }
                } else {
                    val kindListState = rememberLazyListState()
                    LazyRow(
                        state = kindListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .fadingEdge(kindListState),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        groupNames?.takeIf { it.isNotBlank() }?.let {
                            item(key = "group-$it") {
                                TextCard(
                                    text = stringResource(R.string.group_s, it),
                                    textStyle = LegadoTheme.typography.labelLargeEmphasized,
                                    backgroundColor = LegadoTheme.colorScheme.surfaceContainer,
                                    contentColor = LegadoTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        itemsIndexed(
                            items = kindLabels,
                            key = { index, label -> "kind-$index-$label" }
                        ) { _, label ->
                            TextCard(
                                text = label,
                                textStyle = LegadoTheme.typography.labelLargeEmphasized,
                                backgroundColor = LegadoTheme.colorScheme.surfaceContainer,
                                contentColor = LegadoTheme.colorScheme.onSurfaceVariant,
                                onClick = { onTagClick(label) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookInfoActions(
    inBookshelf: Boolean,
    showShelfAction: Boolean = true,
    onShelfClick: () -> Unit,
    onTocClick: () -> Unit,
    onGroupClick: () -> Unit,
    onReadRecordClick: () -> Unit,
) {
    var awaitingShelfAddition by rememberSaveable { mutableStateOf(false) }
    var showShelfRemoveHint by rememberSaveable { mutableStateOf(false) }
    var showLongPressGroupHint by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(inBookshelf) {
        if (awaitingShelfAddition && inBookshelf) {
            awaitingShelfAddition = false
            showShelfRemoveHint = true
            delay(1000)
            showShelfRemoveHint = false
            showLongPressGroupHint = true
            delay(1000)
            showLongPressGroupHint = false
        } else if (!inBookshelf) {
            awaitingShelfAddition = false
            showShelfRemoveHint = false
            showLongPressGroupHint = false
        }
    }

    val shelfLabel = when {
        showShelfRemoveHint -> stringResource(R.string.click_to_remove)
        showLongPressGroupHint -> stringResource(R.string.long_press_group)
        inBookshelf -> stringResource(R.string.already_in_bookshelf)
        else -> stringResource(R.string.add_to_bookshelf)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(LegadoTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showShelfAction) {
            BookInfoActionCard(
                modifier = Modifier.weight(1f),
                icon = if (inBookshelf) Icons.Outlined.Book else Icons.Default.BookmarkAdd,
                label = shelfLabel,
                onLongClick = onGroupClick,
                onClick = {
                    if (!inBookshelf) {
                        awaitingShelfAddition = true
                    } else {
                        awaitingShelfAddition = false
                        showShelfRemoveHint = false
                        showLongPressGroupHint = false
                    }
                    onShelfClick()
                },
            )
        }
        BookInfoActionCard(
            modifier = Modifier.weight(1f),
            icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
            label = stringResource(R.string.view_toc),
            onClick = onTocClick
        )

        BookInfoActionCard(
            modifier = Modifier.weight(1f),
            icon = Icons.Default.Timeline,
            label = stringResource(R.string.read_record),
            onClick = onReadRecordClick
        )
    }
}

@Composable
private fun BookInfoActionCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier,
        onLongClick = onLongClick,
        onClick = onClick,
        containerColor = LegadoTheme.colorScheme.surfaceContainerLow,
        contentColor = LegadoTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppIcon(icon, null)
            AnimatedTextLine(
                text = label,
                style = LegadoTheme.typography.bodySmall,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun BookInfoSummary(
    book: BookInfoBookUi,
    isDetailLoading: Boolean,
    hasChapters: Boolean,
    onRemarkClick: () -> Unit,
    bottomPadding: Dp = 120.dp,
    showReadingProgress: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(LegadoTheme.colorScheme.surface)
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (showReadingProgress) {
            AnimatedTextLine(
                text = stringResource(R.string.toc_s, book.durChapterTitle ?: stringResource(R.string.loading)),
                style = LegadoTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            AnimatedTextLine(
                text = stringResource(R.string.lasted_show, book.latestChapterTitle ?: ""),
                style = LegadoTheme.typography.bodyMedium,
                color = LegadoTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedTextLine(
                    text = stringResource(R.string.read_chapter_total, book.totalChapterNum),
                    style = LegadoTheme.typography.labelMedium,
                    color = LegadoTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                AppText(
                    text = "|",
                    color = LegadoTheme.colorScheme.secondary
                )
                AnimatedTextLine(
                    text = if (book.durChapterIndex + 1 == book.totalChapterNum && book.totalChapterNum > 0) {
                        stringResource(R.string.is_read_finished)
                    } else {
                        stringResource(R.string.read_chapter_index, book.durChapterIndex + 1)
                    },
                    style = LegadoTheme.typography.labelMedium,
                    color = LegadoTheme.colorScheme.secondary,
                )
            }
            if (!hasChapters) {
                AnimatedTextLine(
                    text = stringResource(R.string.error_load_toc),
                    style = LegadoTheme.typography.bodySmall,
                    color = LegadoTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
        book.remark?.takeIf { it.isNotBlank() }?.let { remark ->
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = onRemarkClick,
                containerColor = LegadoTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AnimatedTextLine(
                        text = remark,
                        style = LegadoTheme.typography.labelMediumEmphasized
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (!showReadingProgress) {
            Spacer(modifier = Modifier.height(4.dp))
        }
        AppText(
            text = stringResource(R.string.book_intro),
            style = LegadoTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        BookInfoIntro(intro = book.displayIntro, isLoading = isDetailLoading)
    }
}
@Composable
private fun BookInfoDialogs(
    state: BookInfoUiState,
    onIntent: (BookInfoIntent) -> Unit,
) {
    val dialog = state.dialog
    var deleteOriginal by remember(dialog, state.deleteOriginal) { mutableStateOf(state.deleteOriginal) }
    var remarkText by remember(dialog) { mutableStateOf((dialog as? BookInfoDialog.EditRemark)?.remark.orEmpty()) }

    RemoveFavoriteConfirmDialog(
        show = dialog is BookInfoDialog.RemoveFavorite,
        onDismiss = { onIntent(BookInfoIntent.DismissDialog) },
        onConfirm = { onIntent(BookInfoIntent.ConfirmRemoveFavorite) },
    )

    AppAlertDialog(
        data = dialog as? BookInfoDialog.DeleteBook,
        onDismissRequest = { onIntent(BookInfoIntent.DismissDialog) },
        title = stringResource(R.string.draw),
        text = stringResource(R.string.sure_del),
        confirmText = stringResource(android.R.string.ok),
        onConfirm = {
            onIntent(BookInfoIntent.ConfirmDelete(deleteOriginal))
        },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = { onIntent(BookInfoIntent.DismissDialog) },
        content = { d ->
            if (d.isLocal) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(
                        checked = deleteOriginal,
                        onCheckedChange = { deleteOriginal = it },
                        colors = androidx.compose.material3.CheckboxDefaults.colors(
                            checkedColor = LegadoTheme.colorScheme.primary,
                            checkmarkColor = LegadoTheme.colorScheme.onPrimary,
                            uncheckedColor = LegadoTheme.colorScheme.onSurfaceVariant,
                        )
                    )
                    Text(text = stringResource(R.string.delete_book_file))
                }
            }
        }
    )

    AppAlertDialog(
        data = dialog as? BookInfoDialog.EditRemark,
        onDismissRequest = { onIntent(BookInfoIntent.DismissDialog) },
        title = stringResource(R.string.edit_remark),
        confirmText = stringResource(android.R.string.ok),
        onConfirm = { onIntent(BookInfoIntent.UpdateRemark(remarkText)) },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = { onIntent(BookInfoIntent.DismissDialog) },
        content = {
            AppTextField(
                value = remarkText,
                onValueChange = { remarkText = it },
                label = stringResource(R.string.book_remark),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    )

    val unsupportedWebFile = dialog as? BookInfoDialog.UnsupportedWebFile
    AppAlertDialog(
        data = unsupportedWebFile,
        onDismissRequest = { onIntent(BookInfoIntent.DismissDialog) },
        title = stringResource(R.string.draw),
        text = unsupportedWebFile?.let {
            stringResource(
                R.string.file_not_supported,
                it.webFile.name
            )
        },
        confirmText = stringResource(R.string.open_fun),
        onConfirm = { onIntent(BookInfoIntent.OpenUnsupportedWebFile(it.webFile)) },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = { onIntent(BookInfoIntent.DismissDialog) },
    )

    CoverPreviewDialog(
        preview = dialog as? BookInfoDialog.PhotoPreview,
        bookName = state.book?.name,
        bookAuthor = state.book?.author,
        sourceOrigin = state.book?.origin,
        onDismiss = { onIntent(BookInfoIntent.DismissDialog) },
        onSave = { path ->
            onIntent(BookInfoIntent.SaveCover(path))
            onIntent(BookInfoIntent.DismissDialog)
        },
    )

    val selectWenkuWeb = dialog as? BookInfoDialog.SelectWenkuWebNovel
    AppAlertDialog(
        data = selectWenkuWeb,
        onDismissRequest = { onIntent(BookInfoIntent.DismissDialog) },
            title = stringResource(R.string.choose_network_edition),
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = { onIntent(BookInfoIntent.DismissDialog) },
        content = { d ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                d.webIds.forEach { webId ->
                    AppText(
                        text = webId,
                        style = LegadoTheme.typography.bodyLarge,
                        color = LegadoTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onIntent(BookInfoIntent.SelectWenkuWebNovel(webId))
                            }
                            .padding(vertical = 12.dp),
                    )
                }
            }
        },
    )

    AppAlertDialog(
        show = state.isBusy,
        onDismissRequest = {},
        content = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AppCircularProgressIndicator()
            }
        }
    )

    AppLogSheet(show = state.showAppLogSheet, onDismissRequest = { onIntent(BookInfoIntent.DismissAppLogSheet) })
}

/**
 * 全屏沉浸式封面预览：模糊底图 + 大封面。
 * 右上角：保存图标 | 关闭；点击空白处关闭。
 */
@Composable
private fun CoverPreviewDialog(
    preview: BookInfoDialog.PhotoPreview?,
    bookName: String?,
    bookAuthor: String?,
    sourceOrigin: String?,
    onDismiss: () -> Unit,
    onSave: (path: String) -> Unit,
) {
    if (preview == null) return
    val path = preview.path
    // 绝对 URL（分卷 Amazon 封面等）不要走书源改写
    val coverOrigin = remember(path, sourceOrigin) {
        if (path.startsWith("http://", ignoreCase = true) ||
            path.startsWith("https://", ignoreCase = true)
        ) {
            null
        } else {
            sourceOrigin
        }
    }
    val dismissInteraction = remember { MutableInteractionSource() }
    val consumeInteraction = remember { MutableInteractionSource() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            // 模糊氛围底图
            BookCoverImage(
                name = bookName,
                author = bookAuthor,
                path = path,
                sourceOrigin = coverOrigin,
                memoryCacheKey = "$path#cover-preview-backdrop",
                modifier = Modifier
                    .fillMaxSize()
                    .blur(36.dp)
                    .graphicsLayer { alpha = 0.55f },
                contentScale = ContentScale.Crop,
                showLoadingPlaceholder = false,
                requestBuilder = {
                    size(Size(512, 512))
                },
            )
            // 压暗 + 点击空白关闭
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Black.copy(alpha = 0.42f),
                                0.45f to Color.Black.copy(alpha = 0.58f),
                                1f to Color.Black.copy(alpha = 0.78f),
                            ),
                        ),
                    )
                    .clickable(
                        interactionSource = dismissInteraction,
                        indication = null,
                        onClick = onDismiss,
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverPreviewIconButton(
                        icon = Icons.Default.SaveAlt,
                    contentDescription = stringResource(R.string.save_to_album),
                        onClick = { onSave(path) },
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    CoverPreviewIconButton(
                        icon = Icons.Default.Close,
                        contentDescription = stringResource(android.R.string.cancel),
                        onClick = onDismiss,
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                // 主体封面：拦截点击，避免误关
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .clickable(
                            interactionSource = consumeInteraction,
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    // 主体：原图像素解码，避免按小缩略图显示尺寸再下采样导致发糊
                    BookCoverImage(
                        name = bookName,
                        author = bookAuthor,
                        path = path,
                        sourceOrigin = coverOrigin,
                        ignoreUseDefaultCover = true,
                        showLoadingPlaceholder = false,
                        contentScale = ContentScale.Crop,
                        memoryCacheKey = "$path#cover-preview-hires",
                        requestBuilder = {
                            size(Size.ORIGINAL)
                        },
                        modifier = Modifier
                            .widthIn(max = 360.dp)
                            .fillMaxWidth(0.82f)
                            .aspectRatio(5f / 7f)
                            .shadow(
                                elevation = 28.dp,
                                shape = RoundedCornerShape(14.dp),
                                ambientColor = Color.Black.copy(alpha = 0.55f),
                                spotColor = Color.Black.copy(alpha = 0.7f),
                            )
                            .clip(RoundedCornerShape(14.dp)),
                    )
                    if (!bookName.isNullOrBlank()) {
                        AppText(
                            text = bookName,
                            style = LegadoTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.92f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CoverPreviewIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

