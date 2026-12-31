package io.novelia.app.ui.book.read

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.util.Base64
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import androidx.core.graphics.toColorInt
import androidx.core.graphics.ColorUtils as AndroidColorUtils
import io.novelia.app.BuildConfig
import io.novelia.app.R
import io.novelia.app.constant.AppConst
import io.novelia.app.base.BaseViewModel
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.AppPattern
import io.novelia.app.constant.BookType
import io.novelia.app.constant.EventBus
import io.novelia.app.constant.IntentAction
import io.novelia.app.constant.PreferKey
import io.novelia.app.constant.ReadMenuBlurMode
import io.novelia.app.constant.Status
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.entities.BookProgress
import io.novelia.app.data.entities.Bookmark
import io.novelia.app.data.entities.HighlightRule
import io.novelia.app.data.entities.HttpTTS
import io.novelia.app.data.local.preferences.LocalPreferencesKeys
import io.novelia.app.data.local.preferences.LocalPreferencesRepository
import io.novelia.app.data.novelia.NOVELIA_SECONDARY_MARK
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.NoveliaFavoredFolderLoginRequired
import io.novelia.app.data.novelia.NoveliaFavoredFolderStore
import io.novelia.app.data.novelia.NoveliaShelfMerger
import io.novelia.app.data.novelia.createNoveliaFavoredFolder
import io.novelia.app.data.novelia.createNoveliaFavoredFolderErrorMessage
import io.novelia.app.data.novelia.resolveNoveliaReaderShelfTarget
import io.novelia.app.data.novelia.NoveliaChapterAssembler
import io.novelia.app.data.novelia.NoveliaWebEngine
import io.novelia.app.data.novelia.NoveliaWebLanguageMode
import io.novelia.app.data.novelia.NoveliaWebReaderSettings
import io.novelia.app.data.novelia.NoveliaWebReaderSettingsStore
import io.novelia.app.data.novelia.WenkuVolumeBooks
import io.novelia.app.data.repository.HighlightRulePresets
import io.novelia.app.data.repository.HighlightRuleRepository
import io.novelia.app.data.repository.ReadAloudSettingsRepository
import io.novelia.app.data.repository.ReadBookStyleConfigRepository
import io.novelia.app.data.repository.ReadPreferences
import io.novelia.app.data.repository.ReadSettingsRepository
import io.novelia.app.data.repository.UploadRepository
import io.novelia.app.data.novelia.api.AuthTokenProvider
import io.novelia.app.data.novelia.api.toUserMessage
import io.novelia.app.domain.novelia.NoveliaShelfGateway
import io.novelia.app.exception.NoStackTraceException
import io.novelia.app.feature.reader.core.navigation.ReaderInternalLinkResolver
import io.novelia.app.ui.association.OpenUrlConfirmActivity
import io.novelia.app.help.DefaultData
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.ContentProcessor
import io.novelia.app.help.book.isEpub
import io.novelia.app.help.book.isLocal
import io.novelia.app.help.book.isLocalModified
import io.novelia.app.help.book.isLocalTxt
import io.novelia.app.help.book.isMobi
import io.novelia.app.help.book.isNotShelf
import io.novelia.app.help.book.removeType
import io.novelia.app.help.book.update
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.ReadStyleResolver
import io.novelia.app.help.coroutine.Coroutine
import io.novelia.app.help.http.decompressed
import io.novelia.app.help.http.newCallResponseBody
import io.novelia.app.help.http.okHttpClient
import io.novelia.app.help.http.text
import io.novelia.app.lib.dialogs.SelectItem
import io.novelia.app.model.CacheBook
import io.novelia.app.model.ImageProvider
import io.novelia.app.domain.model.readaloud.ReadAloudSpeedLimit
import io.novelia.app.model.ReadAloud
import io.novelia.app.model.ReadAloudLanguagePolicy
import io.novelia.app.model.ReadBook
import io.novelia.app.model.ReaderBookmarkState
import io.novelia.app.model.TtsLang
import io.novelia.app.model.TtsReadLanguage
import io.novelia.app.model.cache.CacheDownloadState
import io.novelia.app.model.cache.pendingCacheChapterIndices
import io.novelia.app.model.localBook.LocalBook
import io.novelia.app.model.translation.TranslationManager
import io.novelia.app.model.webBook.NoveliaWebBook
import io.novelia.app.service.BaseReadAloudService
import io.novelia.app.ui.book.searchContent.SearchResult
import io.novelia.app.ui.dict.ColorDictApp
import io.novelia.app.ui.dict.ColorDictGeometry
import io.novelia.app.ui.dict.ColorDictProtocol
import io.novelia.app.ui.config.otherConfig.OtherConfig
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.widget.components.importComponents.BaseImportUiState
import io.novelia.app.ui.widget.components.importComponents.ImportItemWrapper
import io.novelia.app.utils.toastOnUi
import io.novelia.app.ui.widget.components.importComponents.ImportStatus
import io.novelia.app.utils.ColorUtils
import io.novelia.app.utils.GSON
import io.novelia.app.utils.ImageSaveUtils
import io.novelia.app.utils.StringUtils
import io.novelia.app.utils.fromJsonObject
import io.novelia.app.utils.hexString
import io.novelia.app.utils.isAbsUrl
import io.novelia.app.utils.isDataUrl
import io.novelia.app.utils.isJsonArray
import io.novelia.app.utils.isJsonObject
import io.novelia.app.utils.openUrlInOtherApp
import io.novelia.app.utils.postEvent
import io.novelia.app.utils.sendToClip
import io.novelia.app.utils.toStringArray
import io.novelia.app.utils.toastOnUi
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.FileNotFoundException
import kotlin.coroutines.coroutineContext
import kotlin.time.Duration.Companion.milliseconds

/**
 * 阅读界面 ViewModel — MVI/UDF 架构
 *
 * 实现 ReadBook.CallBack，桥接 ReadBook 单例回调到 StateFlow/Effect。
 * 保留 BaseViewModel 的 execute {} 模式用于后台任务。
 */
