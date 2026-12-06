package io.novelia.app.ui.main.novelia.discover

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.ImageLoader
import io.novelia.app.R
import io.novelia.app.core.performance.PreloadRuntimeProvider
import io.novelia.app.core.performance.touch
import io.novelia.app.core.performance.trimRecencyTo
import io.novelia.app.ui.config.performanceConfig.PerformanceConfig
import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaBanner
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.main.MainRouteSearch
import io.novelia.app.ui.main.MainUiJankProbe
import io.novelia.app.ui.main.bookshelf.FavoredFolderPickerSheet
import io.novelia.app.ui.main.bookCoverSharedElementKey
import io.novelia.app.ui.main.bookWebSharedElementKey
import io.novelia.app.ui.main.novelia.bookcard.NoveliaBookCardContentType
import io.novelia.app.ui.main.novelia.bookcard.NoveliaBookCardMapper
import io.novelia.app.ui.main.novelia.bookcard.WebBookCard
import io.novelia.app.ui.main.novelia.bookcard.WenkuBookCard
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.adaptiveContentPaddingBookshelf
import io.novelia.app.ui.theme.adaptiveHorizontalPaddingTab
import io.novelia.app.ui.theme.tryWarmImageSeedColorFromMemoryCache
import io.novelia.app.ui.widget.components.AppPullToRefresh
import io.novelia.app.ui.main.pager.LocalMainPageIndex
import io.novelia.app.ui.main.pager.LocalMainPagerBottomBarState
import io.novelia.app.ui.main.pager.LocalMainPagerBottomTabsEnabled
import io.novelia.app.ui.main.pager.LocalMainPagerTopBarHost
import io.novelia.app.ui.main.pager.MainPagerBottomTabBar
import io.novelia.app.ui.main.pager.MainPagerPageChromeEffect
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.LoadMoreFooter
import io.novelia.app.ui.widget.components.button.series.MediumPlainButton
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.widget.components.lazylist.FastScrollLazyVerticalGrid
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.tabRow.AppTabRow
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.utils.toastOnUi
import io.novelia.app.utils.openUrl
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun NoveliaDiscoverScreen(
    isActive: Boolean = true,
    onRequireLogin: (String) -> Unit = {},
    onNavigateToSearch: (MainRouteSearch) -> Unit = {},
    onOpenBookInfo: (
        name: String,
        author: String,
        bookUrl: String,
        origin: String?,
        coverPath: String?,
        sharedCoverKey: String?,
    ) -> Unit = { _, _, _, _, _, _ -> },
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    viewModel: NoveliaDiscoverViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val preloadRuntime = koinInject<PreloadRuntimeProvider>()
    val preloadPolicy by preloadRuntime.coordinator.policy.collectAsStateWithLifecycle()
    val hideDiscoverBanner by PerformanceConfig.hideDiscoverBannerState
    val context = LocalContext.current
    val imageLoader = koinInject<ImageLoader>()
    // 与论坛页一致：网络 = Web tab (page 0)，文库 = page 1，HorizontalPager 滑动切换
    val sections = remember { DiscoverSection.entries.toList() }
    val tabTitles = listOf(
        stringResource(R.string.search_tab_web),
        stringResource(R.string.search_tab_wenku),
    )
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    val scope = rememberCoroutineScope()
    var showTopBarMenu by remember { mutableStateOf(false) }
    var showLayoutSheet by remember { mutableStateOf(false) }
    var pendingShelf by remember {
        mutableStateOf<Pair<NoveliaBookSummary, DiscoverSection>?>(null)
    }
    // 点 Tab 时先把目标页标热，再 animate；已访问 section 保活，避免来回 first-compose
    var pendingExpandPage by remember { mutableIntStateOf(-1) }
    val keepAliveSections = remember { mutableStateSetOf<Int>() }
    val pagerState = rememberPagerState(
        initialPage = state.activeSection.ordinal,
        pageCount = { sections.size },
    )

    LaunchedEffect(isActive, hideDiscoverBanner) {
        if (isActive) {
            MainUiJankProbe.event("discover.active section=${state.activeSection.name}")
            viewModel.onIntent(NoveliaDiscoverIntent.LoadInitial)
        }
    }

    // 仅主 Tab 前台时同步 section / 拉数；邻页预合成不得 SelectSection 抢网。
    LaunchedEffect(isActive, pagerState.settledPage) {
        if (!isActive) return@LaunchedEffect
        val page = pagerState.settledPage
        if (page in sections.indices) {
            keepAliveSections.touch(page)
            keepAliveSections.trimRecencyTo(
                preloadPolicy.innerTabKeepAlive,
                listOf(page, pendingExpandPage),
            )
            sections.getOrNull(page)?.let { section ->
                MainUiJankProbe.event("discover.settled ${section.name}")
                viewModel.onIntent(NoveliaDiscoverIntent.SelectSection(section))
            }
        }
    }

    LaunchedEffect(isActive, state.activeSection) {
        if (!isActive) return@LaunchedEffect
        val target = state.activeSection.ordinal
        if (pagerState.currentPage != target && !pagerState.isScrollInProgress) {
            pagerState.scrollToPage(target)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is NoveliaDiscoverEffect.ShowToast -> context.toastOnUi(effect.message)
                is NoveliaDiscoverEffect.ShowToastRes -> context.toastOnUi(
                    context.getString(effect.messageRes, *effect.args.toTypedArray())
                )
                is NoveliaDiscoverEffect.RequireLogin -> onRequireLogin(effect.returnTarget)
            }
        }
    }

    val pagerTopBarHost = LocalMainPagerTopBarHost.current
    val pagerBottomBarState = LocalMainPagerBottomBarState.current
    val pagerBottomTabsEnabled = LocalMainPagerBottomTabsEnabled.current
    val mainPageIndex = LocalMainPageIndex.current
    val discoverTopBarActions: @Composable RowScope.() -> Unit = {
        TopBarActionButton(
            onClick = {
                onNavigateToSearch(
                    MainRouteSearch(
                        section = state.activeSection,
                        webProviders = state.webFilter.providers.joinToString(","),
                        webType = state.webFilter.type,
                        webLevel = state.webFilter.level,
                        webTranslate = state.webFilter.translate,
                        webSort = state.webFilter.sort,
                        webWordCount = state.webFilter.wordCount,
                        wenkuLevel = state.wenkuFilter.level,
                        fromDiscover = true,
                    )
                )
            },
            imageVector = AppIcons.Search,
            contentDescription = stringResource(R.string.search),
        )
        MediumPlainButton(
            onClick = { viewModel.onIntent(NoveliaDiscoverIntent.FilterToggle(!state.isFilter)) },
            icon = AppIcons.Filter,
            tint = if (state.filterActive) {
                LegadoTheme.colorScheme.primary
            } else {
                LegadoTheme.colorScheme.onSurface
            },
            contentDescription = stringResource(R.string.screen),
        )
        Box {
            TopBarActionButton(
                onClick = { showTopBarMenu = true },
                imageVector = Icons.Default.MoreVert,
                contentDescription = stringResource(R.string.more_menu),
            )
            RoundDropdownMenu(
                expanded = showTopBarMenu,
                onDismissRequest = { showTopBarMenu = false },
            ) { dismiss ->
                RoundDropdownMenuItem(
                    text = stringResource(R.string.refresh),
                    onClick = {
                        viewModel.onIntent(NoveliaDiscoverIntent.Refresh(state.activeSection))
                        dismiss()
                    },
                    leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                )
                RoundDropdownMenuItem(
                    text = stringResource(R.string.layout_setting),
                    onClick = {
                        showLayoutSheet = true
                        dismiss()
                    },
                    leadingIcon = { Icon(Icons.Default.GridView, contentDescription = null) },
                )
            }
        }
    }
    val discoverSectionTabs: @Composable ColumnScope.() -> Unit = {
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
                            "discover.tabTo index=$index ${sections.getOrNull(index)?.name}",
                        )
                        withFrameNanos { }
                        withFrameNanos { }
                        pagerState.animateScrollToPage(index)
                        pendingExpandPage = -1
                        keepAliveSections.touch(index)
                        keepAliveSections.trimRecencyTo(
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
            actions = discoverTopBarActions,
            bottomContent = if (pagerBottomTabsEnabled) ({}) else discoverSectionTabs,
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
                    title = stringResource(R.string.discovery),
                    scrollBehavior = scrollBehavior,
                    actions = discoverTopBarActions,
                    bottomContent = discoverSectionTabs,
                )
            }
        },
        bottomBar = {
            if (pagerTopBarHost != null && pagerBottomTabsEnabled) {
                MainPagerBottomTabBar(
                    visible = pagerBottomBarState?.hidden != true,
                ) {
                    Column { discoverSectionTabs() }
                }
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
                    addAll(keepAliveSections)
                    if (settled in sections.indices) add(settled)
                    if (pendingExpandPage in sections.indices) add(pendingExpandPage)
                    if (isActive && pagerState.isScrollInProgress) {
                        add(pagerState.currentPage)
                        add(pagerState.targetPage)
                    }
                }.maxOfOrNull { abs(it - settled) } ?: 0
                maxOf(need, preloadPolicy.innerTabNeighborPrecompose)
                    .coerceIn(0, sections.lastIndex)
            },
            key = { sections[it].name },
            // 主 Tab 横向滑动时禁用内层，避免与 MainScreen HorizontalPager 抢手势
            userScrollEnabled = isActive,
        ) { page ->
            val section = sections[page]
            val sectionState = state.sections.getValue(section)
            // 已访问 / 滑动中 / pending 目标页才热；主 Tab 失活仍保活已访问。
            val isSectionHot = page == pagerState.settledPage ||
                page in keepAliveSections ||
                page == pendingExpandPage ||
                (isActive && pagerState.isScrollInProgress &&
                    (page == pagerState.currentPage || page == pagerState.targetPage))
            if (!isSectionHot) {
                Box(modifier = Modifier.fillMaxSize())
            } else {
                DiscoverSectionPage(
                    contentPadding = contentPadding,
                    section = section,
                    sectionState = sectionState,
                    favoriteBookUrls = state.favoriteBookUrls,
                    banners = if (section == DiscoverSection.Web && !hideDiscoverBanner) {
                        state.banners
                    } else {
                        kotlinx.collections.immutable.persistentListOf()
                    },
                    isSearch = false,
                    searchKey = "",
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    onRefresh = {
                        viewModel.onIntent(NoveliaDiscoverIntent.Refresh(section))
                    },
                    onSilentRefresh = {
                        viewModel.silentRefreshIfStale(section)
                    },
                    onOpenBookInfo = { item, sharedCoverKey ->
                        val nav = item.toBookInfoNav(section)
                        // List cover is already in Coil memory — seed theme before detail first frame.
                        tryWarmImageSeedColorFromMemoryCache(imageLoader, nav.coverPath)
                        onOpenBookInfo(
                            nav.name,
                            nav.author,
                            nav.bookUrl,
                            nav.origin,
                            nav.coverPath,
                            sharedCoverKey,
                        )
                    },
                    onAddToShelf = { item ->
                        pendingShelf = item to section
                    },
                    onLoadNextPage = {
                        viewModel.onIntent(NoveliaDiscoverIntent.LoadNextPage(section))
                    },
                    onConsumeScrollCompensate = {
                        viewModel.onIntent(NoveliaDiscoverIntent.ConsumeScrollCompensate(section))
                    },
                    onBannerClick = { banner ->
                        val url = banner.linkUrl?.takeIf { it.isNotBlank() }
                        val uri = url?.let(Uri::parse)
                        val searchQuery = banner.key
                            ?.takeIf { it.startsWith("search:", ignoreCase = true) }
                            ?.substringAfter(':')
                            ?.takeIf { it.isNotBlank() }
                            ?: uri?.let {
                                listOf("query", "q", "keyword", "search").firstNotNullOfOrNull(it::getQueryParameter)
                            }
                        if (!searchQuery.isNullOrBlank()) {
                            onNavigateToSearch(
                                MainRouteSearch(
                                    key = searchQuery,
                                    section = DiscoverSection.Web,
                                    fromDiscover = true,
                                ),
                            )
                        } else if (url != null) {
                            context.openUrl(url)
                        }
                    },
                    onBannerImageFailure = { id ->
                        viewModel.onIntent(NoveliaDiscoverIntent.BannerImageFailed(id))
                    },
                imagePrefetchRows = preloadPolicy.discoverImagePrefetchRows,
                )
            }
        }
    }

    DiscoverLayoutSheet(
        show = showLayoutSheet,
        section = state.activeSection,
        onDismissRequest = { showLayoutSheet = false },
    )

    val pending = pendingShelf
    if (pending != null) {
        val (item, section) = pending
        val kind = section.toContentKind()
        FavoredFolderPickerSheet(
            show = true,
            kind = kind,
            currentFavoredId = item.favoredId,
            title = stringResource(R.string.bookshelf_select_favored),
            onDismissRequest = { pendingShelf = null },
            onConfirm = { favoredId ->
                pendingShelf = null
                viewModel.onIntent(
                    NoveliaDiscoverIntent.AddToShelf(item, section, favoredId)
                )
            },
            isLoggedIn = viewModel.isLoggedIn(),
            onCreate = { title, onCreated ->
                viewModel.createFavoredFolder(kind, title, onCreated)
            },
            onDelete = { id ->
                viewModel.deleteFavoredFolder(kind, id)
            },
        )
    }

    NoveliaDiscoverFilterSheet(
        show = state.isFilter,
        section = state.activeSection,
        webFilter = state.webFilter,
        wenkuFilter = state.wenkuFilter,
        canViewNsfw = state.canViewNsfw,
        onDismissRequest = {
            viewModel.onIntent(NoveliaDiscoverIntent.FilterToggle(false))
        },
        onToggleProvider = {
            viewModel.onIntent(NoveliaDiscoverIntent.ToggleWebProvider(it))
        },
        onInvertProviders = {
            viewModel.onIntent(NoveliaDiscoverIntent.InvertWebProviders)
        },
        onSetWebFilter = { type, level, translate, sort ->
            viewModel.onIntent(
                NoveliaDiscoverIntent.SetWebFilter(type, level, translate, sort),
            )
        },
        onSetWenkuLevel = {
            viewModel.onIntent(NoveliaDiscoverIntent.SetWenkuFilter(it))
        },
        onSetWordCount = {
            viewModel.onIntent(NoveliaDiscoverIntent.SetWebFilter(wordCount = it))
        },
        onReset = {
            viewModel.onIntent(NoveliaDiscoverIntent.ResetFilters)
        },
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun DiscoverSectionPage(
    contentPadding: PaddingValues,
    section: DiscoverSection,
    sectionState: DiscoverSectionState,
    favoriteBookUrls: ImmutableSet<String>,
    banners: kotlinx.collections.immutable.ImmutableList<NoveliaBanner>,
    isSearch: Boolean,
    searchKey: String,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    onRefresh: () -> Unit,
    onSilentRefresh: () -> Unit,
    onOpenBookInfo: (NoveliaBookSummary, sharedCoverKey: String?) -> Unit,
    onAddToShelf: (NoveliaBookSummary) -> Unit,
    onLoadNextPage: () -> Unit,
    onConsumeScrollCompensate: () -> Unit,
    onBannerClick: (NoveliaBanner) -> Unit,
    onBannerImageFailure: (String) -> Unit,
    imagePrefetchRows: Int,
) {
    // 静默刷新：页面级 LifecycleOwner 的 ON_RESUME 同时覆盖「落到该 tab」与「应用回前台」
    // （MainScreen 每页独立生命周期：非前台页封顶 STARTED，前台页跟随 Activity）。
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onSilentRefresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    AppPullToRefresh(
        isRefreshing = sectionState.refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
        topPadding = contentPadding.calculateTopPadding(),
    ) {
        when {
            // 刷新中以下拉刷新圆圈为唯一反馈：内容区占位让位，避免两个圆圈同时出现
            sectionState.loading && !sectionState.refreshing && sectionState.items.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyMessage(
                        messageResId = R.string.loading,
                        isLoading = true,
                    )
                }
            }
            sectionState.error != null && !sectionState.refreshing && sectionState.items.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyMessage(
                        message = sectionState.error,
                        buttonText = stringResource(R.string.reload),
                        buttonImageVector = Icons.Default.Refresh,
                        onButtonClick = onRefresh,
                    )
                }
            }
            sectionState.items.isEmpty() -> {
                if (!sectionState.refreshing) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyMessage(
                            message = sectionState.appendError ?: if (sectionState.hasMore && sectionState.page >= 0) {
                                stringResource(R.string.novelia_filtered_page_empty)
                            } else if (isSearch && searchKey.isNotBlank()) {
                    stringResource(R.string.ui_discover_no_results)
                            } else {
                    stringResource(R.string.ui_discover_no_data)
                            },
                            buttonText = if (sectionState.hasMore && sectionState.page >= 0) {
                                stringResource(R.string.novelia_continue_search)
                            } else null,
                            onButtonClick = onLoadNextPage,
                        )
                    }
                }
            }
            else -> {
                DiscoverBookGrid(
                    contentPadding = contentPadding,
                    section = section,
                    items = sectionState.items,
                    banners = banners,
                    favoriteBookUrls = favoriteBookUrls,
                    loadingMore = sectionState.loading && !sectionState.refreshing,
                    appendError = sectionState.appendError,
                    hasMore = sectionState.hasMore,
                    scrollCompensateBy = sectionState.scrollCompensateBy,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    onOpenBookInfo = onOpenBookInfo,
                    onAddToShelf = onAddToShelf,
                    onLoadNextPage = onLoadNextPage,
                    onConsumeScrollCompensate = onConsumeScrollCompensate,
                    onBannerClick = onBannerClick,
                    onBannerImageFailure = onBannerImageFailure,
                    imagePrefetchRows = imagePrefetchRows,
                )
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun DiscoverBookGrid(
    contentPadding: PaddingValues,
    section: DiscoverSection,
    items: List<NoveliaBookSummary>,
    banners: kotlinx.collections.immutable.ImmutableList<NoveliaBanner>,
    favoriteBookUrls: ImmutableSet<String>,
    loadingMore: Boolean,
    appendError: String?,
    hasMore: Boolean,
    scrollCompensateBy: Int,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    onOpenBookInfo: (NoveliaBookSummary, sharedCoverKey: String?) -> Unit,
    onAddToShelf: (NoveliaBookSummary) -> Unit,
    onLoadNextPage: () -> Unit,
    onConsumeScrollCompensate: () -> Unit,
    onBannerClick: (NoveliaBanner) -> Unit,
    onBannerImageFailure: (String) -> Unit,
    imagePrefetchRows: Int,
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    // Web tab：仅列表；文库跟随发现页布局
    val isWeb = section == DiscoverSection.Web
    val isGridMode by remember(section, isLandscape) {
        derivedStateOf {
            val mode = DiscoverLayoutConfig.layout(isLandscape).mode
            !isWeb && mode != 0
        }
    }
    val columns by remember(section, isLandscape) {
        derivedStateOf {
            val prefs = DiscoverLayoutConfig.layout(isLandscape)
            when {
                isWeb -> prefs.listColumns.coerceAtLeast(1)
                prefs.mode == 0 -> prefs.listColumns.coerceAtLeast(1)
                else -> prefs.gridColumns.coerceAtLeast(1)
            }
        }
    }
    val bookItemTitleSmallFont by DiscoverLayoutConfig.titleSmallFontState
    val bookItemTitleMaxLines by DiscoverLayoutConfig.titleMaxLinesState
    val bookItemCoverShadow by DiscoverLayoutConfig.coverShadowState
    val showDivider by DiscoverLayoutConfig.showDividerState
    val listCoverWidth by DiscoverLayoutConfig.listCoverWidthState
    val gridCoverWidth by DiscoverLayoutConfig.gridCoverWidthState
    val showFastScroll by DiscoverLayoutConfig.fastScrollerState

    val mappedAt = remember(items) { System.currentTimeMillis() }
    val webCards = remember(items, section, mappedAt, favoriteBookUrls) {
        if (section != DiscoverSection.Web) emptyList()
        else items.map {
            it to NoveliaBookCardMapper.webFromSummary(
                it, mappedAt, isFavorite = it.toBookInfoNav(section).bookUrl in favoriteBookUrls,
            )
        }
    }
    val wenkuCards = remember(items, section, favoriteBookUrls) {
        if (section != DiscoverSection.Wenku) emptyList()
        else items.map {
            it to NoveliaBookCardMapper.wenkuFromSummary(
                it, isFavorite = it.toBookInfoNav(section).bookUrl in favoriteBookUrls,
            )
        }
    }
    val gridState = rememberLazyGridState()
    // Prefetch ~2 grid rows of covers (list does not prefetch).
    val beyondBoundsItemCount = if (isGridMode) {
        columns * imagePrefetchRows.coerceAtLeast(0)
    } else {
        0
    }

    LaunchedEffect(scrollCompensateBy) {
        if (scrollCompensateBy > 0) {
            val index = gridState.firstVisibleItemIndex
            val offset = gridState.firstVisibleItemScrollOffset
            gridState.scrollToItem(index + scrollCompensateBy, offset)
            onConsumeScrollCompensate()
        }
    }

    LaunchedEffect(gridState, items.size, loadingMore, appendError) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = info.totalItemsCount
            total > 0 && last >= total - 3
        }
            .distinctUntilChanged()
            .collect { nearEnd ->
                if (nearEnd && !loadingMore && appendError == null) {
                    onLoadNextPage()
                }
            }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 发现页的列数由布局设置直接决定，封面宽度只作为上限参与卡片自身约束。
        val effectiveColumns = columns.coerceAtLeast(1)
        FastScrollLazyVerticalGrid(
            columns = GridCells.Fixed(effectiveColumns),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = adaptiveContentPaddingBookshelf(
                top = contentPadding.calculateTopPadding(),
                bottom = if (ThemeConfig.useFloatingBottomBar || ThemeConfig.enableBlur) 120.dp else 8.dp,
                horizontal = 8.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(if (isGridMode) 8.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isGridMode) 8.dp else 0.dp),
            showFastScroll = showFastScroll,
            beyondBoundsItemCount = if (isGridMode) {
                effectiveColumns * imagePrefetchRows.coerceAtLeast(0)
            } else {
                0
            },
        ) {
            if (isWeb && banners.isNotEmpty()) {
                item(
                    key = "novelia-banner-carousel",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "novelia-banner",
                ) {
                    NoveliaBannerCarousel(
                        banners = banners,
                        onClick = onBannerClick,
                        onImageFailure = onBannerImageFailure,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }
            if (isWeb) {
                items(
                    items = webCards,
                    key = { (summary, _) -> summary.stableId },
                    contentType = { NoveliaBookCardContentType.WebList },
                ) { (summary, card) ->
                    val nav = remember(summary, section) { summary.toBookInfoNav(section) }
                    val sharedCardKey = bookWebSharedElementKey(
                        nav.bookUrl,
                        "discover:web",
                    )
                    WebBookCard(
                        item = card,
                        titleMaxLines = bookItemTitleMaxLines,
                        titleSmallFont = bookItemTitleSmallFont,
                        showDivider = showDivider,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        sharedCardKey = sharedCardKey,
                        onClick = { onOpenBookInfo(summary, sharedCardKey) },
                        onLongClick = { onAddToShelf(summary) },
                    )
                }
            } else {
                items(
                    items = wenkuCards,
                    key = { (summary, _) -> summary.stableId },
                    contentType = {
                        if (isGridMode) NoveliaBookCardContentType.WenkuGrid
                        else NoveliaBookCardContentType.WenkuList
                    },
                ) { (summary, card) ->
                    val nav = remember(summary, section) { summary.toBookInfoNav(section) }
                    val sharedCoverKey = bookCoverSharedElementKey(
                        nav.bookUrl,
                        "discover:wenku",
                    )
                    WenkuBookCard(
                        item = card,
                        isGrid = isGridMode,
                        titleMaxLines = bookItemTitleMaxLines,
                        titleSmallFont = bookItemTitleSmallFont,
                        coverShadow = bookItemCoverShadow,
                        showDivider = showDivider,
                        listCoverWidth = listCoverWidth,
                        gridCoverWidth = gridCoverWidth,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        sharedCoverKey = sharedCoverKey,
                        onClick = { onOpenBookInfo(summary, sharedCoverKey) },
                        onLongClick = { onAddToShelf(summary) },
                    )
                }
            }
            if (loadingMore || appendError != null || !hasMore) {
                item(
                    key = "load-more-footer",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "load-more-footer",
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
