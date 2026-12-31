package io.novelia.app.ui.main

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.NavDisplay
import io.novelia.app.BuildConfig
import io.novelia.app.R
import io.novelia.app.base.BaseComposeActivity
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.domain.novelia.NoveliaLink
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.config.AppConfig
import io.novelia.app.model.ReadAloud
import io.novelia.app.help.config.LocalConfig
import io.novelia.app.help.coroutine.Coroutine
import io.novelia.app.help.storage.Backup
import io.novelia.app.lib.dialogs.alert
import io.novelia.app.ui.about.CrashLogsDialog
import io.novelia.app.ui.book.changecover.ChangeCoverDialog
import io.novelia.app.ui.book.read.ReadBookInputHandler
import io.novelia.app.ui.book.read.ReadBookRouteHost
import io.novelia.app.feature.reader.core.model.PageDirection
import io.novelia.app.ui.config.otherConfig.OtherConfig
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.ProvideAppContentColor
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.widget.components.FloatingBottomBar
import io.novelia.app.ui.widget.components.coui.CouiFloatingNavigation
import io.novelia.app.ui.widget.components.coui.LocalCouiFloatingNavigation
import io.novelia.app.ui.widget.components.coui.rememberCouiCapsuleRenderer
import io.novelia.app.ui.widget.components.FloatingBottomBarItem
import io.novelia.app.ui.widget.components.mochi.AppMochiNavigationBar
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.welcome.WelcomeActivity
import io.novelia.app.ui.widget.components.privacy.PrivateAppStartGate
import io.novelia.app.ui.widget.dialog.VariableDialog
import io.novelia.app.domain.model.PlaybackCapsuleSource
import io.novelia.app.ui.book.audio.AudioPlayerMorphHost
import io.novelia.app.ui.book.readaloud.ReadAloudBarCapsuleSlot
import io.novelia.app.ui.book.readaloud.ReadAloudBarCapsuleEndPadding
import io.novelia.app.ui.book.readaloud.ReadAloudBarCapsuleSize
import io.novelia.app.ui.book.readaloud.ReadAloudPlayerMorphHost
import io.novelia.app.ui.book.readaloud.ReadAloudPlayerOverlayBus
import io.novelia.app.ui.book.readaloud.ReadAloudShellHost
import io.novelia.app.ui.book.readaloud.morph.CapsuleAnchorKind
import io.novelia.app.ui.book.readaloud.morph.rememberReadAloudMorphState
import io.novelia.app.ui.book.readaloud.player.ReadAloudPlayerViewModel
import io.novelia.app.domain.gateway.PlaybackCapsuleGateway
import io.novelia.app.domain.model.PlaybackCapsuleState
import io.novelia.app.ui.main.pager.MainShellChromeMode
import io.novelia.app.ui.main.pager.resolveMainShellChromeMode
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import io.novelia.app.utils.LogUtils
import io.novelia.app.utils.applyAppSystemBars
import io.novelia.app.utils.showDialogFragment
import io.novelia.app.utils.startActivity
import io.novelia.app.utils.openUrl
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.collections.immutable.toImmutableList
import org.koin.androidx.viewmodel.ext.android.viewModel
import com.itos.coui.backdrop.couiBackdrop
import com.itos.coui.backdrop.rememberCouiBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import ui.feice.mochi.basic.MochiTabItem

/**
 * 主界面
 */
open class MainActivity : BaseComposeActivity(), VariableDialog.Callback, ChangeCoverDialog.CallBack {

    companion object {
        private const val KEY_RESTORE_READ_ROUTE = "restoreReadRoute"
        private const val KEY_RESTORE_READ_BOOK_URL = "restoreReadBookUrl"
        private const val KEY_RESTORE_READ_ALOUD = "restoreReadAloud"
        private const val KEY_RESTORE_SHOW_READ_ALOUD_CONTROLS = "restoreShowReadAloudControls"
        private const val KEY_RESTORE_READ_IN_BOOKSHELF = "restoreReadInBookshelf"
        private const val KEY_RESTORE_READ_CHAPTER_CHANGED = "restoreReadChapterChanged"

        @Volatile
        var hasActiveReadBookRoute: Boolean = false

        fun createLauncherIntent(context: Context): Intent =
            MainIntent.createLauncherIntent(context)

        fun createHomeIntent(context: Context): Intent = MainIntent.createHomeIntent(context)

        fun createCacheIntent(
            context: Context,
            groupId: Long = -1L,
            kindOrdinal: Int = -1,
        ): Intent = MainIntent.createCacheIntent(context, groupId, kindOrdinal)

        fun createReadBookIntent(
            context: Context,
            bookUrl: String? = null,
            readAloud: Boolean = false,
            inBookshelf: Boolean = true,
            chapterChanged: Boolean = false,
            showReadAloudControls: Boolean = false,
        ): Intent = MainIntent.createReadBookIntent(
            context = context,
            bookUrl = bookUrl,
            readAloud = readAloud,
            inBookshelf = inBookshelf,
            chapterChanged = chapterChanged,
            showReadAloudControls = showReadAloudControls,
        )

        fun createAudioPlayIntent(
            context: Context,
            bookUrl: String,
            inBookshelf: Boolean = true,
        ): Intent = MainIntent.createAudioPlayIntent(context, bookUrl, inBookshelf)

        fun createSearchIntent(
            context: Context,
            key: String? = null,
            scopeRaw: String? = null,
            section: io.novelia.app.ui.main.novelia.discover.DiscoverSection? = null,
        ): Intent = MainIntent.createSearchIntent(context, key, scopeRaw, section)

        fun createBookInfoIntent(
            context: Context,
            name: String? = null,
            author: String? = null,
            bookUrl: String,
            origin: String? = null,
            coverPath: String? = null
        ): Intent =
            MainIntent.createBookInfoIntent(context, name, author, bookUrl, origin, coverPath)

        fun createForumArticleIntent(context: Context, articleId: String): Intent =
            MainIntent.createForumArticleIntent(context, articleId)
    }