class ReadBookViewModel(
    application: Application,
    val translateChapterUseCase: io.novelia.app.domain.usecase.TranslateChapterUseCase,
    private val readSettingsRepository: ReadSettingsRepository,
    private val readBookStyleConfigRepository: ReadBookStyleConfigRepository,
    private val readAloudSettingsRepository: ReadAloudSettingsRepository,
    private val localPreferencesRepository: LocalPreferencesRepository,
    private val highlightRuleRepository: HighlightRuleRepository,
    private val uploadRepository: UploadRepository,
    private val noveliaShelfGateway: NoveliaShelfGateway,
    private val noveliaFavoredFolderStore: NoveliaFavoredFolderStore,
    private val authTokenProvider: AuthTokenProvider,
) : BaseViewModel(application), ReadBook.CallBack {

    // --- MVI State ---

    private val _uiState = MutableStateFlow(
        ReadBookUiState(
            defaultNoveliaLanguage = NoveliaWebReaderSettingsStore.defaultLanguage(),
        ),
    )
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<ReadBookEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()
    private var searchNavigationJob: Job? = null
    private var searchNavigationGeneration = 0L
    private var pendingThemeImportAsNew: Boolean? = null
    private var pendingThemeExportIds: Set<String>? = null
    private val themeTransferMutex = Mutex()

    private fun cancelSearchNavigation() {
        searchNavigationGeneration++
        searchNavigationJob?.cancel()
    }

    private suspend fun emitEffectWhenSubscribed(effect: ReadBookEffect) {
        _effects.subscriptionCount.first { it > 0 }
        _effects.emit(effect)
    }

    /** 查询支持 ColorDict/GoldenDict 协议的已安装辞典应用，更新状态并返回。 */
    private suspend fun loadExternalDictApps(): List<ColorDictApp> {
        _uiState.update { it.copy(externalDictLoading = true) }
        val apps = withContext(IO) {
            ColorDictProtocol.queryApps(getApplication(), loadIcons = true)
        }
        _uiState.update {
            it.copy(externalDictApps = apps.toImmutableList(), externalDictLoading = false)
        }
        return apps
    }

    private fun externalDictGeometry(
        gravity: Int?,
        height: Int?,
        width: Int?,
    ): ColorDictGeometry? {
        if (gravity == null || height == null || width == null) return null
        return ColorDictGeometry(gravity = gravity, height = height, width = width)
    }

    private fun closeReadMenu() {
        _uiState.update { it.copy(menuState = ReadBookMenuState()) }
    }

    private fun collectCacheDownloadTaskState() {
        viewModelScope.launch {
            CacheBook.downloadStateFlow.collect { updateCacheDownloadTaskState(it) }
        }
    }

    private fun updateCacheDownloadTaskState(
        state: CacheDownloadState = CacheBook.downloadStateFlow.value,
    ) {
        val bookState = ReadBook.book?.bookUrl?.let { state.books[it] }
        val task = if (bookState == null) {
            CacheDownloadTaskUiState()
        } else {
            CacheDownloadTaskUiState(
                waitingCount = bookState.waitingCount,
                runningCount = bookState.runningIndices.size,
                pausedCount = bookState.pausedIndices.size,
                failedCount = bookState.failedIndices.size,
            )
        }
        _uiState.update { current ->
            if (current.cacheDownloadTask == task) current
            else current.copy(cacheDownloadTask = task)
        }
    }

    private fun previewCacheRange(startIndex: Int, endIndex: Int) {
        val book = ReadBook.book ?: return
        if (endIndex < startIndex) return
        val requestId = ++cacheRangePreviewRequestId
        execute {
            val chapters = appDb.bookChapterDao.getChapterList(book.bookUrl)
            val selected = chapters.filter { it.index in startIndex..endIndex }
            val pendingCount = selected.pendingCacheChapterIndices {
                BookHelp.isChapterCacheComplete(book, it)
            }.size
            val cachedChapters = chapters.count { chapter ->
                chapter.isVolume || BookHelp.hasContent(book, chapter)
            }
            CacheRangePreview(
                bookUrl = book.bookUrl,
                start = startIndex,
                end = endIndex,
                totalChapters = book.totalChapterNum,
                cachedChapters = cachedChapters,
                pendingChapters = pendingCount,
            )
        }.onSuccess { preview ->
            if (requestId != cacheRangePreviewRequestId) return@onSuccess
            _uiState.update { current ->
                if (current.cacheRangePreview == preview) current
                else current.copy(cacheRangePreview = preview)
            }
        }.onError {
            AppLog.put("统计离线缓存范围失败", it)
        }
    }

    private fun cacheChapters(startIndex: Int, endIndex: Int) {
        val book = ReadBook.book ?: return
        if (endIndex < startIndex) return
        execute {
            appDb.bookChapterDao.getChapterList(book.bookUrl, startIndex, endIndex)
                .pendingCacheChapterIndices { BookHelp.isChapterCacheComplete(book, it) }
        }.onSuccess { indices ->
            if (indices.isEmpty()) {
                _effects.tryEmit(
                    ReadBookEffect.ShowToast(context.getString(R.string.all_chapters_cached))
                )
                return@onSuccess
            }
            _effects.tryEmit(ReadBookEffect.DownloadChapters(indices))
            val skipped = endIndex - startIndex + 1 - indices.size
            val message = if (skipped > 0) {
                context.getString(R.string.cache_dispatch_summary, indices.size, skipped)
            } else {
                context.getString(R.string.start_downloading_chapters, indices.size)
            }
            _effects.tryEmit(ReadBookEffect.ShowToast(message))
            updateCacheDownloadTaskState()
        }.onError {
            AppLog.put("筛选待缓存章节失败", it)
            _effects.tryEmit(
                ReadBookEffect.ShowToast(
                    context.getString(R.string.error_load_msg, it.localizedMessage)
                )
            )
        }
    }

    private val sysEngines: List<TextToSpeech.EngineInfo> by lazy {
        val tts = TextToSpeech(context, null)
        val engines = tts.engines
        tts.shutdown()
        engines
    }

    private val _readPreferences = MutableStateFlow(ReadPreferences())
    val readPreferences = _readPreferences.asStateFlow()

    private var pendingBooksDirReloadChapterList: Boolean = false
    private var pendingContentEditCursorOffset: Int? = null
    private var pendingContentEditAnchor: String? = null
    private var cacheRangePreviewRequestId = 0L

    val isInitFinish: Boolean get() = _uiState.value.isInitFinish

    fun setAutoPage(active: Boolean) {
        _uiState.update { it.copy(isAutoPage = active) }
    }

    init {
        ReadConfig.detectClickArea()
        ReadBook.register(this)
        collectReadPreferences()
        collectReadAloudPreferences()
        collectEventBus()
        collectCacheDownloadTaskState()
    }

    // --- MVI Intent Dispatcher ---

    fun onIntent(intent: ReadBookIntent) {
        when (intent) {
            is ReadBookIntent.InitData -> {
                initData(intent.intent)
                justInitData = true
            }
            is ReadBookIntent.InitReadBookConfig -> initReadBookConfig(intent.intent)
            is ReadBookIntent.CheckSwitchDayNight -> checkSwitchDayNight(intent.lux)
            is ReadBookIntent.DismissReminder -> dismissReminder()
            is ReadBookIntent.NextChapter -> ReadBook.moveToNextChapter(upContent = true)
            is ReadBookIntent.PrevChapter -> ReadBook.moveToPrevChapter(upContent = true, toLast = false)
            is ReadBookIntent.OpenChapter -> openChapter(intent.index, intent.pos)
            is ReadBookIntent.OpenReaderLink -> openReaderLink(intent.link)
            is ReadBookIntent.RestoreInternalLinkProgress -> {
                ReadBook.restoreInternalLinkReturnProgress()
                _uiState.update { syncFromReadBook(it) }
            }
            is ReadBookIntent.SkipToPage -> ReadBook.skipToPage(intent.pageIndex)
            is ReadBookIntent.ToggleMenu -> _uiState.update {
                if (it.menuVisible) {
                    readBookStyleConfigRepository.save()
                    it.copy(menuState = ReadBookMenuState())
                } else {
                    // 打开菜单先同步一次引擎桥数据（章名/页码/去重标记/替换徽标）：
                    // Compose 翻页路径不触发 uiState 同步，否则菜单显示打开前的旧值
                    syncFromReadBook(it).copy(menuState = ReadBookMenuState(visible = true))
                }
            }

            is ReadBookIntent.ShowMenu -> _uiState.update {
                it.copy(menuState = ReadBookMenuState(visible = true))
            }

            is ReadBookIntent.HideMenu -> _uiState.update {
                readBookStyleConfigRepository.save()
                it.copy(menuState = ReadBookMenuState())
            }

            is ReadBookIntent.OpenReadMenuRoute -> _uiState.update {
                val currentStack = it.menuState.routeStack
                val nextStack = if (currentStack.lastOrNull() == intent.route) {
                    currentStack
                } else {
                    (currentStack + intent.route).toImmutableList()
                }
                it.copy(
                    menuState = it.menuState.copy(
                        visible = true,
                        routeStack = nextStack,
                    ),
                )
            }

            is ReadBookIntent.ReadMenuBack -> _uiState.update {
                if (it.menuState.canNavigateBack) {
                    readBookStyleConfigRepository.save()
                    val nextStack = it.menuState.routeStack.dropLast(1).toImmutableList()
                    it.copy(menuState = it.menuState.copy(routeStack = nextStack))
                } else {
                    readBookStyleConfigRepository.save()
                    it.copy(menuState = ReadBookMenuState())
                }
            }

            is ReadBookIntent.OpenSearch -> {
                cancelSearchNavigation()
                closeReadMenu()
                _uiState.update { it.copy(searchContentQuery = intent.word ?: "") }
                ReadBook.book?.bookUrl?.let { bookUrl ->
                    _effects.tryEmit(ReadBookEffect.OpenSearchActivity(intent.word, bookUrl))
                }
            }

            is ReadBookIntent.ExitSearch -> exitSearch()
            is ReadBookIntent.ShowSearchMenu -> _uiState.update { it.copy(searchMenuVisible = true) }
            is ReadBookIntent.HideSearchMenu -> _uiState.update { it.copy(searchMenuVisible = false) }
            is ReadBookIntent.SetSearchResults -> {
                cancelSearchNavigation()
                _uiState.update {
                    val results = intent.results.toImmutableList()
                    val index = intent.index.coerceSearchResultIndex(results.size)
                    it.copy(
                        searchResultList = results,
                        searchResultIndex = index,
                        isShowingSearchResult = true,
                        searchMenuVisible = true,
                        menuState = ReadBookMenuState(),
                        searchContentQuery = intent.query ?: it.searchContentQuery,
                    )
                }
            }

            is ReadBookIntent.SetSearchResultIndex -> {
                _uiState.update {
                    it.copy(
                        searchResultIndex = intent.index.coerceSearchResultIndex(
                            it.searchResultList.size
                        )
                    )
                }
            }

            is ReadBookIntent.SetShowingSearchResult -> {
                _uiState.update { it.copy(isShowingSearchResult = intent.value) }
            }

            is ReadBookIntent.NavigateSearchResultByOffset -> {
                navigateSearchResultByOffset(intent.offset)
            }

            is ReadBookIntent.NavigateToSearchResult -> {
                ReadBook.saveCurrentBookProgress()
                _uiState.update {
                    it.copy(
                        searchResultIndex = intent.index.coerceSearchResultIndex(
                            it.searchResultList.size
                        )
                    )
                }
                navigateToSearchResult(intent.result)
            }

            is ReadBookIntent.RestoreLastBookProgress -> {
                _uiState.update { it.copy(activeDialog = null) }
                ReadBook.restoreLastBookProgress()
            }

            is ReadBookIntent.KeepCurrentBookProgress -> {
                ReadBook.lastBookProgress = null
                _uiState.update { it.copy(activeDialog = null) }
            }

            is ReadBookIntent.ToggleReadAloud -> {
                if (!ReadBook.isCurrentBookReadAloud) {
                    openReadMenuRoute(ReadBookMenuRoute.ReadAloud)
                }
                _effects.tryEmit(ReadBookEffect.ToggleReadAloud)
            }

            is ReadBookIntent.ToggleAutoPage -> _effects.tryEmit(ReadBookEffect.ToggleAutoPage)
            is ReadBookIntent.OpenAiChat -> {
                ReadBook.book?.let { book ->
                    closeReadMenu()
                    _effects.tryEmit(ReadBookEffect.OpenAiChat(io.novelia.app.domain.model.AiReadingContext(
                        book.bookUrl, book.name, book.author, ReadBook.durChapterIndex, _uiState.value.chapterName,
                    )))
                }
            }
            is ReadBookIntent.StopAutoPage -> _effects.tryEmit(ReadBookEffect.StopAutoPage)
            is ReadBookIntent.RefreshCurrentChapter -> refreshCurrentChapter()
            is ReadBookIntent.RefreshAllChapters -> refreshAllChapters()
            is ReadBookIntent.RefreshContentAfter -> refreshContentAfter()
            is ReadBookIntent.ChangeReplaceRule -> changeReplaceRule(intent.enabled)
            is ReadBookIntent.ToggleTranslation -> toggleTranslation()
            is ReadBookIntent.UpdateNoveliaWebReaderSettings -> updateNoveliaWebReaderSettings(intent.settings)
            is ReadBookIntent.SetDefaultNoveliaLanguage -> setDefaultNoveliaLanguage(intent.language)
            is ReadBookIntent.OpenChapterResult -> openChapter(intent.index, intent.chapterPos)
            is ReadBookIntent.ReplaceRuleResult -> replaceRuleChanged()
            is ReadBookIntent.BookInfoResult -> {
                if (intent.bookDeleted) {
                    _effects.tryEmit(ReadBookEffect.Finish)
                } else {
                    ReadBook.loadOrUpContent()
                }
            }
            is ReadBookIntent.FontFolderSelected -> {
                setFontFolder(intent.uri.toString())
                _uiState.update { it.copy(activeSheet = null) }
                _uiState.update { it.copy(activeSheet = ReadBookSheet.FontSelect) }
            }
            is ReadBookIntent.SureNewProgress -> ReadBook.setProgress(intent.progress)
            is ReadBookIntent.AddBookmark -> handleAddBookmark()
            is ReadBookIntent.ToggleBookmarkAt -> {
                val book = ReadBook.book ?: return
                toggleBookmarkAt(
                    book = book,
                    chapterIndex = intent.chapterIndex,
                    chapterTitle = intent.chapterTitle,
                    chapterPos = intent.chapterPos,
                    startPos = intent.startPos,
                    endPos = intent.endPos,
                    pageText = intent.pageText,
                )
            }
            is ReadBookIntent.SaveBookmark -> saveBookmark(intent.bookmark)
            is ReadBookIntent.DeleteBookmark -> deleteBookmark(intent.bookmark)
            is ReadBookIntent.CancelSelect -> _effects.tryEmit(ReadBookEffect.CancelSelect)
            is ReadBookIntent.UpSystemUiVisibility -> _effects.tryEmit(ReadBookEffect.UpSystemUiVisibility)
            is ReadBookIntent.UpContent -> ReadBook.loadOrUpContent()
            is ReadBookIntent.SetBrightness -> {
                ReadBookConfig.readBrightness = intent.value
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readBrightness = intent.value)) }
                viewModelScope.launch {
                    readSettingsRepository.setReadBrightness(intent.value)
                }
                _effects.tryEmit(ReadBookEffect.SetBrightness(intent.value))
            }

            is ReadBookIntent.ToggleBrightnessAuto -> {
                ReadBookConfig.brightnessAuto = intent.auto
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(brightnessAuto = intent.auto)) }
                viewModelScope.launch {
                    readSettingsRepository.setBrightnessAuto(intent.auto)
                }
                _effects.tryEmit(
                    ReadBookEffect.ToggleBrightnessAuto(
                        intent.auto,
                        _uiState.value.menuConfig.readBrightness
                    )
                )
            }
            is ReadBookIntent.SeekToChapter -> {
                ReadBook.saveCurrentBookProgress()
                openChapter(intent.index)
            }

            is ReadBookIntent.ShowSheet -> {
                if (intent.sheet is ReadBookSheet.Download) {
                    updateCacheDownloadTaskState()
                    _uiState.update { it.copy(cacheRangePreview = null) }
                }
                if (intent.sheet is ReadBookSheet.ThemeManager) {
                    refreshThemes()
                    updateThemeManager { copy(columns = readBookStyleConfigRepository.themeGridColumns) }
                }
                if (intent.sheet is ReadBookSheet.HighlightRuleConfig) {
                    loadHighlightRules()
                    _uiState.update { it.copy(activeSheet = intent.sheet) }
                } else {
                    _uiState.update { it.copy(activeSheet = intent.sheet) }
                }
            }
            is ReadBookIntent.DismissSheet -> _uiState.update {
                if (it.activeSheet is ReadBookSheet.ContentEdit) {
                    it.copy(
                        activeSheet = null,
                        contentEditText = "",
                        contentEditTitle = "",
                        contentEditCursorOffset = 0,
                        contentEditLoading = false,
                        contentEditSaveToSource = false,
                    )
                } else if (it.activeSheet is ReadBookSheet.HighlightRuleConfig) {
                    it.copy(
                        activeSheet = null,
                        highlightRuleConfig = it.highlightRuleConfig.copy(
                            editingRule = null,
                            showNewRule = false,
                            deleteRule = null,
                        ),
                    )
                } else if (it.activeSheet is ReadBookSheet.Download) {
                    it.copy(activeSheet = null, cacheRangePreview = null)
                } else {
                    it.copy(activeSheet = null)
                }
            }
            is ReadBookIntent.SetActiveSheet -> _uiState.update {
                it.copy(activeSheet = intent.sheet)
            }
            is ReadBookIntent.ShowDialog -> _uiState.update { it.copy(activeDialog = intent.dialog) }
            is ReadBookIntent.DismissDialog -> _uiState.update { it.copy(activeDialog = null) }

            is ReadBookIntent.OpenBookInfo -> {
                ReadBook.book?.let { book ->
                    closeReadMenu()
                    _effects.tryEmit(ReadBookEffect.OpenBookInfo(book.name, book.author, book.bookUrl))
                }
            }
            is ReadBookIntent.OpenChapterList -> {
                ReadBook.book?.bookUrl?.let { bookUrl ->
                    closeReadMenu()
                    _effects.tryEmit(ReadBookEffect.OpenChapterList(bookUrl))
                }
            }
            is ReadBookIntent.OpenChapterUrl -> openChapterUrl()
            is ReadBookIntent.ToggleReadUrlInBrowser -> toggleReadUrlInBrowser()
            is ReadBookIntent.OpenContentEdit -> openContentEdit()
            is ReadBookIntent.LoadContentEdit -> loadContentEdit()
            is ReadBookIntent.SaveContentEdit -> saveContentEdit(intent.content, intent.saveToSource)
            is ReadBookIntent.ResetContentEdit -> resetContentEdit()
            is ReadBookIntent.SetContentEditText -> {
                _uiState.update { it.copy(contentEditText = intent.text) }
            }
            is ReadBookIntent.SetContentEditSaveToSource -> {
                _uiState.update { it.copy(contentEditSaveToSource = intent.value) }
            }
            is ReadBookIntent.RefreshImage -> refreshImage(intent.src)
            is ReadBookIntent.SaveImage -> saveImage(intent.src)
            is ReadBookIntent.ReverseContent -> reverseContent()
            is ReadBookIntent.ReverseRemoveSameTitle -> reverseRemoveSameTitle()
            is ReadBookIntent.RetranslateCurrentChapter -> retranslateCurrentChapter()
            // Menu actions
            is ReadBookIntent.MenuUpdateToc -> {
                ReadBook.book?.let { book ->
                    if (book.isEpub) {
                        io.novelia.app.help.book.BookHelp.clearCache(book)
                        io.novelia.app.model.localBook.EpubFile.clear()
                    }
                    if (book.isMobi) {
                        io.novelia.app.model.localBook.MobiFile.clear()
                    }
                    loadChapterList(book)
                }
            }

            is ReadBookIntent.MenuSameTitleRemoved -> {
                val book = ReadBook.book
                if (book == null || ReadBook.composeSameTitleRemoved) {
                    reverseRemoveSameTitle()
                } else {
                    val chapterIndex = ReadBook.composePageState?.chapterIndex
                        ?: ReadBook.durChapterIndex
                    viewModelScope.launch(IO) {
                        val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, chapterIndex)
                        val hasDuplicateTitle = chapter != null &&
                            ContentProcessor.get(book).removeSameTitleCache.contains(
                                chapter.getFileName("nr")
                            )
                        withContext(Main) {
                            if (hasDuplicateTitle) {
                                reverseRemoveSameTitle()
                            } else {
                                context.toastOnUi(R.string.ui_msg_no_duplicate_title_to_remove)
                            }
                        }
                    }
                }
            }

            is ReadBookIntent.MenuImageStyle -> {
                ReadBook.book?.setImageStyle(intent.style)
                if (intent.style == Book.imgStyleSingle) {
                    ReadBook.book?.setPageAnim(0)
                    _effects.tryEmit(ReadBookEffect.MenuImageStyleChanged(intent.style))
                }
                ReadBook.loadContent(false)
            }

            is ReadBookIntent.MenuSettingReplace -> {
                closeReadMenu()
                _effects.tryEmit(ReadBookEffect.MenuSettingReplace)
            }
            is ReadBookIntent.MenuTocRegex -> {
                closeReadMenu()
                _effects.tryEmit(
                    ReadBookEffect.MenuTocRegex(
                        ReadBook.book?.bookUrl ?: "",
                        ReadBook.book?.tocUrl
                    )
                )
            }
            is ReadBookIntent.TocRegexResult -> {
                ReadBook.book?.let {
                    it.tocUrl = intent.tocRegex
                    loadChapterList(it)
                }
            }
            is ReadBookIntent.MenuRefreshDur -> {
                ReadBook.book?.let { book ->
                    if (book.isLocal) {
                        _effects.tryEmit(ReadBookEffect.UpContent(0, true))
                    } else {
                        _effects.tryEmit(ReadBookEffect.UpContent(0, true))
                        refreshContentDur(book)
                    }
                }
            }

            is ReadBookIntent.MenuRefreshAfter -> {
                ReadBook.book?.let { book ->
                    if (book.isLocal) {
                        _effects.tryEmit(ReadBookEffect.UpContent(0, true))
                    } else {
                        ReadBook.clearReaderLayoutState()
                        _effects.tryEmit(ReadBookEffect.UpContent(0, true))
                        refreshContentAfter(book)
                    }
                }
            }

            is ReadBookIntent.MenuRefreshAll -> {
                ReadBook.book?.let { book ->
                    if (book.isLocal) {
                        _effects.tryEmit(ReadBookEffect.UpContent(0, true))
                    } else {
                        ReadBook.clearReaderLayoutState()
                        _effects.tryEmit(ReadBookEffect.UpContent(0, true))
                        refreshContentAll(book)
                    }
                }
            }

            is ReadBookIntent.MenuEnableReplace -> {
                ReadBook.book?.let {
                    it.setUseReplaceRule(!it.getUseReplaceRule())
                    ReadBook.saveRead()
                    replaceRuleChanged()
                }
            }

            is ReadBookIntent.MenuReSegment -> {
                ReadBook.book?.let {
                    if (NoveliaBookMirror.isNoveliaOrigin(it.origin)) return@let
                    it.setReSegment(!it.getReSegment())
                    ReadBook.loadContent(false)
                }
            }

            is ReadBookIntent.MenuDelRubyTag -> {
                ReadBook.book?.let {
                    if (it.getDelTag(Book.rubyTag)) it.removeDelTag(Book.rubyTag)
                    else it.addDelTag(Book.rubyTag)
                    refreshContentAll(it)
                }
            }

            is ReadBookIntent.MenuDelHTag -> {
                ReadBook.book?.let {
                    if (it.getDelTag(Book.hTag)) it.removeDelTag(Book.hTag)
                    else it.addDelTag(Book.hTag)
                    refreshContentAll(it)
                }
            }

            is ReadBookIntent.MenuReverseContent -> {
                ReadBook.book?.let { reverseContent(it) }
            }

            is ReadBookIntent.RemoveFromBookshelf -> removeFromBookshelf()
            is ReadBookIntent.OnConfigUpdated -> {
                _uiState.update { it.copy(styleConfig = buildStyleConfig()) }
                _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(intent.actions))
            }

            is ReadBookIntent.UpdateConfig -> {
                handleConfigUpdate(intent.update)
            }
            is ReadBookIntent.AddHighlightRule -> _uiState.update {
                it.copy(highlightRuleConfig = it.highlightRuleConfig.copy(showNewRule = true))
            }

            is ReadBookIntent.AddHighlightRulePresets -> {
                // 只补缺失 id 的预设，不覆盖用户改过样式的同名规则；默认全关，按需打开
                val existing = _uiState.value.highlightRuleConfig.rules
                val missing = HighlightRulePresets.rules.filter { preset ->
                    existing.none { it.id == preset.id }
                }
                if (missing.isNotEmpty()) {
                    saveHighlightRules(existing + missing)
                }
            }

            is ReadBookIntent.EditHighlightRule -> _uiState.update {
                it.copy(highlightRuleConfig = it.highlightRuleConfig.copy(editingRule = intent.rule))
            }

            is ReadBookIntent.ToggleHighlightRule -> {
                val rules = _uiState.value.highlightRuleConfig.rules.map {
                    if (it.id == intent.rule.id) it.copy(enabled = intent.enabled) else it
                }
                saveHighlightRules(rules)
            }

            is ReadBookIntent.SaveHighlightRule -> {
                val currentRules = _uiState.value.highlightRuleConfig.rules
                val updatedRules = if (currentRules.any { it.id == intent.rule.id }) {
                    currentRules.map { if (it.id == intent.rule.id) intent.rule else it }
                } else {
                    currentRules + intent.rule
                }
                saveHighlightRules(updatedRules)
            }

            is ReadBookIntent.DismissHighlightRuleEdit -> _uiState.update {
                it.copy(
                    highlightRuleConfig = it.highlightRuleConfig.copy(
                        editingRule = null,
                        showNewRule = false,
                    ),
                )
            }

            is ReadBookIntent.RequestDeleteHighlightRule -> _uiState.update {
                it.copy(highlightRuleConfig = it.highlightRuleConfig.copy(deleteRule = intent.rule))
            }

            is ReadBookIntent.ConfirmDeleteHighlightRule -> deletePendingHighlightRule()
            is ReadBookIntent.DismissDeleteHighlightRule -> _uiState.update {
                it.copy(highlightRuleConfig = it.highlightRuleConfig.copy(deleteRule = null))
            }
            is ReadBookIntent.SaveMenuCustomIcon -> saveMenuCustomIcon(intent.id, intent.uri)
            is ReadBookIntent.SaveTitleBarCustomIcon -> saveTitleBarCustomIcon(intent.id, intent.uri)
            is ReadBookIntent.OpenMenuCustomIconPicker -> {
                _effects.tryEmit(ReadBookEffect.OpenMenuCustomIconPicker(intent.id))
            }
            is ReadBookIntent.OpenTitleBarCustomIconPicker -> {
                _effects.tryEmit(ReadBookEffect.OpenTitleBarCustomIconPicker(intent.id))
            }
            is ReadBookIntent.OpenBookmarkBadgeImagePicker -> {
                _effects.tryEmit(ReadBookEffect.OpenBookmarkBadgeImagePicker)
            }
            is ReadBookIntent.SaveBookmarkBadgeImage -> saveBookmarkBadgeImage(intent.uri)
            is ReadBookIntent.ClearBookmarkBadgeImage -> clearBookmarkBadgeImage()
            is ReadBookIntent.SaveMenuButtonConfig -> saveMenuButtonConfig(intent.items)
            is ReadBookIntent.SaveTitleBarButtonConfig -> saveTitleBarButtonConfig(intent.items)
            is ReadBookIntent.SaveTitleBarActionConfig -> saveTitleBarActionConfig(intent.items)
            is ReadBookIntent.SaveMoreActionsConfig -> saveMoreActionsConfig(intent.items)

            is ReadBookIntent.KeepLightChanged -> {
                ReadConfig.keepLight = intent.value
                _readPreferences.update { it.copy(keepLight = intent.value) }
                viewModelScope.launch {
                    readSettingsRepository.setKeepLight(intent.value)
                }
                _effects.tryEmit(ReadBookEffect.UpScreenTimeOut)
            }
            is ReadBookIntent.SetOrientation -> {
                ReadConfig.screenOrientation = intent.value
                viewModelScope.launch {
                    readSettingsRepository.setScreenOrientation(intent.value)
                }
                _effects.tryEmit(ReadBookEffect.SetOrientation)
            }
            is ReadBookIntent.TextSelectAbleChanged -> _effects.tryEmit(
                ReadBookEffect.UpTextSelectAble(
                    intent.enabled
                )
            )

            is ReadBookIntent.MediaButtonPressed -> {
                if (intent.play) {
                    _effects.tryEmit(ReadBookEffect.ToggleReadAloud)
                } else {
                    ReadBook.readAloud(!BaseReadAloudService.pause)
                }
            }

            ReadBookIntent.OpenReadAloudPlayer -> {
                _uiState.update { it.copy(activeSheet = null) }
                _effects.tryEmit(ReadBookEffect.OpenReadAloudPlayer)
            }
            is ReadBookIntent.ReadAloudAction -> {
                openReadMenuRoute(ReadBookMenuRoute.ReadAloud)
            }
            is ReadBookIntent.ConfirmAddCurrentBookToBookshelf -> addCurrentBookToBookshelfAndFinish()
            is ReadBookIntent.SelectFavoredFolder -> addCurrentBookToFavoredFolder(intent.favoredId)
            is ReadBookIntent.CreateFavoredFolder -> createFavoredFolder(intent.title, intent.onCreated)
            is ReadBookIntent.ExitWithoutAddingCurrentBookToBookshelf -> removeCurrentNotShelfBookAndFinish()
            is ReadBookIntent.ConfirmOpenNextWenkuVolume -> openNextWenkuVolume()

            is ReadBookIntent.ShowReadAloudConfig -> {
                _uiState.update {
                    it.copy(
                        speakEngineName = computeSpeakEngineName(),
                        readAloudDetachReminder = ReadConfig.readAloudDetachReminderEnabled,
                        ttsReadLanguage = TtsReadLanguage.fromWire(ReadConfig.ttsReadLanguage),
                        ttsBookLanguageLabel = ReadAloudLanguagePolicy.modeLabel(
                            ReadAloudLanguagePolicy.bookLanguageMode(ReadBook.book)
                        ),
                        ttsEngineSlotLabel = computeEngineSlotLabel(),
                        activeSheet = ReadBookSheet.ReadAloudConfig,
                    )
                }
                loadTtsEngineItems()
            }

            is ReadBookIntent.SelectSpeakEngine -> {
                showSpeakEngineConfig()
            }

            is ReadBookIntent.OpenPreDownloadNumPicker -> {
                _uiState.update {
                    it.copy(
                        preDownloadNum = ReadConfig.preDownloadNum,
                        activeSheet = ReadBookSheet.PreDownloadConfig,
                    )
                }
            }

            is ReadBookIntent.OpenCacheCleanTimePicker -> {
                _uiState.update {
                    it.copy(
                        audioCacheCleanTime = ReadConfig.audioCacheCleanTimeOrgin,
                        activeSheet = ReadBookSheet.AudioCacheCleanConfig,
                    )
                }
            }

            is ReadBookIntent.ApplySpeakEngine -> {
                applySpeakEngine(intent.value, perBook = false)
            }

            is ReadBookIntent.SetTtsReadLanguage -> setTtsReadLanguage(intent.language)

            is ReadBookIntent.ApplyPreDownloadNum -> {
                ReadConfig.preDownloadNum = intent.value
                _uiState.update {
                    it.copy(
                        preDownloadNum = intent.value,
                        activeSheet = ReadBookSheet.ReadAloudConfig,
                    )
                }
            }

            is ReadBookIntent.ApplyAudioCacheCleanTime -> {
                ReadConfig.audioCacheCleanTimeOrgin = intent.value
                _uiState.update {
                    it.copy(
                        audioCacheCleanTime = intent.value,
                        activeSheet = ReadBookSheet.ReadAloudConfig,
                    )
                }
            }

            is ReadBookIntent.EditHttpTts -> {
                if (intent.engineId == null) {
                    _uiState.update {
                        it.copy(
                            editingHttpTts = HttpTTS(),
                            activeSheet = ReadBookSheet.HttpTtsEdit(),
                        )
                    }
                } else {
                    execute {
                        appDb.httpTTSDao.get(intent.engineId)
                    }.onSuccess { tts ->
                        _uiState.update {
                            it.copy(
                                editingHttpTts = tts,
                                activeSheet = ReadBookSheet.HttpTtsEdit(intent.engineId),
                            )
                        }
                    }
                }
            }

            is ReadBookIntent.DeleteHttpTts -> {
                execute {
                    appDb.httpTTSDao.get(intent.engineId)?.let { tts ->
                        appDb.httpTTSDao.delete(tts)
                    }
                }.onSuccess {
                    loadTtsEngineItems()
                    val effectiveBefore = ReadAloud.ttsEngine
                    ReadAloud.clearEngineRefs(intent.engineId.toString())
                    if (ReadAloud.ttsEngine != effectiveBefore) {
                        ReadAloud.upReadAloudClass()
                    }
                }
            }

            is ReadBookIntent.SaveHttpTts -> {
                execute {
                    appDb.httpTTSDao.insert(intent.httpTTS)
                }.onSuccess {
                    loadTtsEngineItems()
                    _uiState.update {
                        it.copy(
                            editingHttpTts = null,
                            activeSheet = ReadBookSheet.SpeakEngineConfig,
                        )
                    }
                }
            }

            is ReadBookIntent.ApplySpeakEnginePerBook -> {
                applySpeakEngine(intent.value, perBook = true)
            }

            is ReadBookIntent.OpenHttpTtsLogin -> {
                _effects.tryEmit(ReadBookEffect.OpenHttpTtsLogin(intent.engineId))
            }

            is ReadBookIntent.ImportHttpTtsJson -> {
                importHttpTtsSource(intent.json)
            }

            is ReadBookIntent.ImportHttpTtsSource -> {
                importHttpTtsSource(intent.text)
            }

            is ReadBookIntent.ExportAllHttpTts -> {
                _effects.tryEmit(ReadBookEffect.OpenHttpTtsExportPicker)
            }

            is ReadBookIntent.ExportAllHttpTtsAsUrl -> {
                execute {
                    val json = exportHttpTtsJson()
                    uploadRepository.upload(
                        fileName = "httpTTS.json",
                        file = json,
                        contentType = "application/json"
                    )
                }.onSuccess { url ->
                    context.sendToClip(url)
                    _effects.tryEmit(ReadBookEffect.ShowToast(context.getString(R.string.copy_url)))
                }
            }

            is ReadBookIntent.ExportHttpTtsToFile -> {
                execute {
                    val json = exportHttpTtsJson()
                    context.contentResolver.openOutputStream(intent.uri)?.use { os ->
                        os.write(json.toByteArray())
                    }
                }.onSuccess {
                    _effects.tryEmit(ReadBookEffect.ShowToast(context.getString(R.string.export_success)))
                }
            }

            is ReadBookIntent.ImportHttpTtsFile -> {
                _effects.tryEmit(ReadBookEffect.OpenHttpTtsImportPicker)
            }

            is ReadBookIntent.ImportHttpTtsFileSelected -> {
                execute<String?> {
                    val text = context.contentResolver.openInputStream(intent.uri)
                        ?.use { it.reader().readText() }
                    text
                }.onSuccess { text ->
                    if (!text.isNullOrBlank()) importHttpTtsSource(text)
                }
            }

            ReadBookIntent.CancelHttpTtsImport -> cancelHttpTtsImport()

            is ReadBookIntent.ToggleHttpTtsImportSelection -> {
                toggleHttpTtsImportSelection(intent.index)
            }

            is ReadBookIntent.ToggleHttpTtsImportAll -> {
                toggleHttpTtsImportAll(intent.isSelected)
            }

            is ReadBookIntent.UpdateHttpTtsImportItem -> {
                updateHttpTtsImportItem(intent.index, intent.httpTTS)
            }

            ReadBookIntent.SaveImportedHttpTts -> saveImportedHttpTts()

            is ReadBookIntent.SetReadAloudIgnoreAudioFocus -> {
                viewModelScope.launch { readAloudSettingsRepository.setIgnoreAudioFocus(intent.value) }
            }
            is ReadBookIntent.SetReadAloudDetachReminder -> {
                viewModelScope.launch {
                    readAloudSettingsRepository.setReadAloudDetachReminderEnabled(intent.value)
                }
                _uiState.update { it.copy(readAloudDetachReminder = intent.value) }
            }
            is ReadBookIntent.SetReadAloudPauseOnPhoneCall -> {
                viewModelScope.launch { readAloudSettingsRepository.setPauseReadAloudWhilePhoneCalls(intent.value) }
            }
            is ReadBookIntent.SetReadAloudWakeLock -> {
                viewModelScope.launch { readAloudSettingsRepository.setReadAloudWakeLock(intent.value) }
            }
            is ReadBookIntent.SetReadAloudMediaButtonPerNext -> {
                viewModelScope.launch { readAloudSettingsRepository.setMediaButtonPerNext(intent.value) }
            }
            is ReadBookIntent.SetReadAloudByPage -> {
                viewModelScope.launch { readAloudSettingsRepository.setReadAloudByPage(intent.value) }
                if (intent.value) postEvent(EventBus.MEDIA_BUTTON, false)
            }
            is ReadBookIntent.SetReadAloudSystemMediaCompat -> {
                viewModelScope.launch { readAloudSettingsRepository.setSystemMediaControlCompatibilityChange(intent.value) }
            }
            is ReadBookIntent.SetReadAloudStreamAudio -> {
                viewModelScope.launch { readAloudSettingsRepository.setStreamReadAloudAudio(intent.value) }
                if (intent.value) postEvent(EventBus.MEDIA_BUTTON, false)
            }
            is ReadBookIntent.SetReadAloudLoudnessBalance -> {
                viewModelScope.launch {
                    readAloudSettingsRepository.setReadAloudLoudnessBalance(intent.value)
                }
                _uiState.update { it.copy(readAloudLoudnessBalance = intent.value) }
            }
            is ReadBookIntent.ReadAloudPrevParagraph -> ReadAloud.prevParagraph(context)
            is ReadBookIntent.ReadAloudTogglePause -> _effects.tryEmit(ReadBookEffect.ToggleReadAloud)
            is ReadBookIntent.ReadAloudStop -> {
                ReadAloud.stop(context)
                _uiState.update { it.copy(isReadAloudRunning = false, isReadAloudPaused = false) }
            }
            is ReadBookIntent.ReadAloudNextParagraph -> ReadAloud.nextParagraph(context)
            is ReadBookIntent.ReadAloudPrevChapter -> ReadAloud.selectChapter(context, ReadAloud.bookSession.chapterIndex - 1)
            is ReadBookIntent.ReadAloudNextChapter -> ReadAloud.selectChapter(context, ReadAloud.bookSession.chapterIndex + 1)
            is ReadBookIntent.SetReadAloudTtsTimer -> setReadAloudTtsTimer(intent.value)
            is ReadBookIntent.SaveReadAloudTtsTimer -> {
                viewModelScope.launch { readAloudSettingsRepository.saveTtsTimer(intent.value) }
                _effects.tryEmit(ReadBookEffect.ShowToast(context.getString(R.string.save_success)))
            }
            is ReadBookIntent.SetReadAloudTtsFollowSys -> {
                viewModelScope.launch { readAloudSettingsRepository.setTtsFollowSys(intent.value) }
                _uiState.update { it.copy(readAloudTtsFollowSys = intent.value) }
            }
            is ReadBookIntent.SetReadAloudTtsSpeechRate -> setReadAloudTtsSpeechRate(intent.value)
            is ReadBookIntent.OpenSystemTtsSettings -> {
                _effects.tryEmit(ReadBookEffect.OpenSystemTtsSettings)
            }
            is ReadBookIntent.OpenTtsCache -> {
                _effects.tryEmit(ReadBookEffect.OpenTtsCacheScreen)
            }
            is ReadBookIntent.ClearTtsCache -> {
                io.novelia.app.utils.TTSCacheUtils.clearTtsCache()
                _effects.tryEmit(ReadBookEffect.TtsCacheCleared(context.getString(R.string.clear_cache_success)))
            }

            is ReadBookIntent.SelectFont -> selectFont(intent.path)
            is ReadBookIntent.SelectTitleFont -> selectTitleFont(intent.path)
            is ReadBookIntent.SelectSecondaryFont -> selectSecondaryFont(intent.path)
            is ReadBookIntent.SelectTitleSystemTypeface -> {
                ReadConfig.systemTypefaces = intent.index
                ReadBookConfig.titleFont = ""
                _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                    setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent)
                ))
            }
            is ReadBookIntent.SelectSystemTypeface -> {
                ReadConfig.systemTypefaces = intent.index
                ReadBookConfig.textFont = ""
                _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                    setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent)
                ))
            }

            is ReadBookIntent.SelectSecondarySystemTypeface -> {
                // 辅字系统字体独立于主字（此前副字体面板的系统字体项传空路径，
                // 实际是「清空辅字字体回落主字」的空操作，选了没变化）
                ReadConfig.systemTypefacesSecondary = intent.index
                ReadBookConfig.secondaryFont = ""
                _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                    setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.ReloadContent)
                ))
            }

            is ReadBookIntent.ColorSelected -> colorSelected(intent.dialogId, intent.color)
            is ReadBookIntent.ShowPageAnimConfig -> {
                _uiState.update { it.copy(activeSheet = ReadBookSheet.PageAnim) }
            }

            is ReadBookIntent.OpenReplaceEditor -> _effects.tryEmit(
                ReadBookEffect.OpenReplaceEditor(
                    intent.id,
                    intent.pattern
                )
            )

            is ReadBookIntent.ReplaceRuleChanged -> replaceRuleChanged()
            is ReadBookIntent.OpenFontFolderPicker -> _effects.tryEmit(ReadBookEffect.OpenFontFolderPicker)
            is ReadBookIntent.OpenReadStyleImagePicker -> {
                _effects.tryEmit(ReadBookEffect.OpenReadStyleImagePicker)
            }
            is ReadBookIntent.OpenReadStyleImagePickerForMode -> {
                _effects.tryEmit(ReadBookEffect.OpenReadStyleImagePickerForMode(intent.isNight))
            }
            is ReadBookIntent.OpenReadStyleImport -> {
                pendingThemeImportAsNew = null
                _effects.tryEmit(ReadBookEffect.OpenReadStyleImport)
            }
            is ReadBookIntent.OpenReadStyleExport -> {
                pendingThemeExportIds = null
                _effects.tryEmit(ReadBookEffect.OpenReadStyleExport)
            }
            is ReadBookIntent.OpenThemeImport -> {
                pendingThemeImportAsNew = intent.asNew
                _effects.tryEmit(ReadBookEffect.OpenReadStyleImport)
            }
            is ReadBookIntent.ExportThemes -> {
                val ids = _uiState.value.themeManager.selectedIds.toSet()
                if (ids.isNotEmpty()) {
                    if (intent.share) shareThemes(ids) else {
                        pendingThemeExportIds = ids
                        _effects.tryEmit(ReadBookEffect.OpenReadStyleExport)
                    }
                }
            }
            is ReadBookIntent.ThemeQuery -> updateThemeManager { copy(query = intent.value) }
            is ReadBookIntent.ThemeManage -> updateThemeManager {
                copy(managing = intent.enabled, query = "", selectedIds = emptySet<String>().toImmutableSet())
            }
            is ReadBookIntent.ThemeFlowLayout -> updateThemeManager { copy(flowLayout = intent.enabled) }
            is ReadBookIntent.ThemeColumns -> {
                readBookStyleConfigRepository.themeGridColumns = intent.value
                updateThemeManager { copy(columns = readBookStyleConfigRepository.themeGridColumns) }
            }
            is ReadBookIntent.ToggleTheme -> {
                if (_uiState.value.styleConfig.themeItems.any { it.id == intent.id && !it.preset }) {
                    updateThemeManager {
                        copy(selectedIds = (if (intent.id in selectedIds) selectedIds - intent.id
                            else selectedIds + intent.id).toImmutableSet())
                    }
                }
            }
            is ReadBookIntent.SelectAllThemes -> updateThemeManager {
                val custom = _uiState.value.styleConfig.themeItems.filterNot { it.preset }.map { it.id }.toSet()
                copy(selectedIds = (if (selectedIds.containsAll(custom)) emptySet() else custom).toImmutableSet())
            }
            is ReadBookIntent.InvertThemeSelection -> updateThemeManager {
                copy(selectedIds = _uiState.value.styleConfig.themeItems.filter {
                    !it.preset && it.id !in selectedIds
                }.map { it.id }.toImmutableSet())
            }
            is ReadBookIntent.MoveTheme -> {
                readBookStyleConfigRepository.moveStyle(intent.fromId, intent.toId)
                refreshThemes()
            }
            is ReadBookIntent.MoveThemesToEdge -> {
                readBookStyleConfigRepository.moveStylesToEdge(_uiState.value.themeManager.selectedIds, intent.toTop)
                refreshThemes()
            }
            is ReadBookIntent.RequestDeleteThemes -> updateThemeManager { copy(deleteIds = selectedIds) }
            is ReadBookIntent.CancelDeleteThemes -> updateThemeManager { copy(deleteIds = emptySet<String>().toImmutableSet()) }
            is ReadBookIntent.ConfirmDeleteThemes -> {
                readBookStyleConfigRepository.deleteStyles(_uiState.value.themeManager.deleteIds)
                refreshThemes(reload = true)
                updateThemeManager { copy(deleteIds = emptySet<String>().toImmutableSet()) }
            }
            is ReadBookIntent.ReadStyleImageSelected -> {
                applyReadStyleBackgroundImage(intent.uri)
            }
            is ReadBookIntent.ReadStyleImageSelectedForMode -> {
                applyReadStyleBackgroundImageForMode(intent.uri, intent.isNight)
            }
            is ReadBookIntent.ReadStyleConfigImportSelected -> {
                importReadStyleConfig(intent.uri)
            }
            is ReadBookIntent.ReadStyleConfigExportSelected -> {
                exportReadStyleConfig(intent.uri)
            }
            is ReadBookIntent.SaveReadStyleConfig -> {
                readBookStyleConfigRepository.save()
            }
            is ReadBookIntent.AddReadStyleConfig -> {
                val newIndex = readBookStyleConfigRepository.addStyle()
                handleConfigUpdate(ConfigUpdate.StyleSelect(newIndex))
                updateThemeManager { copy(query = "") }
            }
            is ReadBookIntent.DeleteCurrentReadStyleConfig -> {
                if (readBookStyleConfigRepository.deleteCurrentStyle()) {
                    _uiState.update {
                        it.copy(
                            styleConfig = buildStyleConfig(),
                            activeSheet = null,
                        )
                    }
                    _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                        setOf(
                            ConfigUpdateAction.UpdateBackground,
                            ConfigUpdateAction.UpdateStyle,
                            ConfigUpdateAction.ReloadContent,
                            ConfigUpdateAction.UpdatePageAnim
                        )
                    ))
                }
            }
            is ReadBookIntent.ApplyPresetTheme -> {
                val presets = DefaultData.readConfigs
                val preset = presets.getOrNull(intent.presetIndex) ?: return@onIntent
                ReadBookConfig.durConfig =
                    GSON.fromJsonObject<ReadBookConfig.Config>(GSON.toJson(preset)).getOrNull()
                        ?: return@onIntent
                readBookStyleConfigRepository.save()
                _uiState.update { it.copy(styleConfig = buildStyleConfig()) }
                _effects.tryEmit(
                    ReadBookEffect.UpdateReadViewConfig(
                        setOf(
                            ConfigUpdateAction.UpdateBackground,
                            ConfigUpdateAction.UpdateBackgroundAlpha,
                            ConfigUpdateAction.UpdateStyle,
                            ConfigUpdateAction.UpdateSystemUi,
                            ConfigUpdateAction.ReloadContent,
                            ConfigUpdateAction.UpdatePageAnim
                        )
                    )
                )
            }
            is ReadBookIntent.OpenBgTextConfig -> {
                ReadBookConfig.styleSelect = intent.index
                viewModelScope.launch {
                    readSettingsRepository.setStyleSelect(ReadBookConfig.isComic, intent.index)
                }
                _uiState.update { it.copy(activeSheet = ReadBookSheet.BgTextConfig) }
            }

            is ReadBookIntent.ToggleDayNight -> toggleDayNight()
            is ReadBookIntent.ToggleContentSelectSpeakMod -> {
                if (ReadConfig.contentSelectSpeakMod == 0) {
                    ReadConfig.contentSelectSpeakMod = 1
                    _effects.tryEmit(ReadBookEffect.ShowToast(context.getString(R.string.ui_msg_tts_continuous_from_selection)))
                } else {
                    ReadConfig.contentSelectSpeakMod = 0
                    _effects.tryEmit(ReadBookEffect.ShowToast(context.getString(R.string.ui_msg_tts_read_selection)))
                }
            }
            // Text action menu
            is ReadBookIntent.TextActionAloud -> {
                when (ReadConfig.contentSelectSpeakMod) {
                    1 -> if (intent.chapterPos != null) {
                        // Compose 选区起点即本章起播游标（清偿降级「从选处连续朗读」）
                        ReadBook.durChapterPos = intent.chapterPos
                        ReadBook.readAloud(true, startPos = intent.chapterPos)
                    } else {
                        _effects.tryEmit(ReadBookEffect.TextActionSpeak(intent.text))
                    }
                    else -> _effects.tryEmit(ReadBookEffect.TextActionSpeak(intent.text))
                }
            }

            is ReadBookIntent.TextActionBookmark -> {
                _uiState.update {
                    it.copy(
                        menuState = ReadBookMenuState(),
                        activeSheet = ReadBookSheet.Bookmark(intent.bookmark),
                    )
                }
            }

            is ReadBookIntent.TextActionReplace -> {
                _effects.tryEmit(
                    ReadBookEffect.TextActionReplace(
                        text = intent.text,
                        bookName = ReadBook.book?.name,
                    )
                )
            }

            is ReadBookIntent.TextActionSearchContent -> {
                _uiState.update { it.copy(searchContentQuery = intent.text) }
                ReadBook.book?.bookUrl?.let { bookUrl ->
                    _effects.tryEmit(ReadBookEffect.OpenSearchActivity(intent.text, bookUrl))
                }
            }

            is ReadBookIntent.TextActionDict -> {
                _uiState.update { it.copy(activeSheet = ReadBookSheet.Dict(intent.text)) }
            }

            is ReadBookIntent.TextActionExternalDict -> {
                _uiState.update {
                    it.copy(
                        activeSheet = ReadBookSheet.ExternalDict(
                            word = intent.text,
                            gravity = intent.gravity,
                            height = intent.height,
                            width = intent.width,
                        )
                    )
                }
            }

            is ReadBookIntent.LoadExternalDictApps -> viewModelScope.launch {
                loadExternalDictApps()
            }

            is ReadBookIntent.RequestExternalDict -> viewModelScope.launch {
                val apps = loadExternalDictApps()
                // 仅「自动」时取第一个可用应用；指定了具体组件但已失效时回退到列表
                val target = if (ReadConfig.externalDictDirectLaunch) {
                    val defaultApp = ReadConfig.externalDictApp
                    if (defaultApp.isBlank()) {
                        apps.firstOrNull()
                    } else {
                        apps.firstOrNull { it.componentKey == defaultApp }
                    }
                } else {
                    null
                }
                if (target != null) {
                    _effects.emit(
                        ReadBookEffect.LaunchExternalDict(
                            app = target,
                            text = intent.text,
                            geometry = externalDictGeometry(intent.gravity, intent.height, intent.width),
                        )
                    )
                } else {
                    _uiState.update {
                        it.copy(
                            activeSheet = ReadBookSheet.ExternalDict(
                                word = intent.text,
                                gravity = intent.gravity,
                                height = intent.height,
                                width = intent.width,
                            )
                        )
                    }
                }
            }

            is ReadBookIntent.SelectExternalDictApp -> viewModelScope.launch {
                _effects.emit(
                    ReadBookEffect.LaunchExternalDict(
                        app = intent.app,
                        text = intent.text,
                        geometry = externalDictGeometry(intent.gravity, intent.height, intent.width),
                    )
                )
            }

            is ReadBookIntent.ApplySimulatedReading -> {
                ReadBook.clearReaderLayoutState()
                execute {
                    ReadBook.book?.let { initBook(it) }
                }
            }

            is ReadBookIntent.PageAnimChanged -> {
                _effects.tryEmit(ReadBookEffect.PageAnimChanged)
            }

            is ReadBookIntent.PreviewCacheRange -> {
                previewCacheRange(intent.start, intent.end)
            }

            is ReadBookIntent.DownloadChapters -> cacheChapters(intent.start, intent.end)

            is ReadBookIntent.SaveChapterContent -> {
                ReadBook.book?.let {
                    saveContent(it, intent.content, intent.chapterIndex)
                }
            }

            is ReadBookIntent.OnResume -> handleOnResume()
            is ReadBookIntent.OnPause -> handleOnPause()
            is ReadBookIntent.OnDispose -> handleOnDispose()
            is ReadBookIntent.CloseReadBook -> closeReadBook(intent.keepReadAloud)
            is ReadBookIntent.OpenBooksDirPicker -> requestBooksDirPicker(reloadChapterList = false)
            is ReadBookIntent.BooksDirSelected -> onBooksDirSelected(intent.uri)
        }
    }

    // --- Lifecycle handlers (migrated from ReadBookController) ---

    private fun handleOnResume() {
        if (routeBookUrl != ReadBook.book?.bookUrl) return
        ReadAloud.bookSession.upReadTime()
        ReadBook.isUiActive = true
        if (ReadBook.isCurrentBookReadAloud) ReadAloud.bookSession.finishReadTime()
        // Read time tracking
        ReadBook.readStartTime = System.currentTimeMillis()
        ReadBook.initReadTime()
        ReadBook.startAutoSaveSession()
        val currentBook = ReadBook.book
        val finalFollowingPosition = currentBook?.let { book ->
            ReadAloud.bookSession.latestFollowingPosition(book.bookUrl, book.durChapterTime)
        }
        if (finalFollowingPosition != null) {
            val (chapter, position) = finalFollowingPosition
            ReadBook.composeReadAloudPosition = chapter to position
            BaseReadAloudService.withSpeechNavigation {
                if (ReadBook.durChapterIndex != chapter) {
                    ReadBook.openChapter(chapter, position)
                } else ReadBook.durChapterPos = position
            }
        }

        // View-layer operations via effects
        _effects.tryEmit(ReadBookEffect.UpSystemUiVisibility)
        _effects.tryEmit(ReadBookEffect.UpTime)
        _effects.tryEmit(ReadBookEffect.UpScreenTimeOut)
        // 时间/电量广播注册已移至 Controller.onResume 直连
    }

    private var justInitData = false

    private fun handleOnPause() {
        backupJob?.cancel()
        if (routeBookUrl != ReadBook.book?.bookUrl) return
        _effects.tryEmit(ReadBookEffect.StopAutoPage)

        // Read time tracking
        ReadBook.saveRead()
        ReadBook.stopAutoSaveSession()
        ReadBook.upReadTime()
        ReadBook.commitReadSession()
        ReadBook.isUiActive = false
        if (ReadBook.isCurrentBookReadAloud && !BaseReadAloudService.pause) ReadAloud.bookSession.upReadTime()
        ReadBook.cancelPreDownloadTask()

        // View-layer
        _effects.tryEmit(ReadBookEffect.UpSystemUiVisibility)

        // 广播注销已移至 Controller.onPause 直连

        if (!BuildConfig.DEBUG) {
            ReadBook.uploadProgress()
            _effects.tryEmit(ReadBookEffect.BackupNow)
        }
        justInitData = false
    }

    private fun handleOnDispose() {
        backupJob?.cancel()
        if (routeBookUrl == ReadBook.book?.bookUrl) ReadBook.cancelPreDownloadTask()
    }

    private fun showSpeakEngineConfig() {
        loadTtsEngineItems {
            _uiState.update { it.copy(activeSheet = ReadBookSheet.SpeakEngineConfig) }
        }
    }

    private fun loadTtsEngineItems(onSuccess: (() -> Unit)? = null) {
        execute {
            buildList {
                add(ReadBookTtsEngineItem(context.getString(R.string.system_tts), null))
                sysEngines.forEach { engine ->
                    add(
                        ReadBookTtsEngineItem(
                            title = engine.label,
                            value = GSON.toJson(SelectItem(engine.label, engine.name)),
                        )
                    )
                }
                appDb.httpTTSDao.all.forEach { httpTts ->
                    add(
                        ReadBookTtsEngineItem(
                            title = httpTts.name,
                            value = httpTts.id.toString(),
                            loginUrl = httpTts.loginUrl,
                        )
                    )
                }
            }
        }.onSuccess { items ->
            _uiState.update {
                it.copy(
                    ttsEngineItems = items.toImmutableList(),
                    selectedTtsEngine = ReadAloud.effectiveEngine(ReadAloud.targetLang(ReadBook.book), ReadBook.book),
                )
            }
            onSuccess?.invoke()
        }
    }

    private fun importHttpTtsSource(text: String) {
        _uiState.update {
            it.copy(httpTtsImportState = BaseImportUiState.Loading)
        }
        execute {
            val list = importHttpTtsSourceAwait(text.trim())
            val items = list.map { httpTTS ->
                val old = appDb.httpTTSDao.get(httpTTS.id)
                val status = when {
                    old == null -> ImportStatus.New
                    httpTTS.lastUpdateTime > old.lastUpdateTime -> ImportStatus.Update
                    else -> ImportStatus.Existing
                }
                ImportItemWrapper(
                    data = httpTTS,
                    oldData = old,
                    status = status,
                    isSelected = status != ImportStatus.Existing,
                )
            }
            if (items.isEmpty()) {
                throw NoStackTraceException(context.getString(R.string.wrong_format))
            }
            BaseImportUiState.Success(
                source = text,
                items = items,
            )
        }.onSuccess { importState ->
            _uiState.update {
                it.copy(httpTtsImportState = importState)
            }
        }.onError {
            AppLog.put("导入朗读引擎失败\n${it.localizedMessage}", it, true)
            _uiState.update { state ->
                state.copy(
                    httpTtsImportState = BaseImportUiState.Error(
                        it.localizedMessage ?: context.getString(R.string.wrong_format)
                    )
                )
            }
        }
    }

    private suspend fun importHttpTtsSourceAwait(text: String): List<HttpTTS> {
        return when {
            text.isHttpTtsImportUri() -> {
                val src = Uri.parse(text).getQueryParameter("src")
                    ?: throw NoStackTraceException(context.getString(R.string.wrong_format))
                importHttpTtsSourceAwait(src)
            }
            text.isJsonObject() -> listOf(HttpTTS.fromJson(text).getOrThrow())
            text.isJsonArray() -> HttpTTS.fromJsonArray(text).getOrThrow()
            text.isDataUrl() -> {
                val data = AppPattern.dataUriRegex.find(text)?.groupValues?.getOrNull(1)
                    ?: throw NoStackTraceException(context.getString(R.string.wrong_format))
                val body = Base64.decode(data, Base64.DEFAULT).toString(Charsets.UTF_8)
                importHttpTtsSourceAwait(body)
            }
            text.isAbsUrl() -> {
                val body = okHttpClient.newCallResponseBody {
                    if (text.endsWith("#requestWithoutUA")) {
                        url(text.substringBeforeLast("#requestWithoutUA"))
                        header(AppConst.UA_NAME, "null")
                    } else {
                        url(text)
                    }
                }.decompressed().text()
                importHttpTtsSourceAwait(body)
            }
            else -> throw NoStackTraceException(context.getString(R.string.wrong_format))
        }
    }

    private fun cancelHttpTtsImport() {
        _uiState.update {
            it.copy(
                httpTtsImportState = BaseImportUiState.Idle,
                activeSheet = ReadBookSheet.SpeakEngineConfig,
            )
        }
    }

    private fun toggleHttpTtsImportSelection(index: Int) {
        val importState = _uiState.value.httpTtsImportState
            as? BaseImportUiState.Success<HttpTTS> ?: return
        if (index !in importState.items.indices) return
        val items = importState.items.toMutableList()
        val item = items[index]
        items[index] = item.copy(isSelected = !item.isSelected)
        _uiState.update {
            it.copy(httpTtsImportState = importState.copy(items = items))
        }
    }

    private fun toggleHttpTtsImportAll(isSelected: Boolean) {
        val importState = _uiState.value.httpTtsImportState
            as? BaseImportUiState.Success<HttpTTS> ?: return
        _uiState.update {
            it.copy(
                httpTtsImportState = importState.copy(
                    items = importState.items.map { item ->
                        item.copy(isSelected = isSelected)
                    }
                )
            )
        }
    }

    private fun updateHttpTtsImportItem(index: Int, httpTTS: HttpTTS) {
        val importState = _uiState.value.httpTtsImportState
            as? BaseImportUiState.Success<HttpTTS> ?: return
        if (index !in importState.items.indices) return
        val items = importState.items.toMutableList()
        items[index] = items[index].copy(data = httpTTS)
        _uiState.update {
            it.copy(
                httpTtsImportState = importState.copy(
                    items = items,
                    version = importState.version + 1,
                )
            )
        }
    }

    private fun saveImportedHttpTts() {
        val importState = _uiState.value.httpTtsImportState
            as? BaseImportUiState.Success<HttpTTS> ?: return
        val selected = importState.items
            .filter { it.isSelected }
            .map { it.data }
        if (selected.isEmpty()) return
        execute {
            appDb.httpTTSDao.insert(*selected.toTypedArray())
        }.onSuccess {
            loadTtsEngineItems()
            _uiState.update {
                it.copy(
                    httpTtsImportState = BaseImportUiState.Idle,
                    activeSheet = ReadBookSheet.SpeakEngineConfig,
                )
            }
            _effects.tryEmit(ReadBookEffect.ShowToast(context.getString(R.string.success)))
        }.onError {
            AppLog.put("保存朗读引擎失败\n${it.localizedMessage}", it, true)
            _uiState.update { state ->
                state.copy(
                    httpTtsImportState = BaseImportUiState.Error(
                        it.localizedMessage ?: context.getString(R.string.wrong_format)
                    )
                )
            }
        }
    }

    private fun exportHttpTtsJson(): String {
        return GSON.toJson(appDb.httpTTSDao.all)
    }

    /**
     * 应用朗读引擎到当前语言槽（引擎面板感知朗读语言：跟随主字段/中文→中文槽，
     * 日文→日文槽）。全局应用清当前槽的书级覆盖，仅此书则写书级覆盖。
     */
    private fun applySpeakEngine(value: String?, perBook: Boolean) {
        val slot = ReadAloud.targetLang(ReadBook.book) ?: TtsLang.Zh
        if (perBook) {
            ReadAloud.setBookEngine(slot, value)
        } else {
            ReadAloud.setBookEngine(slot, null)
            ReadAloud.setGlobalEngine(slot, value)
        }
        if (!BaseReadAloudService.isRun || ReadBook.isCurrentBookReadAloud || !perBook) ReadAloud.upReadAloudClass()
        _uiState.update {
            it.copy(
                selectedTtsEngine = ReadAloud.effectiveEngine(ReadAloud.targetLang(ReadBook.book), ReadBook.book),
                speakEngineName = computeSpeakEngineName(),
                activeSheet = ReadBookSheet.ReadAloudConfig,
            )
        }
    }

    /**
     * 切换朗读语言：写偏好 → 服务运行中原地重建队列续读；语言槽对应服务类型变化
     * （系统 TTS ↔ 在线朗读）则停旧起新；未运行仅刷新服务类解析。显式切到未配置
     * 专属引擎的语言时提示沿用当前引擎。
     */
    private fun setTtsReadLanguage(language: TtsReadLanguage) {
        ReadConfig.ttsReadLanguage = language.wire
        val wasRunning = BaseReadAloudService.isRun
        val newClass = ReadAloud.resolveReadAloudClass()
        if (wasRunning && newClass == ReadAloud.currentClass) {
            // 同类服务：原地重建本章队列，按当前朗读位置续读
            runCatching {
                context.startService(
                    Intent(context, ReadAloud.currentClass).apply {
                        action = IntentAction.upTtsReadLanguage
                        putExtra("sessionGeneration", ReadAloud.bookSession.state.value.generation)
                    }
                )
            }.onFailure {
                AppLog.put("切换朗读语言失败", it)
            }
        } else {
            ReadAloud.upReadAloudClass()
        }
        if (language != TtsReadLanguage.Follow) {
            val target = if (language == TtsReadLanguage.Zh) TtsLang.Zh else TtsLang.Jp
            if (!ReadAloud.hasDedicatedEngine(target)) {
                context.toastOnUi(
                    context.getString(R.string.tts_engine_slot_unfilled, target.label())
                )
            }
        }
        _uiState.update {
            it.copy(
                ttsReadLanguage = language,
                speakEngineName = computeSpeakEngineName(),
                selectedTtsEngine = ReadAloud.effectiveEngine(ReadAloud.targetLang(ReadBook.book), ReadBook.book),
                ttsEngineSlotLabel = computeEngineSlotLabel(),
            )
        }
    }

    /** 引擎面板当前配置的语言槽：目标语言，非对照书回落中文槽。 */
    private fun computeEngineSlotLabel(): String =
        (ReadAloud.targetLang(ReadBook.book) ?: TtsLang.Zh).label()

    /**
     * 书源 START_READ 回调：loadContent/loadOrUpContent 的完成回调挂在已退役 View
     * 排版链上永不触发——直接以 DB 章节行发出（语义=开始阅读本书，无需排版态）。
     */

    /**
     * 旧搜索会话结果重定位：缓存结果只有 mContent 空间的 queryIndexInChapter，
     * 没有引擎空间下标——经搜索仓储（DI single，持有上次会话的查询参数）重跑该章
     * 搜索，按出现序号取回引擎空间坐标；仓储不可用或未命中返回 null。
     */
    private suspend fun relocateSearchResult(book: Book, result: SearchResult, query: String): SearchResult? {
        val repository = org.koin.core.context.GlobalContext.get()
            .get<io.novelia.app.data.repository.SearchContentRepository>()
        val session = repository.getLastSession(book.bookUrl)?.takeIf { it.query == query }
        return repository.relocateInEngine(
            book = book,
            chapterIndex = result.chapterIndex,
            occurrence = result.resultCountWithinChapter,
            fallbackChapterPos = result.queryIndexInChapter,
            query = query,
            replaceEnabled = session?.replaceEnabled ?: true,
            regexReplace = session?.regexReplace ?: result.isRegex,
        )
    }

    private fun computeSpeakEngineName(): String {
        val ttsEngine = ReadAloud.effectiveEngine(ReadAloud.targetLang(ReadBook.book), ReadBook.book)
            ?: return context.getString(R.string.system_tts)
        if (StringUtils.isNumeric(ttsEngine)) {
            return appDb.httpTTSDao.getName(ttsEngine.toLong())
                ?: context.getString(R.string.system_tts)
        }
        return GSON.fromJsonObject<SelectItem<String>>(ttsEngine)
            .getOrNull()?.title
            ?: context.getString(R.string.system_tts)
    }

    /**
     * Start the auto-backup job (called on page change).
     */
    fun startBackupJob() {
        backupJob?.cancel()
        backupJob = viewModelScope.launch(IO) {
            delay(5 * 60 * 1000) // 5 minutes
            ReadBook.book?.let { book ->
                book.update()
                coroutineContext.ensureActive()
                _effects.tryEmit(ReadBookEffect.BackupNow)
            }
        }
    }

    private var backupJob: Job? = null
    private var bookmarkStateJob: Job? = null
    private val bookmarkToggleMutex = Mutex()

    private fun handleAddBookmark() {
        viewModelScope.launch(IO) {
            val book = ReadBook.book ?: return@launch
            val page = ReadBook.composePageState
                ?.takeIf { it.chapterIndex == ReadBook.durChapterIndex }
                ?: return@launch
            val chapterTitle = appDb.bookChapterDao
                .getChapter(book.bookUrl, page.chapterIndex)
                ?.title
                .orEmpty()
            val bookmark = Bookmark(
                bookName = book.name,
                bookAuthor = book.author,
                chapterIndex = page.chapterIndex,
                chapterPos = ReadBook.durChapterPos,
                chapterName = chapterTitle,
                bookText = page.pageText,
                content = "",
            )
            withContext(Main) {
                _uiState.update {
                    it.copy(
                        menuState = ReadBookMenuState(),
                        activeSheet = ReadBookSheet.Bookmark(bookmark),
                    )
                }
            }
        }
    }
    // --- ReadBook.CallBack Implementation ---

    override fun upMenuView() {
        _uiState.update { syncFromReadBook(it) }
    }

    override fun loadChapterList(book: Book) {
        ReadBook.upMsg(context.getString(R.string.toc_updateing))
        observeBookmarkState(book)
        doLoadChapterList(book)
    }

    /**
     * 维护 [ReaderBookmarkState]：渲染层要在主线程热路径上同步判定「本页是否有书签」
     * 画角标，不能起协程查库，所以把当前书的书签位置整份缓存进会话快照（上游 b161ea230）。
     * 换书时重订；VM 销毁随 scope 结束，快照按书键失配兜底。
     */
    private fun observeBookmarkState(book: Book) {
        bookmarkStateJob?.cancel()
        bookmarkStateJob = viewModelScope.launch(IO) {
            appDb.bookmarkDao.flowByBook(book.name, book.author).collect { bookmarks ->
                ReaderBookmarkState.update(book.name, book.author, bookmarks)
                _effects.tryEmit(ReadBookEffect.UpBookmarkBadge)
            }
        }
    }

    /**
     * 滑动书签核心（View 路径与 Compose 渲染器共用，C3）：页范围由调用方提供，
     * 本函数不读 View 排版态。
     */
    private fun toggleBookmarkAt(
        book: Book,
        chapterIndex: Int,
        chapterTitle: String,
        chapterPos: Int,
        startPos: Int,
        endPos: Int,
        pageText: String,
    ) {
        viewModelScope.launch(IO) {
            bookmarkToggleMutex.withLock {
                val existing = appDb.bookmarkDao.getByChapterRange(
                    bookName = book.name,
                    bookAuthor = book.author,
                    chapterIndex = chapterIndex,
                    startPos = startPos,
                    endPos = endPos,
                )
                if (existing.isEmpty()) {
                    appDb.bookmarkDao.insert(
                        Bookmark(
                            bookName = book.name,
                            bookAuthor = book.author,
                            chapterIndex = chapterIndex,
                            chapterName = chapterTitle,
                            chapterPos = chapterPos,
                            bookText = pageText.replace(BOOK_TEXT_MARKS, "").trim(),
                            content = "",
                        )
                    )
                } else {
                    // 只删离当前阅读位置最近的一条：同一页可能有多条书签，不应整页误删。
                    val nearest = existing.minByOrNull { abs(it.chapterPos - chapterPos) }
                        ?: return@withLock
                    appDb.bookmarkDao.delete(nearest)
                }
            }
        }
    }

    override fun notifyBookChanged() {
        _uiState.update { syncFromReadBook(it) }
        if (!ReadBook.inBookshelf) {
            removeFromBookshelf { _effects.tryEmit(ReadBookEffect.Finish) }
        }
    }

    override fun sureNewProgress(progress: BookProgress) {
        _uiState.update {
            it.copy(activeDialog = ReadBookDialog.ConfirmRestoreProgress(progress))
        }
    }

    override fun onWenkuVolumeEnded() {
        val volume = ReadBook.book ?: return
        if (!WenkuVolumeBooks.isVolumeBook(volume)) return
        if (_uiState.value.activeDialog is ReadBookDialog.ConfirmNextWenkuVolume) return
        val parentUrl = volume.getVariable(NoveliaBookMirror.VAR_PARENT_BOOK_URL)
            .takeIf { it.isNotBlank() } ?: return
        val parent = appDb.bookDao.getBook(parentUrl) ?: return
        val next = WenkuVolumeBooks.nextVolume(parent, volume) ?: run {
        context.toastOnUi(R.string.ui_msg_last_volume)
            return
        }
        _uiState.update {
            it.copy(activeDialog = ReadBookDialog.ConfirmNextWenkuVolume(next.title))
        }
    }

    private fun openNextWenkuVolume() {
        _uiState.update { it.copy(activeDialog = null) }
        val volume = ReadBook.book ?: return
        if (!WenkuVolumeBooks.isVolumeBook(volume)) return
        execute {
            val parentUrl = volume.getVariable(NoveliaBookMirror.VAR_PARENT_BOOK_URL)
                .takeIf { it.isNotBlank() }
                ?: throw NoStackTraceException("找不到父书")
            val parent = appDb.bookDao.getBook(parentUrl)
                ?: throw NoStackTraceException("找不到父书")
            val next = WenkuVolumeBooks.nextVolume(parent, volume)
                ?: throw NoStackTraceException("没有下一卷")
            WenkuVolumeBooks.openOrCreate(parent, next)
        }.onSuccess { nextBook ->
            ReadBook.book?.let { WenkuVolumeBooks.mirrorProgressToParent(it) }
            val chapters = appDb.bookChapterDao.getChapterList(nextBook.bookUrl)
            ReadBook.resetData(nextBook)
            routeBookUrl = nextBook.bookUrl
            ReadBook.isUiActive = true
            if (chapters.isNotEmpty()) {
                ReadBook.chapterSize = chapters.size
                ReadBook.simulatedChapterSize = chapters.size
            }
            ReadBook.loadContent(resetPageOffset = true)
            _uiState.update { syncFromReadBook(it) }
            _effects.tryEmit(ReadBookEffect.UpContent(0, true))
        }.onError {
            AppLog.put("打开下一卷失败", it)
            context.toastOnUi(it.localizedMessage ?: context.getString(R.string.ui_msg_open_next_volume_failed))
        }
    }

    // --- EventBus Bridge ---

    private inline fun <reified T> eventFlow(tag: String) = callbackFlow {
        val obs = androidx.lifecycle.Observer<T> { trySend(it) }
        com.jeremyliao.liveeventbus.LiveEventBus.get<T>(tag).observeForever(obs)
        awaitClose {
            com.jeremyliao.liveeventbus.LiveEventBus.get<T>(tag).removeObserver(obs)
        }
    }

    private inline fun <reified T> eventFlowSticky(tag: String) = callbackFlow {
        val obs = androidx.lifecycle.Observer<T> { trySend(it) }
        com.jeremyliao.liveeventbus.LiveEventBus.get<T>(tag).observeStickyForever(obs)
        awaitClose {
            com.jeremyliao.liveeventbus.LiveEventBus.get<T>(tag).removeObserver(obs)
        }
    }

    private fun collectEventBus() {
        viewModelScope.launch {
            eventFlow<String>(EventBus.TIME_CHANGED).collect { time ->
                _uiState.update { it.copy(time = time) }
                _effects.tryEmit(ReadBookEffect.UpTime)
            }
        }
        viewModelScope.launch {
            eventFlow<Int>(EventBus.BATTERY_CHANGED).collect { level ->
                _uiState.update { it.copy(battery = level) }
                _effects.tryEmit(ReadBookEffect.UpBattery(level))
            }
        }
        viewModelScope.launch {
            eventFlow<ArrayList<Int>>(EventBus.UP_CONFIG).collect { values ->
                _uiState.update {
                    it.copy(styleConfig = buildStyleConfig())
                }
                // Convert legacy integer codes to ConfigUpdateAction set
                val actions = values.mapNotNull { code ->
                    when (code) {
                        0 -> ConfigUpdateAction.UpdateSystemUi
                        1 -> ConfigUpdateAction.UpdateBackground
                        2 -> ConfigUpdateAction.UpdateStyle
                        3 -> ConfigUpdateAction.UpdateBackgroundAlpha
                        4 -> ConfigUpdateAction.UpdatePageSlopSquare
                        5 -> ConfigUpdateAction.ReloadContent
                        6 -> ConfigUpdateAction.UpdateContent
                        8 -> ConfigUpdateAction.UpdateChapterStyle
                        9 -> ConfigUpdateAction.InvalidateTextPage
                        10 -> ConfigUpdateAction.UpdateLayout
                        11 -> ConfigUpdateAction.SubmitRenderTask
                        else -> null
                    }
                }.toSet()
                if (actions.isNotEmpty()) {
                    emitEffectWhenSubscribed(ReadBookEffect.UpdateReadViewConfig(actions))
                }
            }
        }
        viewModelScope.launch {
            eventFlow<Int>(EventBus.ALOUD_STATE).collect { state ->
                _uiState.update {
                    it.copy(
                        isReadAloudRunning = ReadBook.isCurrentBookReadAloud && state != Status.STOP,
                        isReadAloudPaused = ReadBook.isCurrentBookReadAloud && state == Status.PAUSE,
                    )
                }

            }
        }
        viewModelScope.launch {
            @Suppress("UNCHECKED_CAST")
            eventFlow<List<SearchResult>>(EventBus.SEARCH_RESULT).collect { results ->
                _uiState.update { it.copy(searchResultList = results.toImmutableList()) }
            }
        }
        viewModelScope.launch {
            eventFlow<Boolean>(EventBus.UP_SEEK_BAR).collect {
                _uiState.update { syncFromReadBook(it) }
                _effects.tryEmit(ReadBookEffect.UpSeekBar)
            }
        }
        viewModelScope.launch {
            eventFlow<Boolean>(EventBus.REFRESH_BOOK_CONTENT).collect {
                _effects.tryEmit(ReadBookEffect.RefreshBookContent)
            }
        }
        viewModelScope.launch {
            eventFlow<Boolean>(EventBus.MEDIA_BUTTON).collect { play ->
                if (routeBookUrl != ReadBook.book?.bookUrl || !ReadBook.isUiActive) return@collect
                if (play) {
                    _effects.tryEmit(ReadBookEffect.ToggleReadAloud)
                } else {
                    ReadBook.readAloud(!BaseReadAloudService.pause)
                }
            }
        }
    }

    private fun collectReadPreferences() {
        viewModelScope.launch {
            var previous: ReadPreferences? = null
            readSettingsRepository.preferences.collect { preferences ->
                val old = previous
                previous = preferences
                ReadConfig.syncReadPreferences(preferences)
                ReadBookConfig.readMenuPaletteStyle = preferences.readMenuPaletteStyle
                _readPreferences.value = preferences
                _uiState.update { applyButtonPreferences(syncFromReadBook(it), preferences) }
                if (!preferences.hasMenuClickArea()) {
                    ReadConfig.detectClickArea()
                    readSettingsRepository.setClickAction(PreferKey.clickActionMC, 0)
                }
                if (old != null && old.keepLight != preferences.keepLight) {
                    _effects.tryEmit(ReadBookEffect.UpScreenTimeOut)
                }
                if (old != null && old.screenOrientation != preferences.screenOrientation) {
                    _effects.tryEmit(ReadBookEffect.SetOrientation)
                }
            }
        }
    }

    private suspend fun syncReadPreferencesSnapshot() {
        val preferences = readSettingsRepository.preferences.first()
        ReadConfig.syncReadPreferences(preferences)
        _readPreferences.value = preferences
        _uiState.update { applyButtonPreferences(it, preferences) }
    }

    private fun applyButtonPreferences(
        state: ReadBookUiState,
        preferences: ReadPreferences,
    ): ReadBookUiState = state.copy(
        menuConfig = state.menuConfig.copy(
            titleBarButtons = parseReadButtonConfig(preferences.titleBarButtons).toImmutableList(),
            bottomBarButtons = parseReadButtonConfig(preferences.bottomBarButtons).toImmutableList(),
            titleBarActions = parseTitleBarActionConfig(preferences.titleBarActions).toImmutableList(),
            moreActionItems = parseMoreActionsConfig(preferences.moreActionsConfig).toImmutableList(),
        ),
    )

    private fun collectReadAloudPreferences() {
        viewModelScope.launch {
            BaseReadAloudService.timerState.collect { timer ->
                _uiState.update { it.copy(
                    readAloudTtsTimer = if (BaseReadAloudService.isRun) timer.minutes else ReadConfig.ttsTimer,
                    readAloudTimerChapters = timer.chapters,
                    readAloudTimerFinishing = timer.finishChapterIndex != null,
                ) }
            }
        }
        viewModelScope.launch {
            ReadAloud.bookSession.state.map { it.book?.bookUrl }.distinctUntilChanged().collect {
                _uiState.update { current ->
                    current.copy(
                        isReadAloudRunning = ReadBook.isCurrentBookReadAloud,
                        isReadAloudPaused = ReadBook.isCurrentBookReadAloud && BaseReadAloudService.pause,
                    )
                }
            }
        }
        viewModelScope.launch {
            ReadAloud.idleExoPlayerChain.collect {
                _uiState.update { current ->
                    current.copy(readAloudMaxPlaybackSpeed = ReadAloud.maxPlaybackSpeed)
                }
            }
        }
        viewModelScope.launch {
            readAloudSettingsRepository.preferences.collect { prefs ->
                ReadAloud.requestIdlePlaybackChainResolution()
                _uiState.update {
                    it.copy(
                        readAloudIgnoreAudioFocus = prefs.ignoreAudioFocus,
                        readAloudPauseOnPhoneCall = prefs.pauseReadAloudWhilePhoneCalls,
                        readAloudWakeLock = prefs.readAloudWakeLock,
                        readAloudMediaButtonPerNext = prefs.mediaButtonPerNext,
                        readAloudByPage = prefs.readAloudByPage,
                        readAloudSystemMediaCompat = prefs.systemMediaControlCompatibilityChange,
                        readAloudStreamAudio = prefs.streamReadAloudAudio,
                        readAloudLoudnessBalance = prefs.readAloudLoudnessBalance,
                        readAloudTtsFollowSys = prefs.ttsFollowSys,
                        readAloudTtsSpeechRate = prefs.ttsSpeechRate,
                        readAloudMaxPlaybackSpeed = ReadAloud.maxPlaybackSpeed,
                        readAloudTtsTimer = if (BaseReadAloudService.isRun) BaseReadAloudService.timerState.value.minutes else prefs.ttsTimer,
                    )
                }
            }
        }
    }

    private fun toggleReadAloudPause() {
        if (_uiState.value.isReadAloudPaused) {
            ReadAloud.resume(context)
            _uiState.update { it.copy(isReadAloudPaused = false) }
        } else {
            ReadAloud.pause(context)
            _uiState.update { it.copy(isReadAloudPaused = true) }
        }
    }

    private fun setReadAloudTtsTimer(value: Int) {
        val timer = value.coerceIn(0, 180)
        ReadAloud.setTimer(context, timer)
        _uiState.update { it.copy(readAloudTtsTimer = timer) }
    }

    private fun setReadAloudTtsSpeechRate(value: Int) {
        val max = _uiState.value.readAloudMaxPlaybackSpeed
        val clamped = ReadAloudSpeedLimit.clampSliderValue(value, max)
        viewModelScope.launch {
            readAloudSettingsRepository.setTtsSpeechRate(clamped)
            ReadAloud.upTtsSpeechRate(context)
        }
        _uiState.update { it.copy(readAloudTtsSpeechRate = clamped) }
    }

    fun setFontFolder(value: String) {
        viewModelScope.launch {
            readSettingsRepository.setFontFolder(value)
        }
    }

    private fun ReadPreferences.hasMenuClickArea(): Boolean {
        return clickActionTL * clickActionTC * clickActionTR *
                clickActionML * clickActionMC * clickActionMR *
                clickActionBL * clickActionBC * clickActionBR == 0
    }

    // --- State Sync ---

    internal fun onReaderThemeApplied() {
        _uiState.update { it.copy(styleConfig = buildStyleConfig()) }
    }

    private fun buildStyleConfig(): ReadBookStyleConfig {
        val config = ReadBookConfig
        val actualConfig = config.config
        val dur = config.durConfig
        val book = ReadBook.book
        val showNoveliaPanel = book?.origin?.let { NoveliaBookMirror.isDisplayOrigin(it) } == true
        val bilingualContent =
            book?.origin?.let { NoveliaBookMirror.isBilingualContentOrigin(it) } == true
        val noveliaSettings = book?.let { WenkuVolumeBooks.readerSettingsOf(it) }
            ?: book?.getNoveliaWebReaderSettings()
            ?: NoveliaWebReaderSettings.Default
        return ReadBookStyleConfig(
            styleSelect = config.styleSelect,
        styleName = dur.name.ifBlank { context.getString(R.string.ui_style_text) },
            bgAlpha = config.bgAlpha.toFloat(),
            bgType = dur.bgType,
            bgStr = dur.bgStr,
            darkStatusIcon = dur.getDarkStatusIcon(),
            bgTypeNight = dur.bgTypeNight,
            bgStrNight = dur.bgStrNight,
            darkStatusIconNight = dur.getDarkStatusIconNight(),
            bgTypeEInk = dur.bgTypeEInk,
            bgStrEInk = dur.bgStrEInk,
            darkStatusIconEInk = dur.getDarkStatusIconEInk(),
            textSize = config.textSize,
            secondaryTextSize = config.secondaryTextSize,
            // 网络书 Assembler mark；文库卷 opacity→mark；对照模式显示辅字区
            showSecondaryTypeface = bilingualContent && noveliaSettings.language.isBilingual,
            showNoveliaDisplay = showNoveliaPanel,
            textColor = dur.getTextColor(),
            textColorNight = dur.getTextColorNight(),
            textColorEInk = dur.getTextColorEInk(),
            pageAnim = actualConfig.getPageAnim(),
            pageAnimEInk = actualConfig.getPageAnimEInk(),
            pageAnimSpeed = actualConfig.getPageAnimSpeed(),
            shareLayout = config.shareLayout,
            configCount = config.configList.size,
            themeItems = config.configList.mapIndexed { index, theme ->
                val background = ReadStyleResolver.currentBackground(theme)
                val mode = when (ReadStyleResolver.currentMode()) {
                    ReadStyleResolver.ReadStyleMode.Day -> 0
                    ReadStyleResolver.ReadStyleMode.Night -> 1
                    ReadStyleResolver.ReadStyleMode.EInk -> 2
                }
                ReadThemeItem(
                    id = theme.id, name = theme.name, preset = index < 5,
                    backgroundPath = if (background.type == 1) "file:///android_asset/bg/${background.value}"
                        else ReadStyleResolver.backgroundPath(theme, mode),
                    backgroundColor = runCatching { background.value.toColorInt() }.getOrDefault(0xffeeeeee.toInt()),
                    textColor = theme.curTextColor(),
                )
            }.toImmutableList(),
        )
    }

    private fun syncFromReadBook(current: ReadBookUiState): ReadBookUiState {
        val book = ReadBook.book
        val showNoveliaPanel = book?.origin?.let { NoveliaBookMirror.isDisplayOrigin(it) } == true
        val noveliaSettings = book?.let { WenkuVolumeBooks.readerSettingsOf(it) }
            ?: NoveliaWebReaderSettings.Default
        val isTranslationInProgress = book?.let {
            TranslationManager.getChapterTaskStateFlow(it.bookUrl, ReadBook.durChapterIndex) != null
        } ?: false
        return current.copy(
            isReadAloudRunning = ReadBook.isCurrentBookReadAloud,
            isReadAloudPaused = ReadBook.isCurrentBookReadAloud && BaseReadAloudService.pause,
            // 换书防串门：单例 ReadBook 在上一本书退出后仍持旧状态，本 VM 的
            // collector 会在 initData 之前把它同步进来。只有与路由已声明的目标书
            // 一致时才放行，resetData 前界面保持加载态（不闪上一本书的正文）
            book = book?.takeIf { it.bookUrl == routeBookUrl },
            bookName = book?.name ?: "",
            chapterName = ReadBook.composeChapterTitle,
            chapterUrl = ReadBook.composeChapterUrl,
            chapterSize = ReadBook.chapterSize,
            durChapterIndex = ReadBook.durChapterIndex,
            durChapterPos = ReadBook.durChapterPos,
            durPageIndex = ReadBook.durPageIndex,
            canReturnToInternalLink = ReadBook.hasInternalLinkReturnProgress(),
            isLocalBook = ReadBook.isLocalBook,
            msg = ReadBook.msg,
            seekProgress = calculateSeekProgress(),
            seekMax = calculateSeekMax(),
            replaceRuleEnabled = book?.getUseReplaceRule() ?: false,
            effectiveReplaceCount = ReadBook.composeEffectiveReplaceCount,
            translationMode = book?.getTranslationMode() ?: false,
            isTranslationInProgress = isTranslationInProgress,
            isNoveliaWebBook = showNoveliaPanel,
            noveliaWebReaderSettings = noveliaSettings,
            noveliaChapterAvailableEngines = resolveNoveliaChapterAvailableEngines(book)
                .toImmutableList(),
            isLocalTxt = book?.isLocalTxt == true,
            isEpub = book?.isEpub == true,
            useReplaceRule = book?.getUseReplaceRule() ?: false,
            reSegment = book?.getReSegment() ?: false,
            delRubyTag = book?.getDelTag(Book.rubyTag) ?: false,
            delHTag = book?.getDelTag(Book.hTag) ?: false,
            sameTitleRemoved = ReadBook.composeSameTitleRemoved,
            styleConfig = buildStyleConfig(),
            menuConfig = ReadMenuConfig(
                titleBarIconPosition = ReadBookConfig.titleBarIconPosition,
                showTitleBarIcons = ReadBookConfig.showTitleBarIcons,
                readMenuFloatingBottomBar = ReadBookConfig.readMenuFloatingBottomBar,
                readMenuBottomCornerRadius = ReadBookConfig.readMenuBottomCornerRadius,
                readMenuIconItemsPerRow = ReadBookConfig.readMenuIconItemsPerRow,
                readMenuIconRowCount = ReadBookConfig.readMenuIconRowCount,
                readMenuBorderWidth = ReadBookConfig.readMenuBorderWidth,
                readMenuBorderColor = ReadBookConfig.readMenuBorderColor,
                readMenuBorderColorNight = ReadBookConfig.readMenuBorderColorNight,
                readMenuBlurAlpha = ReadBookConfig.readMenuBlurAlpha,
                readMenuBlurColor = ReadBookConfig.readMenuBlurColor,
                readMenuPaletteStyle = ReadBookConfig.readMenuPaletteStyle,
                readMenuBlurRadius = ReadBookConfig.readMenuBlurRadius,
                readMenuLensRadius = ReadBookConfig.readMenuLensRadius,
                readMenuTopBarBlurMode = ReadBookConfig.readMenuTopBarBlurMode,
                readMenuBottomBarBlurMode = ReadBookConfig.readMenuBottomBarBlurMode,
                readMenuTopBarLiquidGlassButtons = ReadBookConfig.readMenuTopBarLiquidGlassButtons,
                readMenuFloatingIconLiquidGlass = ReadBookConfig.readMenuFloatingIconLiquidGlass,
                readMenuTopBarTitleCapsule = ReadBookConfig.readMenuTopBarTitleCapsule,
                readMenuBottomBarLiquidGlassButtons = ReadBookConfig.readMenuBottomBarLiquidGlassButtons,
                readMenuTopBarBlurStyle = ReadBookConfig.readMenuTopBarBlurStyle,
                readMenuBottomBarBlurStyle = ReadBookConfig.readMenuBottomBarBlurStyle,
                readMenuIconStyle = ReadBookConfig.readMenuIconStyle,
                readMenuIconShowText = ReadBookConfig.readMenuIconShowText,
                readSliderMode = ReadBookConfig.readSliderMode,
                titleBarCustomIcons = ReadBookConfig.titleBarCustomIcons.toImmutableMap(),
                readMenuCustomIcons = ReadBookConfig.readMenuCustomIcons.toImmutableMap(),
                titleBarButtons = current.menuConfig.titleBarButtons,
                bottomBarButtons = current.menuConfig.bottomBarButtons,
                titleBarActions = current.menuConfig.titleBarActions,
                moreActionItems = current.menuConfig.moreActionItems,
                showBrightnessView = ReadBookConfig.showBrightnessView,
                brightnessVwPos = ReadBookConfig.brightnessVwPos,
                readBrightness = ReadBookConfig.readBrightness,
                brightnessAuto = ReadBookConfig.brightnessAuto,
                showMenuIcon = ReadBookConfig.showMenuIcon,
            ),
        )
    }

    private fun saveTitleBarButtonConfig(items: List<ReadBookButtonConfigItem>) {
        val normalized = normalizeReadButtonConfig(items)
        _uiState.update {
            it.copy(
                menuConfig = it.menuConfig.copy(
                    titleBarButtons = normalized.toImmutableList(),
                ),
            )
        }
        viewModelScope.launch {
            readSettingsRepository.setTitleBarButtons(encodeReadButtonConfig(normalized))
        }
    }

    private fun saveMenuButtonConfig(items: List<ReadBookButtonConfigItem>) {
        val normalized = normalizeReadButtonConfig(items)
        _uiState.update {
            it.copy(
                menuConfig = it.menuConfig.copy(
                    bottomBarButtons = normalized.toImmutableList(),
                ),
            )
        }
        viewModelScope.launch {
            readSettingsRepository.setBottomBarButtons(encodeReadButtonConfig(normalized))
        }
    }

    private fun saveTitleBarActionConfig(items: List<ReadBookButtonConfigItem>) {
        val normalized = normalizeTitleBarActionConfig(items)
        _uiState.update {
            it.copy(
                menuConfig = it.menuConfig.copy(
                    titleBarActions = normalized.toImmutableList(),
                ),
            )
        }
        viewModelScope.launch {
            readSettingsRepository.setTitleBarActions(encodeReadButtonConfig(normalized))
        }
    }

    private fun saveMoreActionsConfig(items: List<ReadBookButtonConfigItem>) {
        val normalized = normalizeMoreActionsConfig(items)
        _uiState.update {
            it.copy(
                menuConfig = it.menuConfig.copy(
                    moreActionItems = normalized.toImmutableList(),
                ),
            )
        }
        viewModelScope.launch {
            readSettingsRepository.setMoreActionsConfig(encodeReadButtonConfig(normalized))
        }
    }

    private fun calculateSeekProgress(): Int {
        return when (ReadConfig.progressBarBehavior) {
            "page" -> ReadBook.durPageIndex
            else -> ReadBook.durChapterIndex
        }
    }

    private fun calculateSeekMax(): Int {
        return when (ReadConfig.progressBarBehavior) {
            // C4 桥：Compose 渲染器下页数由引擎提供（curTextChapter 缺席）
            "page" -> (ReadBook.composePageState?.pageCount ?: 1) - 1
            else -> ReadBook.chapterSize - 1
        }
    }

    // --- Business Logic (migrated from Activity / kept from old ViewModel) ---

    fun initReadBookConfig(intent: Intent) {
        val bookUrl = intent.getStringExtra("bookUrl")
        val book = when {
            bookUrl.isNullOrEmpty() -> appDb.bookDao.lastReadBook
            else -> appDb.bookDao.getBook(bookUrl)
        } ?: return
        ReadBook.upReadBookConfig(book)
    }

    fun initData(intent: Intent, success: (() -> Unit)? = null) {
        execute {
            syncReadPreferencesSnapshot()
            ReadBook.inBookshelf = intent.getBooleanExtra("inBookshelf", true)
            ReadBook.chapterChanged = intent.getBooleanExtra("chapterChanged", false)
            val bookUrl = intent.getStringExtra("bookUrl")
            val book = when {
                bookUrl.isNullOrEmpty() -> appDb.bookDao.lastReadBook
                else -> appDb.bookDao.getBook(bookUrl)
            } ?: ReadBook.book
            when {
                book != null -> initBook(resolveWenkuParentForReading(book))
                else -> {
                    ReadBook.upMsg(context.getString(R.string.no_book))
                    AppLog.put("未找到书籍\nbookUrl:$bookUrl")
                }
            }
            val index = intent.getIntExtra("index", -1)
            val chapterPos = intent.getIntExtra("chapterPos", -1)
            if (index >= 0 && chapterPos >= 0) {
                ReadBook.saveCurrentBookProgress()
                openChapter(index, chapterPos)
            }
        }.onSuccess {
            success?.invoke()
        }.onError {
        val msg = context.getString(
            R.string.ui_msg_reader_init_failed_reason,
            it.localizedMessage ?: context.getString(R.string.unknown_error),
        )
            ReadBook.upMsg(msg)
            AppLog.put(msg, it)
        }.onFinally {
            ReadBook.saveRead()
        }
    }

    /**
     * 文库父书无 TOC/正文；入口若传入父书（书架长按、阅读记录 name+author、lastRead 镜像进度），
     * 先拉分卷元数据再落到上次/首卷 EPUB Book。
     */
    private suspend fun resolveWenkuParentForReading(book: Book): Book {
        if (book.origin != NoveliaBookMirror.ORIGIN_WENKU) return book
            ReadBook.upMsg(context.getString(R.string.ui_msg_opening_volume))
        if (WenkuVolumeBooks.volumesOf(book).isEmpty()) {
            NoveliaWebBook.getBookInfo(book, canReName = false)
            book.save()
        }
        return WenkuVolumeBooks.resolveForReading(book)
    }

    /** 当前路由已声明的目标书号：initBook 解析完成后写入，syncFromReadBook 据此防串门。 */
    private var routeBookUrl: String? = null

    fun markJustInitData() {
        justInitData = true
    }

    fun markContentLoadFinished() {
        _uiState.update { syncFromReadBook(it).copy(isInitFinish = true) }
    }
    private suspend fun initBook(book: Book) {
        routeBookUrl = book.bookUrl
        val playing = ReadAloud.bookSession.state.value
        val sessionOwnsBook = ReadAloud.bookSession.owns(book.bookUrl)
        val readerPosition = if (sessionOwnsBook) {
            ReadAloud.bookSession.latestFollowingPosition(book.bookUrl, book.durChapterTime)
                ?: playing.readerPosition
        } else null
        val readerBook = readerPosition?.let { (chapter, position) ->
            book.copy(durChapterIndex = chapter, durChapterPos = position)
        } ?: book
        val isSameBook = ReadBook.book?.bookUrl == book.bookUrl
        if (isSameBook) {
            ReadBook.upData(readerBook)
            if (sessionOwnsBook) {
                ReadBook.durChapterPos = readerBook.durChapterPos
                ReadBook.composeReadAloudPosition = playing.chapterIndex to playing.position
            }
        } else {
            ReadBook.resetData(readerBook)
        }
        _uiState.update { it.copy(isInitFinish = true) }
        if (!book.isLocal && book.tocUrl.isEmpty() && !loadBookInfo(book)) {
            return
        }
        if (book.isLocal && !checkLocalBookFileExist(book)) {
            return
        }
        if ((ReadBook.chapterSize == 0 || book.isLocalModified()) && !loadChapterListAwait(book)) {
            return
        }
        ReadBook.upMsg(null)

        if (!isSameBook) {
            ReadBook.loadContent(resetPageOffset = true)
        } else {
            ReadBook.loadOrUpContent()
        }
        if (ReadBook.chapterChanged) {
            ReadBook.chapterChanged = false
        }
    }

    private fun checkLocalBookFileExist(book: Book): Boolean {
        try {
            LocalBook.getBookInputStream(book)
            return true
        } catch (e: Throwable) {
            ReadBook.upMsg(
                appCtx.getString(
                    R.string.novelia_error_open_local_book,
                    e.toUserMessage(R.string.novelia_error_check_file),
                ),
            )
            if (e is SecurityException || e is FileNotFoundException) {
                requestBooksDirPicker(reloadChapterList = false)
            }
            return false
        }
    }

    private suspend fun loadBookInfo(book: Book): Boolean {
        if (book.isLocal) return true
        try {
            NoveliaWebBook.getBookInfo(book, canReName = false)
            return true
        } catch (e: Throwable) {
            coroutineContext.ensureActive()
            ReadBook.upMsg(
                appCtx.getString(
                    R.string.novelia_error_load_book_details,
                    e.toUserMessage(R.string.novelia_error_check_network),
                ),
            )
            return false
        }
    }

    private fun doLoadChapterList(book: Book) {
        execute {
            if (loadChapterListAwait(book)) {
                ReadBook.upMsg(null)
            }
        }
    }

    private suspend fun loadChapterListAwait(book: Book): Boolean {
        if (book.isLocal) {
            kotlin.runCatching {
                LocalBook.getChapterList(book).let {
                    appDb.withTransaction {
                        appDb.bookChapterDao.delByBook(book.bookUrl)
                        appDb.bookChapterDao.insert(*it.toTypedArray())
                    }
                    appDb.bookDao.update(book)
                    ReadBook.onChapterListUpdated(book)
                }
                return true
            }.onFailure {
                when (it) {
                    is SecurityException, is FileNotFoundException -> {
                        requestBooksDirPicker(reloadChapterList = true)
                    }
                    else -> {
                        AppLog.put("LoadTocError:${it.localizedMessage}", it)
                        ReadBook.upMsg("LoadTocError:${it.localizedMessage}")
                    }
                }
                return false
            }
        } else {
            run {
                val oldBook = book.copy()
                runCatching { NoveliaWebBook.getChapterList(book) }
                    .onSuccess { cList ->
                        if (oldBook.bookUrl == book.bookUrl) {
                            appDb.bookDao.update(book)
                        } else {
                            appDb.bookDao.replace(oldBook, book)
                            BookHelp.updateCacheFolder(oldBook, book)
                        }
                        appDb.withTransaction {
                            appDb.bookChapterDao.delByBook(oldBook.bookUrl)
                            appDb.bookChapterDao.insert(*cList.toTypedArray())
                        }
                        ReadBook.onChapterListUpdated(book, oldBook.bookUrl)
                        return true
                    }.onFailure {
                        coroutineContext.ensureActive()
                        ReadBook.upMsg(context.getString(R.string.error_load_toc))
                        return false
                    }
            }
        }
        return true
    }

    fun openChapter(index: Int, durChapterPos: Int = 0, success: (() -> Unit)? = null) {
        ReadBook.openChapter(index, durChapterPos, success = success)
    }


    private fun openReaderLink(link: String) {
        val currentBook = ReadBook.book ?: return
        viewModelScope.launch(IO) {
            val target = if (currentBook.isLocal) {
                ReaderInternalLinkResolver.resolve(
                    rawLink = link,
                    chapters = appDb.bookChapterDao.getChapterList(currentBook.bookUrl),
                    currentChapterIndex = ReadBook.durChapterIndex,
                )
            } else {
                null
            }
            withContext(Main) {
                if (target == null) {
                    context.startActivity(
                        Intent(context, OpenUrlConfirmActivity::class.java)
                            .putExtra("uri", link)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } else {
                    ReadBook.rememberInternalLinkReturnProgress()
                    _uiState.update { it.copy(canReturnToInternalLink = true) }
                    openChapter(target.first, target.second)
                }
            }
        }
    }
    fun removeFromBookshelf(success: (() -> Unit)? = null) {
        val book = ReadBook.book
        Coroutine.async {
            book?.delete()
        }.onSuccess {
            success?.invoke()
        }
    }

    private var closeReadBookKeepReadAloud = false

    private fun closeReadBook(keepReadAloud: Boolean = false) {
        closeReadBookKeepReadAloud = keepReadAloud
        val book = ReadBook.book
        if (!ReadBook.inBookshelf && book != null && OtherConfig.showAddToShelfAlert) {
            _uiState.update {
                it.copy(activeDialog = ReadBookDialog.ConfirmAddToBookshelf(book.name))
            }
        } else if (!ReadBook.inBookshelf) {
            removeCurrentNotShelfBookAndFinish()
        } else {
            stopReadAloudForClose()
            _effects.tryEmit(ReadBookEffect.Finish)
        }
    }

    private fun stopReadAloudForClose() {
        if (closeReadBookKeepReadAloud || !ReadBook.isCurrentBookReadAloud) {
            return
        }
        ReadAloud.stop(context)
        _uiState.update { it.copy(isReadAloudRunning = false, isReadAloudPaused = false) }
    }

    private fun addCurrentBookToBookshelfAndFinish() {
        val book = ReadBook.book ?: return removeCurrentNotShelfBookAndFinish()
        val target = resolveNoveliaReaderShelfTarget(book)
        if (target == null) {
            addLocalBookToBookshelfAndFinish(book)
            return
        }
        viewModelScope.launch {
            if (authTokenProvider.accessToken().isNullOrBlank()) {
                _uiState.update { it.copy(activeDialog = null) }
                _effects.tryEmit(ReadBookEffect.OpenNoveliaAuth("reader"))
                return@launch
            }
            // 只有冷启动无缓存时才等待夹列表；已有缓存直接打开，避免同步回包覆盖用户刚选中的夹。
            if (noveliaFavoredFolderStore.folders(target.kind).isEmpty()) {
                runCatching { noveliaShelfGateway.syncFolders() }
            }
            _uiState.update {
                it.copy(
                    activeDialog = null,
                    activeSheet = ReadBookSheet.FavoredFolderPicker(
                        kind = target.kind,
                        currentFavoredId = NoveliaShelfMerger.favoredIdOf(book),
                    ),
                )
            }
        }
    }

    private fun addCurrentBookToFavoredFolder(favoredId: String) {
        val book = ReadBook.book ?: return removeCurrentNotShelfBookAndFinish()
        val target = resolveNoveliaReaderShelfTarget(book)
        _uiState.update { it.copy(activeSheet = null) }
        if (target == null) {
            addLocalBookToBookshelfAndFinish(book)
            return
        }
        execute {
            if (authTokenProvider.accessToken().isNullOrBlank()) {
                throw NoveliaFavoredFolderLoginRequired()
            }
            // 第一步不可恢复：先确认账号收藏写入成功。失败时本地仍保持未收藏，允许重试。
            noveliaShelfGateway.putFavorite(target.bookUrl, target.origin, favoredId)
            if (book.origin == NoveliaBookMirror.ORIGIN_WEB) {
                val toc = appDb.bookChapterDao.getChapterList(book.bookUrl)
                book.removeType(BookType.notShelf)
                book.variable = NoveliaShelfMerger.withFavoredId(book.variable, favoredId)
                if (book.order == 0) {
                    book.order = appDb.bookDao.minOrder - 1
                }
                appDb.bookDao.insert(book)
                if (toc.isNotEmpty()) {
                    appDb.bookChapterDao.insert(*toc.toTypedArray())
                }
            } else {
                // 文库父书可能只是内存里的详情对象；先清掉旧镜像上的 notShelf，避免 merge 保留旧 type。
                appDb.bookDao.getBook(target.bookUrl)?.let { existing ->
                    val updated = existing.withoutNotShelf(favoredId)
                    if (updated != existing) appDb.bookDao.update(updated)
                }
            }
            // 上云已成功；本地书架刷新失败不能回滚云端收藏，记录失败由返回书架后的同步重试。
            val refreshError = runCatching {
                noveliaShelfGateway.syncKind(target.kind, force = true)
            }.exceptionOrNull()
            if (refreshError == null) {
                appDb.bookDao.getBook(target.bookUrl)?.let { shelfBook ->
                    val updated = shelfBook.withoutNotShelf(favoredId)
                    if (updated != shelfBook) appDb.bookDao.update(updated)
                }
            }
            ReadBook.inBookshelf = true
            refreshError
        }.onSuccess { refreshError ->
            _uiState.update { it.copy(activeDialog = null, activeSheet = null) }
            if (refreshError == null) {
                _effects.tryEmit(ReadBookEffect.ShowToast(context.getString(R.string.ui_msg_added_to_shelf)))
            } else {
                AppLog.put("加入书架后刷新书架失败", refreshError)
                _effects.tryEmit(
                    ReadBookEffect.ShowToast(context.getString(R.string.novelia_error_sync_favorites_failed)),
                )
            }
            stopReadAloudForClose()
            _effects.tryEmit(ReadBookEffect.Finish)
        }.onError {
            if (it is NoveliaFavoredFolderLoginRequired) {
                _uiState.update { it.copy(activeDialog = null, activeSheet = null) }
                _effects.tryEmit(ReadBookEffect.OpenNoveliaAuth("reader"))
                return@onError
            }
            AppLog.put("添加书籍到书架失败", it)
            context.toastOnUi(it.localizedMessage ?: context.getString(R.string.book_add_failed))
        }
    }

    private fun createFavoredFolder(title: String, onCreated: (String?) -> Unit) {
        val kind = (_uiState.value.activeSheet as? ReadBookSheet.FavoredFolderPicker)?.kind
        if (kind == null) {
            onCreated(null)
            return
        }
        execute {
            createNoveliaFavoredFolder(
                isLoggedIn = !authTokenProvider.accessToken().isNullOrBlank(),
                folderStore = noveliaFavoredFolderStore,
                shelfGateway = noveliaShelfGateway,
                kind = kind,
                title = title,
            )
        }.onSuccess { onCreated(it) }.onError {
            if (it is NoveliaFavoredFolderLoginRequired) {
                _uiState.update { it.copy(activeSheet = null) }
                _effects.tryEmit(ReadBookEffect.OpenNoveliaAuth("reader"))
            } else {
                context.toastOnUi(createNoveliaFavoredFolderErrorMessage(context, it))
            }
            onCreated(null)
        }
    }

    private fun addLocalBookToBookshelfAndFinish(book: Book) {
        execute {
            val toc = appDb.bookChapterDao.getChapterList(book.bookUrl)
            book.removeType(BookType.notShelf)
            if (book.order == 0) {
                book.order = appDb.bookDao.minOrder - 1
            }
            appDb.bookDao.insert(book)
            if (toc.isNotEmpty()) {
                appDb.bookChapterDao.insert(*toc.toTypedArray())
            }
            ReadBook.inBookshelf = true
        }.onSuccess {
            _uiState.update { it.copy(activeDialog = null, activeSheet = null) }
            stopReadAloudForClose()
            _effects.tryEmit(ReadBookEffect.Finish)
        }.onError {
            AppLog.put("添加书籍到书架失败", it)
            context.toastOnUi(R.string.book_add_failed)
        }
    }

    private fun removeCurrentNotShelfBookAndFinish() {
        _uiState.update { it.copy(activeDialog = null) }
        removeFromBookshelf {
            stopReadAloudForClose()
            _effects.tryEmit(ReadBookEffect.Finish)
        }
    }

    private fun refreshCurrentChapter() {
        execute {
            ReadBook.book?.let { book ->
                appDb.bookChapterDao.getChapter(book.bookUrl, ReadBook.durChapterIndex)
                    ?.let { chapter ->
                        BookHelp.delContent(book, chapter)
                        ReadBook.loadContent(ReadBook.durChapterIndex, resetPageOffset = false)
                    }
            }
        }
    }

    // Backward-compatible alias for Activity
    fun refreshContentDur(book: Book) {
        refreshCurrentChapter()
    }

    private fun refreshContentAfter() {
        execute {
            ReadBook.book?.let { book ->
                appDb.bookChapterDao.getChapterList(
                    book.bookUrl,
                    ReadBook.durChapterIndex,
                    book.totalChapterNum
                ).forEach { chapter ->
                    BookHelp.delContent(book, chapter)
                }
                ReadBook.loadContent(false)
            }
        }
    }

    // Backward-compatible alias for Activity
    fun refreshContentAfter(book: Book) {
        refreshContentAfter()
    }

    private fun refreshAllChapters() {
        execute {
            ReadBook.book?.let { book ->
                BookHelp.clearCache(book)
                ReadBook.loadContent(false)
            }
        }
    }

    // Backward-compatible alias for Activity
    fun refreshContentAll(book: Book) {
        refreshAllChapters()
    }

    fun saveContent(book: Book, content: String, chapterIndex: Int = ReadBook.durChapterIndex) {
        execute {
            appDb.bookChapterDao.getChapter(book.bookUrl, chapterIndex)
                ?.let { chapter ->
                    BookHelp.saveText(book, chapter, content)
                    ReadBook.loadContent(chapterIndex, resetPageOffset = false)
                }
        }
    }

    private fun openContentEdit() {
        // C4：编辑定位锚 durChapterPos（parser 空间）；View 页首行锚随排版链退役
        pendingContentEditCursorOffset = ReadBook.durChapterPos
        pendingContentEditAnchor = null
        _uiState.update { it.copy(activeSheet = ReadBookSheet.ContentEdit) }
    }

    private fun resolveContentEditCursorOffset(text: String): Int {
        if (text.isEmpty()) {
            clearPendingContentEditLocation()
            return 0
        }
        // C4：编辑定位锚 durChapterPos（parser 空间）；View 页首行锚随排版链退役
        val preferred = (pendingContentEditCursorOffset ?: ReadBook.durChapterPos)
            .coerceIn(0, text.length)
        clearPendingContentEditLocation()
        return preferred
    }

    private fun clearPendingContentEditLocation() {
        pendingContentEditCursorOffset = null
        pendingContentEditAnchor = null
    }

    private fun loadContentEdit() {
        _uiState.update { it.copy(contentEditLoading = true, contentEditText = "") }
        execute {
            val book = ReadBook.book ?: return@execute
            val chapter = appDb.bookChapterDao
                .getChapter(book.bookUrl, ReadBook.durChapterIndex)
                ?: return@execute
            val title = ReadBook.noveliaDisplayTitle(book, chapter)
                .replace(NOVELIA_SECONDARY_MARK, "")
            val contentProcessor = ContentProcessor.get(book.name, book.origin)
            val rawContent = BookHelp.getContent(book, chapter) ?: return@execute
            val text = contentProcessor.getContent(book, chapter, rawContent, includeTitle = false)
                .toString()
            val cursorOffset = resolveContentEditCursorOffset(text)
            _uiState.update {
                it.copy(
                    contentEditText = text,
                    contentEditTitle = title,
                    contentEditCursorOffset = cursorOffset,
                    contentEditIsLocalTxt = book.isLocalTxt,
                )
            }
        }.onFinally {
            _uiState.update { it.copy(contentEditLoading = false) }
        }
    }

    private fun saveContentEdit(content: String, saveToSource: Boolean) {
        execute {
            val book = ReadBook.book ?: return@execute
            val chapter = appDb.bookChapterDao
                .getChapter(book.bookUrl, ReadBook.durChapterIndex)
                ?: return@execute
            BookHelp.saveText(book, chapter, content, saveToSource)
            ReadBook.loadContent(ReadBook.durChapterIndex, resetPageOffset = false)
        }
    }

    private fun resetContentEdit() {
        _uiState.update { it.copy(contentEditLoading = true) }
        execute {
            val book = ReadBook.book ?: return@execute
            val chapter = appDb.bookChapterDao
                .getChapter(book.bookUrl, ReadBook.durChapterIndex)
                ?: return@execute
            BookHelp.delContent(book, chapter)
            if (!book.isLocal) {
                NoveliaWebBook.getContent(book, chapter)
            }
            val contentProcessor = ContentProcessor.get(book.name, book.origin)
            val rawContent = BookHelp.getContent(book, chapter)
            val text = if (rawContent != null) {
                contentProcessor.getContent(book, chapter, rawContent, includeTitle = false)
                    .toString()
            } else {
                ""
            }
            val cursorOffset = resolveContentEditCursorOffset(text)
            _uiState.update {
                it.copy(
                    contentEditText = text,
                    contentEditCursorOffset = cursorOffset,
                    contentEditLoading = false,
                )
            }
            ReadBook.loadContent(ReadBook.durChapterIndex, resetPageOffset = false)
        }.onError {
            _uiState.update { it.copy(contentEditLoading = false) }
        }
    }

    fun reverseContent() {
        execute {
            val book = ReadBook.book ?: return@execute
            val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, ReadBook.durChapterIndex)
                ?: return@execute
            val content = BookHelp.getContent(book, chapter) ?: return@execute
            val stringBuilder = StringBuilder()
            content.toStringArray().forEach {
                stringBuilder.insert(0, it)
            }
            BookHelp.saveText(book, chapter, stringBuilder.toString())
            ReadBook.loadContent(ReadBook.durChapterIndex, resetPageOffset = false)
        }
    }

    // Backward-compatible overload for Activity
    fun reverseContent(book: Book) {
        reverseContent()
    }

    /**
     * Compute the search result position and emit [ReadBookEffect.NavigateToSearchResult]
     * so the Controller can navigate and highlight.
     */
    private fun navigateToSearchResult(result: SearchResult) {
        cancelSearchNavigation()
        val generation = searchNavigationGeneration
        val query = _uiState.value.searchContentQuery
        if (query.isEmpty()) return
        val book = ReadBook.book ?: return
        if (result.bookUrl.isNotEmpty() && result.bookUrl != book.bookUrl) return
        fun applyResult(target: SearchResult) {
            if (generation != searchNavigationGeneration || ReadBook.book !== book ||
                _uiState.value.searchContentQuery != query ||
                _uiState.value.searchResultList.getOrNull(_uiState.value.searchResultIndex) != result
            ) return
            ReadBook.durChapterIndex = result.chapterIndex
            ReadBook.durChapterPos = target.queryIndexInEngine
            _uiState.update { state ->
                syncFromReadBook(state).copy(
                    searchResultList = state.searchResultList.map {
                        if (it == result) it.copy(
                            queryIndexInEngine = target.queryIndexInEngine,
                            queryIndexInChapter = target.queryIndexInChapter,
                            matchLength = target.matchLength,
                            isTitleMatch = target.isTitleMatch,
                        ) else it
                    }.toImmutableList(),
                )
            }
        }
        if (result.queryIndexInEngine >= 0) {
            applyResult(result)
            return
        }
        searchNavigationJob = viewModelScope.launch {
            try {
                val relocated = relocateSearchResult(book, result, query)
                    ?: return@launch
                applyResult(relocated)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (generation == searchNavigationGeneration && ReadBook.book === book) {
                    _effects.tryEmit(
                        ReadBookEffect.ShowToast(
                            error.localizedMessage ?: context.getString(R.string.search_location_failed)
                        )
                    )
                }
            }
        }
    }

    fun reverseRemoveSameTitle() {
        execute {
            val book = ReadBook.book ?: return@execute
            // C4：桥数据承载当前章与开关态（旧 curTextChapter 分支随排版链退役）
            val chapterIndex = ReadBook.composePageState?.chapterIndex
                ?: ReadBook.durChapterIndex
            val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, chapterIndex)
                ?: return@execute
            BookHelp.setRemoveSameTitle(
                book, chapter, !ReadBook.composeSameTitleRemoved
            )
            ReadBook.composeSameTitleRemoved = !ReadBook.composeSameTitleRemoved
            ReadBook.loadContent(ReadBook.durChapterIndex)
        }
    }

    fun refreshImage(src: String) {
        execute {
            ReadBook.book?.let { book ->
                val vFile = BookHelp.getImage(book, src)
                ImageProvider.bitmapLruCache.remove(vFile.absolutePath)
                vFile.delete()
            }
        }.onFinally {
            ReadBook.loadContent(false)
        }
    }

    fun saveImage(src: String?) {
        src ?: return
        val book = ReadBook.book ?: return

        execute {
            val image = BookHelp.getImage(book, src)
            val byteArray = image.readBytes()
            val success = ImageSaveUtils.saveImageToGallery(
                context,
                byteArray,
                folderName = "Legado"
            )
            if (!success) throw NoStackTraceException("保存到相册失败")
        }.onError {
            context.toastOnUi(
                context.getString(
                    R.string.ui_msg_save_image_failed_reason,
                    it.localizedMessage ?: context.getString(R.string.unknown_error),
                )
            )
        }.onSuccess {
            context.toastOnUi(R.string.saved_to_album)
        }
    }

    fun replaceRuleChanged() {
        execute {
            ReadBook.book?.let {
                ContentProcessor.get(it.name, it.origin).upReplaceRules()
                ReadBook.loadContent(resetPageOffset = false)
            }
        }
    }

    private fun changeReplaceRule(enabled: Boolean) {
        ReadBook.book?.let {
            it.setUseReplaceRule(enabled)
            ReadBook.saveRead()
            replaceRuleChanged()
        }
    }

    private fun saveBookmark(bookmark: Bookmark) {
        viewModelScope.launch(IO) {
            appDb.bookmarkDao.insert(bookmark)
            _uiState.update {
                it.copy(
                    activeSheet = null,
                    menuState = ReadBookMenuState(),
                )
            }
        }
    }

    private fun deleteBookmark(bookmark: Bookmark) {
        viewModelScope.launch(IO) {
            appDb.bookmarkDao.delete(bookmark)
            _uiState.update {
                it.copy(
                    activeSheet = null,
                    menuState = ReadBookMenuState(),
                )
            }
        }
    }

    private fun openReadMenuRoute(route: ReadBookMenuRoute) {
        _uiState.update {
            it.copy(
                menuState = ReadBookMenuState(
                    visible = true,
                    routeStack = kotlinx.collections.immutable.persistentListOf(
                        ReadBookMenuRoute.Main,
                        route,
                    ),
                ),
            )
        }
    }

    @Suppress("LongMethod")
    private fun handleConfigUpdate(update: ConfigUpdate) {
        when (update) {
            // --- Text style ---
            is ConfigUpdate.TextSize -> ReadBookConfig.textSize = update.value
            is ConfigUpdate.LetterSpacing -> ReadBookConfig.letterSpacing = update.value
            is ConfigUpdate.LineSpacing -> ReadBookConfig.lineSpacingExtra = update.value
            is ConfigUpdate.ParagraphSpacing -> ReadBookConfig.paragraphSpacing = update.value
            is ConfigUpdate.ParagraphIndent -> ReadBookConfig.paragraphIndent = update.value
            is ConfigUpdate.TextItalic -> ReadBookConfig.textItalic = update.value
            is ConfigUpdate.TextBold -> ReadBookConfig.textBold = update.value
            is ConfigUpdate.TextColor -> ReadBookConfig.durConfig.setCurTextColor(update.color)
            is ConfigUpdate.TextAccentColor -> ReadBookConfig.durConfig.setCurTextAccentColor(update.color)
            is ConfigUpdate.SecondaryFont -> ReadBookConfig.secondaryFont = update.path
            is ConfigUpdate.SecondaryTextColor -> {
                if (ReadStyleResolver.isNightTheme()) {
                    ReadBookConfig.secondaryTextColorNight = update.color
                } else {
                    ReadBookConfig.secondaryTextColor = update.color
                }
            }
            is ConfigUpdate.SecondaryTextSize -> ReadBookConfig.secondaryTextSize = update.value
            is ConfigUpdate.SecondaryTextBold -> ReadBookConfig.secondaryTextBold = update.value
            is ConfigUpdate.SecondaryTextItalic -> ReadBookConfig.secondaryTextItalic = update.value

            // --- Title style ---
            is ConfigUpdate.TitleMode -> ReadBookConfig.titleMode = update.value
            is ConfigUpdate.TitleBold -> ReadBookConfig.titleBold = update.value
            is ConfigUpdate.TitleSegScaling -> ReadBookConfig.titleSegScaling = update.value
            is ConfigUpdate.TitleLineSpacingExtra -> ReadBookConfig.titleLineSpacingExtra = update.value
            is ConfigUpdate.TitleLineSpacingSub -> ReadBookConfig.titleLineSpacingSub = update.value
            is ConfigUpdate.TitleSize -> ReadBookConfig.titleSize = update.value
            is ConfigUpdate.TitleTopSpacing -> ReadBookConfig.titleTopSpacing = update.value
            is ConfigUpdate.TitleBottomSpacing -> ReadBookConfig.titleBottomSpacing = update.value
            is ConfigUpdate.TitleColor -> ReadBookConfig.titleColor = update.color
            is ConfigUpdate.TitleFont -> ReadBookConfig.titleFont = update.path
            is ConfigUpdate.TitleSegType -> ReadBookConfig.titleSegType = update.value
            is ConfigUpdate.TitleSegDistance -> ReadBookConfig.titleSegDistance = update.value
            is ConfigUpdate.TitleSegFlag -> ReadBookConfig.titleSegFlag = update.value

            // --- Header / footer tips ---
            is ConfigUpdate.HeaderMode -> ReadBookConfig.headerMode = update.value
            is ConfigUpdate.FooterMode -> ReadBookConfig.footerMode = update.value
            is ConfigUpdate.TipHeaderLeft -> {
                ReadBookConfig.tipHeaderLeft = update.value
                ReadBook.updateWholeBookPageDemand()
            }
            is ConfigUpdate.TipHeaderMiddle -> {
                ReadBookConfig.tipHeaderMiddle = update.value
                ReadBook.updateWholeBookPageDemand()
            }
            is ConfigUpdate.TipHeaderRight -> {
                ReadBookConfig.tipHeaderRight = update.value
                ReadBook.updateWholeBookPageDemand()
            }
            is ConfigUpdate.TipFooterLeft -> {
                ReadBookConfig.tipFooterLeft = update.value
                ReadBook.updateWholeBookPageDemand()
            }
            is ConfigUpdate.TipFooterMiddle -> {
                ReadBookConfig.tipFooterMiddle = update.value
                ReadBook.updateWholeBookPageDemand()
            }
            is ConfigUpdate.TipFooterRight -> {
                ReadBookConfig.tipFooterRight = update.value
                ReadBook.updateWholeBookPageDemand()
            }
            is ConfigUpdate.CustomTipHeaderLeft -> ReadBookConfig.customTipHeaderLeft = update.value
            is ConfigUpdate.CustomTipHeaderMiddle -> ReadBookConfig.customTipHeaderMiddle = update.value
            is ConfigUpdate.CustomTipHeaderRight -> ReadBookConfig.customTipHeaderRight = update.value
            is ConfigUpdate.CustomTipFooterLeft -> ReadBookConfig.customTipFooterLeft = update.value
            is ConfigUpdate.CustomTipFooterMiddle -> ReadBookConfig.customTipFooterMiddle = update.value
            is ConfigUpdate.CustomTipFooterRight -> ReadBookConfig.customTipFooterRight = update.value
            is ConfigUpdate.HeaderFont -> ReadBookConfig.headerFont = update.path
            is ConfigUpdate.HeaderFontSize -> ReadBookConfig.headerFontSize = update.value
            is ConfigUpdate.TipHeaderColor -> ReadBookConfig.tipHeaderColor = update.color
            is ConfigUpdate.TipFooterColor -> ReadBookConfig.tipFooterColor = update.color
            is ConfigUpdate.TipDividerColor -> ReadBookConfig.tipDividerColor = update.color

            // --- Layout / style ---
            is ConfigUpdate.StyleSelect -> {
                ReadBookConfig.styleSelect = update.index
                viewModelScope.launch {
                    readSettingsRepository.setStyleSelect(ReadBookConfig.isComic, update.index)
                }
            }
            is ConfigUpdate.ShareLayout -> {
                ReadBookConfig.shareLayout = update.value
                viewModelScope.launch {
                    readSettingsRepository.setShareLayout(update.value)
                }
            }
            is ConfigUpdate.PageAnim -> ReadBookConfig.pageAnim = update.value
            is ConfigUpdate.PageAnimSpeed -> {
                val speed = update.value.coerceIn(0, 3)
                ReadBookConfig.durConfig.setPageAnimSpeed(speed)
                _uiState.update {
                    it.copy(styleConfig = it.styleConfig.copy(pageAnimSpeed = speed))
                }
            }

            // --- Menu appearance ---
            is ConfigUpdate.MenuBgColor -> {
                ReadBookConfig.readMenuBgColor = update.color
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuBgColor(update.color)
                }
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }
            is ConfigUpdate.MenuAccentColor -> {
                ReadBookConfig.readMenuAccentColor = update.color
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuAccentColor(update.color)
                }
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }
            is ConfigUpdate.MenuContainerColor -> {
                ReadBookConfig.readMenuContainerColor = update.color
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuContainerColor(update.color)
                }
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }
            is ConfigUpdate.MenuBgColorNight -> {
                ReadBookConfig.readMenuBgColorNight = update.color
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuBgColorNight(update.color)
                }
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }
            is ConfigUpdate.MenuAccentColorNight -> {
                ReadBookConfig.readMenuAccentColorNight = update.color
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuAccentColorNight(update.color)
                }
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }
            is ConfigUpdate.MenuContainerColorNight -> {
                ReadBookConfig.readMenuContainerColorNight = update.color
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuContainerColorNight(update.color)
                }
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }
            is ConfigUpdate.MenuColorMode -> {
                val value = update.value.coerceIn(0, 1)
                ReadBookConfig.readMenuColorMode = value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuColorMode(value)
                }
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }
            is ConfigUpdate.ReadBarStyle -> {
                val value = update.value.coerceIn(0, 2)
                ReadConfig.readBarStyle = value
                viewModelScope.launch {
                    readSettingsRepository.setReadBarStyle(value)
                }
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }

            // --- Menu bar border ---
            is ConfigUpdate.BorderWidth -> {
                ReadBookConfig.readMenuBorderWidth = update.value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuBorderWidth(update.value)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readMenuBorderWidth = update.value)) }
            }
            is ConfigUpdate.BorderColor -> {
                ReadBookConfig.readMenuBorderColor = update.color
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuBorderColor(update.color)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readMenuBorderColor = update.color)) }
            }
            is ConfigUpdate.BorderColorNight -> {
                ReadBookConfig.readMenuBorderColorNight = update.color
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuBorderColorNight(update.color)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readMenuBorderColorNight = update.color)) }
            }

            // --- Shadow ---
            is ConfigUpdate.TextShadow -> ReadBookConfig.textShadow = update.value
            is ConfigUpdate.ShadowRadius -> ReadBookConfig.shadowRadius = update.value
            is ConfigUpdate.ShadowDx -> ReadBookConfig.shadowDx = update.value
            is ConfigUpdate.ShadowDy -> ReadBookConfig.shadowDy = update.value
            is ConfigUpdate.ShadowColor -> ReadBookConfig.durConfig.setCurShadColor(update.color)

            // --- Underline ---
            is ConfigUpdate.Underline -> ReadBookConfig.underline = update.value
            is ConfigUpdate.DottedLine -> ReadBookConfig.dottedLine = update.value
            is ConfigUpdate.UnderlineExtend -> ReadBookConfig.underlineExtend = update.value
            is ConfigUpdate.UnderlineHeight -> ReadBookConfig.underlineHeight = update.value
            is ConfigUpdate.UnderlinePadding -> ReadBookConfig.underlinePadding = update.value
            is ConfigUpdate.DottedBase -> ReadBookConfig.durConfig.dottedBase = update.value
            is ConfigUpdate.DottedRatio -> ReadBookConfig.durConfig.dottedRatio = update.value
            is ConfigUpdate.UnderlineColor -> ReadBookConfig.durConfig.setUnderlineColor(update.color)

            // --- Body padding ---
            is ConfigUpdate.PaddingTop -> ReadBookConfig.paddingTop = update.value
            is ConfigUpdate.PaddingBottom -> ReadBookConfig.paddingBottom = update.value
            is ConfigUpdate.PaddingLeft -> ReadBookConfig.paddingLeft = update.value
            is ConfigUpdate.PaddingRight -> ReadBookConfig.paddingRight = update.value

            // --- Header padding ---
            is ConfigUpdate.HeaderPaddingTop -> ReadBookConfig.headerPaddingTop = update.value
            is ConfigUpdate.HeaderPaddingBottom -> ReadBookConfig.headerPaddingBottom = update.value
            is ConfigUpdate.HeaderPaddingLeft -> ReadBookConfig.headerPaddingLeft = update.value
            is ConfigUpdate.HeaderPaddingRight -> ReadBookConfig.headerPaddingRight = update.value
            is ConfigUpdate.ShowHeaderLine -> ReadBookConfig.showHeaderLine = update.value

            // --- Footer padding ---
            is ConfigUpdate.FooterPaddingTop -> ReadBookConfig.footerPaddingTop = update.value
            is ConfigUpdate.FooterPaddingBottom -> ReadBookConfig.footerPaddingBottom = update.value
            is ConfigUpdate.FooterPaddingLeft -> ReadBookConfig.footerPaddingLeft = update.value
            is ConfigUpdate.FooterPaddingRight -> ReadBookConfig.footerPaddingRight = update.value
            is ConfigUpdate.ShowFooterLine -> ReadBookConfig.showFooterLine = update.value

            // --- Background / display ---
            is ConfigUpdate.BgStr -> ReadBookConfig.durConfig.bgStr = update.value
            is ConfigUpdate.BgStrNight -> ReadBookConfig.durConfig.bgStrNight = update.value
            is ConfigUpdate.BgStrEInk -> ReadBookConfig.durConfig.bgStrEInk = update.value
            is ConfigUpdate.BgType -> ReadBookConfig.durConfig.bgType = update.value
            is ConfigUpdate.BgTypeNight -> ReadBookConfig.durConfig.bgTypeNight = update.value
            is ConfigUpdate.BgTypeEInk -> ReadBookConfig.durConfig.bgTypeEInk = update.value
            is ConfigUpdate.BgAlpha -> ReadBookConfig.bgAlpha = update.value
            is ConfigUpdate.StatusIconDark -> ReadBookConfig.durConfig.setCurStatusIconDark(update.value)
            is ConfigUpdate.StyleName -> readBookStyleConfigRepository.renameCurrentStyle(update.value)
            is ConfigUpdate.MenuIconShowText -> {
                ReadBookConfig.readMenuIconShowText = update.value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuIconShowText(update.value)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readMenuIconShowText = update.value)) }
            }
            is ConfigUpdate.MenuIconStyle -> {
                val value = update.value.coerceIn(0, 2)
                ReadBookConfig.readMenuIconStyle = value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuIconStyle(value)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readMenuIconStyle = value)) }
            }
            is ConfigUpdate.MenuIconItemsPerRow -> {
                val value = update.value.coerceIn(2, 8)
                ReadBookConfig.readMenuIconItemsPerRow = value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuIconItemsPerRow(value)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readMenuIconItemsPerRow = value)) }
            }
            is ConfigUpdate.MenuIconRowCount -> {
                val value = update.value.coerceIn(1, 2)
                ReadBookConfig.readMenuIconRowCount = value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuIconRowCount(value)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readMenuIconRowCount = value)) }
            }
            is ConfigUpdate.MenuBottomCornerRadius -> {
                val value = update.value.coerceIn(0, 32)
                ReadBookConfig.readMenuBottomCornerRadius = value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuBottomCornerRadius(value)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readMenuBottomCornerRadius = value)) }
            }
            is ConfigUpdate.FloatingBottomBar -> {
                ReadBookConfig.readMenuFloatingBottomBar = update.value
                val needsBlurFallback = !update.value &&
                        ReadBookConfig.readMenuBottomBarBlurMode == ReadMenuBlurMode.LiquidGlass
                if (needsBlurFallback) {
                    ReadBookConfig.readMenuBottomBarBlurMode = ReadMenuBlurMode.Haze
                }
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuFloatingBottomBar(update.value)
                    if (needsBlurFallback) {
                        readSettingsRepository.setReadMenuBottomBarBlurMode(ReadMenuBlurMode.Haze)
                    }
                }
                _uiState.update {
                    it.copy(
                        menuConfig = it.menuConfig.copy(
                            readMenuFloatingBottomBar = update.value,
                            readMenuBottomBarBlurMode = if (needsBlurFallback) ReadMenuBlurMode.Haze
                            else it.menuConfig.readMenuBottomBarBlurMode,
                        )
                    )
                }
            }
            is ConfigUpdate.ShowMenuIcon -> {
                ReadBookConfig.showMenuIcon = update.value
                viewModelScope.launch {
                    readSettingsRepository.setShowMenuIcon(update.value)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(showMenuIcon = update.value)) }
            }
            is ConfigUpdate.MenuTopBarBlurMode -> {
                val mode = update.value.coerceIn(0, 2).let {
                    if (it == ReadMenuBlurMode.LiquidGlass) ReadMenuBlurMode.Haze else it
                }
                ReadBookConfig.readMenuTopBarBlurMode = mode
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuTopBarBlurMode(mode)
                }
                _uiState.update {
                    it.copy(menuConfig = it.menuConfig.copy(readMenuTopBarBlurMode = mode))
                }
            }

            is ConfigUpdate.MenuBottomBarBlurMode -> {
                val mode = update.value.coerceIn(0, 2)
                ReadBookConfig.readMenuBottomBarBlurMode = mode
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuBottomBarBlurMode(mode)
                }
                _uiState.update {
                    it.copy(menuConfig = it.menuConfig.copy(readMenuBottomBarBlurMode = mode))
                }
            }

            is ConfigUpdate.MenuTopBarLiquidGlassButtons -> {
                ReadBookConfig.readMenuTopBarLiquidGlassButtons = update.value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuTopBarLiquidGlassButtons(update.value)
                }
                _uiState.update {
                    it.copy(menuConfig = it.menuConfig.copy(readMenuTopBarLiquidGlassButtons = update.value))
                }
            }

            is ConfigUpdate.MenuFloatingIconLiquidGlass -> {
                ReadBookConfig.readMenuFloatingIconLiquidGlass = update.value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuFloatingIconLiquidGlass(update.value)
                }
                _uiState.update {
                    it.copy(menuConfig = it.menuConfig.copy(readMenuFloatingIconLiquidGlass = update.value))
                }
            }

            is ConfigUpdate.MenuTopBarTitleCapsule -> {
                ReadBookConfig.readMenuTopBarTitleCapsule = update.value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuTopBarTitleCapsule(update.value)
                }
                _uiState.update {
                    it.copy(menuConfig = it.menuConfig.copy(readMenuTopBarTitleCapsule = update.value))
                }
            }

            is ConfigUpdate.MenuBottomBarLiquidGlassButtons -> {
                ReadBookConfig.readMenuBottomBarLiquidGlassButtons = update.value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuBottomBarLiquidGlassButtons(update.value)
                }
                _uiState.update {
                    it.copy(menuConfig = it.menuConfig.copy(readMenuBottomBarLiquidGlassButtons = update.value))
                }
            }

            is ConfigUpdate.MenuTopBarBlurSelection -> {
                val mode = update.mode.coerceIn(0, 2).let {
                    if (it == ReadMenuBlurMode.LiquidGlass) ReadMenuBlurMode.Haze else it
                }
                val style = update.style.coerceIn(0, 1)
                ReadBookConfig.readMenuTopBarBlurMode = mode
                ReadBookConfig.readMenuTopBarBlurStyle = style
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuTopBarBlurMode(mode)
                    readSettingsRepository.setReadMenuTopBarBlurStyle(style)
                }
                _uiState.update {
                    it.copy(
                        menuConfig = it.menuConfig.copy(
                            readMenuTopBarBlurMode = mode,
                            readMenuTopBarBlurStyle = style,
                        )
                    )
                }
            }

            is ConfigUpdate.MenuBottomBarBlurStyle -> {
                val style = update.value.coerceIn(0, 1)
                ReadBookConfig.readMenuBottomBarBlurStyle = style
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuBottomBarBlurStyle(style)
                }
                _uiState.update {
                    it.copy(menuConfig = it.menuConfig.copy(readMenuBottomBarBlurStyle = style))
                }
            }
            is ConfigUpdate.MenuBlurRadius -> {
                ReadBookConfig.readMenuBlurRadius = update.value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuBlurRadius(update.value)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readMenuBlurRadius = update.value)) }
            }
            is ConfigUpdate.MenuBlurAlpha -> {
                ReadBookConfig.readMenuBlurAlpha = update.value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuBlurAlpha(update.value)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readMenuBlurAlpha = update.value)) }
            }
            is ConfigUpdate.MenuBlurColor -> {
                ReadBookConfig.readMenuBlurColor = update.color
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuBlurColor(update.color)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readMenuBlurColor = update.color)) }
            }
            is ConfigUpdate.MenuPaletteStyle -> {
                ReadBookConfig.readMenuPaletteStyle = update.value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuPaletteStyle(update.value)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readMenuPaletteStyle = update.value)) }
            }
            is ConfigUpdate.MenuLensRadius -> {
                ReadBookConfig.readMenuLensRadius = update.value
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuLensRadius(update.value)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readMenuLensRadius = update.value)) }
            }
            is ConfigUpdate.MenuCustomIcon -> {
                val icons = ReadBookConfig.readMenuCustomIcons.toMutableMap()
                if (update.path.isBlank()) {
                    icons.remove(update.id)?.let { path ->
                        runCatching { java.io.File(path).delete() }
                    }
                } else {
                    icons[update.id] = update.path
                }
                ReadBookConfig.readMenuCustomIcons = icons
                viewModelScope.launch {
                    readSettingsRepository.setReadMenuCustomIcons(
                        ReadBookConfig.encodeReadMenuCustomIcons(icons)
                    )
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(readMenuCustomIcons = icons.toImmutableMap())) }
            }
            is ConfigUpdate.TitleBarCustomIcon -> {
                val icons = ReadBookConfig.titleBarCustomIcons.toMutableMap()
                if (update.path.isBlank()) {
                    icons.remove(update.id)?.let { path ->
                        runCatching { java.io.File(path).delete() }
                    }
                } else {
                    icons[update.id] = update.path
                }
                ReadBookConfig.titleBarCustomIcons = icons
                viewModelScope.launch {
                    readSettingsRepository.setTitleBarCustomIcons(
                        ReadBookConfig.encodeReadMenuCustomIcons(icons)
                    )
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(titleBarCustomIcons = icons.toImmutableMap())) }
            }
            is ConfigUpdate.TitleBarIconPosition -> {
                ReadBookConfig.titleBarIconPosition = update.value
                viewModelScope.launch {
                    readSettingsRepository.setTitleBarIconPosition(update.value)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(titleBarIconPosition = update.value)) }
            }
            is ConfigUpdate.ShowTitleBarIcons -> {
                ReadBookConfig.showTitleBarIcons = update.value
                viewModelScope.launch {
                    readSettingsRepository.setShowTitleBarIcons(update.value)
                }
                _uiState.update { it.copy(menuConfig = it.menuConfig.copy(showTitleBarIcons = update.value)) }
            }

            // --- System UI (also persists to DataStore) ---
            is ConfigUpdate.HideStatusBar -> {
                ReadBookConfig.hideStatusBar = update.value
                viewModelScope.launch {
                    readSettingsRepository.setHideStatusBar(update.value)
                }
            }
            is ConfigUpdate.HideNavigationBar -> {
                ReadBookConfig.hideNavigationBar = update.value
                viewModelScope.launch {
                    readSettingsRepository.setHideNavigationBar(update.value)
                }
            }

            // --- Display toggles ---
            is ConfigUpdate.PaddingDisplayCutouts -> {
                ReadConfig.paddingDisplayCutouts = update.value
                viewModelScope.launch {
                    readSettingsRepository.setPaddingDisplayCutouts(update.value)
                }
            }
            is ConfigUpdate.TitleBarMode -> {
                ReadConfig.titleBarMode = update.value
                viewModelScope.launch {
                    readSettingsRepository.setTitleBarMode(update.value)
                }
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }
            is ConfigUpdate.ReadBodyToLh -> {
                ReadBookConfig.readBodyToLh = update.value
                viewModelScope.launch {
                    readSettingsRepository.setReadBodyToLh(update.value)
                }
            }
            is ConfigUpdate.TextFullJustify -> {
                ReadBookConfig.textFullJustify = update.value
                viewModelScope.launch {
                    readSettingsRepository.setTextFullJustify(update.value)
                }
            }
            is ConfigUpdate.TextBottomJustify -> {
                ReadBookConfig.textBottomJustify = update.value
                viewModelScope.launch {
                    readSettingsRepository.setTextBottomJustify(update.value)
                }
            }
            is ConfigUpdate.AdaptSpecialStyle -> {
                ReadConfig.adaptSpecialStyle = update.value
                viewModelScope.launch {
                    readSettingsRepository.setAdaptSpecialStyle(update.value)
                }
            }
            is ConfigUpdate.UseZhLayout -> {
                ReadBookConfig.useZhLayout = update.value
                viewModelScope.launch {
                    readSettingsRepository.setUseZhLayout(update.value)
                }
            }
            is ConfigUpdate.ShowBrightnessView -> {
                ReadBookConfig.showBrightnessView = update.value
                viewModelScope.launch {
                    readSettingsRepository.setShowBrightnessView(update.value)
                }
                _uiState.update {
                    it.copy(menuConfig = it.menuConfig.copy(showBrightnessView = update.value))
                }
                postEvent(PreferKey.showBrightnessView, "")
            }

            is ConfigUpdate.BrightnessVwPos -> {
                ReadBookConfig.brightnessVwPos = update.value
                viewModelScope.launch {
                    readSettingsRepository.setBrightnessVwPos(update.value)
                }
                _uiState.update {
                    it.copy(menuConfig = it.menuConfig.copy(brightnessVwPos = update.value))
                }
            }

            is ConfigUpdate.BrightnessAuto -> {
                ReadBookConfig.brightnessAuto = update.value
                _uiState.update {
                    it.copy(menuConfig = it.menuConfig.copy(brightnessAuto = update.value))
                }
                viewModelScope.launch {
                    readSettingsRepository.setBrightnessAuto(update.value)
                }
                _effects.tryEmit(
                    ReadBookEffect.ToggleBrightnessAuto(
                        update.value,
                        _uiState.value.menuConfig.readBrightness
                    )
                )
            }
            is ConfigUpdate.UseUnderlineGlobal -> {
                ReadConfig.useUnderline = update.value
                viewModelScope.launch {
                    readSettingsRepository.setUseUnderline(update.value)
                }
            }
            is ConfigUpdate.ReadSliderMode -> {
                ReadBookConfig.readSliderMode = update.value
                viewModelScope.launch {
                    readSettingsRepository.setReadSliderMode(update.value)
                }
                _uiState.update {
                    it.copy(menuConfig = it.menuConfig.copy(readSliderMode = update.value))
                }
            }
            is ConfigUpdate.DoubleHorizontalPage -> {
                ReadConfig.doubleHorizontalPage = update.value
                viewModelScope.launch {
                    readSettingsRepository.setDoubleHorizontalPage(update.value)
                }
            }
            is ConfigUpdate.ProgressBarBehavior -> {
                ReadConfig.progressBarBehavior = update.value
                viewModelScope.launch {
                    readSettingsRepository.setProgressBarBehavior(update.value)
                }
                _uiState.update { it.copy(styleConfig = buildStyleConfig()) }
            }
            is ConfigUpdate.MouseWheelPage -> {
                ReadConfig.mouseWheelPage = update.value
                viewModelScope.launch {
                    readSettingsRepository.setMouseWheelPage(update.value)
                }
            }
            is ConfigUpdate.VolumeKeyPage -> {
                ReadConfig.volumeKeyPage = update.value
                viewModelScope.launch {
                    readSettingsRepository.setVolumeKeyPage(update.value)
                }
            }
            is ConfigUpdate.VolumeKeyPageOnPlay -> {
                ReadConfig.volumeKeyPageOnPlay = update.value
                viewModelScope.launch {
                    readSettingsRepository.setVolumeKeyPageOnPlay(update.value)
                }
            }
            is ConfigUpdate.KeyPageOnLongPress -> {
                ReadConfig.keyPageOnLongPress = update.value
                viewModelScope.launch {
                    readSettingsRepository.setKeyPageOnLongPress(update.value)
                }
            }
            is ConfigUpdate.SliderVibrator -> {
                ReadConfig.sliderVibrator = update.value
                viewModelScope.launch {
                    readSettingsRepository.setSliderVibrator(update.value)
                }
            }
            is ConfigUpdate.SelectVibrator -> {
                ReadConfig.selectVibrator = update.value
                viewModelScope.launch {
                    readSettingsRepository.setSelectVibrator(update.value)
                }
            }

            is ConfigUpdate.AutoSuggestDayNight -> {
                ReadConfig.autoSuggestDayNight = update.value
                viewModelScope.launch {
                    readSettingsRepository.setAutoSuggestDayNight(update.value)
                }
            }
            is ConfigUpdate.SelectText -> {
                ReadConfig.selectText = update.value
                viewModelScope.launch {
                    readSettingsRepository.setSelectText(update.value)
                }
                _effects.tryEmit(ReadBookEffect.UpTextSelectAble(update.value))
            }
            is ConfigUpdate.SwipeToAddBookmark -> {
                ReadConfig.swipeToAddBookmark = update.value
                viewModelScope.launch {
                    readSettingsRepository.setSwipeToAddBookmark(update.value)
                }
            }
            is ConfigUpdate.BookmarkBadgeImage -> {
                ReadConfig.bookmarkBadgeImage = update.value
                viewModelScope.launch { readSettingsRepository.setBookmarkBadgeImage(update.value) }
                _effects.tryEmit(ReadBookEffect.UpBookmarkBadge)
            }
            is ConfigUpdate.BookmarkBadgeSize -> {
                ReadConfig.bookmarkBadgeSize = update.value
                viewModelScope.launch { readSettingsRepository.setBookmarkBadgeSize(update.value) }
                _effects.tryEmit(ReadBookEffect.UpBookmarkBadge)
            }
            is ConfigUpdate.BookmarkBadgePosition -> {
                ReadConfig.bookmarkBadgePosition = update.value
                viewModelScope.launch { readSettingsRepository.setBookmarkBadgePosition(update.value) }
                _effects.tryEmit(ReadBookEffect.UpBookmarkBadge)
            }
            is ConfigUpdate.BookmarkBadgeOffsetX -> {
                ReadConfig.bookmarkBadgeOffsetX = update.value
                viewModelScope.launch { readSettingsRepository.setBookmarkBadgeOffsetX(update.value) }
                _effects.tryEmit(ReadBookEffect.UpBookmarkBadge)
            }
            is ConfigUpdate.BookmarkBadgeOffsetY -> {
                ReadConfig.bookmarkBadgeOffsetY = update.value
                viewModelScope.launch { readSettingsRepository.setBookmarkBadgeOffsetY(update.value) }
                _effects.tryEmit(ReadBookEffect.UpBookmarkBadge)
            }
            is ConfigUpdate.NoAnimScrollPage -> {
                ReadConfig.noAnimScrollPage = update.value
                viewModelScope.launch {
                    readSettingsRepository.setNoAnimScrollPage(update.value)
                }
                _effects.tryEmit(ReadBookEffect.UpPageAnim(upRecorder = false))
            }
            is ConfigUpdate.OptimizeRender -> {
                ReadConfig.optimizeRender = update.value
                viewModelScope.launch {
                    readSettingsRepository.setOptimizeRender(update.value)
                }
            }
            is ConfigUpdate.ShowImageLink -> {
                ReadConfig.showImageLink = update.value
                viewModelScope.launch {
                    readSettingsRepository.setShowImageLink(update.value)
                }
            }
            is ConfigUpdate.ClickImgWay -> {
                ReadConfig.clickImgWay = update.value
                viewModelScope.launch {
                    readSettingsRepository.setClickImgWay(update.value)
                }
            }
            is ConfigUpdate.DisableReturnKey -> {
                ReadConfig.disableReturnKey = update.value
                viewModelScope.launch {
                    readSettingsRepository.setDisableReturnKey(update.value)
                }
            }
            is ConfigUpdate.ExpandTextMenu -> {
                ReadConfig.expandTextMenu = update.value
                viewModelScope.launch {
                    readSettingsRepository.setExpandTextMenu(update.value)
                }
            }
            is ConfigUpdate.ShowSelectMenuIcon -> {
                ReadConfig.showSelectMenuIcon = update.value
                viewModelScope.launch {
                    readSettingsRepository.setShowSelectMenuIcon(update.value)
                }
            }
            is ConfigUpdate.TextSelectMenuFilter -> {
                ReadConfig.textSelectMenuFilter = update.value
                viewModelScope.launch {
                    readSettingsRepository.setTextSelectMenuFilter(update.value)
                }
            }
            is ConfigUpdate.ExternalDictDirectLaunch -> {
                ReadConfig.externalDictDirectLaunch = update.value
                viewModelScope.launch {
                    readSettingsRepository.setExternalDictDirectLaunch(update.value)
                }
            }
            is ConfigUpdate.ExternalDictApp -> {
                ReadConfig.externalDictApp = update.value
                viewModelScope.launch {
                    readSettingsRepository.setExternalDictApp(update.value)
                }
            }
            is ConfigUpdate.ShowReadTitleAddition -> {
                ReadConfig.showReadTitleAddition = update.value
                viewModelScope.launch {
                    readSettingsRepository.setShowReadTitleAddition(update.value)
                }
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }

            // --- Auto read ---
            is ConfigUpdate.AutoReadSpeed -> {
                ReadBookConfig.autoReadSpeed = update.value
                viewModelScope.launch {
                    readSettingsRepository.setAutoReadSpeed(update.value)
                }
            }

            // --- Chinese converter ---
            is ConfigUpdate.ChineseConverterType -> {
                ReadConfig.chineseConverterType = update.value
                viewModelScope.launch {
                    readSettingsRepository.setChineseConverterType(update.value)
                }
            }
        }

        // Notify rendering layer
        if (update.actions.isNotEmpty()) {
            _uiState.update { it.copy(styleConfig = buildStyleConfig()) }
            _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(update.actions))
        } else {
            _uiState.update { it.copy(styleConfig = buildStyleConfig()) }
        }
    }

    private fun loadHighlightRules() {
        val configName = ReadBookConfig.durConfig.name
        _uiState.update {
            it.copy(
                highlightRuleConfig = it.highlightRuleConfig.copy(
                    rules = highlightRuleRepository.load(configName).toImmutableList(),
                    editingRule = null,
                    showNewRule = false,
                    deleteRule = null,
                ),
            )
        }
    }

    private fun saveHighlightRules(rules: List<HighlightRule>) {
        val configName = ReadBookConfig.durConfig.name
        val sanitizedRules = rules.map(highlightRuleRepository::sanitizeRule)
        highlightRuleRepository.save(configName, sanitizedRules)
        _uiState.update {
            it.copy(
                highlightRuleConfig = it.highlightRuleConfig.copy(
                    rules = highlightRuleRepository.load(configName).toImmutableList(),
                    editingRule = null,
                    showNewRule = false,
                    deleteRule = null,
                ),
            )
        }
        _effects.tryEmit(
            ReadBookEffect.UpdateReadViewConfig(
                setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
            )
        )
    }

    private fun deletePendingHighlightRule() {
        val rule = _uiState.value.highlightRuleConfig.deleteRule ?: return
        val configName = ReadBookConfig.durConfig.name
        highlightRuleRepository.delete(rule)
        _uiState.update {
            it.copy(
                highlightRuleConfig = it.highlightRuleConfig.copy(
                    rules = highlightRuleRepository.load(configName).toImmutableList(),
                    deleteRule = null,
                ),
            )
        }
        _effects.tryEmit(
            ReadBookEffect.UpdateReadViewConfig(
                setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
            )
        )
    }

    private fun saveMenuCustomIcon(id: String, uri: Uri) {
        execute {
            val iconFile = java.io.File(context.filesDir, "read_menu_icons/$id.png")
            iconFile.parentFile?.mkdirs()
            context.contentResolver.openInputStream(uri)?.use { input ->
                iconFile.outputStream().use { output -> input.copyTo(output) }
            }
            handleConfigUpdate(ConfigUpdate.MenuCustomIcon(id, iconFile.absolutePath))
        }
    }

    private fun saveTitleBarCustomIcon(id: String, uri: Uri) {
        execute {
            val iconFile = java.io.File(context.filesDir, "title_bar_icons/$id.png")
            iconFile.parentFile?.mkdirs()
            context.contentResolver.openInputStream(uri)?.use { input ->
                iconFile.outputStream().use { output -> input.copyTo(output) }
            }
            handleConfigUpdate(ConfigUpdate.TitleBarCustomIcon(id, iconFile.absolutePath))
        }
    }

    private fun saveBookmarkBadgeImage(uri: Uri) {
        execute {
            val badgeFile = java.io.File(context.filesDir, "bookmark_badges/custom")
            badgeFile.parentFile?.mkdirs()
            context.contentResolver.openInputStream(uri)?.use { input ->
                badgeFile.outputStream().use { output -> input.copyTo(output) }
            }
            handleConfigUpdate(ConfigUpdate.BookmarkBadgeImage(badgeFile.absolutePath))
        }
    }

    private fun clearBookmarkBadgeImage() {
        java.io.File(context.filesDir, "bookmark_badges/custom").delete()
        handleConfigUpdate(ConfigUpdate.BookmarkBadgeImage(""))
    }

    private fun selectFont(path: String) {
        ReadBookConfig.textFont = path
        _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
            setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.UpdateStyle)
        ))
    }

    private fun selectTitleFont(path: String) {
        ReadBookConfig.titleFont = path
        _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
            setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.UpdateStyle)
        ))
    }

    private fun selectSecondaryFont(path: String) {
        ReadBookConfig.secondaryFont = path
        _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
            setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent, ConfigUpdateAction.UpdateStyle)
        ))
    }

    private fun toggleDayNight() {
        val nextMode = if (ReadConfig.isNightTheme) "1" else "2"
        ThemeConfig.themeMode = nextMode
        _uiState.update { it.copy(styleConfig = buildStyleConfig()) }
        _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
            setOf(
                ConfigUpdateAction.UpdateBackground,
                ConfigUpdateAction.UpdateStyle,
                ConfigUpdateAction.UpdateContent,
                ConfigUpdateAction.UpdateSystemUi
            )
        ))
        postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
    }

    private fun applyReadStyleBackgroundImage(uri: Uri) {
        viewModelScope.launch(IO) {
            runCatching {
                val name = queryDisplayName(uri)
                val path = context.contentResolver.openInputStream(uri)?.use {
                    readBookStyleConfigRepository.saveBackgroundImage(it, name)
                } ?: throw FileNotFoundException(uri.toString())
                readBookStyleConfigRepository.setCurrentBackgroundImage(path)
                _uiState.update { it.copy(styleConfig = buildStyleConfig()) }
                _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                    setOf(ConfigUpdateAction.UpdateBackground)
                ))
                context.getString(R.string.success)
            }.onSuccess { message ->
                _effects.tryEmit(ReadBookEffect.ShowToast(message))
            }.onFailure { throwable ->
                AppLog.put("选择阅读背景图失败", throwable)
                _effects.tryEmit(ReadBookEffect.LongToast(throwable.localizedMessage ?: context.getString(R.string.error)))
            }
        }
    }

    private fun applyReadStyleBackgroundImageForMode(uri: Uri, isNight: Boolean) {
        viewModelScope.launch(IO) {
            runCatching {
                val name = queryDisplayName(uri)
                val path = context.contentResolver.openInputStream(uri)?.use {
                    readBookStyleConfigRepository.saveBackgroundImage(it, name)
                } ?: throw FileNotFoundException(uri.toString())
                readBookStyleConfigRepository.setCurrentBackgroundImageForMode(path, isNight)
                _uiState.update { it.copy(styleConfig = buildStyleConfig()) }
                _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                    setOf(ConfigUpdateAction.UpdateBackground)
                ))
                context.getString(R.string.success)
            }.onSuccess { message ->
                _effects.tryEmit(ReadBookEffect.ShowToast(message))
            }.onFailure { throwable ->
                AppLog.put("选择阅读背景图失败", throwable)
                _effects.tryEmit(ReadBookEffect.LongToast(throwable.localizedMessage ?: context.getString(R.string.error)))
            }
        }
    }

    private fun updateThemeManager(reduce: ReadThemeManagerUiState.() -> ReadThemeManagerUiState) {
        _uiState.update { it.copy(themeManager = it.themeManager.reduce()) }
    }

    private fun refreshThemes(reload: Boolean = false) {
        val config = buildStyleConfig()
        val available = config.themeItems.filterNot { it.preset }.map { it.id }.toSet()
        _uiState.update {
            it.copy(styleConfig = config, themeManager = it.themeManager.copy(
                selectedIds = it.themeManager.selectedIds.intersect(available).toImmutableSet(),
                deleteIds = it.themeManager.deleteIds.intersect(available).toImmutableSet(),
            ))
        }
        if (reload) _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(setOf(
            ConfigUpdateAction.UpdateBackground, ConfigUpdateAction.UpdateStyle,
            ConfigUpdateAction.ReloadContent, ConfigUpdateAction.UpdatePageAnim,
        )))
    }

    private fun shareThemes(ids: Set<String>) {
        viewModelScope.launch(IO) {
            runCatching {
                themeTransferMutex.withLock {
                    val bytes = readBookStyleConfigRepository.exportStyles(ids)
                    java.io.File(context.cacheDir, "readThemes-${System.currentTimeMillis()}.zip")
                        .also { it.writeBytes(bytes) }
                }
            }.onSuccess { _effects.tryEmit(ReadBookEffect.ShareThemeFile(it)) }
                .onFailure { _effects.tryEmit(ReadBookEffect.LongToast(it.localizedMessage ?: context.getString(R.string.error))) }
        }
    }

    private fun importReadStyleConfig(uri: Uri) {
        val asNew = pendingThemeImportAsNew
        pendingThemeImportAsNew = null
        viewModelScope.launch(IO) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw FileNotFoundException(uri.toString())
                themeTransferMutex.withLock {
                    if (asNew == null) readBookStyleConfigRepository.importCurrentStyle(bytes)
                    else readBookStyleConfigRepository.importStyles(bytes, asNew)
                }
                refreshThemes()
                updateThemeManager { copy(query = "") }
                _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                    setOf(
                        ConfigUpdateAction.UpdateBackground,
                        ConfigUpdateAction.UpdateStyle,
                        ConfigUpdateAction.ReloadContent,
                        ConfigUpdateAction.UpdatePageAnim
                    )
                ))
                context.getString(R.string.success)
            }.onSuccess { message ->
                _effects.tryEmit(ReadBookEffect.ShowToast(message))
            }.onFailure { throwable ->
                AppLog.put("导入阅读样式失败", throwable)
                _effects.tryEmit(ReadBookEffect.LongToast(throwable.localizedMessage ?: context.getString(R.string.error)))
            }
        }
    }

    private fun exportReadStyleConfig(uri: Uri) {
        val ids = pendingThemeExportIds
        pendingThemeExportIds = null
        viewModelScope.launch(IO) {
            runCatching {
                val bytes = themeTransferMutex.withLock {
                    if (ids == null) readBookStyleConfigRepository.exportCurrentStyle()
                    else readBookStyleConfigRepository.exportStyles(ids)
                }
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw FileNotFoundException(uri.toString())
                context.getString(R.string.export_success)
            }.onSuccess { message ->
                _effects.tryEmit(ReadBookEffect.ShowToast(message))
            }.onFailure { throwable ->
                AppLog.put("导出阅读样式失败", throwable)
                _effects.tryEmit(ReadBookEffect.LongToast(throwable.localizedMessage ?: context.getString(R.string.error)))
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else {
                null
            }
        }
    }

    private fun colorSelected(dialogId: Int, color: Int) {
        ReadBookConfig.durConfig.apply {
            when (dialogId) {
                ReadBookColorPickerIds.SHADOW_COLOR -> {
                    setCurShadColor(color)
                    _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                        setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent, ConfigUpdateAction.InvalidateTextPage, ConfigUpdateAction.SubmitRenderTask)
                    ))
                }

                ReadBookColorPickerIds.TEXT_COLOR -> {
                    setCurTextColor(color)
                    _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                        setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent, ConfigUpdateAction.InvalidateTextPage, ConfigUpdateAction.SubmitRenderTask)
                    ))
                    if (ReadConfig.readBarStyleFollowPage) {
                        postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
                    }
                }

                ReadBookColorPickerIds.TEXT_ACCENT_COLOR -> {
                    setCurTextAccentColor(color)
                    _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                        setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent, ConfigUpdateAction.InvalidateTextPage, ConfigUpdateAction.SubmitRenderTask)
                    ))
                    if (ReadConfig.readBarStyleFollowPage) {
                        postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
                    }
                }

                ReadBookColorPickerIds.BG_COLOR -> {
                    setCurBg(0, "#${color.hexString}")
                    _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                        setOf(ConfigUpdateAction.UpdateBackground)
                    ))
                    if (ReadConfig.readBarStyleFollowPage) {
                        postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
                    }
                }

                ReadBookColorPickerIds.TIP_HEADER_COLOR -> {
                    ReadBookConfig.tipHeaderColor = color
                    postEvent(EventBus.TIP_COLOR, "")
                    _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                        setOf(ConfigUpdateAction.UpdateStyle)
                    ))
                }

                ReadBookColorPickerIds.TIP_FOOTER_COLOR -> {
                    ReadBookConfig.tipFooterColor = color
                    postEvent(EventBus.TIP_COLOR, "")
                    _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                        setOf(ConfigUpdateAction.UpdateStyle)
                    ))
                }

                ReadBookColorPickerIds.TIP_DIVIDER_COLOR -> {
                    ReadBookConfig.tipDividerColor = color
                    postEvent(EventBus.TIP_COLOR, "")
                    _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                        setOf(ConfigUpdateAction.UpdateStyle)
                    ))
                }

                ReadBookColorPickerIds.TITLE_COLOR -> {
                    ReadBookConfig.titleColor = color
                    _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                        setOf(ConfigUpdateAction.UpdateChapterStyle, ConfigUpdateAction.ReloadContent)
                    ))
                }

                ReadBookColorPickerIds.MENU_BG_COLOR -> {
                    ReadBookConfig.readMenuBgColor = color
                    viewModelScope.launch {
                        readSettingsRepository.setReadMenuBgColor(color)
                    }
                    postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
                }

                ReadBookColorPickerIds.MENU_ACCENT_COLOR -> {
                    ReadBookConfig.readMenuAccentColor = color
                    viewModelScope.launch {
                        readSettingsRepository.setReadMenuAccentColor(color)
                    }
                    postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
                }

                ReadBookColorPickerIds.UNDERLINE_COLOR -> {
                    setUnderlineColor(color)
                    _effects.tryEmit(ReadBookEffect.UpdateReadViewConfig(
                        setOf(ConfigUpdateAction.UpdateStyle, ConfigUpdateAction.UpdateContent, ConfigUpdateAction.InvalidateTextPage, ConfigUpdateAction.SubmitRenderTask)
                    ))
                }
            }
        }
    }

    private fun toggleTranslation() {
        val book = ReadBook.book ?: return
        book.setTranslationMode(!book.getTranslationMode())
        book.save()
        ReadBook.loadContent(false)
    }

    private fun setDefaultNoveliaLanguage(language: NoveliaWebLanguageMode) {
        NoveliaWebReaderSettingsStore.saveDefaultLanguage(language)
        _uiState.update { it.copy(defaultNoveliaLanguage = language) }
    }

    private fun updateNoveliaWebReaderSettings(settings: NoveliaWebReaderSettings) {
        val book = ReadBook.book ?: return
        when {
            book.origin == NoveliaBookMirror.ORIGIN_WEB ->
                updateWebNoveliaReaderSettings(book, settings)
            WenkuVolumeBooks.isVolumeBook(book) -> {
                // 文库整卷重下太慢：版本只在详情页选择
            context.toastOnUi(R.string.ui_msg_switch_version_in_details)
            }
        }
    }

    private fun updateWebNoveliaReaderSettings(
        book: Book,
        settings: NoveliaWebReaderSettings,
    ) {
        val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, ReadBook.durChapterIndex)
            ?: return
        val oldTracks = BookHelp.getNoveliaTracks(book, chapter)
        val oldAssembled = oldTracks?.let {
            NoveliaChapterAssembler.assemble(it, book.getNoveliaWebReaderSettings())
        }
        val logicalIndex = if (oldAssembled != null) {
            NoveliaChapterAssembler.logicalIndexAt(
                ReadBook.durChapterPos,
                oldAssembled.logicalStarts,
            )
        } else {
            0
        }
        book.setNoveliaWebReaderSettings(settings)
        book.save()
        // 清掉旧语言组装的 .nb；tracks 保留，翻到已读章会按新设置现装
        BookHelp.clearAssembledContent(book)
        _uiState.update {
            it.copy(
                noveliaWebReaderSettings = settings,
                styleConfig = buildStyleConfig(),
            )
        }
        viewModelScope.launch {
            val wantsZh = settings.language != NoveliaWebLanguageMode.Jp
            var assembled = NoveliaWebBook.reassembleCachedContent(book, chapter)
            // Cache missing, or cache has no usable translation for ZH/bilingual —
            // re-fetch from API (book-level GPT/Sakura counts don't guarantee this chapter).
            if (assembled == null || (wantsZh && assembled.fellBackToJp)) {
                runCatching {
                    assembled = NoveliaWebBook.refreshWebChapter(book, chapter)
                }.onFailure {
                    if (assembled == null) {
                        BookHelp.delContent(book, chapter)
                        ReadBook.clearReaderLayoutState()
                        forceNoveliaReaderContentRefresh()
                        ReadBook.loadContent(false)
                        return@launch
                    }
                }
            }
            val result = assembled ?: return@launch
            ReadBook.durChapterPos = NoveliaChapterAssembler.charPosForLogicalIndex(
                logicalIndex,
                result.logicalStarts,
            )
            if (wantsZh && result.fellBackToJp) {
                val message = if (settings.language == NoveliaWebLanguageMode.Zh) {
                context.getString(R.string.ui_msg_no_translation_show_japanese)
                } else {
                context.getString(R.string.ui_msg_no_translation_source_show_japanese)
                }
                context.toastOnUi(message)
            }
            ReadBook.clearReaderLayoutState()
            forceNoveliaReaderContentRefresh()
            ReadBook.loadContent(false)
            upMenuView()
        }
    }

    /** 语言/译源切换后强制失效分页缓存，避免 identity 校验命中旧排版的页面。 */
    private fun forceNoveliaReaderContentRefresh() {
        _effects.tryEmit(
            ReadBookEffect.UpdateReadViewConfig(setOf(ConfigUpdateAction.UpdateContent))
        )
    }

    private fun updateWenkuVolumeReaderSettings(
        book: Book,
        settings: NoveliaWebReaderSettings,
    ) {
        // 保留：旧路径已废弃，文库显示改在详情页。
            context.toastOnUi(R.string.ui_msg_switch_version_in_details)
    }

    private fun resolveNoveliaChapterAvailableEngines(
        book: Book?,
    ): List<NoveliaWebEngine> {
        if (book == null) return emptyList()
        if (WenkuVolumeBooks.isVolumeBook(book)) {
            return WenkuVolumeBooks.availableEnginesOf(book)
        }
        if (book.origin != NoveliaBookMirror.ORIGIN_WEB) return emptyList()
        val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, ReadBook.durChapterIndex)
            ?: return emptyList()
        val tracks = BookHelp.getNoveliaTracks(book, chapter) ?: return emptyList()
        return tracks.availableEngines(NoveliaWebEngine.defaultOrder)
    }

    private fun retranslateCurrentChapter() {
        val book = ReadBook.book ?: return
        viewModelScope.launch {
            val chapter = appDb.bookChapterDao.getChapter(
                book.bookUrl, ReadBook.durChapterIndex
            ) ?: return@launch
            if (TranslationManager.getChapterTaskStateFlow(book.bookUrl, chapter.index) != null) {
                _effects.tryEmit(
                    ReadBookEffect.ShowToast(context.getString(R.string.retranslate_in_progress))
                )
                return@launch
            }
            TranslationManager.deleteTranslationCache(book, chapter)
            book.setTranslationMode(true)
            book.save()
            _uiState.update {
                it.copy(
                    translationMode = true,
                    isTranslationInProgress = false,
                )
            }
            ReadBook.loadContent(false)
        }
    }

    private fun openChapterUrl() {
        if (ReadBook.isLocalBook) return
        val book = ReadBook.book ?: return
        val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, ReadBook.durChapterIndex)
            ?: return
        val url = chapter.getAbsoluteURL()
        if (url.isBlank()) return
        viewModelScope.launch {
            val useBrowser = localPreferencesRepository
                .getPreference(LocalPreferencesKeys.READ_URL_IN_BROWSER, false)
                .first()
            if (useBrowser) {
                context.openUrlInOtherApp(url.substringBefore(",{"))
            } else {
                _effects.tryEmit(
                    ReadBookEffect.OpenWebView(
                        title = chapter.title,
                        url = url,
                    )
                )
            }
        }
    }

    private fun toggleReadUrlInBrowser() {
        viewModelScope.launch {
            val current = localPreferencesRepository
                .getPreference(LocalPreferencesKeys.READ_URL_IN_BROWSER, false)
                .first()
            val newValue = !current
            localPreferencesRepository.updatePreference(
                LocalPreferencesKeys.READ_URL_IN_BROWSER, newValue
            )
            context.toastOnUi(
                if (newValue) R.string.open_by_browser else R.string.open_by_webview
            )
        }
    }

    private fun requestBooksDirPicker(reloadChapterList: Boolean) {
        pendingBooksDirReloadChapterList = reloadChapterList
        _effects.tryEmit(ReadBookEffect.OpenBooksDirPicker)
    }

    private fun onBooksDirSelected(uri: Uri) {
        OtherConfig.defaultBookTreeUri = uri.toString()
        val reloadChapterList = pendingBooksDirReloadChapterList
        pendingBooksDirReloadChapterList = false
        val book = ReadBook.book ?: return
        if (reloadChapterList) {
            doLoadChapterList(book)
        } else {
            execute { initBook(book) }
        }
    }

    private fun exitSearch() {
        cancelSearchNavigation()
        _uiState.update {
            it.copy(
                isShowingSearchResult = false,
                searchMenuVisible = false,
                activeDialog = if (ReadBook.lastBookProgress != null) {
                    ReadBookDialog.RestoreLastBookProgress
                } else {
                    it.activeDialog
                }
            )
        }
        _effects.tryEmit(ReadBookEffect.ExitSearch)
    }

    private fun navigateSearchResultByOffset(offset: Int) {
        val state = _uiState.value
        val currentIndex = state.searchResultIndex.coerceSearchResultIndex(
            state.searchResultList.size
        )
        val targetIndex = currentIndex + offset
        val result = state.searchResultList.getOrNull(targetIndex) ?: return
        ReadBook.saveCurrentBookProgress()
        _uiState.update { it.copy(searchResultIndex = targetIndex) }
        navigateToSearchResult(result)
    }

    override fun onCleared() {
        cancelSearchNavigation()
        super.onCleared()
        // Playback (including a paused session) belongs to the service, not this route's VM.
        ReadBook.unregister(this)
    }

    fun addToBookshelf(book: Book, toc: List<BookChapter>, success: (() -> Unit)? = null) {
        execute {
            book.removeType(BookType.notShelf)
            if (book.order == 0) {
                book.order = appDb.bookDao.minOrder - 1
            }
            appDb.bookDao.insert(book)
            appDb.bookChapterDao.insert(*toc.toTypedArray())
        }.onSuccess {
            success?.invoke()
        }.onError {
            AppLog.put("添加书籍到书架失败", it)
            context.toastOnUi(R.string.book_add_failed)
        }
    }

    private var lastSwitchDayNightReminderTime: Long = 0L
    private val reminderQueue = ArrayDeque<ReminderUiState>()

    private fun showReminder(reminder: ReminderUiState) {
        if (_uiState.value.activeReminder == null && reminderQueue.isEmpty()) {
            _uiState.update { it.copy(activeReminder = reminder) }
        } else {
            reminderQueue.addLast(reminder)
        }
    }

    private fun isReadBgLight(colorInt: Int): Boolean {
        // io.novelia.app.utils.ColorUtils.isColorLight 判断条件是 >= 0.5
        // 实际很多肉眼觉得亮的颜色会被判断为false，例如 0xFFC5B098
        return AndroidColorUtils.calculateLuminance(colorInt) >= LIGHT_LUMINANCE_THRESHOLD
    }

    private fun checkSwitchDayNight(lux: Float) {
        if (!ReadConfig.autoSuggestDayNight) return
        if (System.currentTimeMillis() - lastSwitchDayNightReminderTime < REMINDER_COOLDOWN_MS) return

        val isNight = ReadConfig.isNightTheme
        val styleConfig = _uiState.value.styleConfig
        if (!isNight && lux <= DARK_LUX_THRESHOLD) {
            val bgType = styleConfig.bgType
            val isLightBg = if (bgType == 0) {
                val colorInt = runCatching { styleConfig.bgStr.toColorInt() }.getOrDefault(0xFFEEEEEE.toInt())
                isReadBgLight(colorInt)
            } else {
                val meanColor = ReadBookConfig.bgMeanColor
                //Log.d("fansangg","meanColor = ${ColorUtils.intToString(meanColor)},isLight = ${isReadBgLight(meanColor)}")
                if (meanColor != 0) isReadBgLight(meanColor) else true
            }
            if (isLightBg) {
                lastSwitchDayNightReminderTime = System.currentTimeMillis()
                showReminder(
                    ReminderUiState(
                        message = context.getString(R.string.switch_to_dark_mode_tip),
                        actionText = context.getString(R.string.switch_action),
                        actionIntent = ReadBookIntent.ToggleDayNight,
                    )
                )
            }
        } else if (isNight && lux >= BRIGHT_LUX_THRESHOLD) {
            val bgTypeNight = styleConfig.bgTypeNight
            val isDarkBg = if (bgTypeNight == 0) {
                val colorInt = runCatching { styleConfig.bgStrNight.toColorInt() }.getOrDefault(0xFF000000.toInt())
                !isReadBgLight(colorInt)
            } else {
                val meanColor = ReadBookConfig.bgMeanColor
                //Log.d("fansangg","meanColor = ${ColorUtils.intToString(meanColor)},isLight = ${isReadBgLight(meanColor)}")
                if (meanColor != 0) !isReadBgLight(meanColor) else true
            }
            if (isDarkBg) {
                lastSwitchDayNightReminderTime = System.currentTimeMillis()
                showReminder(
                    ReminderUiState(
                        message = context.getString(R.string.switch_to_light_mode_tip),
                        actionText = context.getString(R.string.switch_action),
                        actionIntent = ReadBookIntent.ToggleDayNight,
                    )
                )
            }
        }
    }

    private fun dismissReminder() {
        _uiState.update { it.copy(activeReminder = null) }
        if (reminderQueue.isNotEmpty()) {
            viewModelScope.launch {
                //延迟一下，让上一个提醒的动画结束
                delay(500.milliseconds)
                if (_uiState.value.activeReminder == null && reminderQueue.isNotEmpty()) {
                    val next = reminderQueue.removeFirst()
                    _uiState.update { it.copy(activeReminder = next) }
                }
            }
        }
    }
}

