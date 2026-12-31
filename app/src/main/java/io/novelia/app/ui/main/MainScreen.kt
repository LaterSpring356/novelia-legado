package io.novelia.app.ui.main

import android.content.Intent
import android.os.SystemClock
import android.view.ViewConfiguration
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.core.performance.PreloadRuntimeProvider
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.ui.main.bookshelf.BookshelfScreen
import io.novelia.app.ui.main.bookshelf.BookshelfViewModel
import io.novelia.app.ui.main.home.HomeDashboardRouteScreen
import io.novelia.app.ui.main.novelia.discover.DiscoverSection
import io.novelia.app.ui.main.novelia.discover.NoveliaDiscoverScreen
import io.novelia.app.ui.main.novelia.discover.toBookInfoNav
import io.novelia.app.ui.main.novelia.forum.NoveliaForumListScreen
import io.novelia.app.ui.main.novelia.rank.NoveliaRankDestinationScreen
import io.novelia.app.ui.main.my.MyScreen
import io.novelia.app.ui.main.my.PrefClickEvent
import io.novelia.app.ui.main.pager.LocalMainPageIndex
import io.novelia.app.ui.main.pager.LocalMainPagerBottomBarState
import io.novelia.app.ui.main.pager.LocalMainPagerBottomTabsEnabled
import io.novelia.app.ui.main.pager.LocalMainPagerTopBarHost
import io.novelia.app.ui.main.pager.MainPagerBottomBarState
import io.novelia.app.ui.main.pager.MainPagerTopBarHost
import io.novelia.app.ui.main.pager.MainShellChromeMode
import io.novelia.app.ui.main.pager.resolveMainShellChromeMode
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.button.series.MediumTonalButton
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.GlassDefaults
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.navigation.AppNavigationBar
import io.novelia.app.ui.widget.components.navigation.AppNavigationBarItem
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.widget.components.mochi.MochiNavigationRailItem
import io.novelia.app.ui.widget.components.pager.rememberPagerFlingPassThroughConnection
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.pager.MainPagerTopBar
import io.novelia.app.ui.widget.components.topbar.pager.rememberMainPagerTopBarAppBarState
import io.novelia.app.ui.widget.dialog.TextDialog
import io.novelia.app.utils.sendToClip
import io.novelia.app.utils.openUrl
import io.novelia.app.utils.showDialogFragment
import io.novelia.app.utils.startActivityForBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.withContext
import io.novelia.performance.PreloadToken
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.NavigationRailDefaults
import top.yukonga.miuix.kmp.basic.NavigationRailValue
import top.yukonga.miuix.kmp.basic.rememberNavigationRailState
import top.yukonga.miuix.kmp.basic.NavigationRail as MiuixNavigationRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem as MiuixNavigationRailItem

