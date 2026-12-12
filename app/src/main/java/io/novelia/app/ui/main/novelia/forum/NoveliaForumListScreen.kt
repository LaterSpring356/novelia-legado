package io.novelia.app.ui.main.novelia.forum

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.core.performance.PreloadRuntimeProvider
import io.novelia.app.core.performance.touch
import io.novelia.app.core.performance.trimRecencyTo
import io.novelia.app.domain.novelia.ForumArticle
import io.novelia.app.ui.config.forumConfig.ForumLayoutConfig
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.main.MainDestination
import io.novelia.app.ui.main.MainUiJankProbe
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.adaptiveHorizontalPaddingTab
import io.novelia.app.ui.main.pager.LocalMainPageIndex
import io.novelia.app.ui.main.pager.LocalMainPagerBottomBarState
import io.novelia.app.ui.main.pager.LocalMainPagerBottomTabsEnabled
import io.novelia.app.ui.main.pager.LocalMainPagerTopBarHost
import io.novelia.app.ui.main.pager.MainPagerBottomTabBar
import io.novelia.app.ui.main.pager.MainPagerPageChromeEffect
import io.novelia.app.ui.widget.components.AppPullToRefresh
import io.novelia.app.ui.widget.components.AppExtendedFloatingActionButton
import io.novelia.app.ui.widget.components.LocalAppContentDrawsBehindBars
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.AnimatedFabSlot
import io.novelia.app.ui.widget.components.AppSmallCircleFab
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.LoadMoreFooter
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.widget.components.tabRow.AppTabRow
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import kotlin.math.abs