    private val viewModel by viewModel<MainViewModel>()
    private val routeEvents = MutableSharedFlow<NavKey>(extraBufferCapacity = 1)
    private var bookInfoVariableSetter: ((String, String?) -> Unit)? = null
    private var pendingCoverChange: ((String) -> Unit)? = null
    private var shouldApplyDefaultToRead = true
    private var restoredReadBookRoute: MainRouteReadBook? = null
    private val navRouteTracker = MainNavRouteTracker()
    private val latestBackStack: List<NavKey>
        get() = navRouteTracker.backStack.value
    private val readBookHostRegistry = ReadBookHostRegistry()
    private var playbackOverlayVisible = false
    internal val activeReadBookInputHandler: ReadBookInputHandler?
        get() = foregroundReadBookInputHandler
    internal var onOpenActiveReadAloudControls: (() -> Unit)? = null
    internal val activeReadBookRoute: MainRouteReadBook?
        get() = readBookHostRegistry.lastActiveRoute
    private val foregroundReadBookInputHandler: ReadBookInputHandler?
        get() = readBookHostRegistry.foregroundHandler(
            currentRoute = navRouteTracker.currentRoute,
            isPlaybackOverlayVisible = playbackOverlayVisible,
        )
    private val foregroundReadBookRouteHost: ReadBookRouteHost?
        get() = foregroundReadBookInputHandler as? ReadBookRouteHost
    internal fun registerReadBookHost(
        route: MainRouteReadBook,
        handler: ReadBookInputHandler,
    ) {
        readBookHostRegistry.register(route, handler)
        hasActiveReadBookRoute = readBookHostRegistry.hasActive
    }

    internal fun unregisterReadBookHost(
        route: MainRouteReadBook,
        handler: ReadBookInputHandler,
    ) {
        readBookHostRegistry.unregister(route, handler)
        hasActiveReadBookRoute = readBookHostRegistry.hasActive
    }

    internal fun isForegroundReadBookHost(host: ReadBookRouteHost): Boolean =
        readBookHostRegistry.isForeground(
            host = host,
            currentRoute = navRouteTracker.currentRoute,
            isPlaybackOverlayVisible = playbackOverlayVisible,
        )

    override fun setupSystemBar() {
        when (
            resolveMainSystemBarMode(
                currentRoute = navRouteTracker.currentRoute,
                isPlaybackOverlayVisible = playbackOverlayVisible,
                hasForegroundReadBookHost = foregroundReadBookRouteHost != null,
            )
        ) {
            MainSystemBarMode.PlaybackOverlay -> applyAppSystemBars(
                isLightBar = !isAppDarkTheme(),
                showSystemBars = true,
            )
            MainSystemBarMode.ReadBook -> foregroundReadBookRouteHost?.upSystemUiVisibility()
            MainSystemBarMode.AppShell -> super.setupSystemBar()
        }
    }

    private var readAloudPlayerVisible by mutableStateOf(false)
    private var audioPlayerVisible by mutableStateOf(false)
    private var audioPlayerBookUrl by mutableStateOf("")
    private var audioPlayerInBookshelf by mutableStateOf(true)
    private var openedPlayerAtStartup = false
    internal var readerObscuredByPlayer = false
    private val startupSplashGate = StartupSplashGate()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { startupSplashGate.shouldKeepSplash() }
        shouldApplyDefaultToRead = savedInstanceState == null
        restoredReadBookRoute = savedInstanceState?.restoreReadBookRoute()
        openedPlayerAtStartup = intent.getBooleanExtra(MainIntent.EXTRA_OPEN_READ_ALOUD_PLAYER, false)
        if (intent.getBooleanExtra(MainIntent.EXTRA_OPEN_AUDIO_PLAYER, false)) {
            audioPlayerBookUrl = intent.getStringExtra(MainIntent.EXTRA_BOOK_URL).orEmpty()
            audioPlayerInBookshelf = intent.getBooleanExtra(MainIntent.EXTRA_IN_BOOKSHELF, true)
            audioPlayerVisible = audioPlayerBookUrl.isNotBlank()
            intent.removeExtra(MainIntent.EXTRA_OPEN_AUDIO_PLAYER)
        }
        readAloudPlayerVisible = (openedPlayerAtStartup ||
                savedInstanceState?.getBoolean("readAloudPlayerVisible") == true) &&
                ReadAloud.bookSession.book != null
        intent.removeExtra(MainIntent.EXTRA_OPEN_READ_ALOUD_PLAYER)
        super.onCreate(savedInstanceState)
        MainUiJankProbe.start()
        MainJankStats.start(this)

        if (checkStartupRoute()) return