internal const val DEFAULT_ENABLED_BUTTON_COUNT = 5

internal fun parseReadButtonConfig(
    raw: String?,
    ids: List<String> = ReadBookButtonIds,
    defaultEnabled: Set<String> = ids.take(DEFAULT_ENABLED_BUTTON_COUNT).toSet(),
    missingEnabled: Boolean = true,
): List<ReadBookButtonConfigItem> {
    val parsed = raw
        ?.split(";")
        ?.mapNotNull { token ->
            val parts = token.split(",")
            val id = parts.getOrNull(0)?.takeIf { it in ids }
            val enabled = parts.getOrNull(1)?.toBooleanStrictOrNull()
            if (id != null && enabled != null) {
                ReadBookButtonConfigItem(id, enabled)
            } else {
                null
            }
        }
        .orEmpty()
    return if (parsed.isEmpty()) {
        ids.map { ReadBookButtonConfigItem(id = it, enabled = it in defaultEnabled) }
    } else {
        normalizeReadButtonConfig(parsed, ids, missingEnabled)
    }
}

internal fun parseTitleBarActionConfig(raw: String?): List<ReadBookButtonConfigItem> =
    parseReadButtonConfig(
        raw = raw,
        ids = ReadMenuActionIds,
        defaultEnabled = DEFAULT_TITLE_BAR_ACTION_IDS,
        missingEnabled = false,
    )