@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class
)
@Composable
fun MainScreen(
    viewModel: MainViewModel = koinViewModel(),
    preloadRuntime: PreloadRuntimeProvider = koinInject(),
    useRail: Boolean,
    onNavigationRailWidthChanged: (androidx.compose.ui.unit.Dp) -> Unit = {},
    tabBarState: MainTabBarState,
    onOpenSettings: () -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToSearch: (String?) -> Unit,
    onNavigateToDiscoverSearch: (MainRouteSearch) -> Unit = {},
    onNavigateToCache: (Long, NoveliaContentKind?) -> Unit,
    onNavigateToBookCacheManage: () -> Unit,
    onNavigateToBackupSettings: () -> Unit,
    onNavigateToBookInfo: (name: String, author: String, bookUrl: String, origin: String?, coverPath: String?, sharedCoverKey: String?) -> Unit,
    onNavigateToRuleSub: () -> Unit,
    onNavigateToReadRecord: () -> Unit,
    onNavigateToReadRecordOverview: () -> Unit,
    onNavigateToHighlightTagRule: () -> Unit,
    onNavigateToTagDict: () -> Unit = {},
    onNavigateToAbout: () -> Unit,
    onNavigateToAllBookmarks: () -> Unit = {},
    onNavigateToDictRules: () -> Unit = {},
    onNavigateToReplaceRules: () -> Unit = {},
    onNavigateToTxtTocRules: () -> Unit = {},
    onNavigateToNoveliaAuth: (String?) -> Unit = {},
    onNavigateToForumArticle: (String) -> Unit = {},
    onNavigateToForumEditor: (String?) -> Unit = {},
    onNavigateToForumProfile: () -> Unit = {},
    onNavigateToStrikes: () -> Unit = {},
    onNavigateToBlacklist: () -> Unit = {},
    onNavigateToForumSearch: (String, String?) -> Unit = { _, _ -> },
    /** 私密功能需要本地密码时引导去设置页（上游 7b1e90e02a） */
    onNavigateToPrivateSettings: () -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val inListPane = LocalInListPane.current
    val effectiveUseRail = useRail || inListPane
    val density = LocalDensity.current
    val mainUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val defaultHelpTitle = stringResource(R.string.help)

    LaunchedEffect(viewModel, context) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is MainEffect.OpenUrl -> {
                    context.openUrl(effect.url)
                }

                is MainEffect.CopyUrl -> context.sendToClip(effect.url)
                is MainEffect.ShowMarkdown -> {
                    val activity = context as? AppCompatActivity ?: return@collectLatest
                    val title = effect.title.ifBlank { defaultHelpTitle }
                    val mdText = withContext(Dispatchers.IO) {
                        context.assets
                            .open("help/md/${effect.path}.md")
                            .bufferedReader()
                            .use { it.readText() }
                    }
                    activity.showDialogFragment(TextDialog(title, mdText, TextDialog.Mode.MD))
                }

                is MainEffect.StartActivity -> {
                    context.startActivity(Intent(context, effect.destination).apply {
                        effect.configTag?.let { putExtra("configTag", it) }
                    })
                }

                MainEffect.ExitApp -> (context as? ComponentActivity)?.finish()
                MainEffect.NavigateToReadRecord -> onNavigateToReadRecord()
                MainEffect.NavigateToHighlightTagRule -> onNavigateToHighlightTagRule()
                MainEffect.NavigateToTagDict -> onNavigateToTagDict()
                MainEffect.NavigateToAbout -> onNavigateToAbout()
            }
        }
    }

    val destinations = mainUiState.destinations
    val preloadPolicy by preloadRuntime.coordinator.policy.collectAsStateWithLifecycle()

    // Fallback if bookshelf is never shown (e.g. default tab is Home).
    LaunchedEffect(preloadPolicy.warmFallbackDelayMs) {
        delay(preloadPolicy.warmFallbackDelayMs)
        MainUiWarmup.markWarm()
    }

    val uiWarm by MainUiWarmup.isWarm.collectAsStateWithLifecycle()
    // Keep opened destinations composed without changing the pager cache window per transition.
    val keepAlivePages = remember { mutableStateSetOf<Int>() }
    val precomposedPages = remember { mutableStateSetOf<Int>() }

    val initialPage = remember(destinations, mainUiState.defaultHomePage) {
        val index = destinations.indexOfFirst {
            it.route == mainUiState.defaultHomePage
        }
        if (index != -1) index else 0
    }
    val pagerState = rememberPagerState(initialPage = initialPage) { destinations.size }
    val pagerNestedScrollConnection = rememberPagerFlingPassThroughConnection(
        state = pagerState,
        orientation = Orientation.Horizontal,
    )
    val mainPagerBottomBarState = remember { MainPagerBottomBarState() }
    LaunchedEffect(pagerState.settledPage) {
        mainPagerBottomBarState.reveal()
    }
    val bottomBarScrollConnection = remember(pagerNestedScrollConnection, mainPagerBottomBarState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                mainPagerBottomBarState.onScroll(available.y)
                return pagerNestedScrollConnection.onPreScroll(available, source)
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                mainPagerBottomBarState.onScroll(available.y)
                return pagerNestedScrollConnection.onPostScroll(consumed, available, source)
            }

            override suspend fun onPreFling(available: Velocity): Velocity =
                pagerNestedScrollConnection.onPreFling(available)

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                pagerNestedScrollConnection.onPostFling(consumed, available)
        }
    }
    var bookshelfScrollToTopRequest by remember { mutableLongStateOf(0L) }
    var lastBookshelfNavClickTime by remember { mutableLongStateOf(0L) }
    // Pre-compose destination before animateScrollToPage so mid-anim is not empty shell.
    var pendingExpandPage by remember { mutableIntStateOf(-1) }
    var activePreloadToken by remember { mutableStateOf<PreloadToken?>(null) }

    fun trimKeepAlivePages(vararg protectedPages: Int) {
        val limit = preloadPolicy.mainPageKeepAlive.coerceAtLeast(1)
        val protected = protectedPages.filter { it in destinations.indices }.toSet()
        while (keepAlivePages.size > limit) {
            val removable = keepAlivePages.firstOrNull { it !in protected } ?: break
            keepAlivePages.remove(removable)
        }
    }

    LaunchedEffect(pagerState.settledPage, uiWarm, destinations.size) {
        if (!uiWarm) return@LaunchedEffect
        val settled = pagerState.settledPage
        if (settled in destinations.indices) {
            keepAlivePages.add(settled)
            trimKeepAlivePages(settled, pendingExpandPage)
        }
        keepAlivePages.retainAll { it in destinations.indices }
    }

    LaunchedEffect(pagerState.isScrollInProgress) {
        if (pagerState.isScrollInProgress) {
            if (activePreloadToken == null) {
                activePreloadToken = preloadRuntime.coordinator.beginIntent("main.pager.drag")
            }
        } else {
            activePreloadToken?.let { token ->
                preloadRuntime.coordinator.settle(token)
                delay(250)
                preloadRuntime.coordinator.markIdle(token)
            }
            activePreloadToken = null
        }
    }

    LaunchedEffect(preloadPolicy.mainPageKeepAlive) {
        trimKeepAlivePages(pagerState.settledPage, pendingExpandPage)
    }

    LaunchedEffect(
        uiWarm,
        pagerState.settledPage,
        destinations.size,
        preloadPolicy.mainPageNeighborPrecompose,
    ) {
        if (!uiWarm) return@LaunchedEffect
        if (preloadPolicy.mainPageNeighborPrecompose <= 0) {
            precomposedPages.clear()
            return@LaunchedEffect
        }
        delay(800)
        val center = pagerState.settledPage
        for (page in destinations.indices.sortedBy { abs(it - center) }) {
            if (page == center || page in precomposedPages) continue
            while (pendingExpandPage != -1 || pagerState.isScrollInProgress) {
                delay(250)
            }
            if (pagerState.settledPage != center) return@LaunchedEffect
            precomposedPages.add(page)
            withFrameNanos { }
            withFrameNanos { }
            delay(200)
        }
        precomposedPages.retainAll { it in destinations.indices }
    }

    fun requestBookshelfScrollToTop(index: Int) {
        bookshelfScrollToTopRequest++
        pendingExpandPage = index
        coroutineScope.launch {
            withFrameNanos { }
            pagerState.animateScrollToPage(index)
            pendingExpandPage = -1
        }
    }

    fun handleMainDestinationClick(index: Int, destination: MainDestination) {
        MainUiJankProbe.event("tab.click index=$index dest=${destination.route}")
        if (destination == MainDestination.Bookshelf) {
            val now = SystemClock.uptimeMillis()
            if (
                (pagerState.currentPage == index || pagerState.targetPage == index) &&
                now - lastBookshelfNavClickTime <= ViewConfiguration.getDoubleTapTimeout()
            ) {
                requestBookshelfScrollToTop(index)
                lastBookshelfNavClickTime = 0L
                return
            }
            lastBookshelfNavClickTime = now
        }
        if (index == pagerState.settledPage && !pagerState.isScrollInProgress) {
            return
        }
        val token = preloadRuntime.coordinator.beginIntent("main.tab.click")
        activePreloadToken = token
        pendingExpandPage = index
        coroutineScope.launch {
            // 上游点击 tab 直接起动画（MainScreen 无预热等待）。uiWarm 时所有主页面
            // 已组合，双帧等待纯属延迟，跳过；冷启动窗口（beyond=0）才保留预热。
            if (!uiWarm) {
                withFrameNanos { }
                withFrameNanos { }
            }
            if (!preloadRuntime.coordinator.isCurrent(token)) return@launch
            preloadRuntime.coordinator.beginTransition(token)
            MainUiJankProbe.event("tab.animateTo index=$index dest=${destination.route}")
            pagerState.animateScrollToPage(index)
            if (!preloadRuntime.coordinator.isCurrent(token)) return@launch
            MainUiJankProbe.event("tab.animateTo.done index=$index")
            pendingExpandPage = -1
            if (uiWarm) {
                keepAlivePages.add(index)
                trimKeepAlivePages(index)
            }
        }
    }
    LaunchedEffect(destinations) {
        if (destinations.isNotEmpty() && pagerState.currentPage !in destinations.indices) {
            pagerState.scrollToPage(destinations.lastIndex)
        }
    }
    // 悬浮底栏由 MainActivity 在共享元素浮层之上绘制，此处只上报当前页与点击行为
    LaunchedEffect(tabBarState) {
        snapshotFlow { pagerState.targetPage }.collect { tabBarState.selectedIndex = it }
    }
    DisposableEffect(tabBarState, destinations) {
        tabBarState.onTabAction = { index, doubleClick ->
            val destination = destinations.getOrNull(index)
            if (destination != null) {
                if (doubleClick && destination == MainDestination.Bookshelf) {
                    requestBookshelfScrollToTop(index)
                } else {
                    handleMainDestinationClick(index, destination)
                }
            }
        }
        onDispose { tabBarState.onTabAction = null }
    }

    val labelVisibilityMode = mainUiState.labelVisibilityMode
    val isUnlabeled = labelVisibilityMode == "unlabeled"
    val alwaysShowLabel = labelVisibilityMode == "labeled"
    val showLabel = !isUnlabeled
    val isDark = LegadoTheme.isDark
    val hasCustomNavigationIcons = destinations.any { destination ->
        destination.resolvedIconPath(selected = false, dark = isDark).isNotEmpty() ||
            destination.resolvedIconPath(selected = true, dark = isDark).isNotEmpty()
    }

    val engine = LegadoTheme.composeEngine
    val mainShellChromeMode = resolveMainShellChromeMode(engine, mainUiState.usePagerTopBar)
    val usePagerTopBar = mainShellChromeMode == MainShellChromeMode.OxygenPager
    val showMainBottomNavigation = mainUiState.showBottomView && !usePagerTopBar
    val pagerTopBarTitles = destinations.map { stringResource(it.labelId) }
        .let { labels -> remember(labels) { labels.toImmutableList() } }
    val mainPagerTopBarHost = remember { MainPagerTopBarHost() }
    val mainPagerTopBarAppBarState = rememberMainPagerTopBarAppBarState(usePagerTopBar)

    val navState = rememberWideNavigationRailState(
        initialValue = if (mainUiState.navExtended)
            WideNavigationRailValue.Expanded
        else
            WideNavigationRailValue.Collapsed
    )

    Row(modifier = Modifier.fillMaxSize()) {
        if (effectiveUseRail && mainUiState.showBottomView) {
            if (LegadoTheme.composeEngine == ComposeEngine.Miuix && !hasCustomNavigationIcons) {
                val miuixNavState = rememberNavigationRailState(
                    initialValue = if (mainUiState.navExtended) {
                        NavigationRailValue.Expanded
                    } else {
                        NavigationRailValue.Collapsed
                    }
                )
                LaunchedEffect(miuixNavState.currentValue) {
                    viewModel.setNavExtended(
                        miuixNavState.currentValue == NavigationRailValue.Expanded
                    )
                }
                Box(modifier = Modifier.fillMaxHeight()) {
                MiuixNavigationRail(
                    modifier = Modifier.onSizeChanged {
                        onNavigationRailWidthChanged(with(density) { it.width.toDp() })
                    },
                    state = miuixNavState,
                    // The list-detail pane already sits inside the system-bar safe area.
                    defaultWindowInsetsPadding = !inListPane,
                    header = {
                        FloatingActionButton(
                            modifier = Modifier
                                .align(Alignment.Start)
                                .padding(start = NavigationRailDefaults.ExpandedItemHorizontalMargin),
                            onClick = { onNavigateToSearch(null) },
                        ) {
                            AppIcon(
                                Icons.Default.Search,
                                contentDescription = null,
                                tint = Color.White
                            )
                        }
                    }
                ) {
                destinations.forEachIndexed { index, destination ->
                        val selected = pagerState.targetPage == index
                        var showGroupMenu by remember { mutableStateOf(false) }
                        val haptic = LocalHapticFeedback.current
                        val destinationLabel = stringResource(destination.labelId)
                        Box {
                            MiuixNavigationRailItem(
                                modifier = Modifier
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = destinationLabel
                                    }
                                    .then(
                                        if (destination == MainDestination.Bookshelf) {
                                            Modifier.combinedClickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = {
                                                    handleMainDestinationClick(index, destination)
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    showGroupMenu = true
                                                }
                                            )
                                        } else Modifier
                                    ),
                                selected = selected,
                                onClick = { handleMainDestinationClick(index, destination) },
                                icon = AppIcons.mainDestination(destination, selected),
                                label = destinationLabel.takeIf { !isUnlabeled }.orEmpty(),
                            )
                            if (destination == MainDestination.Bookshelf && showGroupMenu) {
                                BookshelfRailGroupMenu(
                                    expanded = showGroupMenu,
                                    onDismissRequest = { showGroupMenu = false },
                                    onBeforeSelectGroup = {
                                        if (pagerState.currentPage != index) {
                                            pagerState.scrollToPage(index)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
                }
            } else WideNavigationRail(
                modifier = Modifier.onSizeChanged {
                    onNavigationRailWidthChanged(with(density) { it.width.toDp() })
                },
                state = navState,
                // The list-detail pane already sits inside the system-bar safe area.
                windowInsets = if (inListPane) WindowInsets(0) else WideNavigationRailDefaults.windowInsets,
                header = {
                    val expanded = navState.targetValue == WideNavigationRailValue.Expanded

                    Column {
                        MediumTonalButton(
                            modifier = Modifier.padding(start = 24.dp),
                            onClick = {
                                coroutineScope.launch {
                                    val targetExpanded = !expanded
                                    if (targetExpanded) navState.expand()
                                    else navState.collapse()
                                    viewModel.setNavExtended(targetExpanded)
                                }
                            },
                            icon = if (expanded) {
                                Icons.AutoMirrored.Filled.MenuOpen
                            } else {
                                Icons.Default.Menu
                            },
                            contentDescription = stringResource(
                                if (expanded) R.string.collapse else R.string.expand
                            ),
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        ExtendedFloatingActionButton(
                            modifier = Modifier.padding(start = 20.dp),
                            onClick = { onNavigateToSearch(null) },
                            expanded = expanded,
                            icon = { AppIcon(Icons.Default.Search, contentDescription = null) },
                            text = { AppText(stringResource(R.string.search)) }
                        )
                    }
                }
            ) {
                // Keep items directly in WideNavigationRail content, matching upstream. The rail owns
                // its insets and arrangement; nesting a scrollable Column clips the last item.
                destinations.forEachIndexed { index, destination ->
                    val selected = pagerState.targetPage == index
                    var showGroupMenu by remember { mutableStateOf(false) }
                    val haptic = LocalHapticFeedback.current
                    val destinationLabel = stringResource(destination.labelId)
                    val railLabel = destinationLabel.takeIf {
                        labelVisibilityMode != "unlabeled"
                    }
                    val railIcon: @Composable () -> Unit = {
                        Box {
                            NavigationIcon(
                                destination = destination,
                                selected = selected,
                                modifier = if (
                                    destination == MainDestination.Bookshelf &&
                                    LegadoTheme.composeEngine != ComposeEngine.Mochi
                                ) {
                                    Modifier.combinedClickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {
                                            handleMainDestinationClick(index, destination)
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            showGroupMenu = true
                                        }
                                    )
                                } else Modifier
                            )

                            if (destination == MainDestination.Bookshelf && showGroupMenu) {
                                BookshelfRailGroupMenu(
                                    expanded = showGroupMenu,
                                    onDismissRequest = { showGroupMenu = false },
                                    onBeforeSelectGroup = {
                                        if (pagerState.currentPage != index) {
                                            pagerState.scrollToPage(index)
                                        }
                                    }
                                )
                            }
                        }
                    }
                    val railItemModifier = Modifier.semantics(mergeDescendants = true) {
                        contentDescription = "nav_${destination.route}"
                    }

                    if (LegadoTheme.composeEngine == ComposeEngine.Mochi) {
                        MochiNavigationRailItem(
                            expanded = navState.targetValue == WideNavigationRailValue.Expanded,
                            selected = selected,
                            onClick = { handleMainDestinationClick(index, destination) },
                            modifier = railItemModifier,
                            onLongClick = if (destination == MainDestination.Bookshelf) {
                                {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    showGroupMenu = true
                                }
                            } else null,
                            label = railLabel,
                            icon = railIcon,
                        )
                    } else {
                        WideNavigationRailItem(
                            modifier = railItemModifier,
                            railExpanded = navState.targetValue == WideNavigationRailValue.Expanded,
                            selected = selected,
                            onClick = {
                                handleMainDestinationClick(index, destination)
                            },
                            icon = railIcon,
                            label = railLabel?.let { { AppText(it) } },
                        )
                    }
                }
            }
        }

        AppScaffold(
            modifier = if (mainPagerTopBarAppBarState != null) {
                Modifier
                    .weight(1f)
                    .nestedScroll(mainPagerTopBarAppBarState.nestedScrollConnection)
            } else {
                Modifier.weight(1f)
            },
            topBar = {
                if (usePagerTopBar) {
                    MainPagerTopBar(
                        pagerState = pagerState,
                        titles = pagerTopBarTitles,
                        host = mainPagerTopBarHost,
                        appBarState = mainPagerTopBarAppBarState,
                    )
                }
            },
            bottomBar = {
                if (!effectiveUseRail && showMainBottomNavigation && !mainUiState.useFloatingBottomBar) {
                    Box(modifier = Modifier.fillMaxWidth().height(80.dp))
                }
            },
            contentWindowInsets = WindowInsets(0)
        ) { padding ->
            Box(
                modifier = if (usePagerTopBar) {
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .consumeWindowInsets(padding)
                } else {
                    Modifier.fillMaxSize()
                }
            ) {
                MainContentBackdrop {
                    // Keep the lazy pager structure stable after warm. Unvisited slots stay as cheap
                    // placeholders; changing this radius per transition remeasures opened pages.
                    val maxBeyond = max(0, destinations.size - 1)
                    val settledPage = pagerState.settledPage
                    val beyondViewport = if (uiWarm) {
                        val targetDistance = if (pendingExpandPage in destinations.indices) {
                            abs(pendingExpandPage - settledPage)
                        } else {
                            0
                        }
                        val idleNeighborDistance = preloadPolicy.mainPageNeighborPrecompose
                            .coerceIn(0, maxBeyond)
                        val transitionDistance = if (pendingExpandPage in destinations.indices) {
                            if (targetDistance > 1) {
                                0
                            } else {
                                maxOf(targetDistance, idleNeighborDistance)
                            }
                        } else {
                            idleNeighborDistance
                        }
                        val precomposeDistance = precomposedPages.maxOfOrNull {
                            abs(it - settledPage)
                        } ?: 0
                        maxOf(transitionDistance, precomposeDistance)
                            .coerceAtMost(maxBeyond)
                    } else {
                        0
                    }
                    HorizontalPager(
                        state = pagerState,
                        pageNestedScrollConnection = bottomBarScrollConnection,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                with(sharedTransitionScope) {
                                    if (this != null) Modifier.skipToLookaheadSize() else Modifier
                                }
                            ),
                        // Split panes reserve the leading edge for system predictive back. Letting
                        // the pager consume that drag leaves a second page/rail underneath on cancel.
                        userScrollEnabled = !inListPane,
                        beyondViewportPageCount = beyondViewport
                    ) { page ->
                        val destination = destinations.getOrNull(page) ?: return@HorizontalPager
                        // 仅 settled 为前台；不要跟 isScrollInProgress（部分机型停稳后会抖，导致
                        // isActive 闪断 → LoadInitial/composition 副作用重跑）。
                        val isActive = page == settledPage
                        // 每页独立 LifecycleOwner：离屏页降为 STARTED，让页内 GIF 等
                        // 生命周期感知资源（如 SourceIcon 动画）自动暂停（上游 13685b336）。
                        val pageLifecycleOwner = rememberMainPageLifecycleOwner(
                            isActive = isActive
                        )
                        val tabTransitionTarget = pendingExpandPage.takeIf { it in destinations.indices }
                        val transitionCurrentPage = pagerState.currentPage
                        val inTabTransitionPath = tabTransitionTarget?.let { target ->
                            page in min(transitionCurrentPage, target)..max(transitionCurrentPage, target) &&
                                abs(page - transitionCurrentPage) <= 1
                        } == true
                        val showFullPage = isActive ||
                            page in keepAlivePages ||
                            page in precomposedPages ||
                            page == pendingExpandPage ||
                            (pagerState.isScrollInProgress &&
                                if (tabTransitionTarget != null) {
                                    inTabTransitionPath
                                } else {
                                    abs(page - transitionCurrentPage) <= 1
                                })
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithContent {
                                    val inOuterViewport = if (pagerState.isScrollInProgress) {
                                        abs(page - pagerState.currentPage) <= 1
                                    } else {
                                        page == pagerState.settledPage
                                    }
                                    if (inOuterViewport) drawContent()
                                }
                        ) {
                            CompositionLocalProvider(
                                LocalLifecycleOwner provides pageLifecycleOwner,
                                LocalMainPageIndex provides page,
                                LocalMainPagerTopBarHost provides
                                    if (usePagerTopBar) mainPagerTopBarHost else null,
                                LocalMainPagerBottomBarState provides
                                    if (usePagerTopBar) mainPagerBottomBarState else null,
                                LocalMainPagerBottomTabsEnabled provides
                                    (usePagerTopBar && !effectiveUseRail),
                            ) {
                            when (destination) {
                                MainDestination.Home -> {
                                    if (showFullPage) {
                                        HomeDashboardRouteScreen(
                                            onOpenBook = { book ->
                                                context.startActivityForBook(book)
                                            },
                                            onNavigateToReadRecord = onNavigateToReadRecord,
                                            onNavigateToReadRecordOverview = onNavigateToReadRecordOverview,
                                            onNavigateToBookCacheManage = onNavigateToBookCacheManage,
                                            sharedTransitionScope = sharedTransitionScope,
                                            animatedVisibilityScope = animatedVisibilityScope,
                                        )
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize())
                                    }
                                }

                                MainDestination.Bookshelf -> BookshelfScreen(
                                    scrollToTopRequest = bookshelfScrollToTopRequest,
                                    onBookClick = { book ->
                                        context.startActivityForBook(book)
                                    },
                                    onBookLongClick = { book, sharedCoverKey ->
                                        onNavigateToBookInfo(
                                            book.name,
                                            book.author,
                                            book.bookUrl,
                                            book.origin,
                                            book.getDisplayCover(),
                                            sharedCoverKey
                                        )
                                    },
                                    onNavigateToSearch = { query -> onNavigateToSearch(query) },
                                    onNavigateToCache = onNavigateToCache,
                                    onRequireLogin = { target -> onNavigateToNoveliaAuth(target) },
                                    onNavigateToSettings = onNavigateToPrivateSettings,
                                    sharedTransitionScope = sharedTransitionScope,
                                    animatedVisibilityScope = animatedVisibilityScope,
                                )

                                MainDestination.Discover -> {
                                    if (showFullPage) {
                                        NoveliaDiscoverScreen(
                                            isActive = isActive,
                                            onRequireLogin = { target -> onNavigateToNoveliaAuth(target) },
                                            onNavigateToSearch = onNavigateToDiscoverSearch,
                                            onOpenBookInfo = { name, author, bookUrl, origin, coverPath, sharedCoverKey ->
                                                onNavigateToBookInfo(
                                                    name,
                                                    author,
                                                    bookUrl,
                                                    origin,
                                                    coverPath,
                                                    sharedCoverKey,
                                                )
                                            },
                                            sharedTransitionScope = sharedTransitionScope,
                                            animatedVisibilityScope = animatedVisibilityScope,
                                        )
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize())
                                    }
                                }

                                MainDestination.Rank -> {
                                    if (showFullPage) {
                                        NoveliaRankDestinationScreen(
                                            isActive = isActive,
                                            onOpenBookInfo = { summary ->
                                                val nav = summary.toBookInfoNav(DiscoverSection.Web)
                                                onNavigateToBookInfo(
                                                    nav.name,
                                                    nav.author,
                                                    nav.bookUrl,
                                                    nav.origin,
                                                    nav.coverPath,
                                                    null,
                                                )
                                            },
                                        )
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize())
                                    }
                                }

                                MainDestination.Forum -> {
                                    if (showFullPage) {
                                        NoveliaForumListScreen(
                                            isTabletLayout = useRail,
                                            isActive = isActive,
                                            onNavigateToArticle = onNavigateToForumArticle,
                                            onNavigateToEditor = onNavigateToForumEditor,
                                             onNavigateToProfile = onNavigateToForumProfile,
                                             onNavigateToSearch = onNavigateToForumSearch,
                                            onRequireLogin = { target -> onNavigateToNoveliaAuth(target) },
                                        )
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize())
                                    }
                                }

                                MainDestination.My -> {
                                    if (showFullPage) {
                                        MyScreen(
                                            onOpenSettings = onOpenSettings,
                                            onNavigateToChat = onNavigateToChat,
                                            onNavigateToNoveliaLogin = { onNavigateToNoveliaAuth("my") },
                                            onNavigateToForumProfile = onNavigateToForumProfile,
                                            onNavigateToStrikes = onNavigateToStrikes,
                                            onNavigateToBlacklist = onNavigateToBlacklist,
                                            onNavigateToAllBookmarks = onNavigateToAllBookmarks,
                                            onNavigateToDictRules = onNavigateToDictRules,
                                            onNavigateToReplaceRules = onNavigateToReplaceRules,
                                            onNavigateToTxtTocRules = onNavigateToTxtTocRules,
                                            onNavigate = { event ->
                                                when (event) {
                                                    PrefClickEvent.OpenBookCacheManage -> onNavigateToBookCacheManage()
                                                    PrefClickEvent.OpenReadRecord -> onNavigateToReadRecord()
                                                    else -> viewModel.onPrefClickEvent(event)
                                                }
                                            }
                                        )
                                    } else {
                                        Box(modifier = Modifier.fillMaxSize())
                                    }
                                }
                            }
                            }
                        }
                    }
                }

            }
        }
    }
}