        lifecycleScope.launch {
            //设置本地密码
            notifyAppCrash()
            //自动更新书籍
            val isAutoRefreshedBook = savedInstanceState?.getBoolean("isAutoRefreshedBook") ?: false
            if (AppConfig.autoRefreshBook && !isAutoRefreshedBook) {
                viewModel.upAllBookToc()
            }
            viewModel.postLoad()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(MainIntent.EXTRA_OPEN_READ_ALOUD_PLAYER, false)) {
            intent.removeExtra(MainIntent.EXTRA_OPEN_READ_ALOUD_PLAYER)
            readAloudPlayerVisible = true
            return
        }
        if (intent.getBooleanExtra(MainIntent.EXTRA_OPEN_AUDIO_PLAYER, false)) {
            intent.removeExtra(MainIntent.EXTRA_OPEN_AUDIO_PLAYER)
            audioPlayerBookUrl = intent.getStringExtra(MainIntent.EXTRA_BOOK_URL).orEmpty()
            audioPlayerInBookshelf = intent.getBooleanExtra(MainIntent.EXTRA_IN_BOOKSHELF, true)
            audioPlayerVisible = audioPlayerBookUrl.isNotBlank()
            readAloudPlayerVisible = false
        }
        if (!intent.hasExplicitStartRoute()) return
        routeEvents.tryEmit(MainNavigator.resolveStartRoute(intent))
    }

    fun navigateToNoveliaLink(link: NoveliaLink) {
        // 应用内没有论坛分类页路由，直接忽略
        if (link is NoveliaLink.ForumCategory) return
        val route = when (link) {
            is NoveliaLink.Forum -> MainRouteNoveliaForumArticle(link.articleId)
            is NoveliaLink.WebNovel -> MainRouteBookInfo(
                name = null,
                author = null,
                bookUrl = NoveliaBookMirror.webBookUrl(link.providerId, link.novelId),
                origin = NoveliaBookMirror.ORIGIN_WEB,
            )
            is NoveliaLink.Wenku -> MainRouteBookInfo(
                name = null,
                author = null,
                bookUrl = NoveliaBookMirror.wenkuBookUrl(link.novelId),
                origin = NoveliaBookMirror.ORIGIN_WENKU,
            )
        }
        routeEvents.tryEmit(route)
    }

    @OptIn(ExperimentalSharedTransitionApi::class)
    @Composable
    override fun Content() {
        val tabletInterface = ThemeConfig.tabletInterface
        val navigationLayoutDirection = LocalLayoutDirection.current
        val mainUiState by viewModel.uiState.collectAsStateWithLifecycle()
        // Match the upstream rail's first-frame width so entering a pane does not jump once
        // onSizeChanged reports the real expanded/collapsed width.
        val initialRailWidth = if (mainUiState.navExtended) 220f else 96f
        val navigationRailWidth = remember(tabletInterface, mainUiState.navExtended) {
            mutableFloatStateOf(initialRailWidth)
        }
        val initialEnvironment = currentMainAdaptiveLayoutEnvironment()
        val useRail = resolveUseRail(
            tabletInterface = tabletInterface,
            windowWidthDp = initialEnvironment.windowSize.width.value,
            windowHeightDp = initialEnvironment.windowSize.height.value,
            navigationRailWidth = initialRailWidth,
        )
        val panesEnabled = resolveMultiPaneEnabled(
            multiPaneMode = ThemeConfig.multiPaneMode,
            windowWidthDp = initialEnvironment.windowSize.width.value,
            windowHeightDp = initialEnvironment.windowSize.height.value,
        )
        val mainAdaptiveLayoutEnvironment = currentMainAdaptiveLayoutEnvironment(
            navigationRailWidth = if (useRail || panesEnabled) navigationRailWidth.floatValue else 0f,
        )

        val startRoutes = remember {
            val resolved = MainNavigator.resolveStartRoute(intent)
            val hasExplicitStartRoute = intent?.hasExplicitStartRoute() == true
            when {
                !hasExplicitStartRoute && restoredReadBookRoute != null -> {
                    arrayOf(MainRouteHome, restoredReadBookRoute!!)
                }
                shouldApplyDefaultToRead && !openedPlayerAtStartup && OtherConfig.defaultToRead && resolved == MainRouteHome -> {
                    arrayOf(MainRouteHome, MainRouteReadBook())
                }
                else -> {
                    arrayOf(resolved)
                }
            }
        }
        navRouteTracker.onBackStackChanged(startRoutes.toList())
        // Retired route classes cannot be deserialized from the old saved navigation stack.
        val backStack = key("native-book-navigation-v1") { rememberNavBackStack(*startRoutes) }
        val currentRoute = backStack.lastOrNull()
        // Keep the tracker synchronized before effects run, so system-bar and input policies
        // never observe the previous route for one frame.
        SideEffect { navRouteTracker.onBackStackChanged(backStack) }

        // NavDisplay keeps this Activity alive while detail pages are pushed and popped. A
        // route transition can therefore leave the transparent status-bar/insets state from
        // the outgoing page behind for one frame. Restore the main chrome after returning to
        // regular Compose routes; the reader owns its own immersive system-bar state.
        LaunchedEffect(currentRoute) {
            if (currentRoute !is MainRouteReadBook) {
                setupSystemBar()
            }
        }

        val readAloudMorph = rememberReadAloudMorphState()
            val playerPresent by remember {
                derivedStateOf {
                    readAloudPlayerVisible || audioPlayerVisible || readAloudMorph.progress.value > 0.001f
                }
            }

        // 悬浮底栏的跨路由状态：页面只上报数据与回调，绘制由本 Activity 在浮层之上统一完成
        val tabBarState = remember { MainTabBarState() }
        val mainShellChromeMode = resolveMainShellChromeMode(
            LegadoTheme.composeEngine,
            mainUiState.usePagerTopBar,
        )
        val pagerTopBarActive = mainShellChromeMode == MainShellChromeMode.OxygenPager
        val showMainBottomNavigation = mainUiState.showBottomView && !pagerTopBarActive
        val useFloatingBottomBar =
            !useRail && showMainBottomNavigation && mainUiState.useFloatingBottomBar
        val useLiquidGlass = useFloatingBottomBar &&
            mainUiState.useFloatingBottomBarLiquidGlass &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val labelVisibilityMode = mainUiState.labelVisibilityMode
        val alwaysShowLabel = labelVisibilityMode == "labeled"
        val showLabel = labelVisibilityMode != "unlabeled"
        val customSecondaryColor = ThemeConfig.customThemeColors(LegadoTheme.isDark).secondary
        val floatingBarSurfaceColor = if (ThemeConfig.isDeepPersonalizationActive && customSecondaryColor != 0) {
            Color(customSecondaryColor)
        } else {
            MaterialTheme.colorScheme.surface
        }
        val floatingBarBackdrop = rememberLayerBackdrop {
            drawRect(floatingBarSurfaceColor)
            drawContent()
        }
        val pageBackground = LegadoTheme.colorScheme.background
        val couiNavigation = if (
            LegadoTheme.composeEngine == ComposeEngine.Coui &&
            useLiquidGlass &&
            pageBackground.alpha == 1f &&
            ThemeResolver.isCouiSupported()
        ) {
            val renderer = rememberCouiCapsuleRenderer()
            if (renderer != null) {
                val pageBackdrop = rememberCouiBackdrop {
                    drawRect(pageBackground)
                    drawContent()
                }
                remember(pageBackdrop, renderer) { CouiFloatingNavigation(pageBackdrop, renderer) }
            } else {
                null
            }
        } else {
            null
        }

        SideEffect {
            shouldApplyDefaultToRead = false
            readerObscuredByPlayer = playerPresent
            playbackOverlayVisible = playerPresent
        }
        LaunchedEffect(playerPresent, currentRoute) {
            if (playerPresent) {
                applyAppSystemBars(isLightBar = !isAppDarkTheme(), showSystemBars = true)
            } else {
                setupSystemBar()
            }
        }

        LaunchedEffect(backStack) {
            routeEvents.collect { route ->
                if (route is MainRouteReadBook && route.showReadAloudControls &&
                    activeReadBookRoute?.bookUrl == route.bookUrl && onOpenActiveReadAloudControls != null) {
                    onOpenActiveReadAloudControls?.invoke()
                } else MainNavigator.navigateToRoute(backStack, route)
            }
        }

        LaunchedEffect(backStack) {
            snapshotFlow { backStack.toList() }
                .collect {
                    navRouteTracker.onBackStackChanged(it)
                    MainNavigator.onBackStackChanged()
                }
        }

        CompositionLocalProvider(LocalStartupSplashGate provides startupSplashGate) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 非首页直达路径（如快捷方式直达阅读器/搜索/设置）立即放行启动页
            SideEffect {
                if (backStack.lastOrNull() != MainRouteHome) {
                    startupSplashGate.markReady()
                }
                if (startupSplashGate.consumeReportFullyDrawn()) {
                    runCatching { reportFullyDrawn() }
                }
            }
            // 启动验证做成单独的 screen（上游 7b1e90e02a）：门槛未过时完全不组合应用界面，
            // 验证页背后看不到书架/阅读界面，也没有可交互的入口
            PrivateAppStartGate {
            val readAloudOverlayActive = readAloudPlayerVisible || readAloudMorph.progress.value > 0f
            val playerViewModel = if (readAloudOverlayActive) {
                koinViewModel<ReadAloudPlayerViewModel>()
            } else {
                null
            }
            val playerIdentity = playerViewModel?.identity?.collectAsStateWithLifecycle()?.value
            val playbackGateway = koinInject<PlaybackCapsuleGateway>()
            val playbackIdentityFlow = remember(playbackGateway) {
                playbackGateway.state.map { it.source to it.bookUrl }.distinctUntilChanged()
            }
            val playbackIdentity by playbackIdentityFlow.collectAsStateWithLifecycle(
                playbackGateway.state.value.let { it.source to it.bookUrl })
            val homeCapsule = backStack.lastOrNull() == MainRouteHome && useFloatingBottomBar
            val anchorPreview = if (playerPresent && playerIdentity != null && playerIdentity.bookUrl.isNotBlank()) PlaybackCapsuleState(
                source = PlaybackCapsuleSource.ReadAloud, bookUrl = playerIdentity.bookUrl,
                bookName = playerIdentity.bookName, author = playerIdentity.author, coverPath = playerIdentity.coverPath,
                sourceOrigin = playerIdentity.sourceOrigin,
            ) else null
            SideEffect {
                readAloudMorph.clearStartAnchors()
                readAloudMorph.expectCapsuleAnchors(if (homeCapsule) CapsuleAnchorKind.HomeBar else CapsuleAnchorKind.Global)
            }
            SideEffect { readAloudMorph.reportCapsuleCoverLinked(playerIdentity != null &&
                playbackIdentity.first == PlaybackCapsuleSource.ReadAloud &&
                playbackIdentity.second == playerIdentity.bookUrl) }
            val openPlayer: (PlaybackCapsuleState) -> Unit = { state ->
                when (resolvePlaybackPlayerEntry(state.source)) {
                    PlaybackPlayerEntry.None -> Unit
                    PlaybackPlayerEntry.AudioBookOverlay -> {
                        readAloudPlayerVisible = false
                        audioPlayerBookUrl = state.bookUrl
                        audioPlayerInBookshelf = state.inBookshelf
                        audioPlayerVisible = true
                    }
                    PlaybackPlayerEntry.ReadAloudOverlay -> {
                        audioPlayerVisible = false
                        readAloudPlayerVisible = true
                    }
                }
            }
            LaunchedEffect(Unit) {
                ReadAloudPlayerOverlayBus.events.collect { openPlayer(it) }
            }
            val pendingUpdate by io.novelia.app.data.release.StartupUpdateChecker.pendingUpdate.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) {
                MainUiWarmup.isWarm.first { it }
                kotlinx.coroutines.delay(3_000)
                io.novelia.app.data.release.StartupUpdateChecker.checkOnceAfterWarmup(this@MainActivity)
            }
            if (pendingUpdate != null) {
                io.novelia.app.ui.about.AppUpdateDialog(
                    release = pendingUpdate,
                    onDownload = { release ->
                        if (release.downloadUrl.isNotBlank() && release.fileName.isNotBlank()) {
                            io.novelia.app.model.Download.start(
                                this@MainActivity,
                                release.downloadUrl,
                                release.fileName,
                            )
                            toastOnUi("开始下载：${release.fileName}")
                        } else {
                            val url = release.htmlUrl.ifBlank {
                                io.novelia.app.constant.NoveliaCompliance.releasesUrl(io.novelia.app.BuildConfig.SOURCE_CODE_URL)
                            }
                            if (url.isNotBlank()) this@MainActivity.openUrl(url)
                        }
                    },
                    onOpenUrl = { url ->
                        if (url.isNotBlank()) this@MainActivity.openUrl(url)
                    },
                    onIgnoreVersion = { tag ->
                        io.novelia.app.data.release.StartupUpdateChecker.ignoreVersion(this@MainActivity, tag)
                    },
                    onDismiss = {
                        io.novelia.app.data.release.StartupUpdateChecker.dismiss()
                    },
                )
            }
            // 仅玻璃形态需要内容采样源：layerBackdrop 会让整棵内容树每帧双绘制
            // （drawContent + recordLayer），非玻璃/经典栏挂它纯属每帧白税。
            SharedTransitionLayout(
                modifier = if (useLiquidGlass) {
                    Modifier
                        .layerBackdrop(floatingBarBackdrop)
                        .then(
                            if (couiNavigation != null) {
                                Modifier.couiBackdrop(couiNavigation.backdrop)
                            } else {
                                Modifier
                            }
                        )
                } else {
                    Modifier
                }.then(if (playerPresent) Modifier.clearAndSetSemantics { } else Modifier),
            ) {
                val sharedTransitionScope = this

                val navOnBack = {
                    MainNavigator.navigateBack(this@MainActivity, backStack, navRouteTracker)
                }
                val navEntryDecorators: List<NavEntryDecorator<NavKey>> = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                )
                val navEntries = rememberDecoratedNavEntries(
                    backStack = backStack,
                    entryDecorators = navEntryDecorators,
                    entryProvider = mainEntryProvider(
                        backStack = backStack,
                        useRail = useRail,
                        panesEnabled = panesEnabled,
                        onNavigationRailWidthChanged = { width ->
                            navigationRailWidth.floatValue = width.value
                        },
                        sharedTransitionScope = sharedTransitionScope,
                        mainViewModel = viewModel,
                        tabBarState = tabBarState,
                        readerObscuredByPlayer = playerPresent,
                        navRouteTracker = navRouteTracker,
                        onNavigateToRoute = { route ->
                            MainNavigator.navigateToRoute(backStack, route)
                        },
                        onNavigateBack = navOnBack,
                        onRegisterVariableSetter = { setter -> bookInfoVariableSetter = setter }
                    )
                )
                val currentAdaptiveLayoutEnvironment by rememberUpdatedState(
                    mainAdaptiveLayoutEnvironment,
                )
                val currentHasAdaptivePair by rememberUpdatedState(
                    panesEnabled && listDetailEntries(navEntries) != null,
                )
                val navSceneStrategies = listOf(
                    remember {
                        ModalOverlaySceneStrategy(
                            isTopEntry = { contentKey ->
                                backStack.lastOrNull()?.let { NavEntry(it) {}.contentKey == contentKey } == true
                            },
                            predictiveBackEnabled = { AppConfig.isPredictiveBackEnabled },
                        )
                    },
                    remember(panesEnabled) {
                        ListDetailSceneStrategy(
                            isEnabled = { panesEnabled },
                            environment = { currentAdaptiveLayoutEnvironment },
                            isEntryRetained = { contentKey ->
                                backStack.any { route ->
                                    NavEntry(route) {}.contentKey == contentKey
                                }
                            },
                            stackSize = { backStack.size },
                            canCollapse = { !currentHasAdaptivePair },
                        )
                    },
                    SinglePaneSceneStrategy(),
                )
                val navSceneState = rememberSceneState(
                    entries = navEntries,
                    sceneStrategies = navSceneStrategies,
                    sharedTransitionScope = sharedTransitionScope,
                    onBack = navOnBack,
                )
                val navigationEventState = rememberNavigationEventState(navSceneState)
                val splitBackPreview = rememberSplitBackPreviewState()
                MainBackNavigationHandler(
                    sceneState = navSceneState,
                    state = navigationEventState,
                    splitBackPreview = splitBackPreview,
                    onBack = navOnBack,
                )
                CompositionLocalProvider(
                    LocalSplitBackPreviewState provides splitBackPreview,
                ) {
                    NavDisplay(
                        sceneState = navSceneState,
                        navigationEventState = navigationEventState,
                        transitionSpec = {
                            navigationPreset(
                                forward = true,
                                layoutDirection = navigationLayoutDirection,
                            ) ?: (EnterTransition.None togetherWith ExitTransition.None)
                        },
                        popTransitionSpec = {
                            navigationPreset(
                                forward = false,
                                layoutDirection = navigationLayoutDirection,
                            ) ?: (EnterTransition.None togetherWith ExitTransition.None)
                        },
                        predictivePopTransitionSpec = { swipeEdge ->
                            navigationPreset(
                                forward = false,
                                layoutDirection = navigationLayoutDirection,
                                swipeEdge = swipeEdge,
                            ) ?: (EnterTransition.None togetherWith ExitTransition.None)
                        },
                    )
                }
            }
            val chromeTarget = if (backStack.lastOrNull() == MainRouteHome && showMainBottomNavigation) {
                MainChromeTarget.Home
            } else {
                MainChromeTarget.None
            }

            // NavDisplay mutates the logical back stack immediately, then animates scenes for
            // 360-480ms. One keyed transition keeps the outgoing chrome visible while the target
            // scene moves in; two independent visibility blocks switched at different times.
            val chromeModifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .zIndex(1f)
                .then(if (playerPresent) Modifier.clearAndSetSemantics { } else Modifier)

            AnimatedContent(
                targetState = chromeTarget,
                contentKey = { it.key },
                transitionSpec = {
                    fadeIn(
                        animationSpec = tween(
                            durationMillis = 360,
                            easing = LinearOutSlowInEasing,
                        ),
                    ) togetherWith fadeOut(
                        animationSpec = tween(
                            durationMillis = 360,
                            easing = LinearOutSlowInEasing,
                        ),
                    )
                },
                label = "mainChrome",
                modifier = chromeModifier,
            ) { target ->
                when (target) {
                    MainChromeTarget.Home -> {
                        val destinations = mainUiState.destinations
                        val isDark = LegadoTheme.isDark
                        val isMochi = LegadoTheme.composeEngine == ComposeEngine.Mochi
                        val mochiTabs = if (isMochi) {
                            destinations.map { destination ->
                                MochiTabItem(
                                    label = stringResource(destination.labelId),
                                    selectedIcon = { tint ->
                                        ProvideAppContentColor(tint) {
                                            NavigationIcon(
                                                destination = destination,
                                                selected = true,
                                                tint = tint,
                                            )
                                        }
                                    },
                                    icon = { tint ->
                                        ProvideAppContentColor(tint) {
                                            NavigationIcon(
                                                destination = destination,
                                                selected = false,
                                                tint = tint,
                                            )
                                        }
                                    },
                                )
                            }.toImmutableList()
                        } else {
                            emptyList<MochiTabItem>().toImmutableList()
                        }
                        if (useFloatingBottomBar) {
                            var readAloudCapsuleShown by remember { mutableStateOf(false) }
                            var playbackControlsExpanded by rememberSaveable { mutableStateOf(false) }
                            val expansion by animateFloatAsState(
                                targetValue = if (playbackControlsExpanded && readAloudCapsuleShown) 1f else 0f,
                                animationSpec = spring(
                                    dampingRatio = 1f,
                                    stiffness = 260f,
                                    visibilityThreshold = 0.0001f
                                ),
                                label = "homePlaybackControls",
                            )
                            BoxWithConstraints(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                // BoxWithConstraints 的 maxWidth 是整屏宽度，横向留白必须显式扣除，
                                // 否则窄屏六项导航的选中胶囊会顶到屏幕边缘。
                                val horizontalScreenPadding = 16.dp
                                val contentWidth =
                                    (maxWidth - horizontalScreenPadding * 2).coerceAtLeast(0.dp)
                                val gap = ReadAloudBarCapsuleEndPadding
                                val capsuleReserve by animateDpAsState(
                                    targetValue = if (readAloudCapsuleShown) ReadAloudBarCapsuleSize + gap else 0.dp,
                                    // 入场前立即留出空间；退场后逐步归还，避免停播时导航宽度跳变。
                                    animationSpec = if (readAloudCapsuleShown) snap() else spring(
                                        dampingRatio = 1f,
                                        stiffness = 260f
                                    ),
                                    label = "homePlaybackReserve",
                                )
                                val navigationAvailableWidth =
                                    (contentWidth - capsuleReserve).coerceAtLeast(0.dp)
                                // 保留原导航项的自然宽度和居中位置，不把没有胶囊的底栏拉满。
                                val requestedNavigationWidth = 76.dp * destinations.size + 8.dp
                                val navigationTabsCompressed =
                                    requestedNavigationWidth > navigationAvailableWidth
                                // 密集导航时给两端阴影和按压放大留出安全边距，避免贴到屏幕边缘。
                                val navigationShadowGuard = if (navigationTabsCompressed) 8.dp else 0.dp
                                val normalNavigationWidth = requestedNavigationWidth
                                    .coerceAtMost(
                                        (navigationAvailableWidth - navigationShadowGuard * 2)
                                            .coerceAtLeast(0.dp)
                                    )
                                val navigationStartInset =
                                    horizontalScreenPadding +
                                        (navigationAvailableWidth - normalNavigationWidth) / 2
                                val expandedCapsuleWidth = (contentWidth - ReadAloudBarCapsuleSize - gap)
                                    .coerceAtLeast(ReadAloudBarCapsuleSize)
                                val capsuleWidth = ReadAloudBarCapsuleSize +
                                        (expandedCapsuleWidth - ReadAloudBarCapsuleSize) * expansion
                                val navigationWidth = normalNavigationWidth +
                                        (contentWidth - normalNavigationWidth) * expansion
                                if (isMochi && !playbackControlsExpanded && expansion <= 0f) {
                                    AppMochiNavigationBar(
                                        items = mochiTabs,
                                        selectedIndex = tabBarState.selectedIndex,
                                        onSelect = { index ->
                                            tabBarState.onTabAction?.invoke(index, false)
                                        },
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .offset(x = navigationStartInset)
                                            .width(navigationWidth),
                                        showLabel = showLabel,
                                        alwaysShowLabel = alwaysShowLabel,
                                        floating = true,
                                        glass = useLiquidGlass,
                                    )
                                } else CompositionLocalProvider(LocalCouiFloatingNavigation provides couiNavigation) {
                                    FloatingBottomBar(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .offset(x = navigationStartInset * (1f - expansion))
                                        .width(navigationWidth),
                                    compactProgress = expansion,
                                    expandedWidth = normalNavigationWidth,
                                    onRestoreNavigation = { playbackControlsExpanded = false },
                                    selectedIndex = { tabBarState.selectedIndex },
                                    onSelected = { index -> tabBarState.onTabAction?.invoke(index, false) },
                                    onReselected = { index -> tabBarState.onTabAction?.invoke(index, false) },
                                    backdrop = floatingBarBackdrop,
                                    tabsCount = destinations.size,
                                    isBlurEnabled = useLiquidGlass,
                                    hasCustomIcons = destinations.any { destination ->
                                        destination.resolvedIconPath(selected = false, dark = isDark).isNotEmpty() ||
                                            destination.resolvedIconPath(selected = true, dark = isDark).isNotEmpty()
                                    },
                                    pressedScale = if (navigationTabsCompressed) 68f / 56f else 78f / 56f
                                ) {
                                    destinations.forEachIndexed { index, destination ->
                                        val selected = tabBarState.selectedIndex == index
                                        val hasCustomIcon = destination.resolvedIconPath(
                                            selected = selected,
                                            dark = isDark,
                                        ).isNotEmpty()
                                        FloatingBottomBarItem(
                                            selected = selected,
                                            enabled = !playbackControlsExpanded && expansion <= 0.05f,
                                            onClick = { tabBarState.onTabAction?.invoke(index, false) },
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 76.dp)
                                                .semantics(mergeDescendants = true) {
                                                    contentDescription = "nav_${destination.route}"
                                                }
                                        ) {
                                            NavigationIcon(destination = destination, selected = selected)
                                            if (!hasCustomIcon && showLabel && (alwaysShowLabel || selected)) {
                                                AppText(
                                                    text = stringResource(destination.labelId),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                                }
                                // 听书/有声书底栏胶囊（上游 db8e715d8a）。
                                // 本仓播放页差异：有声书开 AudioPlayActivity，朗读回阅读器
                                // （经典控制面板所在），morph 播放页待播放页特性立项。
                                ReadAloudBarCapsuleSlot(
                                    enabled = homeCapsule,
                                    morph = readAloudMorph,
                                    anchorPreview = anchorPreview,
                                    onOpenPlayer = openPlayer,
                                    controlsExpanded = playbackControlsExpanded,
                                    expansion = expansion,
                                    width = capsuleWidth,
                                    expandedWidth = expandedCapsuleWidth,
                                    onControlsExpandedChange = { playbackControlsExpanded = it },
                                    onOccupiedWidthChanged = { readAloudCapsuleShown = it > 0 },
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = horizontalScreenPadding),
                                    backdrop = floatingBarBackdrop,
                                    isBlurEnabled = useLiquidGlass,
                                )
                            }
                        } else if (!useRail) {
                            if (isMochi) {
                                AppMochiNavigationBar(
                                    items = mochiTabs,
                                    selectedIndex = tabBarState.selectedIndex,
                                    onSelect = { index ->
                                        tabBarState.onTabAction?.invoke(index, false)
                                    },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth(),
                                    showLabel = showLabel,
                                    alwaysShowLabel = alwaysShowLabel,
                                    floating = false,
                                    glass = false,
                                )
                            } else {
                                MainNavigationBar(
                                    destinations = destinations,
                                    selectedIndex = { tabBarState.selectedIndex },
                                    showLabel = showLabel,
                                    alwaysShowLabel = alwaysShowLabel,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth(),
                                    onDestinationClick = { index, _ ->
                                        tabBarState.onTabAction?.invoke(index, false)
                                    },
                                )
                            }
                        }
                    }
                    MainChromeTarget.None -> {
                        // 占位与底栏等高：None 若为零尺寸，AnimatedContent 的默认
                        // SizeTransform 会把容器高度动画到 0，退出中的底栏被中间
                        // 尺寸约束压扁并随容器下沉（表现为底栏「缩入角落」）；
                        // 等高后 Home↔None 转场只剩纯淡入淡出。
                        val navbarPadding = WindowInsets.navigationBars
                            .asPaddingValues()
                            .calculateBottomPadding()
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(navbarPadding + if (useFloatingBottomBar) 76.dp else 80.dp),
                        )
                    }
                }
            }
            if (!homeCapsule && (playbackIdentity.first != null || anchorPreview != null)) {
                Box(Modifier.fillMaxSize().zIndex(2f)) {
                    ReadAloudShellHost(enabled = true, obscured = playerPresent, morph = readAloudMorph,
                        anchorPreview = anchorPreview, onOpenPlayer = openPlayer)
                }
            }
            if (playerViewModel != null || audioPlayerVisible || audioPlayerBookUrl.isNotBlank()) {
                Box(Modifier.fillMaxSize().zIndex(3f)) {
                    if (playerViewModel != null) {
                        ReadAloudPlayerMorphHost(viewModel = playerViewModel, morph = readAloudMorph,
                            visible = readAloudPlayerVisible, awaitCapsuleAnchor = playerIdentity?.bookUrl?.isNotBlank() == true,
                            predictiveBackEnabled = AppConfig.isPredictiveBackEnabled,
                            onDismiss = { readAloudPlayerVisible = false },
                            onRestore = { readAloudPlayerVisible = true },
                            onOpenClassic = { url ->
                                routeEvents.tryEmit(MainRouteReadBook(bookUrl = url, showReadAloudControls = true))
                            },
                            onOpenCache = { MainNavigator.navigateToRoute(backStack, MainRouteTtsCache) },
                            onOpenVoiceEffect = { MainNavigator.navigateToRoute(backStack, MainRouteVoiceEffect) },
                            onOpenCastHub = { MainNavigator.navigateToRoute(backStack, MainRouteCastHub) })
                    }
                    if (audioPlayerVisible || audioPlayerBookUrl.isNotBlank()) {
                        AudioPlayerMorphHost(
                            bookUrl = audioPlayerBookUrl,
                            inBookshelf = audioPlayerInBookshelf,
                            morph = readAloudMorph,
                            visible = audioPlayerVisible,
                            awaitCapsuleAnchor = audioPlayerBookUrl.isNotBlank(),
                            predictiveBackEnabled = AppConfig.isPredictiveBackEnabled,
                            onDismiss = { audioPlayerVisible = false },
                        )
                    }
                }
            }
            }
        }
        }
    }


    private fun checkStartupRoute(): Boolean {
        return when {
            LocalConfig.isFirstOpenApp -> {
                startActivity<WelcomeActivity>()
                finish()
                true
            }
            else -> false
        }
    }

    private fun notifyAppCrash() {
        if (!LocalConfig.appCrash || BuildConfig.DEBUG) {
            return
        }
        LocalConfig.appCrash = false
        alert(getString(R.string.draw), getString(R.string.ui_crash_dialog_message)) {
            yesButton {
                showDialogFragment<CrashLogsDialog>()
            }
            noButton()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("readAloudPlayerVisible", readAloudPlayerVisible)
        if (AppConfig.autoRefreshBook) {
            outState.putBoolean("isAutoRefreshedBook", true)
        }
        val readRoute = latestBackStack.lastOrNull() as? MainRouteReadBook
            ?: activeReadBookRoute
        if (readRoute != null) {
            outState.putBoolean(KEY_RESTORE_READ_ROUTE, true)
            outState.putString(KEY_RESTORE_READ_BOOK_URL, readRoute.bookUrl)
            outState.putBoolean(KEY_RESTORE_READ_ALOUD, readRoute.readAloud)
            outState.putBoolean(KEY_RESTORE_SHOW_READ_ALOUD_CONTROLS, readRoute.showReadAloudControls)
            outState.putBoolean(KEY_RESTORE_READ_IN_BOOKSHELF, readRoute.inBookshelf)
            outState.putBoolean(KEY_RESTORE_READ_CHAPTER_CHANGED, readRoute.chapterChanged)
        }
    }

    private fun Bundle.restoreReadBookRoute(): MainRouteReadBook? {
        if (!getBoolean(KEY_RESTORE_READ_ROUTE, false)) return null
        return MainRouteReadBook(
            bookUrl = getString(KEY_RESTORE_READ_BOOK_URL),
            readAloud = getBoolean(KEY_RESTORE_READ_ALOUD, false),
            showReadAloudControls = getBoolean(KEY_RESTORE_SHOW_READ_ALOUD_CONTROLS, false),
            inBookshelf = getBoolean(KEY_RESTORE_READ_IN_BOOKSHELF, true),
            chapterChanged = getBoolean(KEY_RESTORE_READ_CHAPTER_CHANGED, false),
        )
    }

    private fun Intent.hasExplicitStartRoute(): Boolean {
        return hasExtra(MainIntent.EXTRA_START_ROUTE)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (readerObscuredByPlayer) return super.dispatchKeyEvent(event)
        val keyCode = event.keyCode
        val isDown = event.action == KeyEvent.ACTION_DOWN
        if (keyCode == KeyEvent.KEYCODE_MENU && isDown) {
            activeReadBookInputHandler?.toggleMenu()
            if (activeReadBookInputHandler != null) return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (readerObscuredByPlayer) return super.onGenericMotionEvent(event)
        val controller = activeReadBookInputHandler ?: return super.onGenericMotionEvent(event)
        if (0 != (event.source and InputDevice.SOURCE_CLASS_POINTER) &&
            event.action == MotionEvent.ACTION_SCROLL
        ) {
            val axisValue = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
            LogUtils.d("onGenericMotionEvent", "axisValue = $axisValue")
            controller.mouseWheelPage(
                if (axisValue < 0.0f) PageDirection.NEXT else PageDirection.PREV
            )
            return true
        }
        if (0 != (event.source and InputDevice.SOURCE_CLASS_JOYSTICK) &&
            event.action == MotionEvent.ACTION_MOVE
        ) {
            val yAxis = event.getAxisValue(MotionEvent.AXIS_Y)
            if (kotlin.math.abs(yAxis) > 0.5f) {
                controller.handleKeyPage(
                    if (yAxis > 0) PageDirection.NEXT else PageDirection.PREV
                )
                return true
            }
        }
        return super.onGenericMotionEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (!readerObscuredByPlayer && activeReadBookInputHandler?.onKeyDown(keyCode, event) == true) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (!readerObscuredByPlayer && activeReadBookInputHandler?.onKeyUp(keyCode, event) == true) return true
        return super.onKeyUp(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        if (playbackOverlayVisible) {
            // Returning from background while the playback overlay is visible must reassert
            // visible app-themed system bars after any reader-owned window state.
            window.decorView.post {
                if (playbackOverlayVisible) setupSystemBar()
            }
        }
    }

    override fun onDestroy() {
        MainJankStats.stop()
        super.onDestroy()
        Coroutine.async {
            BookHelp.clearInvalidCache()
        }
        if (!BuildConfig.DEBUG) {
            Backup.autoBack(this)
        }
    }

    override fun setVariable(key: String, variable: String?) {
        bookInfoVariableSetter?.invoke(key, variable)
    }

    internal fun showChangeCoverDialog(
        name: String,
        author: String,
        onSelected: (String) -> Unit,
    ) {
        pendingCoverChange = onSelected
        showDialogFragment(ChangeCoverDialog(name, author))
    }

    override fun coverChangeTo(coverUrl: String) {
        val callback = pendingCoverChange
        pendingCoverChange = null
        callback?.invoke(coverUrl)
    }

}

internal class ReadBookHostRegistry {
    private val hosts = LinkedHashMap<MainRouteReadBook, ReadBookInputHandler>()

    val hasActive: Boolean
        get() = hosts.isNotEmpty()

    val lastActiveRoute: MainRouteReadBook?
        get() = hosts.keys.lastOrNull()

    fun register(route: MainRouteReadBook, handler: ReadBookInputHandler) {
        hosts[route] = handler
    }

    fun unregister(route: MainRouteReadBook, handler: ReadBookInputHandler) {
        if (hosts[route] === handler) hosts.remove(route)
    }

    fun foregroundHandler(
        currentRoute: NavKey?,
        isPlaybackOverlayVisible: Boolean,
    ): ReadBookInputHandler? {
        if (isPlaybackOverlayVisible) return null
        val topRoute = currentRoute as? MainRouteReadBook ?: return null
        return hosts[topRoute]
    }

    fun isForeground(
        host: ReadBookRouteHost,
        currentRoute: NavKey?,
        isPlaybackOverlayVisible: Boolean,
    ): Boolean = foregroundHandler(currentRoute, isPlaybackOverlayVisible) === host
}

internal enum class MainSystemBarMode {
    PlaybackOverlay,
    ReadBook,
    AppShell,
}

internal fun resolveMainSystemBarMode(
    currentRoute: NavKey?,
    isPlaybackOverlayVisible: Boolean,
    hasForegroundReadBookHost: Boolean,
): MainSystemBarMode = when {
    isPlaybackOverlayVisible -> MainSystemBarMode.PlaybackOverlay
    currentRoute is MainRouteReadBook && hasForegroundReadBookHost -> MainSystemBarMode.ReadBook
    else -> MainSystemBarMode.AppShell
}

internal enum class PlaybackPlayerEntry { None, ReadAloudOverlay, AudioBookOverlay }

internal fun resolvePlaybackPlayerEntry(source: PlaybackCapsuleSource?): PlaybackPlayerEntry = when (source) {
    PlaybackCapsuleSource.ReadAloud -> PlaybackPlayerEntry.ReadAloudOverlay
    PlaybackCapsuleSource.AudioBook -> PlaybackPlayerEntry.AudioBookOverlay
    null -> PlaybackPlayerEntry.None
}

class LauncherB : MainActivity()
class LauncherW : MainActivity()
class Launcher1 : MainActivity()
class Launcher2 : MainActivity()
class Launcher3 : MainActivity()
class Launcher4 : MainActivity()
class Launcher5 : MainActivity()
class Launcher6 : MainActivity()
class Launcher0 : MainActivity()

