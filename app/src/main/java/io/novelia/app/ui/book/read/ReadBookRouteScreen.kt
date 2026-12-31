package io.novelia.app.ui.book.read
import io.novelia.app.utils.share

import android.content.Intent
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.theme.LegadoTheme
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import io.novelia.app.R
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.ReadMenuBlurMode
import io.novelia.app.help.IntentHelp
import io.novelia.app.feature.reader.host.NoveliaComposeReaderScreen
import io.novelia.app.model.ReadBook
import io.novelia.app.feature.reader.core.model.PageDirection
import io.novelia.app.ui.book.searchContent.SearchContentResult
import io.novelia.app.ui.browser.WebViewActivity
import io.novelia.app.ui.dict.ColorDictProtocol
import io.novelia.app.ui.replace.ReplaceEditRoute
import io.novelia.app.utils.takePersistablePermissionSafely
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch

interface ReadBookRouteHost {

    val isInMultiWindowModeCompat: Boolean

    fun closeReadBook()

    fun upSystemUiVisibility()

    fun upSystemUiVisibility(
        isInMultiWindow: Boolean,
        toolBarHide: Boolean,
    )
}

/**
 * Narrow interface for hardware input delegation from Activity.
 * MainActivity holds this instead of the full bridge/controller.
 */
interface ReadBookInputHandler {
    fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean
    fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean
    fun mouseWheelPage(direction: PageDirection)
    fun handleKeyPage(direction: PageDirection, longPress: Boolean = false)
    fun toggleMenu()
}

/**
 * Outer wrapper for ReadBookScreen — handles system UI state sync
 * and ActivityResult launcher registration.
 */