internal fun needsForumBottomBarClearance(
    isTabletLayout: Boolean,
    pagerBottomTabsVisible: Boolean,
    contentDrawsBehindBars: Boolean,
    useFloatingBottomBar: Boolean,
): Boolean = !isTabletLayout &&
    !pagerBottomTabsVisible &&
    (useFloatingBottomBar || contentDrawsBehindBars)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoveliaForumListScreen(
    isTabletLayout: Boolean = false,
    isActive: Boolean = true,
    onNavigateToArticle: (String) -> Unit = {},
    onNavigateToEditor: (String?) -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToSearch: (String, String?) -> Unit = { _, _ -> },
    onRequireLogin: (String) -> Unit = {},
    viewModel: NoveliaForumListViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val preloadRuntime = koinInject<PreloadRuntimeProvider>()
    val preloadPolicy by preloadRuntime.coordinator.policy.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val tabTitles = ForumCategory.entries.map { stringResource(it.labelRes) }
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    val scope = rememberCoroutineScope()
    var pendingExpandPage by remember { mutableIntStateOf(-1) }
    var showFilterSheet by remember { mutableStateOf(false) }
    val keepAliveCategories = remember { mutableStateSetOf<Int>() }
    val pagerState = rememberPagerState(
        initialPage = state.activeCategory.ordinal,
        pageCount = { ForumCategory.entries.size },
    )

    LaunchedEffect(isActive) {
        if (isActive) {
            MainUiJankProbe.event("forum.active category=${state.activeCategory.name}")
            viewModel.onIntent(NoveliaForumListIntent.LoadInitial)
        }
    }

    // 仅主 Tab 前台时同步 category / 拉数；邻页预合成不得抢网。
    LaunchedEffect(isActive, pagerState.settledPage) {
        if (!isActive) return@LaunchedEffect
        val page = pagerState.settledPage
        if (page in ForumCategory.entries.indices) {
            keepAliveCategories.touch(page)
            keepAliveCategories.trimRecencyTo(
                preloadPolicy.innerTabKeepAlive,
                listOf(page, pendingExpandPage),
            )
            ForumCategory.entries.getOrNull(page)?.let { category ->
                MainUiJankProbe.event("forum.settled ${category.name}")
                viewModel.onIntent(NoveliaForumListIntent.SelectCategory(category))
            }
        }
    }

    LaunchedEffect(isActive, state.activeCategory) {
        if (!isActive) return@LaunchedEffect
        val target = state.activeCategory.ordinal
        if (pagerState.currentPage != target && !pagerState.isScrollInProgress) {
            pagerState.scrollToPage(target)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is NoveliaForumListEffect.NavigateToArticle -> onNavigateToArticle(effect.articleId)
                is NoveliaForumListEffect.NavigateToEditor -> onNavigateToEditor(null)
                is NoveliaForumListEffect.RequireLogin -> onRequireLogin(effect.returnTarget)
                is NoveliaForumListEffect.ShowToast -> context.toastOnUi(effect.message)
            }
        }
    }

    val listStates = ForumCategory.entries.map { rememberLazyStaggeredGridState() }
    val currentListState = listStates[pagerState.currentPage.coerceIn(0, listStates.lastIndex)]
    val showScrollToTop by remember(currentListState) {
        derivedStateOf {
            currentListState.firstVisibleItemIndex > 0 ||
                currentListState.firstVisibleItemScrollOffset > 240
        }
    }

    val pagerTopBarHost = LocalMainPagerTopBarHost.current
    val pagerBottomBarState = LocalMainPagerBottomBarState.current
    val pagerBottomTabsEnabled = LocalMainPagerBottomTabsEnabled.current
    val mainPageIndex = LocalMainPageIndex.current
    val contentDrawsBehindBars = LocalAppContentDrawsBehindBars.current
    val pagerBottomTabsVisible = pagerTopBarHost != null &&
        pagerBottomTabsEnabled &&
        pagerBottomBarState?.hidden != true
    val needsMainBottomBarClearance = needsForumBottomBarClearance(
        isTabletLayout = isTabletLayout,
        pagerBottomTabsVisible = pagerBottomTabsVisible,
        contentDrawsBehindBars = contentDrawsBehindBars,
        useFloatingBottomBar = ThemeConfig.useFloatingBottomBar,
    )
    val forumTopBarActions: @Composable RowScope.() -> Unit = {
        TopBarActionButton(
            onClick = { onNavigateToSearch(state.activeCategory.apiValue, null) },
            imageVector = AppIcons.Search,
            contentDescription = stringResource(R.string.search),
        )
        TopBarActionButton(
            onClick = onNavigateToProfile,
            imageVector = AppIcons.mainDestination(MainDestination.My, selected = false),
            contentDescription = stringResource(R.string.forum_my_profile),
        )
        TopBarActionButton(
            onClick = { showFilterSheet = true },
            imageVector = AppIcons.Filter,
            tint = if (state.active.hasActiveFilter) {
                LegadoTheme.colorScheme.primary
            } else {
                LegadoTheme.colorScheme.onSurface
            },
            contentDescription = stringResource(R.string.forum_filter_title),
        )
    }
    val forumCategoryTabs: @Composable ColumnScope.() -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .adaptiveHorizontalPaddingTab(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTabRow(
                tabTitles = tabTitles,
                selectedTabIndex = pagerState.currentPage.coerceIn(0, tabTitles.lastIndex),
                onTabSelected = { index ->
                    if (index == pagerState.currentPage && !pagerState.isScrollInProgress) {
                        return@AppTabRow
                    }
                    pendingExpandPage = index
                    scope.launch {
                        MainUiJankProbe.event(
                            "forum.tabTo index=$index ${ForumCategory.entries.getOrNull(index)?.name}",
                        )
                        withFrameNanos { }
                        withFrameNanos { }
                        pagerState.animateScrollToPage(index)
                        pendingExpandPage = -1
                        keepAliveCategories.touch(index)
                        keepAliveCategories.trimRecencyTo(
                            preloadPolicy.innerTabKeepAlive,
                            listOf(index),
                        )
                        pagerBottomBarState?.reveal()
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (pagerTopBarHost != null) {
        MainPagerPageChromeEffect(
            host = pagerTopBarHost,
            pageIndex = mainPageIndex,
            subtitle = null,
            actions = forumTopBarActions,
            bottomContent = if (pagerBottomTabsEnabled) ({}) else forumCategoryTabs,
        )
    }

    AppScaffold(
        modifier = if (pagerTopBarHost != null) {
            Modifier
        } else {
            Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
        },
        contentWindowInsets = if (pagerTopBarHost != null) {
            WindowInsets(0)
        } else {
            ScaffoldDefaults.contentWindowInsets
        },
        topBar = {
            if (pagerTopBarHost == null) {
                GlassMediumFlexibleTopAppBar(
                    modifier = Modifier.fillMaxWidth(),
                    title = stringResource(R.string.forum),
                    scrollBehavior = scrollBehavior,
                    actions = forumTopBarActions,
                    bottomContent = forumCategoryTabs,
                )
            }
        },
        bottomBar = {
            if (pagerTopBarHost != null && pagerBottomTabsEnabled) {
                MainPagerBottomTabBar(
                    visible = pagerBottomBarState?.hidden != true,
                ) {
                    Column { forumCategoryTabs() }
                }
            }
        },
        floatingActionButton = {
            Column(
                modifier = Modifier.padding(
                    // 悬浮底栏或采用后绘制栏体的主题引擎由主界面覆盖本页，FAB 需抬到底栏上方。
                    // 64dp 底栏再预留阴影与 20dp 操作间距；普通底栏也要留出独立安全间距。
                    // rail 模式没有底部导航栏，不能叠加。
                    bottom = if (needsMainBottomBarClearance) 84.dp else 16.dp,
                ),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AnimatedFabSlot(visible = showScrollToTop) {
                    AppSmallCircleFab(
                        onClick = { scope.launch { currentListState.animateScrollToItem(0) } },
                        icon = Icons.Default.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.go_to_top),
                    )
                }
                AppExtendedFloatingActionButton(
                    onClick = { viewModel.onIntent(NoveliaForumListIntent.Publish) },
                    icon = Icons.Default.Add,
                    text = stringResource(R.string.forum_new_post),
                )
            }
        },
    ) { contentPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            // beyond 同步锚住 settled/pending/keepAlive，避免滚动结束瞬间掉 0 dispose。
            beyondViewportPageCount = run {
                val settled = pagerState.settledPage
                val need = buildList {
                    addAll(keepAliveCategories)
                    if (settled in ForumCategory.entries.indices) add(settled)
                    if (pendingExpandPage in ForumCategory.entries.indices) add(pendingExpandPage)
                    if (isActive && pagerState.isScrollInProgress) {
                        add(pagerState.currentPage)
                        add(pagerState.targetPage)
                    }
                }.maxOfOrNull { abs(it - settled) } ?: 0
                maxOf(need, preloadPolicy.innerTabNeighborPrecompose)
                    .coerceIn(0, ForumCategory.entries.lastIndex)
            },
            key = { ForumCategory.entries[it].name },
            userScrollEnabled = isActive,
        ) { page ->
            val category = ForumCategory.entries[page]
            val categoryState = state.categories[page]
            val isCategoryHot = page == pagerState.settledPage ||
                page in keepAliveCategories ||
                page == pendingExpandPage ||
                (isActive && pagerState.isScrollInProgress &&
                    (page == pagerState.currentPage || page == pagerState.targetPage))
            if (!isCategoryHot) {
                Box(modifier = Modifier.fillMaxSize())
            } else {
                ForumCategoryPage(
                    contentPadding = contentPadding,
                    listState = listStates[page],
                    isTabletLayout = isTabletLayout,
                    needsMainBottomBarClearance = needsMainBottomBarClearance,
                    categoryState = categoryState,
                    onRefresh = {
                        viewModel.onIntent(NoveliaForumListIntent.Refresh(category))
                    },
                    onOpenArticle = { id ->
                        viewModel.onIntent(NoveliaForumListIntent.OpenArticle(id))
                    },
                    onLoadNextPage = {
                        viewModel.onIntent(NoveliaForumListIntent.LoadNextPage(category))
                    },
                )
            }
        }
    }

    ForumFilterSheet(
        show = showFilterSheet,
        state = state.active,
        onDismissRequest = { showFilterSheet = false },
        onSortChange = {
            viewModel.onIntent(NoveliaForumListIntent.SetSort(state.activeCategory, it))
        },
        onTagChange = {
            viewModel.onIntent(NoveliaForumListIntent.SetTag(state.activeCategory, it))
        },
    )
}

@Composable
private fun ForumCategoryPage(
    contentPadding: PaddingValues,
    listState: LazyStaggeredGridState,
    isTabletLayout: Boolean,
    needsMainBottomBarClearance: Boolean,
    categoryState: ForumCategoryState,
    onRefresh: () -> Unit,
    onOpenArticle: (String) -> Unit,
    onLoadNextPage: () -> Unit,
) {
    val currentCategoryState by rememberUpdatedState(categoryState)
    var refreshAnchorId by remember { mutableStateOf<String?>(null) }
    var waitingForRefresh by remember { mutableStateOf(false) }

    val refreshWithAnchor = {
        if (!waitingForRefresh) {
            refreshAnchorId = resolveForumFirstVisibleArticleId(
                items = categoryState.items,
                visibleIndices = listState.layoutInfo.visibleItemsInfo.map { it.index },
            )
            waitingForRefresh = true
            onRefresh()
        }
    }

    LaunchedEffect(waitingForRefresh) {
        if (!waitingForRefresh) return@LaunchedEffect
        // Allow the refresh intent to commit its state update before observing completion.
        withFrameNanos { }
        snapshotFlow { currentCategoryState.refreshing }.first { !it }
        resolveForumArticleIndex(currentCategoryState.items, refreshAnchorId)?.let { index ->
            listState.scrollToItem(index)
        }
        refreshAnchorId = null
        waitingForRefresh = false
    }

    AppPullToRefresh(
        isRefreshing = categoryState.refreshing,
        onRefresh = refreshWithAnchor,
        modifier = Modifier.fillMaxSize(),
        topPadding = contentPadding.calculateTopPadding(),
    ) {
        when {
            // 刷新中以下拉刷新圆圈为唯一反馈：内容区占位让位，避免两个圆圈同时出现
            categoryState.loading && !categoryState.refreshing && categoryState.items.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyMessage(
                        messageResId = R.string.loading,
                        isLoading = true,
                    )
                }
            }
            !categoryState.error.isNullOrBlank() && !categoryState.refreshing && categoryState.items.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyMessage(
                        message = categoryState.error.orEmpty(),
                        buttonText = stringResource(R.string.reload),
                        buttonImageVector = Icons.Default.Refresh,
                        onButtonClick = refreshWithAnchor,
                    )
                }
            }
            categoryState.items.isEmpty() -> {
                if (!categoryState.refreshing) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyMessage(message = stringResource(R.string.forum_no_posts))
                    }
                }
            }
            else -> {
                ForumArticleList(
                    contentPadding = contentPadding,
                    listState = listState,
                    isTabletLayout = isTabletLayout,
                    needsMainBottomBarClearance = needsMainBottomBarClearance,
                    items = categoryState.items,
                    loadingMore = categoryState.loading && !categoryState.refreshing,
                    appendError = categoryState.appendError,
                    hasMore = categoryState.hasMore,
                    onOpenArticle = onOpenArticle,
                    onLoadNextPage = onLoadNextPage,
                )
            }
        }
    }
}