internal fun parseMoreActionsConfig(
    raw: String?,
    ids: List<String> = MoreActionIds,
): List<ReadBookButtonConfigItem> {
    if (raw.isNullOrBlank()) {
        return ids.map { ReadBookButtonConfigItem(it, enabled = true) }
    }
    val parsed = raw.split(";").mapNotNull { token ->
        val parts = token.split(",")
        val id = parts.getOrNull(0)?.takeIf { it in ids }
        val enabled = parts.getOrNull(1)?.toBooleanStrictOrNull()
        if (id != null && enabled != null) {
            ReadBookButtonConfigItem(id, enabled)
        } else {
            null
        }
    }
    return normalizeReadButtonConfig(parsed, ids)
}

internal fun normalizeMoreActionsConfig(
    items: List<ReadBookButtonConfigItem>,
): List<ReadBookButtonConfigItem> = normalizeReadButtonConfig(items, MoreActionIds)

internal fun normalizeTitleBarActionConfig(
    items: List<ReadBookButtonConfigItem>,
): List<ReadBookButtonConfigItem> =
    normalizeReadButtonConfig(items, ReadMenuActionIds, missingEnabled = false)

internal fun normalizeReadButtonConfig(
    items: List<ReadBookButtonConfigItem>,
    ids: List<String> = ReadBookButtonIds,
    missingEnabled: Boolean = true,
): List<ReadBookButtonConfigItem> {
    val seen = mutableSetOf<String>()
    val normalized = items.mapNotNull { item ->
        val id = item.id
        if (id in ids && seen.add(id)) {
            ReadBookButtonConfigItem(id, item.enabled)
        } else {
            null
        }
    }.toMutableList()
    ids.forEach { id ->
        if (seen.add(id)) {
            normalized.add(ReadBookButtonConfigItem(id, enabled = missingEnabled))
        }
    }
    return normalized
}