@Composable
fun ReadBookRouteScreen(
    viewModel: ReadBookViewModel,
    readerSessionViewModel: ReaderSessionViewModel,
    host: ReadBookRouteHost,
    controller: ReadBookController,
    isTopRoute: Boolean = true,
    onEffectsReady: () -> Unit = {},
    onOpenTtsCache: () -> Unit = {},
    onOpenReplaceRules: () -> Unit = {},
    onOpenReplaceEditor: (ReplaceEditRoute) -> Unit = {},
    onOpenBookInfo: (name: String, author: String, bookUrl: String) -> Unit = { _, _, _ -> },
    onOpenNoveliaAuth: (returnTarget: String) -> Unit = {},
    onOpenChapterList: (bookUrl: String) -> Unit = {},
    onOpenTocRulePreview: (bookUrl: String, currentTocRegex: String?) -> Unit = { _, _ -> },
    onOpenHttpTtsLogin: (engineId: Long) -> Unit = {},
    onOpenSearch: (word: String?, bookUrl: String) -> Unit = { _, _ -> },
    onOpenAiChat: (io.novelia.app.domain.model.AiReadingContext) -> Unit,
) {
    DisposableEffect(controller) {
        controller.onComposeRendererAttached()
        onDispose { controller.onComposeRendererDetached() }
    }
    val readerRenderState by readerSessionViewModel.uiState.collectAsStateWithLifecycle()
    val composeReaderSession by controller.composeReaderSession.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val readPreferences by viewModel.readPreferences.collectAsStateWithLifecycle()
    val isDarkTheme = LegadoTheme.isDark
    val isEInkMode = ThemeConfig.isEInkMode
    LaunchedEffect(controller, isDarkTheme, isEInkMode) {
        controller.onAppThemeChanged(isDarkTheme)
    }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val effectsReady = remember(viewModel) { CompletableDeferred<Unit>() }
    val menuBackdrop = rememberLayerBackdrop()
    val menuHazeState = remember { HazeState() }
    val useMenuHazeSource = state.menuConfig.readMenuTopBarBlurMode == ReadMenuBlurMode.Haze ||
            state.menuConfig.readMenuBottomBarBlurMode == ReadMenuBlurMode.Haze ||
            (
                    !state.menuConfig.readMenuFloatingBottomBar &&
                            state.menuConfig.readMenuBottomBarBlurMode == ReadMenuBlurMode.LiquidGlass
                    )

    // ── ActivityResult Launchers ──────────────────────────────────────

    val fontFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            it.takePersistablePermissionSafely(context)
            viewModel.onIntent(ReadBookIntent.FontFolderSelected(it))
        }
    }

    val booksDirPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            it.takePersistablePermissionSafely(context)
            viewModel.onIntent(ReadBookIntent.BooksDirSelected(it))
        }
    }

    val readStyleImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.onIntent(ReadBookIntent.ReadStyleImageSelected(it)) }
    }

    var pendingReadStyleImageIsNight by remember { mutableStateOf(false) }
    val readStyleImagePickerForMode = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            viewModel.onIntent(ReadBookIntent.ReadStyleImageSelectedForMode(it, pendingReadStyleImageIsNight))
        }
    }

    val readStyleImportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.onIntent(ReadBookIntent.ReadStyleConfigImportSelected(it)) }
    }

    val readStyleExportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        uri?.let { viewModel.onIntent(ReadBookIntent.ReadStyleConfigExportSelected(it)) }
    }

    var pendingMenuCustomIconId by remember { mutableStateOf<String?>(null) }
    val menuCustomIconPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val id = pendingMenuCustomIconId
        pendingMenuCustomIconId = null
        if (id != null && uri != null) {
            viewModel.onIntent(ReadBookIntent.SaveMenuCustomIcon(id, uri))
        }
    }

    var pendingTitleBarCustomIconId by remember { mutableStateOf<String?>(null) }
    val titleBarCustomIconPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val id = pendingTitleBarCustomIconId
        pendingTitleBarCustomIconId = null
        if (id != null && uri != null) {
            viewModel.onIntent(ReadBookIntent.SaveTitleBarCustomIcon(id, uri))
        }
    }

    val bookmarkBadgeImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) viewModel.onIntent(ReadBookIntent.SaveBookmarkBadgeImage(uri))
    }

    val importHttpTtsPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.onIntent(ReadBookIntent.ImportHttpTtsFileSelected(it)) }
    }

    val exportHttpTtsPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.onIntent(ReadBookIntent.ExportHttpTtsToFile(it)) }
    }

    DisposableEffect(lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
        var listener: SensorEventListener? = null

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (!ReadConfig.autoSuggestDayNight) return@LifecycleEventObserver
                if (lightSensor != null) {
                    listener = object : SensorEventListener {
                        override fun onSensorChanged(sensorEvent: SensorEvent?) {
                            sensorEvent?.values?.firstOrNull()?.let { lux ->
                                //Log.d("fansangg","lux = $lux")
                                viewModel.onIntent(ReadBookIntent.CheckSwitchDayNight(lux))
                            }
                            listener?.let { sensorManager.unregisterListener(it) }
                            listener = null
                        }

                        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                    }
                    sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
                }
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                listener?.let {
                    sensorManager?.unregisterListener(it)
                    listener = null
                }
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            listener?.let { sensorManager?.unregisterListener(it) }
        }
    }

    // ── Effect collection: route handles launcher effects, rest goes to bridge ──

    LaunchedEffect(viewModel) {
        launch {
            viewModel.effects
                .onSubscription {
                    effectsReady.complete(Unit)
                    onEffectsReady()
                }
                .collect { effect ->
                    try {
                        when (effect) {
                            // Launcher-dependent effects — handled directly by route
                            is ReadBookEffect.OpenChapterList -> onOpenChapterList(effect.bookUrl)
                            is ReadBookEffect.OpenBookInfo -> onOpenBookInfo(
                                effect.name,
                                effect.author,
                                effect.bookUrl,
                            )

                            is ReadBookEffect.OpenNoveliaAuth -> onOpenNoveliaAuth(effect.returnTarget)
                            is ReadBookEffect.OpenHttpTtsLogin -> onOpenHttpTtsLogin(effect.engineId)
                            is ReadBookEffect.OpenWebView -> {
                                context.startActivity(
                                    Intent(context, WebViewActivity::class.java).apply {
                                        putExtra("title", effect.title)
                                        putExtra("url", effect.url)
                                        effect.html?.let { putExtra("html", it) }
                                    }
                                )
                            }
                            is ReadBookEffect.OpenSearchActivity -> {
                                onOpenSearch(effect.word, effect.bookUrl)
                            }
                            is ReadBookEffect.MenuSettingReplace -> onOpenReplaceRules()
                            is ReadBookEffect.TextActionReplace -> {
                                val scopes = arrayListOf<String>()
                                effect.bookName?.let { scopes.add(it) }
                                val text = effect.text.lineSequence().map { it.trim() }.joinToString("\n")
                                val editRoute = ReplaceEditRoute(
                                    id = -1, pattern = text,
                                    scope = scopes.joinToString(";"),
                                    isScopeTitle = false, isScopeContent = true,
                                )
                                onOpenReplaceEditor(editRoute)
                            }
                            is ReadBookEffect.OpenReplaceEditor -> {
                                val editRoute = ReplaceEditRoute(id = effect.id, pattern = effect.pattern)
                                onOpenReplaceEditor(editRoute)
                            }
                            is ReadBookEffect.MenuTocRegex -> onOpenTocRulePreview(
                                effect.bookUrl,
                                effect.tocRegex,
                            )
                            is ReadBookEffect.OpenFontFolderPicker -> {
                                fontFolderPicker.launch(null)
                            }
                            is ReadBookEffect.OpenBooksDirPicker -> {
                                booksDirPicker.launch(null)
                            }
                            is ReadBookEffect.OpenReadStyleImagePicker -> {
                                readStyleImagePicker.launch(arrayOf("image/*"))
                            }
                            is ReadBookEffect.OpenReadStyleImagePickerForMode -> {
                                pendingReadStyleImageIsNight = effect.isNight
                                readStyleImagePickerForMode.launch(arrayOf("image/*"))
                            }
                            is ReadBookEffect.OpenReadStyleImport -> {
                                readStyleImportPicker.launch(
                                    arrayOf("application/zip", "application/octet-stream", "*/*")
                                )
                            }
                            is ReadBookEffect.OpenReadStyleExport -> {
                                readStyleExportPicker.launch("readConfig.zip")
                            }
                            is ReadBookEffect.OpenAiChat -> onOpenAiChat(effect.context)
                            is ReadBookEffect.ShareThemeFile -> {
                                context.share(effect.file, "application/zip")
                            }
                            is ReadBookEffect.OpenMenuCustomIconPicker -> {
                                pendingMenuCustomIconId = effect.id
                                menuCustomIconPicker.launch("image/*")
                            }
                            is ReadBookEffect.OpenTitleBarCustomIconPicker -> {
                                pendingTitleBarCustomIconId = effect.id
                                titleBarCustomIconPicker.launch("image/*")
                            }
                            ReadBookEffect.OpenBookmarkBadgeImagePicker -> {
                                bookmarkBadgeImagePicker.launch("image/*")
                            }
                            is ReadBookEffect.OpenSystemTtsSettings -> {
                                IntentHelp.openTTSSetting()
                            }
                            is ReadBookEffect.TtsCacheCleared -> {
                                context.toastOnUi(effect.message)
                            }
                            is ReadBookEffect.OpenTtsCacheScreen -> onOpenTtsCache()
                            is ReadBookEffect.LaunchExternalDict -> {
                                val intent = ColorDictProtocol.buildSearchIntent(
                                    effect.app,
                                    effect.text,
                                    effect.geometry,
                                )
                                runCatching {
                                    context.startActivity(intent)
                                }.onFailure { error ->
                                    AppLog.put(
                                        "启动外部辞典失败\n${error.localizedMessage}",
                                        error,
                                        true,
                                    )
                                    context.toastOnUi(
                                        error.localizedMessage
                                            ?: context.getString(R.string.external_dict_empty)
                                    )
                                    viewModel.onIntent(
                                        ReadBookIntent.TextActionExternalDict(
                                            text = effect.text,
                                            gravity = effect.geometry?.gravity,
                                            height = effect.geometry?.height,
                                            width = effect.geometry?.width,
                                        )
                                    )
                                }
                            }
                            ReadBookEffect.OpenReadAloudPlayer -> {
                                io.novelia.app.ui.book.readaloud.ReadAloudPlayerOverlayBus.request()
                            }
                            is ReadBookEffect.OpenHttpTtsImportPicker -> {
                                importHttpTtsPicker.launch(
                                    arrayOf(
                                        "application/json",
                                        "text/plain"
                                    )
                                )
                            }

                            is ReadBookEffect.OpenHttpTtsExportPicker -> {
                                exportHttpTtsPicker.launch("httpTTS.json")
                            }

                            // All other effects — delegate to bridge (View/Window/Activity operations)
                            else -> controller.handleEffect(effect)
                        }
                    } catch (e: Exception) {
                        AppLog.put("ReadBook effect处理异常: ${effect::class.simpleName}", e)
                    }
                }
        }
    }

    // ── System UI sync ────────────────────────────────────────────────

    LaunchedEffect(isTopRoute, state.menuVisible) {
        if (isTopRoute) {
            host.upSystemUiVisibility(host.isInMultiWindowModeCompat, !state.menuVisible)
        }
    }

    // ── Search result collection (from Navigation3 search route) ──────

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            SearchContentResult.results.collect { result ->
                effectsReady.await()
                if (result.bookUrl != ReadBook.book?.bookUrl) {
                    SearchContentResult.resetReplayCache()
                    return@collect
                }
                viewModel.onIntent(
                    ReadBookIntent.SetSearchResults(result.searchResults, result.index, result.query)
                )
                result.searchResults.getOrNull(result.index)?.let { searchResult ->
                    viewModel.onIntent(
                        ReadBookIntent.NavigateToSearchResult(searchResult, result.index)
                    )
                }
                SearchContentResult.resetReplayCache()
            }
        }
    }

    // ── View layer + Compose UI ───────────────────────────────────────

    // C4 退役：内容层固定为 Compose 渲染器；View 排版族（ReadBookViewLayer/page/）
    // 进入删除流程，控制器残留的 View 回调均为 no-op。
    val composeBook = state.book
    // 搜索命中 → Compose 选区（C5-P2 步骤 2）：queryIndexInEngine 是引擎排版空间的
    // 章内字符位置（正文 0 起算）；旧结果在后台重定位完成前不画近似选区。
    // 标题命中跳至章首，但不能误把正文开头标成标题命中。
    val composeSearchSelection = state.searchResultList.getOrNull(state.searchResultIndex)
        ?.takeIf { state.isShowingSearchResult && !it.isTitleMatch && it.queryIndexInEngine >= 0 }
        ?.let { result ->
            io.novelia.app.feature.reader.core.selection.ReaderSelection(
                chapterIndex = result.chapterIndex,
                anchor = result.queryIndexInEngine.takeIf { it >= 0 }
                    ?: result.queryIndexInChapter,
                focus = (result.queryIndexInEngine.takeIf { it >= 0 }
                    ?: result.queryIndexInChapter) + result.matchLength,
            )
        }

    Box(Modifier.fillMaxSize()) {
        if (composeBook != null) {
            NoveliaComposeReaderScreen(
                composeReaderSession = composeReaderSession,
                readerRenderState = readerRenderState,
                book = composeBook,
                onIntent = viewModel::onIntent,
                autoPageActive = state.isAutoPage,
                autoPagePaused = state.menuVisible,
                onViewportChanged = controller::onComposeReaderViewportChanged,
                onEnsureReaderSession = controller::ensureComposeReaderSession,
                onBackgroundChanged = controller::publishComposeReaderBackground,
                onReaderInteraction = controller::screenOffTimerStart,
                onKeyPageAvailable = { controller.onComposeKeyPage = it },
                onRefreshAvailable = { controller.onComposeRefresh = it },
                onStyleRefreshAvailable = { controller.onComposeStyleRefresh = it },
                onBgRefreshAvailable = { controller.onComposeBgRefresh = it },
                readerMessage = state.msg,
                readerTime = state.time,
                readerBattery = state.battery,
                imageClickImg = controller::clickImg,
                imageOldClickImg = controller::oldClickImg,
                imageShowActionMenu = controller::showActionMenu,
                searchSelection = composeSearchSelection,
                pageTurnSpeed = state.styleConfig.pageAnimSpeed,
                expandTextMenu = readPreferences.expandTextMenu,
                readAloudBarVisible = state.isReadAloudRunning && state.readAloudDetachReminder,
                onVisibleBodyTextPositionProvider = controller::setComposeVisibleBodyTextPositionProvider,
                onScrollAnchorChanged = controller::onComposeScrollAnchorChanged,
                onWindow = controller::publishComposeReaderWindow,
                modifier = Modifier
                    .then(if (useMenuHazeSource) Modifier.hazeSource(menuHazeState) else Modifier)
                    .layerBackdrop(menuBackdrop),
            )
        }
        ReadBookColorTheme(
            styleConfig = state.styleConfig,
            preferences = readPreferences,
        ) {
            ReadBookMenuBar(
                state = state,
                onIntent = viewModel::onIntent,
                backdrop = menuBackdrop,
                hazeState = if (useMenuHazeSource) menuHazeState else null,
            )
            ReadBookSearchBar(state = state, onIntent = viewModel::onIntent)
            ReadBookScreen(
                state = state,
                onIntent = viewModel::onIntent,
                onBack = { controller.closeReadBook() },
            )
        }
    }
}
