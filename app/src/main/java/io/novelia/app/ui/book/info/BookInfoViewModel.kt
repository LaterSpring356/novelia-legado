package io.novelia.app.ui.book.info

import android.app.Activity.RESULT_OK
import android.app.Application
import android.content.Intent
import android.util.Log
import io.novelia.app.BuildConfig
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import coil.ImageLoader
import coil.request.SuccessResult
import io.novelia.app.R
import io.novelia.app.base.BaseViewModel
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.AppPattern
import io.novelia.app.constant.BookType
import io.novelia.app.constant.EventBus
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.entities.readRecord.ReadRecordTimelineDay
import io.novelia.app.data.novelia.DeleteFolderMode
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.NoveliaFavoredFolderStore
import io.novelia.app.data.novelia.NoveliaFolderBookRef
import io.novelia.app.data.novelia.NoveliaShelfMerger
import io.novelia.app.data.novelia.NoveliaWebReaderSettings
import io.novelia.app.data.novelia.WenkuGalleryFocus
import io.novelia.app.data.novelia.WenkuVolumeBooks
import io.novelia.app.data.novelia.api.AuthTokenProvider
import io.novelia.app.data.novelia.createNoveliaFavoredFolder
import io.novelia.app.data.novelia.createNoveliaFavoredFolderErrorMessage
import io.novelia.app.data.novelia.deleteNoveliaFavoredFolderWithMode
import io.novelia.app.data.novelia.NoveliaFavoredFolderLoginRequired
import io.novelia.app.data.novelia.toastMessage
import io.novelia.app.data.repository.BookGroupRepository
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.data.repository.ReadRecordRepository
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaShelfGateway
import io.novelia.app.domain.novelia.NoveliaShelfIds
import io.novelia.app.domain.search.SearchQueryCompiler
import io.novelia.app.domain.tagdict.TagDictRepository
import io.novelia.app.ui.main.novelia.discover.DiscoverSection
import io.novelia.app.domain.usecase.ClearBookCacheUseCase
import io.novelia.app.domain.usecase.FindBookshelfConflictUseCase
import io.novelia.app.exception.NoBooksDirException
import io.novelia.app.exception.NoStackTraceException
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.addType
import io.novelia.app.help.book.getExportFileName
import io.novelia.app.help.book.isLocal
import io.novelia.app.help.book.isNotShelf
import io.novelia.app.help.book.isSameNameAuthor
import io.novelia.app.help.book.isWebFile
import io.novelia.app.help.book.removeType
import io.novelia.app.help.book.upKind
import io.novelia.app.help.book.parseHighlightedTags
import io.novelia.app.help.book.pinnedFromVariable
import io.novelia.app.help.book.updateTo
import io.novelia.app.help.book.withPinnedVariable
import io.novelia.app.help.config.LocalConfig
import io.novelia.app.model.AudioPlay
import io.novelia.app.model.BookCover
import io.novelia.app.model.ReadBook
import io.novelia.app.model.analyzeRule.AnalyzeUrl
import io.novelia.app.model.cache.BookInfoMemoryCache
import io.novelia.app.model.localBook.LocalBook
import io.novelia.app.model.webBook.NoveliaWebBook
import io.novelia.app.ui.config.bookshelfConfig.BookshelfConfig
import io.novelia.app.ui.config.coverConfig.CoverConfig
import io.novelia.app.ui.main.MainIntent
import io.novelia.app.ui.theme.cachedImageSeedColor
import io.novelia.app.ui.theme.prewarmImageSeedColor
import io.novelia.app.ui.widget.components.image.cover.buildCoverImageRequest
import io.novelia.app.utils.ArchiveUtils
import io.novelia.app.utils.GSON
import io.novelia.app.utils.ImageSaveUtils
import io.novelia.app.utils.UrlUtil
import io.novelia.app.utils.splitNotBlank
import io.novelia.app.utils.toastOnUi
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class BookInfoViewModel(
    application: Application,
    private val readRecordRepository: ReadRecordRepository,
    private val clearBookCacheUseCase: ClearBookCacheUseCase,
    private val bookGroupRepository: BookGroupRepository,
    private val imageLoader: ImageLoader,
    private val noveliaShelfGateway: NoveliaShelfGateway,
    private val noveliaFavoredFolderStore: NoveliaFavoredFolderStore,
    private val authTokenProvider: AuthTokenProvider,
    private val bookInfoMemoryCache: BookInfoMemoryCache,
    private val tagDictRepository: TagDictRepository,
    private val findBookshelfConflictUseCase: FindBookshelfConflictUseCase,
    private val bookRepository: BookRepository,
) : BaseViewModel(application) {

    val allGroups = bookGroupRepository.flowAll()

    private val _uiState = MutableStateFlow(BookInfoUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<BookInfoEffect>(extraBufferCapacity = 8)
    val effects = _effects.asSharedFlow()

    @Volatile
    private var loggedIn = false

    private fun observeLoginState() {
        viewModelScope.launch {
            val sessions = authTokenProvider as? NoveliaSessionGateway
            if (sessions != null) {
                sessions.observeSession().collect { session ->
                    val next = !session?.accessToken.isNullOrBlank()
                    if (next != loggedIn) {
                        loggedIn = next
                        syncUiState()
                    }
                }
            } else {
                loggedIn = !authTokenProvider.accessToken().isNullOrBlank()
            }
        }
    }

    private fun collectEventBus() {
        viewModelScope.launch {
            eventFlow<Boolean>(EventBus.REFRESH_BOOK_INFO).collect {
                currentBook?.let { book ->
                    refreshBook(book)
                }
            }
        }
        viewModelScope.launch {
            eventFlow<Boolean>(EventBus.REFRESH_BOOK_TOC).collect {
                currentBook?.let { book ->
                    loadChapter(book)
                }
            }
        }
    }

    private inline fun <reified T> eventFlow(tag: String): Flow<T> = callbackFlow {
        val obs = androidx.lifecycle.Observer<T> { trySend(it) }
        com.jeremyliao.liveeventbus.LiveEventBus.get<T>(tag).observeForever(obs)
        awaitClose {
            com.jeremyliao.liveeventbus.LiveEventBus.get<T>(tag).removeObserver(obs)
        }
    }

    private var currentBook: Book? = null
        set(value) {
            field = value
            observeReadRecordIfNeeded(value)
        }
    private var currentChapterList: List<BookChapter> = emptyList()
    private var currentWebFiles: List<BookInfoWebFile> = emptyList()
    private var currentHighlightedTags: List<HighlightedTag> = emptyList()
    private var currentKindLabels: List<String> = emptyList()
    private var currentGroupNames: String? = null
    private var currentHasCustomGroup = false
    private var currentReadRecordTotalTime = 0L
    private var currentReadRecordTimelineDays: List<ReadRecordTimelineDay> = emptyList()
    private var observingReadRecordKey: String? = null
    private var chapterChanged = false

    var inBookshelf = false
        private set

    private var readRecordObserveJob: Job? = null

    init {
        // Main.immediate can deliver the cached session before the constructor returns.
        collectEventBus()
        observeLoginState()
    }

    fun initData(intent: Intent) {
        initData(
            bookUrl = intent.getStringExtra(MainIntent.EXTRA_BOOK_URL) ?: "",
            name = intent.getStringExtra(MainIntent.EXTRA_BOOK_NAME),
            author = intent.getStringExtra(MainIntent.EXTRA_BOOK_AUTHOR),
            origin = intent.getStringExtra(MainIntent.EXTRA_BOOK_ORIGIN),
            coverPath = intent.getStringExtra(MainIntent.EXTRA_BOOK_COVER)
        )
    }

    fun initData(
        bookUrl: String,
        name: String? = null,
        author: String? = null,
        origin: String? = null,
        coverPath: String? = null
    ) {
        if (currentBook?.bookUrl == bookUrl) return
        _uiState.value = BookInfoUiState() // 立即重置 UI 状态
        val isNovelia = origin != null && NoveliaBookMirror.isCloudOrigin(origin)
        currentBook = if (isNovelia || (!name.isNullOrBlank() && !author.isNullOrBlank())) {
            Book(
                bookUrl = bookUrl,
                name = name.orEmpty(),
                author = author.orEmpty(),
                origin = origin ?: BookType.localTag,
                coverUrl = coverPath
            ).apply {
                addType(BookType.notShelf)
            }
        } else {
            null
        }
        currentChapterList = emptyList()
        currentWebFiles = emptyList()
        currentKindLabels = emptyList()
        currentGroupNames = null
        currentHasCustomGroup = false
        inBookshelf = false
        chapterChanged = false
        clearReadRecordObserve()
        // Keep loading=true for Novelia so comment fetch cannot race the placeholder book frame.
        syncUiState(isTocLoading = isNovelia, isDetailLoading = currentBook?.isLocal != true)
        // Start seed-color extract in parallel with detail fetch (new books have empty cache).
        val prewarmPath = coverPath ?: currentBook?.getDisplayCover()
        if (BuildConfig.DEBUG) {
            Log.d("WenkuSeedDiag", "initData: bookUrl=$bookUrl, origin=$origin, coverPath=$coverPath, currentBookCover=${currentBook?.coverUrl}, prewarmPath=$prewarmPath")
        }
        prewarmBookCoverSeedColor(prewarmPath, origin)
        execute {
            val dbBook = appDb.bookDao.getBook(bookUrl)
            if (dbBook != null) {
                inBookshelf = !dbBook.isNotShelf
                dbBook
            } else {
                val searchBook = appDb.searchBookDao.getSearchBook(bookUrl)?.toBook()
                if (searchBook != null) {
                    inBookshelf = false
                    searchBook
                } else {
                    currentBook ?: throw NoStackTraceException("未找到书籍")
                }
            }
        }.onSuccess { book ->
            // 如果从数据库/搜索中拿到的书没有封面，但我们有传入的封面，则保留传入的封面
            if (book.coverUrl.isNullOrBlank() && !coverPath.isNullOrBlank()) {
                book.coverUrl = coverPath
            }
            upBook(book)
        }.onError {
            context.toastOnUi(it.localizedMessage ?: context.getString(R.string.book_not_found))
            emitEffect(BookInfoEffect.Finish(afterTransition = true))
        }
    }

    fun onIntent(intent: BookInfoIntent) {
        when (intent) {
            BookInfoIntent.DismissSheet -> dismissSheet()
            BookInfoIntent.DismissDialog -> dismissDialog()
            is BookInfoIntent.MenuAction -> handleMenuAction(intent.action)
            is BookInfoIntent.AuthorClick -> onAuthorClick(intent.author, intent.longClick)
            is BookInfoIntent.BookNameClick -> onBookNameClick(intent.longClick)
            is BookInfoIntent.SearchTagClick -> searchTag(intent.tag)
            is BookInfoIntent.SearchArtistClick -> openMetaSearch(
                kind = MetaSearchKind.Artist,
                value = intent.artist,
            )
            is BookInfoIntent.SearchPublisherClick -> openMetaSearch(
                kind = MetaSearchKind.Publisher,
                value = intent.publisher,
            )
            BookInfoIntent.OriginClick -> onOriginClick()
            BookInfoIntent.DismissAppLogSheet -> {
                _uiState.update { it.copy(showAppLogSheet = false) }
            }

            BookInfoIntent.ReadClick -> onReadClick()
            BookInfoIntent.ShelfClick -> onShelfClick()
            BookInfoIntent.DeleteCurrentBook -> {
                val book = currentBook
                if (book != null && io.novelia.app.data.novelia.NoveliaBookMirror.isCloudOrigin(book.origin)) {
                    showDialog(BookInfoDialog.RemoveFavorite)
                } else if (book != null) {
                    showDialog(BookInfoDialog.DeleteBook(book.isLocal))
                }
            }
            BookInfoIntent.TocClick -> onTocClick()
            BookInfoIntent.CoverClick -> setSheet(BookInfoSheet.CoverPicker)
            BookInfoIntent.CoverLongClick -> currentBook?.getDisplayCover()?.takeIf { it.isNotBlank() }
                ?.let { showDialog(BookInfoDialog.PhotoPreview(it)) }

            BookInfoIntent.GroupClick -> {
                val book = currentBook
                if (book != null && NoveliaBookMirror.isCloudOrigin(book.origin)) {
                    setSheet(BookInfoSheet.FavoredFolderPicker)
                } else {
                    setSheet(BookInfoSheet.GroupPicker)
                }
            }
            BookInfoIntent.ReadRecordClick -> setSheet(BookInfoSheet.ReadRecord)
            BookInfoIntent.RemarkClick -> showDialog(BookInfoDialog.EditRemark(currentBook?.remark))
            is BookInfoIntent.SaveCover -> {
                saveCoverToGallery(intent.path)
            }
            is BookInfoIntent.ConfirmDelete -> {
                dismissDialog()
                deleteBook(intent.deleteOriginal)
            }
            BookInfoIntent.ConfirmRemoveFavorite -> {
                dismissDialog()
                delBook()
            }

            is BookInfoIntent.UpdateRemark -> {
                dismissDialog()
                saveRemark(intent.remark)
            }

            is BookInfoIntent.SelectGroup -> {
                dismissSheet()
                updateGroup(intent.groupId)
            }

            is BookInfoIntent.SelectFavoredFolder -> {
                dismissSheet()
                selectFavoredFolder(intent.favoredId)
            }

            is BookInfoIntent.CreateFavoredFolder -> {
                createFavoredFolder(intent.title, intent.onCreated)
            }

            is BookInfoIntent.DeleteFavoredFolder -> {
                deleteFavoredFolderFromPicker(intent.folderId)
            }

            is BookInfoIntent.SelectCover -> {
                dismissSheet()
                updateCover(intent.coverUrl)
            }

            is BookInfoIntent.SelectWebFile -> handleWebFileSelection(
                intent.webFile,
                intent.openAfterImport
            )

            is BookInfoIntent.OpenUnsupportedWebFile -> {
                dismissDialog()
                importOrDownloadWebFile<Uri>(intent.webFile) { uri ->
                    emitEffect(BookInfoEffect.OpenFile(uri, "*/*"))
                }
            }

            is BookInfoIntent.SelectArchiveEntry -> {
                dismissSheet()
                importArchiveBook(intent.archiveUri, intent.entryName) { book ->
                    if (intent.openAfterImport) {
                        openReader(book)
                    }
                }
            }

            BookInfoIntent.WenkuWebNovelClick -> onWenkuWebNovelClick()
            is BookInfoIntent.SelectWenkuWebNovel -> {
                dismissDialog()
                openWenkuWebNovel(intent.webId)
            }
            is BookInfoIntent.WenkuVolumeClick -> onWenkuVolumeClick(intent.asin)
            BookInfoIntent.WenkuGalleryDismiss -> applyWenkuGallery(WenkuGalleryFocus.Event.Dismiss)
            is BookInfoIntent.WenkuVolumeCoverLongClick -> {
                intent.cover.takeIf { it.isNotBlank() }
                    ?.let { showDialog(BookInfoDialog.PhotoPreview(it)) }
            }
            is BookInfoIntent.UpdateWenkuReaderSettings -> {
                updateWenkuReaderSettings(intent.settings)
            }
        }
    }

    fun openEdit() {
        currentBook?.let {
            emitEffect(BookInfoEffect.OpenBookInfoEdit(it.bookUrl))
        }
    }

    fun showAppLog() {
        _uiState.update { it.copy(showAppLogSheet = true) }
    }

    fun refreshCurrentBook() {
        currentBook?.let {
            refreshBook(it)
        }
    }

    fun onInfoEdited() {
        currentBook?.bookUrl?.let { bookUrl ->
            execute {
                val book = appDb.bookDao.getBook(bookUrl) ?: return@execute null
                book
            }.onSuccess {
                it?.let { book -> upBook(book) }
            }
        }
    }

    fun onTocResult(result: Triple<Int, Int, Boolean>?) {
        if (result == null) {
            if (!inBookshelf) {
                delBook()
            }
            return
        }
        chapterChanged = result.third
        val book = currentBook ?: return
        execute {
            book.durChapterIndex = result.first
            book.durChapterPos = result.second
            appDb.bookDao.update(book)
            book
        }.onSuccess {
            currentBook = it
            syncUiState(isTocLoading = false)
            openReader(it)
        }
    }

    fun onReaderResult(resultCode: Int) {
        when (resultCode) {
            RESULT_OK -> {
                inBookshelf = true
                syncUiState()
            }

            READER_RESULT_DELETED -> {
                emitEffect(BookInfoEffect.Finish(resultCode = RESULT_OK))
            }
        }
    }

    fun refreshShelfState() {
        val bookUrl = currentBook?.bookUrl ?: return
        execute {
            appDb.bookDao.getBook(bookUrl)
        }.onSuccess { dbBook ->
            val nextInBookshelf = dbBook != null && !dbBook.isNotShelf
            if (nextInBookshelf) {
                currentBook = dbBook
            }
            if (inBookshelf != nextInBookshelf || nextInBookshelf) {
                inBookshelf = nextInBookshelf
                syncUiState()
            }
        }
    }

    fun toggleCanUpdate() {
        currentBook?.let { book ->
            book.canUpdate = !book.canUpdate
            if (inBookshelf) {
                if (!book.canUpdate) {
                    book.removeType(BookType.updateError)
                }
                saveBook(book)
            }
            syncUiState()
        }
    }

    private fun toggleReadRecordDisabled() {
        val book = currentBook?.takeIf { inBookshelf } ?: return
        execute {
            bookRepository.setReadRecordDisabled(book.bookUrl, !book.disableReadRecord)
        }.onSuccess { updated ->
            if (updated != null) {
                ReadBook.setReadRecordDisabled(updated.bookUrl, updated.disableReadRecord)
                AudioPlay.book?.takeIf { it.bookUrl == updated.bookUrl }
                    ?.disableReadRecord = updated.disableReadRecord
                currentBook?.takeIf { it.bookUrl == updated.bookUrl }?.let {
                    it.disableReadRecord = updated.disableReadRecord
                    syncUiState()
                }
            }
        }.onError {
            context.toastOnUi(it.localizedMessage ?: context.getString(R.string.error))
        }
    }

    fun toggleSplitLongChapter() {
        currentBook?.takeIf { it.isLocal && it.type and BookType.text > 0 }?.let { book ->
            book.setSplitLongChapter(!book.getSplitLongChapter())
            syncUiState(isTocLoading = true)
            loadBookInfo(book, canReName = false)
            if (!book.getSplitLongChapter()) {
                context.toastOnUi(context.getString(R.string.need_more_time_load_content))
            }
        }
    }

    fun toggleDeleteAlert() {
        LocalConfig.bookInfoDeleteAlert = !LocalConfig.bookInfoDeleteAlert
        syncUiState()
    }

    fun topBook() {
        currentBook?.let { book ->
            execute {
                val pinned = pinnedFromVariable(book.variable)
                book.variable = withPinnedVariable(book.variable, !pinned)
                appDb.bookDao.update(book)
                book
            }.onSuccess {
                currentBook = it
                syncUiState()
            }
        }
    }

    fun clearCache() {
        currentBook?.let { book ->
            // 失效详情页内存缓存
            bookInfoMemoryCache.invalidate(book.bookUrl)
            execute {
                // 文库父书：清掉各卷 EPUB 实体 + 稳定路径缓存（父书本身几乎无章缓存）
                if (book.origin == NoveliaBookMirror.ORIGIN_WENKU) {
                    val novelId = NoveliaBookMirror.parseWenkuBookUrl(book.bookUrl)
                    if (novelId != null) {
                        WenkuVolumeBooks.deleteByNovelId(novelId)
                    }
                    // 若正在读某卷，也要清空阅读态
                    ReadBook.book?.let { reading ->
                        if (WenkuVolumeBooks.isVolumeBook(reading) &&
                            reading.getVariable(NoveliaBookMirror.VAR_PARENT_BOOK_URL) == book.bookUrl
                        ) {
                            ReadBook.clearReaderLayoutState()
                        }
                    }
                }
                clearBookCacheUseCase.execute(book.bookUrl)
                if (ReadBook.book?.bookUrl == book.bookUrl) {
                    ReadBook.clearReaderLayoutState()
                }
                io.novelia.app.model.localBook.EpubFile.clear()
            }.onSuccess {
                syncUiState()
                context.toastOnUi(R.string.clear_cache_success)
            }.onError {
            context.toastOnUi(
                context.getString(
                    R.string.ui_msg_clear_cache_failed_reason,
                    it.localizedMessage ?: context.getString(R.string.unknown_error),
                )
            )
            }
        }
    }

    private fun saveCoverToGallery(path: String) {
        val book = currentBook
        val sourceOrigin = if (book?.getDisplayCover() == path) book.origin else null
        execute {
            setBusy(true)
            val request = buildCoverImageRequest(
                context = context,
                data = path,
                sourceOrigin = sourceOrigin,
                loadOnlyWifi = CoverConfig.loadCoverOnlyWifi,
                crossfade = false
            )
            val result = imageLoader.execute(request)
            if (result is SuccessResult) {
                val bitmap = result.drawable.toBitmap()
                val outputStream = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 100, outputStream)
                val byteArray = outputStream.toByteArray()
                ImageSaveUtils.saveImageToGallery(context, byteArray, "Cover_")
            } else {
                false
            }
        }.onSuccess { success ->
            if (success) {
            context.toastOnUi(R.string.save_success)
            } else {
            context.toastOnUi(R.string.save_failed)
            }
        }.onFinally {
            setBusy(false)
        }.onError {
            context.toastOnUi(
                context.getString(
                    R.string.save_failed_with_error,
                    it.localizedMessage ?: context.getString(R.string.unknown_error),
                )
            )
        }
    }

    fun saveRemark(remark: String, success: (() -> Unit)? = null) {
        currentBook?.let { book ->
            execute {
                book.remark = remark
                book.save()
                book
            }.onSuccess {
                currentBook = it
                syncUiState()
                success?.invoke()
            }
        }
    }

    fun saveBook(book: Book?, success: (() -> Unit)? = null) {
        book ?: return
        execute {
            if (book.order == 0) {
                book.order = appDb.bookDao.minOrder - 1
            }
            appDb.bookDao.getBook(book.name, book.author)?.let {
                book.durChapterIndex = it.durChapterIndex
                book.durChapterPos = it.durChapterPos
                book.durChapterTitle = it.durChapterTitle
            }
            book.save()
            if (ReadBook.book?.isSameNameAuthor(book) == true) {
                ReadBook.book = book
            } else if (AudioPlay.book?.isSameNameAuthor(book) == true) {
                AudioPlay.book = book
            }
            book
        }.onSuccess {
            if (currentBook?.bookUrl == it.bookUrl) {
                currentBook = it
                syncUiState()
            }
            success?.invoke()
        }
    }

    fun saveChapterList(success: (() -> Unit)? = null) {
        execute {
            appDb.bookChapterDao.insert(*currentChapterList.toTypedArray())
        }.onSuccess {
            success?.invoke()
        }
    }

    fun addToBookshelf(success: (() -> Unit)? = null) {
        val book = currentBook ?: return
        if (NoveliaBookMirror.isCloudOrigin(book.origin)) {
            // 云书走夹选择；此入口保留 default 兜底（如其它流程直接调用）
            addNoveliaCloudToShelf(book, NoveliaShelfIds.DEFAULT_FOLDER, success)
            return
        }
        bookInfoMemoryCache.invalidate(book.bookUrl)
        execute {
            persistLocalShelf(book)
            book
        }.onSuccess {
            currentBook = it
            inBookshelf = true
            syncUiState()
            success?.invoke()
        }
    }

    fun addToBookshelf(book: Book, toc: List<BookChapter>, success: (() -> Unit)? = null) {
        bookInfoMemoryCache.invalidate(book.bookUrl)
        execute {
            if (NoveliaBookMirror.isCloudOrigin(book.origin)) {
                val loggedIn = refreshLoggedIn()
                if (!loggedIn && !BookshelfConfig.allowOfflineNoveliaFavorites) {
                    throw NoveliaLoginRequiredException()
                }
                // 换源「加为新书」等旁路：已有 favoredId 则沿用，否则 default；必须写入 variable
                val favoredId = book.getVariable(NoveliaBookMirror.VAR_FAVORED_ID)
                    .takeIf { it.isNotBlank() }
                    ?: NoveliaShelfIds.DEFAULT_FOLDER
                if (loggedIn) {
                    noveliaShelfGateway.putFavorite(book.bookUrl, book.origin, favoredId)
                }
                book.variable = NoveliaShelfMerger.withFavoredId(book.variable, favoredId)
            }
            book.removeType(BookType.notShelf)
            if (book.order == 0) {
                book.order = appDb.bookDao.minOrder - 1
            }
            appDb.bookDao.insert(book)
            appDb.bookChapterDao.insert(*toc.toTypedArray())
            book
        }.onSuccess {
            if (currentBook?.bookUrl == it.bookUrl) {
                currentBook = it
                currentChapterList = toc
                inBookshelf = true
                syncUiState(isTocLoading = false)
            }
            success?.invoke()
        }.onError {
            if (it is NoveliaLoginRequiredException) {
                emitEffect(BookInfoEffect.RequireLogin())
                return@onError
            }
            AppLog.put("添加书籍到书架失败", it)
            context.toastOnUi(it.localizedMessage ?: context.getString(R.string.book_add_failed))
        }
    }

    fun delBook(deleteOriginal: Boolean = false, success: (() -> Unit)? = null) {
        val book = currentBook ?: return
        bookInfoMemoryCache.invalidate(book.bookUrl)
        execute {
            if (NoveliaBookMirror.isCloudOrigin(book.origin)) {
                if (refreshLoggedIn()) {
                    noveliaShelfGateway.removeByBookUrl(book.bookUrl, book.origin)
                } else if (BookshelfConfig.allowOfflineNoveliaFavorites) {
                    removeLocalNoveliaFavorite(book)
                } else {
                    throw NoveliaLoginRequiredException()
                }
            } else {
                if (book.isLocal) {
                    LocalBook.deleteBook(book, deleteOriginal)
                }
                book.delete()
            }
        }.onSuccess {
            inBookshelf = false
            syncUiState()
            success?.invoke()
        }.onError {
            if (it is NoveliaLoginRequiredException) {
                emitEffect(BookInfoEffect.RequireLogin())
                return@onError
            }
            AppLog.put("移出书架失败", it)
            context.toastOnUi(it.localizedMessage ?: context.getString(R.string.ui_msg_remove_from_shelf_failed))
        }
    }

    private fun addNoveliaCloudToShelf(
        book: Book,
        favoredId: String = NoveliaShelfIds.DEFAULT_FOLDER,
        success: (() -> Unit)? = null,
    ) {
        bookInfoMemoryCache.invalidate(book.bookUrl)
        execute {
            val loggedIn = refreshLoggedIn()
            if (!loggedIn && !BookshelfConfig.allowOfflineNoveliaFavorites) {
                throw NoveliaLoginRequiredException()
            }
            if (loggedIn) {
                noveliaShelfGateway.putFavorite(book.bookUrl, book.origin, favoredId)
            }
            // 云收藏或明确授权的离线收藏都在本地保留镜像与 favoredId。
            book.variable = NoveliaShelfMerger.withFavoredId(book.variable, favoredId)
            persistLocalShelf(book)
            book to !loggedIn
        }.onSuccess { (savedBook, savedOffline) ->
            currentBook = savedBook
            inBookshelf = true
            syncUiState()
            success?.invoke()
            context.toastOnUi(
                if (savedOffline) R.string.offline_favorite_saved else R.string.ui_msg_added_to_shelf
            )
        }.onError {
            if (it is NoveliaLoginRequiredException) {
                emitEffect(BookInfoEffect.RequireLogin())
                return@onError
            }
            AppLog.put("收藏到 Novelia 失败", it)
            context.toastOnUi(it.localizedMessage ?: context.getString(R.string.ui_msg_favorite_failed_retry))
        }
    }

    private suspend fun persistLocalShelf(book: Book) {
        book.removeType(BookType.notShelf)
        if (book.order == 0) {
            book.order = appDb.bookDao.minOrder - 1
        }
        appDb.bookDao.getBook(book.name, book.author)?.let {
            book.durChapterIndex = it.durChapterIndex
            book.durChapterPos = it.durChapterPos
            book.durChapterTitle = it.durChapterTitle
        }
        if (ReadBook.book?.isSameNameAuthor(book) == true) {
            ReadBook.book = book
        } else if (AudioPlay.book?.isSameNameAuthor(book) == true) {
            AudioPlay.book = book
        }
        book.save()
        appDb.bookChapterDao.insert(*currentChapterList.toTypedArray())
    }

    private suspend fun removeLocalNoveliaFavorite(book: Book) {
        if (book.origin == NoveliaBookMirror.ORIGIN_WENKU) {
            NoveliaBookMirror.parseWenkuBookUrl(book.bookUrl)
                ?.let(WenkuVolumeBooks::deleteByNovelId)
        }
        BookHelp.clearCache(book)
        book.delete()
    }

    private suspend fun ensureNoveliaLoggedIn() {
        if (authTokenProvider.accessToken().isNullOrBlank()) {
            throw NoveliaLoginRequiredException()
        }
    }

    private class NoveliaLoginRequiredException :
        NoStackTraceException("请先登录")

    fun refreshBook(book: Book) {
        // 手动刷新：失效内存缓存，强制走网络
        bookInfoMemoryCache.invalidate(book.bookUrl)
        syncUiState(isTocLoading = true)
        execute {
            if (book.isLocal) {
                book.tocUrl = ""
            }
            book
        }.onError {
            AppLog.put("下载远程书籍<${book.name}>失败", it)
        }.onFinally {
            loadBookInfo(book, canReName = false)
        }
    }

    fun loadBookInfo(
        book: Book,
        canReName: Boolean = true,
        scope: CoroutineScope = viewModelScope,
        showLoading: Boolean = true,
    ) {
        syncUiState(isTocLoading = showLoading, isDetailLoading = !book.isLocal)
        if (book.isLocal) {
            LocalBook.upBookInfo(book)
            currentBook = book
            syncUiState(isTocLoading = showLoading)
            loadChapter(book, showLoading = showLoading)
        } else {
            execute(scope) { NoveliaWebBook.getBookInfo(book, canReName) }
                .onSuccess(IO) { loadedBook ->
                    val dbBook = appDb.bookDao.getBook(loadedBook.name, loadedBook.author)
                    if (!inBookshelf && dbBook != null && !dbBook.isNotShelf && dbBook.origin == loadedBook.origin) {
                        dbBook.updateTo(loadedBook)
                        inBookshelf = true
                    }
                    currentBook = loadedBook
                    if (inBookshelf) {
                        loadedBook.save()
                    } else {
                        // 未加架书：写入内存缓存
                        bookInfoMemoryCache.putBook(loadedBook)
                    }
                    syncUiState(isTocLoading = showLoading, isDetailLoading = false)
                    refreshMeta(loadedBook)
                    if (loadedBook.isWebFile) {
                        loadWebFile(loadedBook)
                        currentChapterList = emptyList()
                        syncUiState(isTocLoading = false)
                    } else {
                        loadChapter(loadedBook, showLoading = showLoading)
                    }
                }.onError {
                    AppLog.put("获取书籍信息失败\n${it.localizedMessage}", it)
                    if (showLoading) {
                        context.toastOnUi(R.string.error_get_book_info)
                    }
                    syncUiState(isTocLoading = false, isDetailLoading = false)
                }
        }
    }

    private fun upBook(book: Book) {
        currentBook = book
        currentChapterList = emptyList()
        currentWebFiles = emptyList()
        currentKindLabels = emptyList()
        currentGroupNames = null
        currentHasCustomGroup = false
        if (BuildConfig.DEBUG) {
            Log.d("WenkuSeedDiag", "upBook: bookUrl=${book.bookUrl}, origin=${book.origin}, coverUrl=${book.coverUrl}, customCover=${book.customCoverUrl}, displayCover=${book.getDisplayCover()}")
        }
        prewarmBookCoverSeedColor(book.getDisplayCover(), book.origin)
        if (NoveliaBookMirror.isCloudOrigin(book.origin)) {
            if (!inBookshelf) {
                val cached = bookInfoMemoryCache.get(book.bookUrl)
                val wait = BookInfoCloudOpen.showTocLoading(
                    origin = book.origin,
                    inBookshelf = false,
                    hasMemoryChapters = cached?.chapters != null,
                )
                if (!wait && cached?.chapters != null) {
                    currentBook = cached.book
                    currentChapterList = cached.chapters
                    syncUiState(isTocLoading = false, isDetailLoading = false)
                    return
                }
                syncUiState(isTocLoading = true, isDetailLoading = true)
                refreshMeta(book)
                loadBookInfo(book, showLoading = true)
                return
            }
            // 已加架：网络/文库同一路径——先画 Room，有旧目录就带上，再后台刷新。
            syncUiState(
                isTocLoading = BookInfoCloudOpen.showTocLoading(
                    origin = book.origin,
                    inBookshelf = true,
                    hasMemoryChapters = false,
                ),
                isDetailLoading = true,
            )
            refreshMeta(book)
            execute {
                appDb.bookChapterDao.getChapterList(book.bookUrl)
            }.onSuccess { chapters ->
                if (currentBook?.bookUrl != book.bookUrl) return@onSuccess
                currentChapterList = chapters
                syncUiState(isTocLoading = false)
                loadBookInfo(book, showLoading = false)
            }.onError {
                if (currentBook?.bookUrl != book.bookUrl) return@onError
                loadBookInfo(book, showLoading = false)
            }
            return
        }
        syncUiState(
            isTocLoading = false,
            isDetailLoading = book.tocUrl.isEmpty() && !book.isLocal,
        )
        refreshMeta(book)
        upCoverByRule(book)
        if (book.tocUrl.isEmpty() && !book.isLocal) {
            // 未加架书：先查内存缓存，命中则直接展示，跳过网络请求
            val cached = bookInfoMemoryCache.get(book.bookUrl)
            if (cached != null) {
                currentBook = cached.book
                currentChapterList = cached.chapters.orEmpty()
                syncUiState(isTocLoading = false, isDetailLoading = false)
                return
            }
            loadBookInfo(book, showLoading = false)
        } else {
            execute {
                appDb.bookChapterDao.getChapterList(book.bookUrl)
            }.onSuccess { chapters ->
                if (chapters.isNotEmpty()) {
                    currentChapterList = chapters
                    syncUiState(isTocLoading = false)
                } else {
                    loadChapter(book, showLoading = false)
                }
            }.onError {
                loadChapter(book, showLoading = false)
            }
        }
    }

    private fun upCoverByRule(book: Book) {
        if (NoveliaBookMirror.isCloudOrigin(book.origin)) return
        execute {
            if (book.coverUrl.isNullOrBlank() && book.customCoverUrl.isNullOrBlank()) {
                val coverUrl = BookCover.searchCover(book)
                if (!coverUrl.isNullOrBlank()) {
                    book.customCoverUrl = coverUrl
                    if (inBookshelf) {
                        saveBook(book)
                    }
                }
            }
            book
        }.onSuccess {
            if (currentBook?.bookUrl == it.bookUrl) {
                currentBook = it
                syncUiState()
            }
        }
    }

    private fun refreshMeta(book: Book) {
        execute {
            book.upKind()
            val userGroupIds = appDb.bookGroupDao.idsSum
            val groupAnd = userGroupIds and book.group
            val hasCustomGroup = book.group > 0L && groupAnd != 0L
            val groupNames = appDb.bookGroupDao.getGroupNames(book.group).joinToString(",")
            val normalizedGroupNames = groupNames.ifBlank { null }
            appDb.bookDao.update(book)
            val finalKinds = book.kind?.splitNotBlank(",", "\n").orEmpty().map { src ->
                if (NoveliaBookMirror.isNoveliaOrigin(book.origin)) {
                    tagDictRepository.translateSrcToDst(src)?.takeIf { it.isNotBlank() } ?: src
                } else {
                    src
                }
            }
            val enabledRules = appDb.highlightTagRuleDao.getEnabled()
            val (highlighted, regular) = parseHighlightedTags(finalKinds, enabledRules)
            HighlightMeta(highlighted, regular, normalizedGroupNames, hasCustomGroup)
        }.onSuccess {
            currentHighlightedTags = it.highlighted
            currentKindLabels = it.regular
            currentGroupNames = it.groupNames
            currentHasCustomGroup = it.hasCustomGroup
            syncUiState()
        }
    }

    private data class HighlightMeta(
        val highlighted: List<HighlightedTag>,
        val regular: List<String>,
        val groupNames: String?,
        val hasCustomGroup: Boolean,
    )

    private fun loadChapter(
        book: Book,
        scope: CoroutineScope = viewModelScope,
        showLoading: Boolean = true,
    ) {
        syncUiState(isTocLoading = showLoading)
        if (book.isLocal) {
            execute(scope) {
                LocalBook.getChapterList(book).also {
                    appDb.bookDao.update(book)
                    appDb.bookChapterDao.delByBook(book.bookUrl)
                    appDb.bookChapterDao.insert(*it.toTypedArray())
                    ReadBook.onChapterListUpdated(book)
                }
            }.onSuccess {
                currentBook = book
                currentChapterList = it
                syncUiState(isTocLoading = false)
            }.onError {
                currentChapterList = emptyList()
                syncUiState(isTocLoading = false)
                context.toastOnUi("LoadTocError:${it.localizedMessage}")
            }
        } else {
            val oldBook = book.copy()
            execute(scope) { NoveliaWebBook.getChapterList(book) }
                .onSuccess(IO) { chapters ->
                    if (inBookshelf) {
                        appDb.bookDao.replace(oldBook, book)
                        if (oldBook.bookUrl != book.bookUrl) {
                            BookHelp.updateCacheFolder(oldBook, book)
                        }
                        // 删除+插入包事务：阅读器 bootstrap 若在两步之间读到空目录会
                        // 直接判定加载失败（进书偶发「加载失败」遮罩的根源）
                        appDb.withTransaction {
                            appDb.bookChapterDao.delByBook(oldBook.bookUrl)
                            appDb.bookChapterDao.insert(*chapters.toTypedArray())
                        }
                        ReadBook.onChapterListUpdated(book)
                    }
                    currentBook = book
                    currentChapterList = chapters
                    if (!inBookshelf) {
                        // 未加架书：目录写入内存缓存
                        bookInfoMemoryCache.putBook(book)
                        bookInfoMemoryCache.putChapters(book.bookUrl, chapters)
                    }
                    syncUiState(isTocLoading = false)
                }.onError {
                    if (showLoading) {
                        currentChapterList = emptyList()
                        context.toastOnUi(R.string.error_get_chapter_list)
                    }
                    syncUiState(isTocLoading = false)
                    AppLog.put("获取目录失败\n${it.localizedMessage}", it)
                }
        }
    }

    private fun loadWebFile(book: Book) {
        execute {
        val fileNameNoExtension = if (book.author.isBlank()) {
            book.name
        } else {
            "${book.name} ${context.getString(R.string.ui_label_author_prefix)}${book.author}"
        }
            book.downloadUrls.orEmpty().map { url ->
                val analyzeUrl = AnalyzeUrl(
                    url,
                    coroutineContext = coroutineContext,
                )
                val fileName = UrlUtil.getFileName(analyzeUrl)
                    ?: "${fileNameNoExtension}.${analyzeUrl.type}"
                BookInfoWebFile(url = url, name = fileName)
            }
        }.onSuccess {
            currentWebFiles = it
            syncUiState(isTocLoading = false)
        }.onError {
            currentWebFiles = emptyList()
            context.toastOnUi("LoadWebFileError\n${it.localizedMessage}")
            syncUiState(isTocLoading = false)
        }
    }

    private fun onReadClick() {
        val book = currentBook ?: return
        if (book.isWebFile) {
            // 暂时废弃：本地书链路停用，webFile 书不响应阅读（前端入口已在 BookInfoScreen 隐藏）
            return
        } else if (book.origin == NoveliaBookMirror.ORIGIN_WENKU) {
            applyWenkuGallery(WenkuGalleryFocus.Event.ReadBar)
        } else {
            readBook(book)
        }
    }

    private fun onShelfClick() {
        val book = currentBook ?: return
        if (inBookshelf) {
            // 已入架：改弹「书架操作」Sheet（上游 45a9425c87）——平铺其他副本/分组/删除，
            // 不再直接进删除确认。无其他副本时 Sheet 只剩分组/删除两键。
            viewModelScope.launch {
                val copies = findBookshelfConflictUseCase.execute(book)
                    ?.candidates.orEmpty()
                    .filter { it.bookUrl != book.bookUrl }
                _uiState.update { it.copy(shelfCopies = copies) }
                setSheet(BookInfoSheet.ShelfActions)
            }
        } else if (book.isWebFile) {
            // 暂时废弃：本地书链路停用，未加架的 webFile 书不响应（前端入口已在 BookInfoScreen 隐藏）
            return
        } else if (NoveliaBookMirror.isCloudOrigin(book.origin)) {
            when {
                isNoveliaLoggedIn() -> setSheet(BookInfoSheet.FavoredFolderPicker)
                BookshelfConfig.allowOfflineNoveliaFavorites ->
                    addNoveliaCloudToShelf(book, NoveliaShelfIds.DEFAULT_FOLDER)
                else -> emitEffect(BookInfoEffect.RequireLogin())
            }
        } else {
            addToBookshelf()
        }
    }

    private fun selectFavoredFolder(favoredId: String) {
        val book = currentBook ?: return
        if (!NoveliaBookMirror.isCloudOrigin(book.origin)) return
        if (inBookshelf) {
            // 已收藏 → 换夹
            execute {
                if (refreshLoggedIn()) {
                    noveliaShelfGateway.putFavorite(book.bookUrl, book.origin, favoredId)
                } else if (BookshelfConfig.allowOfflineNoveliaFavorites) {
                    book.variable = NoveliaShelfMerger.withFavoredId(book.variable, favoredId)
                    book.save()
                } else {
                    throw NoveliaLoginRequiredException()
                }
                book
            }.onSuccess {
                // putFavorite 已写 DB；刷新当前内存书
                currentBook = appDb.bookDao.getBook(book.bookUrl) ?: book
                syncUiState()
            context.toastOnUi(R.string.ui_msg_moved_to_favorites)
            }.onError {
                if (it is NoveliaLoginRequiredException) {
                    emitEffect(BookInfoEffect.RequireLogin())
                    return@onError
                }
                AppLog.put("换收藏夹失败", it)
            context.toastOnUi(it.localizedMessage ?: context.getString(R.string.ui_msg_move_favorites_failed))
            }
        } else {
            addNoveliaCloudToShelf(book, favoredId)
        }
    }

    private fun isNoveliaLoggedIn(): Boolean = loggedIn

    private suspend fun refreshLoggedIn(): Boolean {
        val next = !authTokenProvider.accessToken().isNullOrBlank()
        loggedIn = next
        return next
    }

    private fun currentContentKind(): NoveliaContentKind {
        val origin = currentBook?.origin
        return if (origin == NoveliaBookMirror.ORIGIN_WENKU) {
            NoveliaContentKind.Wenku
        } else {
            NoveliaContentKind.Web
        }
    }

    private fun createFavoredFolder(title: String, onCreated: (String?) -> Unit) {
        val kind = currentContentKind()
        execute {
            createNoveliaFavoredFolder(
                isLoggedIn = refreshLoggedIn(),
                folderStore = noveliaFavoredFolderStore,
                shelfGateway = noveliaShelfGateway,
                kind = kind,
                title = title,
            )
        }.onSuccess { onCreated(it) }.onError {
            if (it is NoveliaFavoredFolderLoginRequired || it is NoveliaLoginRequiredException) {
                emitEffect(BookInfoEffect.RequireLogin())
            } else {
                context.toastOnUi(createNoveliaFavoredFolderErrorMessage(context, it))
            }
            onCreated(null)
        }
    }

    private fun deleteFavoredFolderFromPicker(folderId: String) {
        deleteFavoredFolderWithMode(folderId, DeleteFolderMode.ONLY)
    }

    private fun deleteFavoredFolderWithMode(
        folderId: String,
        mode: DeleteFolderMode,
        targetFolderId: String? = null,
    ) {
        val book = currentBook
        val kind = currentContentKind()
        val bookUrl = book?.bookUrl
        val wasInDeletedFolder = book != null &&
            book.getVariable(NoveliaBookMirror.VAR_FAVORED_ID) == folderId
        execute {
            val books = collectFolderBookRefs(kind, folderId)
            val result = deleteNoveliaFavoredFolderWithMode(
                shelfGateway = noveliaShelfGateway,
                kind = kind,
                folderId = folderId,
                mode = mode,
                targetFolderId = targetFolderId,
                books = books,
            )
            if (wasInDeletedFolder && book != null) {
                when (mode) {
                    DeleteFolderMode.ONLY -> {
                        book.variable = NoveliaShelfMerger.withoutFavoredId(book.variable)
                        if (!book.isNotShelf) book.save()
                        currentBook = book
                    }
                    DeleteFolderMode.UNFAVORITE -> {
                        inBookshelf = false
                        book.variable = NoveliaShelfMerger.withoutFavoredId(book.variable)
                        currentBook = appDb.bookDao.getBook(book.bookUrl) ?: book
                    }
                    DeleteFolderMode.MIGRATE -> {
                        val refreshed = bookUrl?.let { appDb.bookDao.getBook(it) }
                        if (refreshed != null) {
                            currentBook = refreshed
                        } else if (targetFolderId != null) {
                            book.variable = NoveliaShelfMerger.withFavoredId(
                                book.variable,
                                targetFolderId,
                            )
                            currentBook = book
                        }
                    }
                }
            } else if (bookUrl != null) {
                appDb.bookDao.getBook(bookUrl)?.let { currentBook = it }
            }
            result
        }.onSuccess { result ->
            syncUiState()
            context.toastOnUi(result.toastMessage(context))
        }.onError {
            if (it is NoveliaLoginRequiredException) {
                emitEffect(BookInfoEffect.RequireLogin())
                return@onError
            }
            context.toastOnUi(it.localizedMessage ?: context.getString(R.string.ui_msg_delete_failed))
        }
    }

    private fun collectFolderBookRefs(
        kind: NoveliaContentKind,
        folderId: String,
    ): List<NoveliaFolderBookRef> {
        val origin = NoveliaBookMirror.origin(kind)
        return appDb.bookDao.getBooksByOrigins(listOf(origin))
            .filter { NoveliaShelfMerger.favoredIdOf(it) == folderId }
            .map { NoveliaFolderBookRef(it.bookUrl, it.origin) }
    }

    private fun onTocClick() {
        val book = currentBook ?: return
        if (book.origin == NoveliaBookMirror.ORIGIN_WENKU) {
            context.toastOnUi(R.string.ui_msg_select_wenku_volume_below)
            return
        }
        if (currentChapterList.isEmpty()) {
            context.toastOnUi(R.string.chapter_list_empty)
            return
        }
        if (!inBookshelf) {
            book.addType(BookType.notShelf)
            saveBook(book) {
                saveChapterList {
                    emitEffect(BookInfoEffect.OpenToc(book.bookUrl))
                }
            }
        } else {
            emitEffect(BookInfoEffect.OpenToc(book.bookUrl))
        }
    }

    private fun updateGroup(groupId: Long) {
        currentBook?.let { book ->
            book.group = groupId
            currentGroupNames = null
            currentHasCustomGroup = false
            refreshMeta(book)
            if (inBookshelf) {
                saveBook(book)
            } else if (groupId > 0) {
                addToBookshelf()
            } else {
                syncUiState()
            }
        }
    }

    private fun updateCover(coverUrl: String) {
        currentBook?.let { book ->
            book.customCoverUrl = coverUrl
            currentBook = book
            syncUiState()
            if (inBookshelf) {
                saveBook(book)
            }
        }
    }
    private fun deleteBook(deleteOriginal: Boolean) {
        currentBook?.let { book ->
            LocalConfig.deleteBookOriginal = deleteOriginal
            _uiState.update { it.copy(deleteOriginal = deleteOriginal) }
            delBook(deleteOriginal) {
                emitEffect(BookInfoEffect.Finish(resultCode = RESULT_OK))
            }
        }
    }

    private fun handleWebFileSelection(webFile: BookInfoWebFile, openAfterImport: Boolean) {
        when {
            webFile.isSupported -> {
                dismissSheet()
                importOrDownloadWebFile<Book>(webFile) { book ->
                    if (openAfterImport) {
                        openReader(book)
                    }
                }
            }

            webFile.isSupportDecompress -> {
                importOrDownloadWebFile<Uri>(webFile) { uri ->
                    getArchiveFilesName(uri) { fileNames ->
                        if (fileNames.size == 1) {
                            importArchiveBook(uri, fileNames.first()) { book ->
                                if (openAfterImport) {
                                    openReader(book)
                                }
                            }
                        } else {
                            setSheet(
                                BookInfoSheet.ArchiveEntries(
                                    archiveUri = uri,
                                    entries = fileNames,
                                    openAfterImport = openAfterImport,
                                )
                            )
                        }
                    }
                }
            }

            else -> {
                showDialog(BookInfoDialog.UnsupportedWebFile(webFile, openAfterImport))
            }
        }
    }

    private fun readBook(book: Book) {
        if (!inBookshelf) {
            book.addType(BookType.notShelf)
            saveBook(book) {
                saveChapterList {
                    openReader(book)
                }
            }
        } else {
            saveBook(book) {
                openReader(book)
            }
        }
    }

    private fun openReader(book: Book) {
        emitEffect(BookInfoEffect.OpenReader(book.uiCopy(), inBookshelf, chapterChanged))
    }

    private fun handleMenuAction(action: BookInfoMenuAction) {
        val book = currentBook ?: return
        when (action) {
            BookInfoMenuAction.Edit -> {
                if (currentBook?.origin?.let { NoveliaBookMirror.isCloudOrigin(it) } != true) {
                    openEdit()
                }
            }
            BookInfoMenuAction.Share -> {
                val bookJson = GSON.toJson(book)
                emitEffect(
                    BookInfoEffect.PerformAction(

                        action = BookInfoAction.ShareText(
                            chooserTitle = book.name,
                            text = "${book.bookUrl}#$bookJson",
                        )
                    )
                )
            }

            BookInfoMenuAction.Refresh -> refreshCurrentBook()
            BookInfoMenuAction.ReadRecord -> setSheet(BookInfoSheet.ReadRecord)

            BookInfoMenuAction.Top -> topBook()
            BookInfoMenuAction.CopyBookUrl -> emitEffect(
                BookInfoEffect.PerformAction(

                    action = BookInfoAction.CopyText(book.bookUrl),
                )
            )

            BookInfoMenuAction.CopyTocUrl -> emitEffect(
                BookInfoEffect.PerformAction(

                    action = BookInfoAction.CopyText(book.tocUrl),
                )
            )

            BookInfoMenuAction.ToggleCanUpdate -> toggleCanUpdate()
            BookInfoMenuAction.ToggleReadRecordDisabled -> toggleReadRecordDisabled()
            BookInfoMenuAction.ToggleSplitLongChapter -> toggleSplitLongChapter()
            BookInfoMenuAction.ToggleDeleteAlert -> toggleDeleteAlert()
            BookInfoMenuAction.ClearCache -> emitEffect(
                BookInfoEffect.PerformAction(

                    action = BookInfoAction.ClearCache,
                )
            )

            BookInfoMenuAction.ShowLog -> showAppLog()
        }
    }

    private fun onAuthorClick(author: String, longClick: Boolean) {
        val book = currentBook ?: return
        val section = searchSectionFor(book)
        val keyword = author.trim().ifBlank { book.author }
        if (NoveliaBookMirror.isCloudOrigin(book.origin) && !longClick) {
            openMetaSearch(MetaSearchKind.Author, keyword)
            return
        }
        emitEffect(
            BookInfoEffect.PerformAction(

                action = BookInfoAction.Search(
                    keyword = keyword,
                    section = section,
                ),
            )
        )
    }

    private fun onBookNameClick(longClick: Boolean) {
        val book = currentBook ?: return
        emitEffect(
            BookInfoEffect.PerformAction(

                action = BookInfoAction.Search(
                    keyword = book.name,
                    section = searchSectionFor(book),
                ),
            )
        )
    }

    private fun searchTag(label: String) {
        val book = currentBook ?: return
        execute {
            val sourceTags = book.getVariable(NoveliaBookMirror.VAR_KEYWORDS)
                .splitNotBlank(",").toList()
                .ifEmpty { book.kind?.splitNotBlank(",", "\n")?.toList().orEmpty() }
            val source = tagDictRepository.sourceTagForSearch(label, sourceTags)
            if (source.isBlank()) return@execute null
            BookInfoEffect.OpenSearch(
                key = source + "$",
                section = searchSectionFor(book),
            )
        }.onSuccess { effect -> effect?.let(::emitEffect) }
    }

    private enum class MetaSearchKind { Author, Artist, Publisher }

    private fun openMetaSearch(kind: MetaSearchKind, value: String) {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return
        val key = when (kind) {
            MetaSearchKind.Author, MetaSearchKind.Artist, MetaSearchKind.Publisher ->
                SearchQueryCompiler.quoteKeywordIfNeeded(trimmed)
        }
        if (key.isBlank()) return
        emitEffect(
            BookInfoEffect.OpenSearch(
                key = key,
                section = searchSectionFor(currentBook),
            ),
        )
    }

    private fun searchSectionFor(book: Book?): DiscoverSection? = when (book?.origin) {
        NoveliaBookMirror.ORIGIN_WEB -> DiscoverSection.Web
        NoveliaBookMirror.ORIGIN_WENKU -> DiscoverSection.Wenku
        else -> null
    }

    private fun onOriginClick() {
        val book = currentBook ?: return
        if (book.isLocal) return
        // 书源编辑界面已随 L1 裁剪移除;Novelia 合成源不在库中,来源点击统一提示无源
        context.toastOnUi(R.string.error_no_source)
    }

    fun getArchiveFilesName(archiveFileUri: Uri, onSuccess: (List<String>) -> Unit) {
        execute {
            ArchiveUtils.getArchiveFilesName(archiveFileUri) {
                AppPattern.bookFileRegex.matches(it)
            }
        }.onError {
            AppLog.put("getArchiveEntriesName Error:\n${it.localizedMessage}", it)
            context.toastOnUi("getArchiveEntriesName Error:\n${it.localizedMessage}")
        }.onSuccess {
            onSuccess.invoke(it)
        }
    }

    fun importArchiveBook(
        archiveFileUri: Uri,
        archiveEntryName: String,
        success: ((Book) -> Unit)? = null,
    ) {
        execute {
            val suffix = archiveEntryName.substringAfterLast(".")
            LocalBook.importArchiveFile(
                archiveFileUri,
                currentBook!!.getExportFileName(suffix)
            ) {
                it.contains(archiveEntryName)
            }.first()
        }.onSuccess {
            val book = changeToLocalBook(it)
            success?.invoke(book)
        }.onError {
            AppLog.put("importArchiveBook Error:\n${it.localizedMessage}", it)
            context.toastOnUi("importArchiveBook Error:\n${it.localizedMessage}")
        }
    }

    fun <T> importOrDownloadWebFile(webFile: BookInfoWebFile, success: ((T) -> Unit)? = null) {
        val book = currentBook ?: return
        execute {
            setBusy(true)
            if (webFile.isSupported) {
                val localBook = LocalBook.importFileOnLine(
                    webFile.url,
                    book.getExportFileName(webFile.suffix),
                    null
                )
                changeToLocalBook(localBook)
            } else {
                LocalBook.saveBookFile(
                    webFile.url,
                    book.getExportFileName(webFile.suffix),
                    null
                )
            }
        }.onSuccess {
            @Suppress("UNCHECKED_CAST")
            success?.invoke(it as T)
        }.onError {
            when (it) {
                is NoBooksDirException -> emitEffect(BookInfoEffect.OpenSelectBooksDir)
                else -> {
                    AppLog.put("ImportWebFileError\n${it.localizedMessage}", it)
                    context.toastOnUi("ImportWebFileError\n${it.localizedMessage}")
                }
            }
        }.onFinally {
            setBusy(false)
        }
    }

    private fun changeToLocalBook(localBook: Book): Book {
        return LocalBook.mergeBook(localBook, currentBook).let {
            currentBook = it
            currentWebFiles = emptyList()
            inBookshelf = true
            syncUiState(isTocLoading = true)
            refreshMeta(it)
            loadChapter(it)
            it
        }
    }

    private fun observeReadRecordIfNeeded(book: Book?) {
        if (book == null) {
            clearReadRecordObserve()
            return
        }
        val key = io.novelia.app.data.novelia.WenkuVolumeBooks.readRecordKey(book)
        if (observingReadRecordKey == key && readRecordObserveJob?.isActive == true) return
        observingReadRecordKey = key
        readRecordObserveJob?.cancel()
        readRecordObserveJob = viewModelScope.launch {
            combine(
                readRecordRepository.getBookReadTime(key),
                readRecordRepository.getBookTimelineDays(key)
            ) { totalTime, timelineDays ->
                totalTime to timelineDays
            }.collectLatest { (totalTime, timelineDays) ->
                currentReadRecordTotalTime = totalTime
                currentReadRecordTimelineDays = timelineDays
                _uiState.update {
                    it.copy(
                        readRecordTotalTime = currentReadRecordTotalTime,
                        readRecordTimelineDays = currentReadRecordTimelineDays
                    )
                }
            }
        }
    }

    private fun clearReadRecordObserve() {
        readRecordObserveJob?.cancel()
        readRecordObserveJob = null
        observingReadRecordKey = null
        currentReadRecordTotalTime = 0L
        currentReadRecordTimelineDays = emptyList()
    }

    private fun dismissSheet() {
        setSheet(BookInfoSheet.None)
    }

    private fun setSheet(sheet: BookInfoSheet) {
        _uiState.update { it.copy(sheet = sheet) }
    }

    private fun dismissDialog() {
        showDialog(null)
    }

    private fun showDialog(dialog: BookInfoDialog?) {
        _uiState.update { it.copy(dialog = dialog) }
    }

    private fun setBusy(isBusy: Boolean) {
        _uiState.update { it.copy(isBusy = isBusy) }
    }

    private fun setLoadingVolumeAsin(asin: String?) {
        _uiState.update { it.copy(loadingVolumeAsin = asin) }
    }

    /** Parallel seed extract so new-book theme is ready before/with first cover paint. */
    private fun prewarmBookCoverSeedColor(coverPath: String?, origin: String?) {
        val path = coverPath?.takeIf { it.isNotBlank() && it != "use_default_cover" } ?: return
        if (cachedImageSeedColor(path) != null) return
        prewarmImageSeedColor(
            imageLoader = imageLoader,
            context = context,
            data = path,
        ) {
            setParameter("sourceOrigin", origin)
            setParameter("loadOnlyWifi", CoverConfig.loadCoverOnlyWifi)
        }
    }

    private fun syncUiState(
        isTocLoading: Boolean = _uiState.value.isTocLoading,
        isDetailLoading: Boolean = _uiState.value.isDetailLoading,
    ) {
        val wenkuSettings = currentBook
            ?.takeIf { it.origin == NoveliaBookMirror.ORIGIN_WENKU }
            ?.let { WenkuVolumeBooks.readerSettingsOf(it) }
            ?: NoveliaWebReaderSettings.Default
        val wenkuEngines = currentBook
            ?.takeIf { it.origin == NoveliaBookMirror.ORIGIN_WENKU }
            ?.let { WenkuVolumeBooks.availableEnginesAcrossVolumes(it) }
            .orEmpty()
            .toImmutableList()
        _uiState.update {
            it.copy(
                book = currentBook?.toBookInfoBookUi(),
                noveliaWebDetail = currentBook?.toNoveliaWebDetailUiOrNull(context.resources),
                noveliaWenkuDetail = currentBook?.toNoveliaWenkuDetailUiOrNull(context.resources),
                noveliaWenkuReaderSettings = wenkuSettings,
                noveliaWenkuAvailableEngines = wenkuEngines,
                hasChapters = currentChapterList.isNotEmpty(),
                webFiles = currentWebFiles,
                highlightedTags = currentHighlightedTags,
                kindLabels = currentKindLabels,
                groupNames = currentGroupNames,
                hasCustomGroup = currentHasCustomGroup,
                readRecordTotalTime = currentReadRecordTotalTime,
                readRecordTimelineDays = currentReadRecordTimelineDays,
                inBookshelf = inBookshelf,
                isLoggedIn = isNoveliaLoggedIn(),
                isTocLoading = isTocLoading,
                isDetailLoading = isDetailLoading,
                deleteAlertEnabled = LocalConfig.bookInfoDeleteAlert,
                deleteOriginal = LocalConfig.deleteBookOriginal,
            )
        }
    }

    private fun updateWenkuReaderSettings(settings: NoveliaWebReaderSettings) {
        val book = currentBook ?: return
        if (book.origin != NoveliaBookMirror.ORIGIN_WENKU) return
        runCatching {
            WenkuVolumeBooks.saveParentReaderSettings(book, settings)
        }.onSuccess {
            // 立即刷新 UI（含分卷「已缓存」勾，fingerprint 变化后会变灰）
            syncUiState()
        }.onFailure {
            AppLog.put("保存文库阅读版本失败", it)
            context.toastOnUi(it.localizedMessage ?: context.getString(R.string.save_failed))
        }
    }

    private fun onWenkuWebNovelClick() {
        val webIds = _uiState.value.noveliaWenkuDetail?.webIds.orEmpty()
        when (webIds.size) {
            0 -> return
            1 -> openWenkuWebNovel(webIds.first())
            else -> showDialog(BookInfoDialog.SelectWenkuWebNovel(webIds.toImmutableList()))
        }
    }

    private fun openWenkuWebNovel(webId: String) {
        val slash = webId.indexOf('/')
        if (slash <= 0 || slash >= webId.lastIndex) {
            context.toastOnUi(R.string.ui_msg_invalid_web_version_url)
            return
        }
        val providerId = webId.substring(0, slash).trim()
        val novelId = webId.substring(slash + 1).trim()
        if (providerId.isEmpty() || novelId.isEmpty()) {
            context.toastOnUi(R.string.ui_msg_invalid_web_version_url)
            return
        }
        emitEffect(
            BookInfoEffect.NavigateToBookInfo(
                name = novelId,
                author = "",
                bookUrl = NoveliaBookMirror.webBookUrl(providerId, novelId),
                origin = NoveliaBookMirror.ORIGIN_WEB,
                coverPath = null,
            ),
        )
    }

    private fun onWenkuVolumeClick(asin: String) {
        val book = currentBook ?: return
        if (book.origin != NoveliaBookMirror.ORIGIN_WENKU) return
        // 已有分卷在加载时忽略重复点击
        if (_uiState.value.loadingVolumeAsin != null) return
        applyWenkuGallery(WenkuGalleryFocus.Event.TapCover(asin))
    }

    /** 画廊状态机：放大态纯 UI；仅 open 意图才 ensure/建卷 */
    private fun applyWenkuGallery(event: WenkuGalleryFocus.Event) {
        val book = currentBook ?: return
        if (book.origin != NoveliaBookMirror.ORIGIN_WENKU) return
        val result = WenkuGalleryFocus.reduce(_uiState.value.focusedVolumeAsin, event)
        _uiState.update {
            it.copy(
                focusedVolumeAsin = result.focusedAsin,
                volumeProgress = null,
            )
        }
        when (val open = result.open) {
            is WenkuGalleryFocus.OpenTarget.Volume -> {
                val volume = WenkuVolumeBooks.resolveVolume(book, open.asin)
                if (volume == null) {
            context.toastOnUi(R.string.ui_msg_volume_no_epub)
                    return
                }
                openWenkuVolumeReading(book, volume)
            }
            WenkuGalleryFocus.OpenTarget.Resume -> openWenkuVolumeReading(book, volume = null)
            null -> {
                if (result.focusedAsin != null) {
                    queryVolumeProgress(result.focusedAsin)
                }
            }
        }
    }

    /** 放大态进入时懒查分卷阅读进度 */
    private fun queryVolumeProgress(asin: String) {
        val book = currentBook ?: return
        viewModelScope.launch {
            val progress = withContext(IO) {
                val volume = WenkuVolumeBooks.resolveVolume(book, asin) ?: return@withContext null
                val novelId = NoveliaBookMirror.parseWenkuBookUrl(book.bookUrl) ?: return@withContext null
                val bookUrl = WenkuVolumeBooks.volumeBookUrl(novelId, volume.filename)
                val volBook = appDb.bookDao.getBook(bookUrl) ?: return@withContext null
                VolumeProgress(
                    durChapterIndex = volBook.durChapterIndex,
                    totalChapterNum = volBook.totalChapterNum,
                    durChapterTitle = volBook.durChapterTitle,
                )
            }
            // 只回填如果仍在看同一卷
            if (_uiState.value.focusedVolumeAsin == asin) {
                _uiState.update { it.copy(volumeProgress = progress) }
            }
        }
    }

    /**
     */
    private fun openWenkuVolumeReading(
        parent: Book,
        volume: WenkuVolumeBooks.VolumeRef?,
    ) {
        if (_uiState.value.loadingVolumeAsin != null) return
        val hintAsin = volume?.asin
            ?: WenkuVolumeBooks.lastOrFirstVolume(parent)?.asin
        setLoadingVolumeAsin(hintAsin)
        execute {
            WenkuVolumeBooks.openForReading(parent, volume) {
                NoveliaWebBook.getBookInfo(parent, canReName = false)
                if (inBookshelf) parent.save()
                currentBook = parent
            }
        }.onSuccess { volumeBook ->
            chapterChanged = true
            syncUiState()
            openReader(volumeBook)
        }.onError {
            if (it is NoveliaLoginRequiredException) {
                emitEffect(BookInfoEffect.RequireLogin())
                return@onError
            }
            AppLog.put("打开文库分卷失败", it)
            context.toastOnUi(it.localizedMessage ?: context.getString(R.string.ui_msg_open_volume_failed))
        }.onFinally {
            setLoadingVolumeAsin(null)
        }
    }

    private fun emitEffect(effect: BookInfoEffect) {
        _effects.tryEmit(effect)
    }

    private fun Book.toBookInfoBookUi(): BookInfoBookUi {
        return BookInfoBookUi(
            bookUrl = bookUrl,
            name = name,
            author = author,
            realAuthor = getRealAuthor(),
            origin = origin,
            originName = originName,
            coverPath = getDisplayCover(),
            group = group,
            isLocal = isLocal,
            type = type,
            canUpdate = canUpdate,
            disableReadRecord = disableReadRecord,
            splitLongChapter = getSplitLongChapter(),
            durChapterTitle = durChapterTitle,
            latestChapterTitle = latestChapterTitle,
            totalChapterNum = totalChapterNum,
            durChapterIndex = durChapterIndex,
            remark = remark,
            displayIntro = getDisplayIntro(),
            favoredId = getVariable(NoveliaBookMirror.VAR_FAVORED_ID).takeIf { it.isNotBlank() },
            variable = variable,
        )
    }

    private fun Book.uiCopy(): Book {
        return copy().also { snapshot ->
            snapshot.infoHtml = infoHtml
            snapshot.tocHtml = tocHtml
            snapshot.downloadUrls = downloadUrls
        }
    }
}

private val BookInfoWebFile.suffix: String
    get() = UrlUtil.getSuffix(name)

private val BookInfoWebFile.isSupported: Boolean
    get() = AppPattern.bookFileRegex.matches(name)

private val BookInfoWebFile.isSupportDecompress: Boolean
    get() = AppPattern.archiveFileRegex.matches(name)