internal fun encodeReadButtonConfig(items: List<ReadBookButtonConfigItem>): String =
    items.joinToString(";") { "${it.id},${it.enabled}" }

private const val DARK_LUX_THRESHOLD = 10f
private const val BRIGHT_LUX_THRESHOLD = 100f
/** 与 ReadBookController.addBookmark 一致：剔除正文里的排版占位符。 */
private val BOOK_TEXT_MARKS = Regex("[袮꧁]")

private const val LIGHT_LUMINANCE_THRESHOLD = 0.35
private const val REMINDER_COOLDOWN_MS = 10 * 60 * 1000L

private data class SearchTextPoint(
    val pageIndex: Int,
    val lineIndex: Int,
    val charIndex: Int,
)

private fun Int.coerceSearchResultIndex(resultSize: Int): Int {
    return if (resultSize <= 0) 0 else coerceIn(0, resultSize - 1)
}

private fun String.isHttpTtsImportUri(): Boolean {
    val uri = runCatching { Uri.parse(this) }.getOrNull() ?: return false
    return uri.scheme in setOf("legado", "yuedu")
            && uri.host == "import"
            && uri.path.equals("/httpTTS", ignoreCase = true)
}

private fun Book.withoutNotShelf(favoredId: String): Book = copy(
    type = if (isNotShelf) type and BookType.notShelf.inv() else type,
    variable = NoveliaShelfMerger.withFavoredId(variable, favoredId),
)
