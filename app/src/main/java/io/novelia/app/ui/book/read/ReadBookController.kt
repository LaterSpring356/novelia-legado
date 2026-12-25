package io.novelia.app.ui.book.read

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import android.os.Build
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.lifecycleScope
import io.novelia.app.R
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookProgress
import io.novelia.app.help.TTS
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.ReadStyleResolver
import io.novelia.app.feature.reader.host.ComposeReaderEngine
import io.novelia.app.feature.reader.host.ComposeReaderSession
import io.novelia.app.feature.reader.core.model.ReaderPageWindow
import io.novelia.app.feature.reader.core.navigation.ReaderReadAnchor
import io.novelia.app.feature.reader.core.settings.ReaderSettingsSnapshot
import io.novelia.app.feature.reader.platform.ReaderPaginationStyleResolver
import io.novelia.performance.PreloadPolicy
import io.novelia.app.help.storage.Backup
import io.novelia.app.model.CacheBook
import io.novelia.app.model.ReadAloud
import io.novelia.app.model.ReadBook
import io.novelia.app.receiver.TimeBatteryReceiver
import io.novelia.app.service.BaseReadAloudService
import io.novelia.app.feature.reader.core.model.PageDirection
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.utils.ColorUtils
import io.novelia.app.utils.Debounce
import io.novelia.app.utils.buildMainHandler
import io.novelia.app.utils.invisible
import io.novelia.app.utils.longToastOnUi
import io.novelia.app.utils.setLightStatusBar
import io.novelia.app.utils.setOnApplyWindowInsetsListenerCompat
import io.novelia.app.utils.sysBattery
import io.novelia.app.utils.sysScreenOffTime
import io.novelia.app.utils.throttle
import io.novelia.app.utils.toastOnUi
import io.novelia.app.utils.visible
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Encapsulates all the reader logic that used to be in ReadBookActivity.
 * This allows ReadBookRouteScreen to be hosted in any Activity (ReadBookActivity or MainActivity).
 */