@Composable
private fun MainContentBackdrop(
    content: @Composable () -> Unit,
) {
    Box(content = { content() })
}

@Composable
private fun BookshelfRailGroupMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onBeforeSelectGroup: suspend () -> Unit,
    viewModel: BookshelfViewModel = koinViewModel()
) {
    val groupState by viewModel.groupSelectorState.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()

    RoundDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest
    ) { dismiss ->
        groupState.groups.forEachIndexed { groupIndex, group ->
            RoundDropdownMenuItem(
                text = group.groupName,
                onClick = {
                    coroutineScope.launch {
                        onBeforeSelectGroup()
                        viewModel.changeGroup(group.groupId)
                        dismiss()
                    }
                },
                trailingIcon = {
                    if (groupState.selectedGroupIndex == groupIndex) {
                        Icon(
                            Icons.Default.Check,
                            null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun rememberMainPageLifecycleOwner(isActive: Boolean): LifecycleOwner {
    val parentLifecycle = LocalLifecycleOwner.current.lifecycle
    val currentActive by rememberUpdatedState(isActive)
    val owner = remember(parentLifecycle) { MainPageLifecycleOwner() }

    DisposableEffect(parentLifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            owner.update(parentLifecycle.currentState, currentActive)
        }
        parentLifecycle.addObserver(observer)
        owner.update(parentLifecycle.currentState, currentActive)
        onDispose {
            parentLifecycle.removeObserver(observer)
            owner.destroy()
        }
    }

    LaunchedEffect(isActive, parentLifecycle) {
        owner.update(parentLifecycle.currentState, isActive)
    }

    return owner
}