@Composable
private fun ForumArticleList(
    contentPadding: PaddingValues,
    listState: LazyStaggeredGridState,
    isTabletLayout: Boolean,
    needsMainBottomBarClearance: Boolean,
    items: List<ForumArticle>,
    loadingMore: Boolean,
    appendError: String?,
    hasMore: Boolean,
    onOpenArticle: (String) -> Unit,
    onLoadNextPage: () -> Unit,
) {
    val layoutEnabled = ForumLayoutConfig.tabletLayoutEnabled
    val columnMode = ForumLayoutConfig.feedColumnMode
    val titleMaxLines = ForumLayoutConfig.feedTitleMaxLines

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val availableWidthDp = (maxWidth.value - 32f).coerceAtLeast(0f)
        val columns = forumFeedColumnCount(
            availableWidthDp = availableWidthDp,
            isTabletLayout = isTabletLayout,
            layoutEnabled = layoutEnabled,
            mode = columnMode,
        )
        val useTabletCard = isTabletLayout && layoutEnabled
        val nearEndDistance = maxOf(3, columns * 2)

        LaunchedEffect(listState, items.size, loadingMore, appendError, columns) {
            snapshotFlow {
                val info = listState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                val total = info.totalItemsCount
                total > 0 && last >= total - nearEndDistance
            }
                .distinctUntilChanged()
                .collect { nearEnd ->
                    if (nearEnd && !loadingMore && appendError == null) {
                        onLoadNextPage()
                    }
                }
        }

        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(columns),
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = if (needsMainBottomBarClearance) {
                    120.dp + contentPadding.calculateBottomPadding()
                } else {
                    16.dp + contentPadding.calculateBottomPadding()
                },
            ),
            verticalItemSpacing = 12.dp,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = items,
                key = { it.id },
                contentType = { if (useTabletCard) "forum-tablet" else "forum-phone" },
                span = { article ->
                    if (article.pinned && columns > 1) {
                        StaggeredGridItemSpan.FullLine
                    } else {
                        StaggeredGridItemSpan.SingleLane
                    }
                },
            ) { article ->
                if (useTabletCard) {
                    ForumTabletArticleCard(
                        article = article,
                        titleMaxLines = titleMaxLines,
                        onClick = { onOpenArticle(article.id) },
                    )
                } else {
                    ForumArticleCard(
                        article = article,
                        onClick = { onOpenArticle(article.id) },
                    )
                }
            }
            if (loadingMore || appendError != null || !hasMore) {
                item(
                    key = "load-more-footer",
                    span = StaggeredGridItemSpan.FullLine,
                ) {
                    LoadMoreFooter(
                        isLoading = loadingMore,
                        errorMsg = appendError,
                        isEnd = !hasMore,
                        onRetry = onLoadNextPage,
                        autoLoad = false,
                    )
                }
            }
        }
    }
}