class ReadBookController(
    val activity: AppCompatActivity,
    val viewModel: ReadBookViewModel,
    private val readerSessionViewModel: ReaderSessionViewModel,
) : ReadBookRouteHost,
    ReadBookInputHandler,
    ReadBook.ReaderRenderCallback {

    /** 影响分页几何/内容的配置 action：Compose 回路需强制失效缓存重排（见 UpdateReadViewConfig）。 */
    private val COMPOSE_REPAGINATION_ACTIONS = setOf(
        ConfigUpdateAction.UpdateStyle,
        ConfigUpdateAction.UpdateChapterStyle,
        ConfigUpdateAction.UpdateLayout,
        ConfigUpdateAction.UpdatePageAnim,
        ConfigUpdateAction.ReloadContent,
        ConfigUpdateAction.UpdateContent,
    )

    private var routeInitialized = false
    private var pendingReaderSessionRequest: ComposeReaderSessionRequest? = null
    private val _composeReaderSession = MutableStateFlow<ComposeReaderSession?>(null)
    val composeReaderSession = _composeReaderSession.asStateFlow()
    private var appliedReaderTheme: ReadStyleResolver.ReadStyleMode? = null
    private var readerPageWindow = ReaderPageWindow()
    private var readerBackground = ReaderBackgroundState()
    private var readerPaginationError: String? = null
    internal val layoutController = ReaderLayoutCoordinator(
        updateLayoutSize = { _, _ -> },
        relayoutContent = { onComposeStyleRefresh?.invoke() },
    )


    // Fallback handler for effects not yet migrated to controller
    var onUnhandledEffect: (ReadBookEffect) -> Unit = {}
    var onClose: (() -> Unit)? = null

    // Page state — moved from Activity
    var pageChanged: Boolean = false
        private set

    fun resetPageChanged() {
        pageChanged = false
    }

    // Callbacks to Activity for operations that require Activity-level state
    var onScreenOffTimerStart: (() -> Unit)? = null
    var onStartContentLoadFinish: (() -> Unit)? = null

    // Phase 4: callbacks for Activity-dependent effects
    var onToggleReadAloud: (() -> Unit)? = null
    var onToggleAutoPage: (() -> Unit)? = null
    var onStopAutoPage: (() -> Unit)? = null

    /** Compose 门控（C2）下的按键/滚轮翻页出口：refs 缺席时由 screen 注册。 */
    var onComposeKeyPage: ((PageDirection) -> Unit)? = null

    /** Compose 门控（C4）：内容刷新（替换规则/刷新本章）后由 screen 重排版当前章。 */
    var onComposeRefresh: (() -> Unit)? = null

    /** Compose 门控（C4）：样式/排版类配置变更后由 screen 强制失效缓存重排。 */
    var onComposeStyleRefresh: (() -> Unit)? = null

    /** Compose 门控（C4）：仅背景类配置变更后由 screen 重算背景（不重排）。 */
    var onComposeBgRefresh: (() -> Unit)? = null

    private var tts: TTS? = null
    private val timeBatteryReceiver = TimeBatteryReceiver()
    private var timeBatteryReceiverRegistered = false
    private val handler by lazy { buildMainHandler() }
    private val screenOffRunnable by lazy { Runnable { keepScreenOn(false) } }
    private var screenTimeOut: Long = 0
    private var pendingSearchResultMark: IntArray? = null
    private val originalRequestedOrientation = activity.requestedOrientation
    private val originalScreenBrightness = activity.window.attributes.screenBrightness
    private val originalKeepScreenOn =
        (activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
    // justInitData moved to ViewModel (set on InitData intent)

    /**
     * View 路径真相源是 ReadView.autoPager；Compose 门控（C2）下 refs 缺席，
     * 以 viewModel 状态为准（View 路径 refs 在场时行为与改动前逐字节一致）。
     */
    val isAutoPage: Boolean get() = viewModel.uiState.value.isAutoPage

    private fun speak(text: String) {
        if (tts == null) {
            tts = TTS()
        }
        tts?.speak(text)
    }

    fun clearTts() {
        tts?.clearTts()
        tts = null
        unregisterTimeBatteryReceiver()
        restoreActivityWindowState()
    }

    // Phase 5: Key handling / page turn
    var bottomDialogCount: Int = 0

    private val menuLayoutIsVisible: Boolean
        get() = bottomDialogCount > 0 ||
                viewModel.uiState.value.menuVisible ||
                viewModel.uiState.value.searchMenuVisible

    private val nextPageDebounce by lazy { Debounce { keyPage(PageDirection.NEXT) } }
    private val prevPageDebounce by lazy { Debounce { keyPage(PageDirection.PREV) } }

    private val upSeekBarThrottle = throttle(200) {
        onUnhandledEffect(ReadBookEffect.UpSeekBar)
    }

    fun ensureComposeReaderSession(
        book: Book,
        preloadPolicy: PreloadPolicy,
        viewport: ReaderViewport,
    ) {
        val request = ComposeReaderSessionRequest(
            book = book,
            preloadPolicy = preloadPolicy,
            viewport = viewport,
            settings = ReaderSettingsSnapshotFactory.create(book),
        )
        pendingReaderSessionRequest = request
        if (routeInitialized) applyComposeReaderSession(request)
    }

    private fun applyComposeReaderSession(request: ComposeReaderSessionRequest, force: Boolean = false) {
        val book = request.book
        val viewport = request.viewport
        val current = _composeReaderSession.value
        if (!force && current != null &&
            current.bookUrl == book.bookUrl &&
            current.widthPx == viewport.widthPx &&
            current.heightPx == viewport.heightPx &&
            current.contentPadding == viewport.contentPadding &&
            current.layoutMode == viewport.mode &&
            current.settings == request.settings &&
            current.preloadPolicy == request.preloadPolicy
        ) {
            return
        }
        current?.engine?.onStreamPage = null
        _composeReaderSession.value = ComposeReaderSession(
            engine = ComposeReaderEngine(
                book = book,
                viewportWidthPx = viewport.widthPx,
                viewportHeightPx = viewport.heightPx,
                contentPadding = viewport.contentPadding,
                layoutMode = viewport.mode,
                settings = request.settings,
                preloadPolicy = request.preloadPolicy,
            ),
            bookUrl = book.bookUrl,
            widthPx = viewport.widthPx,
            heightPx = viewport.heightPx,
            contentPadding = viewport.contentPadding,
            layoutMode = viewport.mode,
            preloadPolicy = request.preloadPolicy,
        )
    }
    fun onComposeReaderViewportChanged(viewport: ReaderViewport) {
        val previous = layoutController.viewport.value
        layoutController.updateViewport(viewport)
        val effective = layoutController.viewport.value ?: return
        if (previous == effective) return
        ReadBook.publishReaderPaginationEnvironment(
            widthPx = effective.widthPx,
            heightPx = effective.heightPx,
            style = ReaderPaginationStyleResolver.create(
                _composeReaderSession.value?.settings
                    ?: ReaderSettingsSnapshotFactory.create(),
            ),
            contentPaddingLeftPx = effective.contentPadding.left,
            contentPaddingTopPx = effective.contentPadding.top,
            contentPaddingRightPx = effective.contentPadding.right,
            contentPaddingBottomPx = effective.contentPadding.bottom,
        )
        ReadBook.requestWholeBookPageEstimate()
    }

    fun publishComposeReaderWindow(pageWindow: ReaderPageWindow) {
        readerPageWindow = pageWindow
        readerSessionViewModel.submitPageWindow(pageWindow)
    }

    /**
     * Scroll mode reports its first visible body glyph. Keep [ReadBook.durChapterPos] at the
     * durable character anchor rather than the enclosing page start so cold restart can restore
     * the visible paragraph.
     */
    fun onComposeScrollAnchorChanged(anchor: ReaderReadAnchor) {
        ReadBook.book ?: return
        if (ReadBook.durChapterIndex == anchor.chapterIndex &&
            ReadBook.durChapterPos == anchor.chapterPosition
        ) return
        ReadBook.durChapterIndex = anchor.chapterIndex
        ReadBook.durChapterPos = anchor.chapterPosition
        ReadBook.saveRead()
    }

    fun publishComposeReaderBackground(background: ReaderBackgroundState) {
        readerBackground = background
        readerSessionViewModel.submitBackground(background)
    }

    fun updateComposeReaderPaginationError(message: String?) {
        readerPaginationError = message
        readerSessionViewModel.submit(
            ReaderRenderUiState(
                pageWindow = readerPageWindow,
                paginationError = readerPaginationError,
                background = readerBackground,
            )
        )
    }

    fun requestComposeReaderRedraw() {
        readerSessionViewModel.requestRedraw()
    }

    fun onComposeRendererAttached() {
        ReadBook.registerRender(this)
    }

    fun onComposeRendererDetached() {
        appliedReaderTheme = null
        ReadBook.unregisterRender(this)
        _composeReaderSession.value?.engine?.onStreamPage = null
        _composeReaderSession.value = null
        pendingReaderSessionRequest = null
        routeInitialized = false
    }

    override fun upContent(
        relativePosition: Int,
        resetPageOffset: Boolean,
        success: (() -> Unit)?,
    ) {
        viewModel.upMenuView()
        onComposeRefresh?.invoke()
        success?.invoke()
        if (relativePosition == 0) onUnhandledEffect(ReadBookEffect.UpSeekBar)
    }

    override suspend fun upContentAwait(
        relativePosition: Int,
        resetPageOffset: Boolean,
        success: (() -> Unit)?,
    ) {
        withContext(Dispatchers.Main.immediate) {
            upContent(relativePosition, resetPageOffset, success)
        }
    }

    override fun pageChanged() {
        pageChanged = true
        viewModel.upMenuView()
        viewModel.startBackupJob()
    }

    override fun contentLoadFinish() {
        viewModel.markContentLoadFinished()
        onStartContentLoadFinish?.invoke()
    }

    override fun upPageAnim(upRecorder: Boolean) {
        onComposeStyleRefresh?.invoke()
    }

    override fun cancelSelect() {
        pendingSearchResultMark = null
    }
    fun onAppThemeChanged(isDarkTheme: Boolean) {
        val currentReadTheme = ReadStyleResolver.currentMode(isDarkTheme)
        val previous = appliedReaderTheme
        appliedReaderTheme = currentReadTheme
        if (previous == null || previous == currentReadTheme) return
        // 系统换色不会写入排版偏好，需在阅读会话采用新模式后刷新朗读高亮和设置快照。
        viewModel.onReaderThemeApplied()
        onComposeStyleRefresh?.invoke()
        upSystemUiVisibility()
    }

    fun onRouteInitialized() {
        routeInitialized = true
        pendingReaderSessionRequest?.let { applyComposeReaderSession(it, force = true) }
        applyReadBrightness()
        upScreenTimeOut()
    }

    /** View/Window lifecycle work; business session work stays in the ViewModel. */
    fun onResume() {
        setOrientation()
        upSystemUiVisibility()
        screenOffTimerStart()
        // 监听器生命周期直连：resume 时 route 的 effect 收集器可能尚未跑起来，
        // 经 effect 中转会漏注册，表现为回到阅读页后时间/电量不刷新。
        registerTimeBatteryReceiver()
    }

    /** Release listeners even if the route's effect collector has already stopped. */
    fun onPause() {
        upSystemUiVisibility()
        onStopAutoPage?.invoke() ?: stopAutoPage()
        unregisterTimeBatteryReceiver()
    }

    override val isInMultiWindowModeCompat: Boolean
        get() = activity.isInMultiWindowMode

    override fun closeReadBook() {
        // Compose 渲染器（C5）的页序号兜底随阅读会话结束清零，避免残留到下次打开
        ReadBook.composeDurPageIndex = null
        onClose?.invoke() ?: activity.finish()
    }

    @SuppressLint("WrongConstant")
    override fun upSystemUiVisibility(isInMultiWindow: Boolean, toolBarHide: Boolean) {
        val window = activity.window
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.run {
                if (toolBarHide && ReadBookConfig.hideNavigationBar) {
                    hide(WindowInsets.Type.navigationBars())
                } else {
                    show(WindowInsets.Type.navigationBars())
                }
                if (toolBarHide && ReadBookConfig.hideStatusBar) {
                    hide(WindowInsets.Type.statusBars())
                } else {
                    show(WindowInsets.Type.statusBars())
                }
            }
        }

        // Legacy flags
        var flag = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_IMMERSIVE
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        if (!isInMultiWindow) {
            flag = flag or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        }
        if (ReadBookConfig.hideNavigationBar) {
            flag = flag or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            if (toolBarHide) {
                flag = flag or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            }
        }
        if (ReadBookConfig.hideStatusBar && toolBarHide) {
            flag = flag or View.SYSTEM_UI_FLAG_FULLSCREEN
        }
        window.decorView.systemUiVisibility = flag

        if (toolBarHide) {
            activity.setLightStatusBar(ReadBookConfig.durConfig.curStatusIconDark())
        } else {
            activity.setLightStatusBar(ColorUtils.isColorLight(ReadBookConfig.resolvedMenuBgColor))
        }
    }

    fun showActionMenu() {
        val state = viewModel.uiState.value
        when {
            ReadBook.isCurrentBookReadAloud -> viewModel.onIntent(
                ReadBookIntent.OpenReadMenuRoute(ReadBookMenuRoute.ReadAloud)
            )

            isAutoPage -> viewModel.onIntent(ReadBookIntent.OpenReadMenuRoute(ReadBookMenuRoute.AutoRead))
            state.isShowingSearchResult -> viewModel.onIntent(ReadBookIntent.ShowSearchMenu)
            else -> viewModel.onIntent(ReadBookIntent.ShowMenu)
        }
    }

    fun screenOffTimerStart() {
        onScreenOffTimerStart?.invoke() ?: screenOffTimerStartInternal()
    }

    fun upSystemUiVisibility() {
        val state = viewModel.uiState.value
        upSystemUiVisibility(isInMultiWindowModeCompat, !state.menuVisible)
    }
    fun oldClickImg(src: String): Boolean = false

    fun clickImg(click: String, src: String) {
        viewModel.onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.Photo(src)))
    }
    // ── Effect handling ───────────────────────────────────────────────

    /**
     * Handles View-layer and Activity-API effects.
     * Launcher-dependent effects are handled by the route layer.
     */
    fun handleEffect(effect: ReadBookEffect) {
        when (effect) {
            // ── Already migrated (View-layer) ──
            is ReadBookEffect.Finish -> closeReadBook()
            is ReadBookEffect.Recreate -> activity.recreate()
            is ReadBookEffect.UpdateReadViewConfig -> {
                var requestStyleRefresh = false
                effect.actions.forEach { action ->
                    when (action) {
                        ConfigUpdateAction.UpdateSystemUi -> upSystemUiVisibility()
                        ConfigUpdateAction.UpdateBackground -> onComposeBgRefresh?.invoke()
                        ConfigUpdateAction.UpdateStyle -> requestStyleRefresh = true
                        ConfigUpdateAction.UpdateBackgroundAlpha -> onComposeBgRefresh?.invoke()
                        ConfigUpdateAction.UpdatePageSlopSquare -> Unit
                        ConfigUpdateAction.ReloadContent -> {
                            if (onComposeStyleRefresh == null) {
                                if (viewModel.isInitFinish) {
                                    ReadBook.loadContent(resetPageOffset = false)
                                }
                            } else {
                                requestStyleRefresh = true
                            }
                        }
                        ConfigUpdateAction.UpdateContent -> requestStyleRefresh = true
                        ConfigUpdateAction.UpdateChapterStyle -> requestStyleRefresh = true
                        ConfigUpdateAction.InvalidateTextPage -> requestStyleRefresh = true
                        ConfigUpdateAction.UpdateLayout -> requestStyleRefresh = true
                        ConfigUpdateAction.SubmitRenderTask -> requestComposeReaderRedraw()
                        ConfigUpdateAction.UpdatePageAnim -> requestStyleRefresh = true
                    }
                }
                if (requestStyleRefresh) {
                    appliedReaderTheme = ReadStyleResolver.currentMode()
                    onComposeStyleRefresh?.invoke()
                }
            }
            is ReadBookEffect.UpContent -> {
                onComposeRefresh?.invoke()
                effect.success?.invoke()
                if (effect.relativePosition == 0) onUnhandledEffect(ReadBookEffect.UpSeekBar)
            }

            is ReadBookEffect.UpPageAnim -> onComposeStyleRefresh?.invoke()
            is ReadBookEffect.UpBookmarkBadge -> onComposeStyleRefresh?.invoke()
            is ReadBookEffect.UpTime -> Unit
            is ReadBookEffect.UpBattery -> Unit
            is ReadBookEffect.UpSystemUiVisibility -> upSystemUiVisibility()
            is ReadBookEffect.PageAnimChanged -> onComposeStyleRefresh?.invoke()

            is ReadBookEffect.CancelSelect -> {
                pendingSearchResultMark = null
            }
            is ReadBookEffect.MenuImageStyleChanged -> onComposeStyleRefresh?.invoke()

            // ── Simple Activity-API effects ──
            is ReadBookEffect.ShowToast -> activity.toastOnUi(effect.message)
            is ReadBookEffect.LongToast -> activity.longToastOnUi(effect.message)
            is ReadBookEffect.SetBrightness -> {
                val lp = activity.window.attributes
                lp.screenBrightness = effect.value / 100f
                activity.window.attributes = lp
            }

            // ── Launcher-dependent effects — now handled by route layer ──
            is ReadBookEffect.OpenBookmarkBadgeImagePicker -> Unit

            // ── DB query + bookmark effects — now handled by ViewModel ──

            // ── Phase 2: ViewRefs-only effects ──
            is ReadBookEffect.UpSeekBar -> { /* no-op: Compose menu reads from state */
            }

            is ReadBookEffect.UpMenuView -> { /* no-op: Compose menu reads from state */
            }

            is ReadBookEffect.UpTextSelectAble -> Unit

            // UpTtsAloudSpan 效果已移除：朗读段落高亮改由 ReadBook.composeReadAloudPosition
            // 状态驱动（NoveliaComposeReaderScreen.publish 窗口装饰消费），View 链随 C4 退役

            is ReadBookEffect.RefreshBookContent -> {
                ReadBook.book?.let { viewModel.refreshContentDur(it) }
            }

            is ReadBookEffect.PageChanged -> {
                pageChanged = true
                viewModel.startBackupJob()
            }

            is ReadBookEffect.ContentLoadFinish -> {
                onStartContentLoadFinish?.invoke()
            }

            is ReadBookEffect.UpScreenTimeOut -> {
                upScreenTimeOut()
            }

            is ReadBookEffect.ToggleBrightnessAuto -> {
                val lp = activity.window.attributes
                if (effect.auto) {
                    lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                } else {
                    lp.screenBrightness = effect.value / 100f
                }
                activity.window.attributes = lp
            }

            // ── Phase 4: Activity-dependent effects ──
            is ReadBookEffect.ToggleReadAloud -> onToggleReadAloud?.invoke() ?: toggleReadAloud()
            is ReadBookEffect.ToggleAutoPage -> onToggleAutoPage?.invoke() ?: toggleAutoPage()
            is ReadBookEffect.StopAutoPage -> onStopAutoPage?.invoke() ?: stopAutoPage()

            is ReadBookEffect.TextActionSpeak -> speak(effect.text)
            is ReadBookEffect.NavigateToSearchResult -> Unit // C4：定位由 Compose 位置跟随承接，效果不再发出

            is ReadBookEffect.ExitSearch -> Unit

            is ReadBookEffect.ShowConfirmSkipToChapter -> {
                viewModel.onIntent(ReadBookIntent.ShowDialog(ReadBookDialog.ConfirmSkipToChapter))
            }
            is ReadBookEffect.ToggleDayNight -> {
                // Handled directly by ViewModel — effect not currently emitted
            }
            is ReadBookEffect.DownloadChapters -> {
                ReadBook.book?.let { book ->
                    activity.lifecycleScope.launch {
                        CacheBook.start(activity, book, effect.indices)
                    }
                }
            }

            // ── Other Activity operations ──
            is ReadBookEffect.SetOrientation -> {
                setOrientation()
            }

            is ReadBookEffect.BackupNow -> {
                Backup.autoBack(activity)
            }

            // Launcher-dependent effects — handled by route layer, ignored here
            is ReadBookEffect.OpenChapterList,
            is ReadBookEffect.OpenBookInfo,
            is ReadBookEffect.OpenNoveliaAuth,
            is ReadBookEffect.OpenSearchActivity,
            is ReadBookEffect.OpenWebView,
            is ReadBookEffect.MenuSettingReplace,
            is ReadBookEffect.TextActionReplace,
            is ReadBookEffect.OpenReplaceEditor,
            is ReadBookEffect.MenuTocRegex,
            is ReadBookEffect.OpenFontFolderPicker,
            is ReadBookEffect.OpenBooksDirPicker,
            is ReadBookEffect.OpenReadStyleImagePicker,
            is ReadBookEffect.OpenReadStyleImagePickerForMode,
            is ReadBookEffect.OpenReadStyleImport,
            is ReadBookEffect.OpenReadStyleExport,
            is ReadBookEffect.OpenAiChat,
            is ReadBookEffect.ShareThemeFile,
            is ReadBookEffect.OpenMenuCustomIconPicker,
            is ReadBookEffect.OpenTitleBarCustomIconPicker,
            is ReadBookEffect.OpenSystemTtsSettings,
            is ReadBookEffect.OpenHttpTtsImportPicker,
            is ReadBookEffect.OpenHttpTtsExportPicker,
            is ReadBookEffect.OpenHttpTtsLogin,
            is ReadBookEffect.TtsCacheCleared,
            is ReadBookEffect.OpenTtsCacheScreen,
            ReadBookEffect.OpenReadAloudPlayer,
            is ReadBookEffect.ExportJson,
            // DB query + bookmark effects — handled by ViewModel, ignored here
            is ReadBookEffect.AddBookmark -> {
                // Handled by route/ViewModel — no-op here
            }
        }
    }

    // ── Key handling ──

    /** 画布可见正文位置提供器（滚动模式）：宿主经 D2 接线注册，toggleReadAloud 查询。 */
    private var composeVisibleBodyTextPositionProvider:
        (() -> io.novelia.app.feature.reader.core.readaloud.ReaderVisibleTextPosition?)? = null

    fun setComposeVisibleBodyTextPositionProvider(
        provider: (() -> io.novelia.app.feature.reader.core.readaloud.ReaderVisibleTextPosition?)?,
    ) {
        composeVisibleBodyTextPositionProvider = provider
    }

    private fun toggleReadAloud() {
        viewModel.onIntent(ReadBookIntent.StopAutoPage)
        when {
            !ReadBook.isCurrentBookReadAloud -> {
                val scrollPageAnim = ReadBook.pageAnim() == 3
                val composePos = if (scrollPageAnim) {
                    composeVisibleBodyTextPositionProvider?.invoke()
                } else {
                    null
                }
                if (scrollPageAnim && composePos != null) {
                    if (ReadBook.durChapterIndex != composePos.chapterIndex) {
                        ReadBook.openChapter(composePos.chapterIndex, composePos.chapterPosition, false) {
                            ReadBook.readAloud(startPos = composePos.chapterPosition)
                        }
                    } else {
                        ReadBook.durChapterPos = composePos.chapterPosition
                        ReadBook.readAloud(startPos = composePos.chapterPosition)
                    }
                } else {
                    ReadBook.readAloud()
                }
            }

            BaseReadAloudService.pause -> {
                if (ReadBook.pageAnim() == 3 && pageChanged) pageChanged = false
                ReadAloud.resume(activity)
            }

            else -> ReadAloud.pause(activity)
        }
    }

    private fun toggleAutoPage() {
        if (ReadBook.isCurrentBookReadAloud) ReadAloud.stop(activity)
        if (isAutoPage) {
            stopAutoPage()
        } else {
            viewModel.setAutoPage(true)
            onScreenOffTimerStart?.invoke()
        }
    }

    private fun stopAutoPage() {
        if (isAutoPage) {
            viewModel.setAutoPage(false)
            viewModel.onIntent(ReadBookIntent.DismissSheet)
            onScreenOffTimerStart?.invoke()
        }
    }
    override fun toggleMenu() {
        viewModel.onIntent(ReadBookIntent.ToggleMenu)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (menuLayoutIsVisible) {
            return false
        }
        val longPress = event.repeatCount > 0
        when {
            isPrevKey(keyCode) -> {
                handleKeyPage(PageDirection.PREV, longPress)
                return true
            }

            isNextKey(keyCode) -> {
                handleKeyPage(PageDirection.NEXT, longPress)
                return true
            }
        }
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> if (volumeKeyPage(PageDirection.PREV, longPress)) {
                return true
            }

            KeyEvent.KEYCODE_VOLUME_DOWN -> if (volumeKeyPage(PageDirection.NEXT, longPress)) {
                return true
            }

            KeyEvent.KEYCODE_PAGE_UP -> {
                handleKeyPage(PageDirection.PREV, longPress)
                return true
            }

            KeyEvent.KEYCODE_PAGE_DOWN -> {
                handleKeyPage(PageDirection.NEXT, longPress)
                return true
            }

            KeyEvent.KEYCODE_SPACE -> {
                handleKeyPage(PageDirection.NEXT, longPress)
                return true
            }

            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_LEFT -> {
                handleKeyPage(PageDirection.PREV, longPress)
                return true
            }

            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                handleKeyPage(PageDirection.NEXT, longPress)
                return true
            }

            KeyEvent.KEYCODE_MEDIA_NEXT -> {
                if (ReadBook.book != null) {
                    ReadBook.moveToNextChapter(true)
                }
                return true
            }

            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                if (ReadBook.book != null) {
                    ReadBook.moveToPrevChapter(upContent = true, toLast = false)
                }
                return true
            }
        }
        return false
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (volumeKeyPage(PageDirection.NONE, false)) {
                    return true
                }
            }
        }
        return false
    }

    override fun mouseWheelPage(direction: PageDirection) {
        if (menuLayoutIsVisible || !ReadConfig.mouseWheelPage) {
            return
        }
        keyPageDebounce(direction, mouseWheel = true, longPress = false)
    }

    private fun volumeKeyPage(direction: PageDirection, longPress: Boolean): Boolean {
        if (!ReadConfig.volumeKeyPage) {
            return false
        }
        if (!ReadConfig.volumeKeyPageOnPlay && BaseReadAloudService.isPlay()) {
            return false
        }
        handleKeyPage(direction, longPress)
        return true
    }

    override fun handleKeyPage(direction: PageDirection, longPress: Boolean) {
        if (ReadConfig.keyPageOnLongPress || direction == PageDirection.NONE) {
            keyPage(direction)
        } else {
            keyPageDebounce(direction, longPress = longPress)
        }
    }

    private fun keyPageDebounce(
        direction: PageDirection,
        mouseWheel: Boolean = false,
        longPress: Boolean
    ) {
        if (longPress) {
            return
        }
        nextPageDebounce.apply {
            wait = if (mouseWheel) 200L else 600L
            leading = !mouseWheel
            trailing = mouseWheel
        }
        prevPageDebounce.apply {
            wait = if (mouseWheel) 200L else 600L
            leading = !mouseWheel
            trailing = mouseWheel
        }
        when (direction) {
            PageDirection.NEXT -> nextPageDebounce.invoke()
            PageDirection.PREV -> prevPageDebounce.invoke()
            else -> {}
        }
    }

    private fun keyPage(direction: PageDirection) {
        // C4 门控：View 内容层退役，翻页一律交给 screen 注册的引擎句柄
        onComposeKeyPage?.invoke(direction)
    }

    private fun upScreenTimeOut() {
        val keepLightPrefer = ReadConfig.keepLight.toLongOrNull() ?: 0L
        screenTimeOut = keepLightPrefer * 1000L
        screenOffTimerStartInternal()
    }

    private fun applyReadBrightness() {
        val lp = activity.window.attributes
        lp.screenBrightness = if (ReadBookConfig.brightnessAuto) {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        } else {
            ReadBookConfig.readBrightness / 100f
        }
        activity.window.attributes = lp
    }

    private fun restoreActivityWindowState() {
        activity.requestedOrientation = originalRequestedOrientation
        val lp = activity.window.attributes
        lp.screenBrightness = originalScreenBrightness
        activity.window.attributes = lp
        keepScreenOn(originalKeepScreenOn)
        handler.removeCallbacks(screenOffRunnable)
    }

    private fun screenOffTimerStartInternal() {
        handler.post {
            if (screenTimeOut < 0) {
                keepScreenOn(true)
                return@post
            }
            val t = screenTimeOut - activity.sysScreenOffTime
            if (t > 0) {
                keepScreenOn(true)
                handler.removeCallbacks(screenOffRunnable)
                handler.postDelayed(screenOffRunnable, screenTimeOut)
            } else {
                keepScreenOn(false)
            }
        }
    }

    private fun keepScreenOn(on: Boolean) {
        val isScreenOn =
            (activity.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
        if (on == isScreenOn) return
        if (on) {
            activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun registerTimeBatteryReceiver() {
        if (timeBatteryReceiverRegistered) return
        ContextCompat.registerReceiver(
            activity, timeBatteryReceiver, timeBatteryReceiver.filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        timeBatteryReceiverRegistered = true
    }

    private fun unregisterTimeBatteryReceiver() {
        if (!timeBatteryReceiverRegistered) return
        activity.unregisterReceiver(timeBatteryReceiver)
        timeBatteryReceiverRegistered = false
    }

    private fun isPrevKey(keyCode: Int): Boolean {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) {
            return false
        }
        val prevKeysStr = viewModel.readPreferences.value.prevKeys
        return prevKeysStr.split(",").contains(keyCode.toString())
    }

    private fun isNextKey(keyCode: Int): Boolean {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) {
            return false
        }
        val nextKeysStr = viewModel.readPreferences.value.nextKeys
        return nextKeysStr.split(",").contains(keyCode.toString())
    }

    fun setOrientation() {
        when (ReadConfig.screenOrientation) {
            "0" -> activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            "1" -> activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            "2" -> activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            "3" -> activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
            "4" -> activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
            "5" -> activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        }
    }
}

private data class ComposeReaderSessionRequest(
    val book: Book,
    val preloadPolicy: PreloadPolicy,
    val viewport: ReaderViewport,
    val settings: ReaderSettingsSnapshot,
)
