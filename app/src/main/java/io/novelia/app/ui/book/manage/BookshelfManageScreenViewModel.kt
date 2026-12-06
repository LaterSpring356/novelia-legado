package io.novelia.app.ui.book.manage

import android.app.Application
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.base.BaseViewModel
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookGroup
import io.novelia.app.data.novelia.DeleteFolderMode
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.NoveliaFavoredFolderStore
import io.novelia.app.data.novelia.NoveliaFolderBookRef
import io.novelia.app.data.novelia.api.AuthTokenProvider
import io.novelia.app.data.novelia.collectNoveliaFolderBooks
import io.novelia.app.data.novelia.createNoveliaFavoredFolder
import io.novelia.app.data.novelia.createNoveliaFavoredFolderErrorMessage
import io.novelia.app.data.novelia.deleteNoveliaFavoredFolderWithMode
import io.novelia.app.data.novelia.removeNoveliaFavorites
import io.novelia.app.data.novelia.toastMessage
import io.novelia.app.data.repository.BookGroupRepository
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.data.repository.SearchRepository
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaShelfGateway
import io.novelia.app.domain.usecase.BatchCacheDownloadUseCase
import io.novelia.app.domain.usecase.CacheBookChaptersUseCase
import io.novelia.app.domain.usecase.ClearBookCacheUseCase
import io.novelia.app.domain.usecase.DeleteBooksUseCase
import io.novelia.app.domain.usecase.UpdateBooksGroupUseCase
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.isLocal
import io.novelia.app.help.book.pinnedFromVariable
import io.novelia.app.help.config.LocalConfig
import io.novelia.app.model.CacheBook
import io.novelia.app.service.ExportBookService
import io.novelia.app.ui.config.bookshelfConfig.BookshelfConfig
import io.novelia.app.ui.config.bookshelfConfig.BookshelfManageScreenConfig
import io.novelia.app.ui.main.bookshelf.NoveliaShelfTabs
import io.novelia.app.ui.main.bookshelf.toLightBook
import io.novelia.app.utils.cnCompare
import io.novelia.app.utils.move
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min

data class BookshelfManageScreenExportConfig(
    val exportUseReplace: Boolean = true,
    val enableCustomExport: Boolean = false,
    val exportNoChapterName: Boolean = false,
    val exportPictureFile: Boolean = false,
    val exportOrganizeFolders: Boolean = false,
    val parallelExportBook: Boolean = false,
    val exportType: Int = 0,
    val exportCharset: String = "UTF-8",
    val bookExportFileName: String? = null,
    val episodeExportFileName: String = ""
)

data class BookshelfManageScreenUiState(
    val groupId: Long = -1,
    val groupName: String? = null,
    val groupList: List<BookGroup> = emptyList(),
    val folderIds: Map<Long, String> = emptyMap(),
    val folderNames: Map<String, String> = emptyMap(),
    val kind: NoveliaContentKind = NoveliaContentKind.Web,
    val isCloudManage: Boolean = false,
    val books: List<Book> = emptyList(),
    val bookSort: Int = BookshelfConfig.bookshelfSort,
    val bookSortOrder: Int = BookshelfConfig.bookshelfSortOrder,
    val isDownloadRunning: Boolean = false,
    val cacheVersion: Long = 0,
    val deleteBookOriginal: Boolean = LocalConfig.deleteBookOriginal,
    val exportConfig: BookshelfManageScreenExportConfig = BookshelfManageScreenExportConfig()
)

sealed interface BookshelfManageScreenIntent {
    data class Initialize(val groupId: Long, val kind: NoveliaContentKind? = null) : BookshelfManageScreenIntent
    data class ChangeGroup(val groupId: Long) : BookshelfManageScreenIntent
    data class StartDownloadForVisibleBooks(
        val books: List<Book>,
        val downloadAllChapters: Boolean
    ) : BookshelfManageScreenIntent
    data object StopDownload : BookshelfManageScreenIntent
    data class ToggleBookDownload(val book: Book) : BookshelfManageScreenIntent
    data class DeleteBookDownload(val bookUrl: String) : BookshelfManageScreenIntent
    data class ClearBookCache(val book: Book) : BookshelfManageScreenIntent
    data class MoveBooksToGroup(val bookUrls: Set<String>, val groupId: Long) : BookshelfManageScreenIntent
    data class MoveBooksToFavoredFolder(val bookUrls: Set<String>, val favoredId: String) : BookshelfManageScreenIntent
    data class DeleteBooks(val bookUrls: Set<String>, val deleteOriginal: Boolean) : BookshelfManageScreenIntent
    data class RemoveFavorites(val bookUrls: Set<String>) : BookshelfManageScreenIntent
    data class ClearCachesForBooks(val bookUrls: Set<String>) : BookshelfManageScreenIntent
    data class MoveBookOrder(val fromIndex: Int, val toIndex: Int) : BookshelfManageScreenIntent
    data class DownloadBooks(val bookUrls: Set<String>, val downloadAllChapters: Boolean) : BookshelfManageScreenIntent
    data class SetExportUseReplace(val enabled: Boolean) : BookshelfManageScreenIntent
    data class SetEnableCustomExport(val enabled: Boolean) : BookshelfManageScreenIntent
    data class SetExportNoChapterName(val enabled: Boolean) : BookshelfManageScreenIntent
    data class SetExportPictureFile(val enabled: Boolean) : BookshelfManageScreenIntent
    data class SetExportOrganizeFolders(val enabled: Boolean) : BookshelfManageScreenIntent
    data class SetParallelExportBook(val enabled: Boolean) : BookshelfManageScreenIntent
    data class SetExportType(val type: Int) : BookshelfManageScreenIntent
    data class SetExportCharset(val charset: String) : BookshelfManageScreenIntent
    data class SetBookExportFileName(val fileName: String?) : BookshelfManageScreenIntent
    data class SetEpisodeExportFileName(val fileName: String) : BookshelfManageScreenIntent
}

sealed interface BookshelfManageScreenEffect {
    data class NotifyBookChanged(val bookUrl: String) : BookshelfManageScreenEffect
    data class ShowMessage(val message: String) : BookshelfManageScreenEffect
    data class OpenBookInfo(val bookUrl: String, val name: String, val author: String) : BookshelfManageScreenEffect
}

class BookshelfManageScreenViewModel(
    application: Application,
    private val bookRepository: BookRepository,
    private val bookGroupRepository: BookGroupRepository,
    private val searchRepository: SearchRepository,
    val bookshelfManageScreenConfig: BookshelfManageScreenConfig,
    private val batchCacheDownloadUseCase: BatchCacheDownloadUseCase,
    private val cacheBookChaptersUseCase: CacheBookChaptersUseCase,
    private val clearBookCacheUseCase: ClearBookCacheUseCase,
    private val deleteBooksUseCase: DeleteBooksUseCase,
    private val updateBooksGroupUseCase: UpdateBooksGroupUseCase,
    private val noveliaFavoredFolderStore: NoveliaFavoredFolderStore,
    private val noveliaShelfGateway: NoveliaShelfGateway,
    private val authTokenProvider: AuthTokenProvider,
) : BaseViewModel(application) {

    private companion object {
        const val DOWNLOAD_STATUS_REFRESH_INTERVAL_MILLIS = 2_000L
    }

    private val _uiState = MutableStateFlow(BookshelfManageScreenUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<BookshelfManageScreenEffect>(extraBufferCapacity = 32)
    val effects = _effects.asSharedFlow()

    private val cacheCounts = ConcurrentHashMap<String, Int>()
    private val pendingDownloadBookUrls = ConcurrentHashMap.newKeySet<String>()
    private val downloadFailureMessages = ConcurrentHashMap<String, String>()
    private var booksJob: Job? = null
    private var groupsJob: Job? = null
    private var cacheLoadJob: Job? = null
    private var observersStarted = false
    private val pendingDownloadStatusBookUrls = ConcurrentHashMap.newKeySet<String>()
    private val pendingCacheCountRefreshBookUrls = ConcurrentHashMap.newKeySet<String>()
    @Volatile
    private var pendingDownloadRunningRefresh = false
    @Volatile
    private var loggedIn = false

    init {
        viewModelScope.launch {
            val sessions = authTokenProvider as? NoveliaSessionGateway
            if (sessions != null) {
                sessions.observeSession().collect { session ->
                    loggedIn = !session?.accessToken.isNullOrBlank()
                }
            } else {
                loggedIn = !authTokenProvider.accessToken().isNullOrBlank()
            }
        }
    }

    fun dispatch(intent: BookshelfManageScreenIntent) {
        when (intent) {
            is BookshelfManageScreenIntent.Initialize -> initialize(intent.groupId, intent.kind)
            is BookshelfManageScreenIntent.ChangeGroup -> changeGroup(intent.groupId)
            is BookshelfManageScreenIntent.StartDownloadForVisibleBooks -> startDownloadForVisibleBooks(
                intent.books,
                intent.downloadAllChapters
            )

            BookshelfManageScreenIntent.StopDownload -> CacheBook.stop(context)
            is BookshelfManageScreenIntent.ToggleBookDownload -> toggleBookDownload(intent.book)
            is BookshelfManageScreenIntent.DeleteBookDownload -> CacheBook.remove(context, intent.bookUrl)
            is BookshelfManageScreenIntent.ClearBookCache -> clearCacheForBook(intent.book)
            is BookshelfManageScreenIntent.MoveBooksToGroup -> moveBooksToGroup(intent.bookUrls, intent.groupId)
            is BookshelfManageScreenIntent.MoveBooksToFavoredFolder ->
                moveBooksToFavoredFolder(intent.bookUrls, intent.favoredId)
            is BookshelfManageScreenIntent.DeleteBooks -> deleteBooks(intent.bookUrls, intent.deleteOriginal)
            is BookshelfManageScreenIntent.RemoveFavorites -> removeFavorites(intent.bookUrls)
            is BookshelfManageScreenIntent.ClearCachesForBooks -> clearCachesForBooks(intent.bookUrls)
            is BookshelfManageScreenIntent.MoveBookOrder -> moveBookOrder(intent.fromIndex, intent.toIndex)
            is BookshelfManageScreenIntent.DownloadBooks -> downloadBooks(intent.bookUrls, intent.downloadAllChapters)
            is BookshelfManageScreenIntent.SetExportUseReplace -> {
                bookshelfManageScreenConfig.exportUseReplace = intent.enabled
                syncExportConfig()
                val msg = context.getString(
                    if (intent.enabled) R.string.ui_msg_replace_enabled
                    else R.string.ui_msg_replace_disabled
                )
                _effects.tryEmit(BookshelfManageScreenEffect.ShowMessage(msg))
            }

            is BookshelfManageScreenIntent.SetEnableCustomExport -> {
                bookshelfManageScreenConfig.enableCustomExport = intent.enabled
                syncExportConfig()
            }

            is BookshelfManageScreenIntent.SetExportNoChapterName -> {
                bookshelfManageScreenConfig.exportNoChapterName = intent.enabled
                syncExportConfig()
            }

            is BookshelfManageScreenIntent.SetExportPictureFile -> {
                bookshelfManageScreenConfig.exportPictureFile = intent.enabled
                syncExportConfig()
            }

            is BookshelfManageScreenIntent.SetExportOrganizeFolders -> {
                bookshelfManageScreenConfig.exportOrganizeFolders = intent.enabled
                syncExportConfig()
            }

            is BookshelfManageScreenIntent.SetParallelExportBook -> {
                bookshelfManageScreenConfig.parallelExportBook = intent.enabled
                syncExportConfig()
            }

            is BookshelfManageScreenIntent.SetExportType -> {
                bookshelfManageScreenConfig.exportType = intent.type
                syncExportConfig()
            }

            is BookshelfManageScreenIntent.SetExportCharset -> {
                bookshelfManageScreenConfig.exportCharset = intent.charset
                syncExportConfig()
            }

            is BookshelfManageScreenIntent.SetBookExportFileName -> {
                bookshelfManageScreenConfig.bookExportFileName = intent.fileName
                syncExportConfig()
            }

            is BookshelfManageScreenIntent.SetEpisodeExportFileName -> {
                bookshelfManageScreenConfig.episodeExportFileName = intent.fileName
                syncExportConfig()
            }
        }
    }

    fun getCacheCount(bookUrl: String): Int? = cacheCounts[bookUrl]

    fun isBookDownloading(bookUrl: String): Boolean {
        if (CacheBook.pendingAdmissionFlow.value[bookUrl].orZero() > 0) return true
        val bookState = CacheBook.downloadStateFlow.value.books[bookUrl] ?: return false
        return bookState.waitingCount > 0 || bookState.runningIndices.isNotEmpty()
    }

    fun getDownloadFailureMessage(bookUrl: String): String? {
        return downloadFailureMessages[bookUrl]
    }

    fun isBookPreparingDownload(bookUrl: String): Boolean {
        return pendingDownloadBookUrls.contains(bookUrl)
    }

    private fun initialize(groupId: Long, kind: NoveliaContentKind? = null) {
        val resolvedKind = kind ?: resolveFallbackKind()
        val isCloud = NoveliaShelfTabs.isCloudTab(groupId)
        _uiState.update {
            it.copy(
                groupId = groupId,
                kind = resolvedKind,
                isCloudManage = isCloud,
            )
        }
        syncExportConfig()
        if (isCloud) {
            applyCloudFolders(resolvedKind)
            observeCloudFolders(resolvedKind)
        } else {
            observeGroups()
        }
        observeBooks(groupId)
        observeDownloadAndExportChanges()
        refreshGroupName(groupId)
    }

    /** 未显式指定 kind（外部 Intent 进入）时回退到上次的种类偏好。 */
    private fun resolveFallbackKind(): NoveliaContentKind {
        return NoveliaContentKind.entries.getOrNull(BookshelfConfig.noveliaShelfKind)
            ?: NoveliaContentKind.Web
    }

    private fun currentKind(): NoveliaContentKind = uiState.value.kind

    private fun changeGroup(groupId: Long) {
        _uiState.update { it.copy(groupId = groupId) }
        observeBooks(groupId)
        refreshGroupName(groupId)
    }

    private fun observeGroups() {
        groupsJob?.cancel()
        groupsJob = viewModelScope.launch {
            bookGroupRepository.flowAll().collect { groups ->
                _uiState.update {
                    it.copy(
                        groupList = groups,
                        folderIds = emptyMap(),
                        folderNames = emptyMap(),
                    )
                }
            }
        }
    }

    private fun applyCloudFolders(kind: NoveliaContentKind) {
        val folders = noveliaFavoredFolderStore.folders(kind)
        val previous = BookshelfConfig.folderGroupIds(kind)
        val (groups, folderIds, idByFavored) = NoveliaShelfTabs.buildSyntheticGroups(
            kind = kind,
            folders = folders,
            allLabel = context.getString(io.novelia.app.R.string.all),
            previousIds = previous,
        )
        BookshelfConfig.saveFolderGroupIds(kind, idByFavored)
        val folderNames = folders.associate { it.id to it.title.ifBlank { it.id } }
        _uiState.update {
            it.copy(
                groupList = groups,
                folderIds = folderIds,
                folderNames = folderNames,
            )
        }
    }

    private fun observeCloudFolders(kind: NoveliaContentKind) {
        groupsJob?.cancel()
        groupsJob = viewModelScope.launch {
            noveliaFavoredFolderStore.observeFolders(kind).collect {
                applyCloudFolders(kind)
                refreshGroupName(uiState.value.groupId)
            }
        }
    }

    private fun observeBooks(groupId: Long) {
        booksJob?.cancel()
        booksJob = viewModelScope.launch {
            val queryGroupId = if (NoveliaShelfTabs.isCloudTab(groupId)) {
                NoveliaShelfTabs.originGroupId(currentKind())
            } else {
                groupId
            }
            val shelfFlow = bookRepository.flowBookShelfByGroup(queryGroupId)
            val filteredFlow = if (NoveliaShelfTabs.isCloudTab(groupId)) {
                combine(
                    shelfFlow,
                    uiState.map { it.folderIds }.distinctUntilChanged(),
                ) { books, folderIds ->
                    NoveliaShelfTabs.filterByCloudTab(
                        items = books,
                        groupId = groupId,
                        folderIds = folderIds,
                        variableOf = { it.variable },
                    )
                }
            } else {
                shelfFlow
            }
            filteredFlow.map { books ->
                val booksDownload = books.map { it.toLightBook() }
                val bookSort = bookshelfManageScreenConfig.getBookSortByGroupId(groupId)
                val isDescending = bookshelfManageScreenConfig.bookshelfSortOrder == 1
                bookSort to when (bookSort) {
                    1 -> if (isDescending) booksDownload.sortedByDescending { it.latestChapterTime }
                    else booksDownload.sortedBy { it.latestChapterTime }

                    2 -> if (isDescending) {
                        booksDownload.sortedWith { o1, o2 -> o2.name.cnCompare(o1.name) }
                    } else {
                        booksDownload.sortedWith { o1, o2 -> o1.name.cnCompare(o2.name) }
                    }

                    3 -> if (isDescending) booksDownload.sortedByDescending { it.order }
                    else booksDownload.sortedBy { it.order }

                    else -> if (isDescending) booksDownload.sortedByDescending { it.durChapterTime }
                    else booksDownload.sortedBy { it.durChapterTime }
                }.sortedBy { !pinnedFromVariable(it.variable) }
            }.collect { (bookSort, books) ->
                _uiState.update {
                    it.copy(
                        books = books,
                        bookSort = bookSort,
                        bookSortOrder = bookshelfManageScreenConfig.bookshelfSortOrder
                    )
                }
                loadCacheCounts(books)
            }
        }
    }

    private fun observeDownloadAndExportChanges() {
        if (observersStarted) return
        observersStarted = true
        viewModelScope.launch {
            CacheBook.cacheSuccessFlow.collect { chapter ->
                scheduleCacheCountRefresh(chapter.bookUrl)
            }
        }
        viewModelScope.launch {
            CacheBook.downloadStateFlow.collect { downloadState ->
                val successfulBookUrls = downloadState.books
                    .filterValues {
                        it.successCount > 0 &&
                                it.failedIndices.isEmpty() &&
                                it.failureMessage == null
                    }
                    .keys
                val failureMsgs = downloadState.books.mapNotNull { (bookUrl, bookState) ->
                    val message = bookState.failureMessage ?: if (bookState.failedIndices.isNotEmpty()) {
                        context.getString(
                            R.string.ui_msg_failed_chapter_count,
                            bookState.failedIndices.size,
                        )
                    } else {
                        null
                    }
                    message?.let { bookUrl to it }
                }.toMap()
                pendingDownloadBookUrls.removeAll(downloadState.books.keys)
                successfulBookUrls.forEach { downloadFailureMessages.remove(it) }
                downloadFailureMessages.putAll(failureMsgs)
                _uiState.update {
                    it.copy(isDownloadRunning = downloadState.isRunning || CacheBook.pendingAdmissionFlow.value.isNotEmpty())
                }
                downloadState.books.keys.forEach { bookUrl ->
                    scheduleDownloadStatusRefresh(bookUrl)
                }
                scheduleDownloadStatusRefresh()
            }
        }
        viewModelScope.launch {
            CacheBook.pendingAdmissionFlow.collect { pending ->
                pending.keys.forEach { bookUrl ->
                    scheduleDownloadStatusRefresh(bookUrl)
                }
                scheduleDownloadStatusRefresh()
            }
        }
        viewModelScope.launch {
            CacheBook.queueChangedFlow.collect { bookUrl ->
                scheduleDownloadStatusRefresh(bookUrl)
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(DOWNLOAD_STATUS_REFRESH_INTERVAL_MILLIS)
                flushDownloadStatusRefresh()
            }
        }
        viewModelScope.launch {
            ExportBookService.exportBookUpdateFlow.collect { bookUrl ->
                emitBookChanged(bookUrl)
            }
        }
    }

    private fun syncExportConfig() {
        _uiState.update {
            it.copy(
                exportConfig = BookshelfManageScreenExportConfig(
                    exportUseReplace = bookshelfManageScreenConfig.exportUseReplace,
                    enableCustomExport = bookshelfManageScreenConfig.enableCustomExport,
                    exportNoChapterName = bookshelfManageScreenConfig.exportNoChapterName,
                    exportPictureFile = bookshelfManageScreenConfig.exportPictureFile,
                    exportOrganizeFolders = bookshelfManageScreenConfig.exportOrganizeFolders,
                    parallelExportBook = bookshelfManageScreenConfig.parallelExportBook,
                    exportType = bookshelfManageScreenConfig.exportType,
                    exportCharset = bookshelfManageScreenConfig.exportCharset,
                    bookExportFileName = bookshelfManageScreenConfig.bookExportFileName,
                    episodeExportFileName = bookshelfManageScreenConfig.episodeExportFileName
                )
            )
        }
    }

    private fun syncDownloadRunning() {
        _uiState.update {
            it.copy(isDownloadRunning = CacheBook.isRun || CacheBook.pendingAdmissionFlow.value.isNotEmpty())
        }
    }

    private fun refreshGroupName(groupId: Long) {
        if (NoveliaShelfTabs.isCloudTab(groupId)) {
            val state = uiState.value
            val title = NoveliaShelfTabs.resolveTabName(groupId, state.groupList)
                ?: if (NoveliaShelfTabs.isAll(groupId)) {
                    context.getString(io.novelia.app.R.string.all)
                } else {
                    val favoredId = state.folderIds[groupId]
                    favoredId?.let { state.folderNames[it] ?: it }
                        ?: context.getString(io.novelia.app.R.string.all)
                }
            _uiState.update { it.copy(groupName = title) }
            return
        }
        execute {
            val title = bookGroupRepository.getByID(groupId)?.groupName
            title ?: context.getString(io.novelia.app.R.string.no_group)
        }.onSuccess { groupName ->
            _uiState.update { it.copy(groupName = groupName) }
        }
    }

    private fun loadCacheCounts(books: List<Book>) {
        cacheLoadJob?.cancel()
        cacheLoadJob = viewModelScope.launch(Dispatchers.IO) {
            val visibleBookUrls = books.mapTo(hashSetOf()) { it.bookUrl }
            cacheCounts.keys.toList().forEach { bookUrl ->
                if (!visibleBookUrls.contains(bookUrl)) {
                    cacheCounts.remove(bookUrl)
                }
            }
            val changedBookUrls = linkedSetOf<String>()
            books.forEach { book ->
                if (!book.isLocal && !cacheCounts.containsKey(book.bookUrl)) {
                    cacheCounts[book.bookUrl] = calculateCacheCount(book)
                    changedBookUrls.add(book.bookUrl)
                }
                ensureActive()
            }
            if (changedBookUrls.isNotEmpty()) {
                _uiState.update { it.copy(cacheVersion = it.cacheVersion + 1) }
            }
        }
    }

    private fun scheduleCacheCountRefresh(bookUrl: String) {
        if (bookUrl.isNotBlank()) {
            pendingCacheCountRefreshBookUrls.add(bookUrl)
        }
        pendingDownloadRunningRefresh = true
    }

    private fun scheduleDownloadStatusRefresh(bookUrl: String = "") {
        if (bookUrl.isNotBlank()) {
            pendingDownloadStatusBookUrls.add(bookUrl)
        }
        pendingDownloadRunningRefresh = true
    }

    private suspend fun flushDownloadStatusRefresh() {
        val cacheRefreshBookUrls = pendingCacheCountRefreshBookUrls.toList()
        cacheRefreshBookUrls.forEach { pendingCacheCountRefreshBookUrls.remove(it) }
        val statusBookUrls = pendingDownloadStatusBookUrls.toList()
        statusBookUrls.forEach { pendingDownloadStatusBookUrls.remove(it) }
        val shouldSyncDownloadRunning = pendingDownloadRunningRefresh ||
            cacheRefreshBookUrls.isNotEmpty() ||
            statusBookUrls.isNotEmpty()
        pendingDownloadRunningRefresh = false
        val changedBookUrls = linkedSetOf<String>()
        val visibleBookUrls = uiState.value.books.mapTo(hashSetOf()) { it.bookUrl }
        cacheRefreshBookUrls.forEach { bookUrl ->
            if (visibleBookUrls.contains(bookUrl)) {
                bookRepository.getBook(bookUrl)?.let { book ->
                    cacheCounts[bookUrl] = calculateCacheCount(book)
                    changedBookUrls.add(bookUrl)
                }
            }
        }
        statusBookUrls.forEach { bookUrl ->
            if (visibleBookUrls.contains(bookUrl)) {
                changedBookUrls.add(bookUrl)
            }
        }
        if (shouldSyncDownloadRunning) {
            syncDownloadRunning()
        }
        emitBooksChanged(changedBookUrls)
    }

    private suspend fun calculateCacheCount(book: Book): Int {
        val cacheNames = BookHelp.getChapterFiles(book)
        if (cacheNames.isEmpty()) return 0
        val totalCount = bookRepository.getChapterCount(book.bookUrl)
        val cachedFileCount = cacheNames.count { it.endsWith(".nb") }
        return min(cachedFileCount + bookRepository.getVolumeCount(book.bookUrl), totalCount)
    }

    private fun Int?.orZero(): Int = this ?: 0

    private fun startDownloadForVisibleBooks(books: List<Book>, downloadAllChapters: Boolean) {
        val bookUrls = books.mapTo(hashSetOf()) { it.bookUrl }
        bookUrls.forEach { downloadFailureMessages.remove(it) }
        execute {
            batchCacheDownloadUseCase.execute(
                bookUrls = bookUrls,
                downloadAllChapters = downloadAllChapters,
                skipAudioBooks = true
            )
        }.onFinally {
            syncDownloadRunning()
        }
    }

    private fun toggleBookDownload(book: Book) {
        if (book.isLocal) return
        if (isBookDownloading(book.bookUrl) || pendingDownloadBookUrls.contains(book.bookUrl)) {
            CacheBook.remove(context, book.bookUrl)
            pendingDownloadBookUrls.remove(book.bookUrl)
            emitBookChanged(book.bookUrl)
            syncDownloadRunning()
        } else {
            pendingDownloadBookUrls.add(book.bookUrl)
            downloadFailureMessages.remove(book.bookUrl)
            emitBookChanged(book.bookUrl)
            execute {
                cacheBookChaptersUseCase.executeRange(book.bookUrl, 0, book.lastChapterIndex)
            }.onSuccess { count ->
                if (count <= 0) {
                    pendingDownloadBookUrls.remove(book.bookUrl)
                    downloadFailureMessages[book.bookUrl] =
                        context.getString(R.string.cache_manage_no_cacheable_chapters)
                    emitBookChanged(book.bookUrl)
                    _effects.tryEmit(
                        BookshelfManageScreenEffect.ShowMessage(
                            context.getString(R.string.cache_manage_no_cacheable_chapters)
                        )
                    )
                }
            }.onError { error ->
                pendingDownloadBookUrls.remove(book.bookUrl)
                downloadFailureMessages[book.bookUrl] =
                    error.localizedMessage ?: context.getString(R.string.unknown_error)
                emitBookChanged(book.bookUrl)
                _effects.tryEmit(
                    BookshelfManageScreenEffect.ShowMessage(
                        context.getString(
                            R.string.ui_msg_cache_failed_reason,
                            error.localizedMessage ?: context.getString(R.string.unknown_error),
                        )
                    )
                )
            }.onFinally {
                syncDownloadRunning()
            }
        }
    }

    private fun moveBooksToGroup(bookUrls: Set<String>, groupId: Long) {
        if (bookUrls.isEmpty()) return
        val safeGroupId = groupId.coerceAtLeast(0L)
        execute {
            updateBooksGroupUseCase.replaceGroup(bookUrls, safeGroupId)
        }.onError {
            _effects.tryEmit(
                BookshelfManageScreenEffect.ShowMessage(
                    context.getString(
                        R.string.ui_msg_move_group_failed_reason,
                        it.localizedMessage ?: context.getString(R.string.unknown_error),
                    )
                )
            )
        }
    }

    private fun moveBooksToFavoredFolder(bookUrls: Set<String>, favoredId: String) {
        if (bookUrls.isEmpty() || favoredId.isBlank()) return
        execute {
            var moved = 0
            var skipped = 0
            bookUrls.forEach { url ->
                val book = bookRepository.getBook(url)
                if (book == null || !NoveliaBookMirror.isCloudOrigin(book.origin)) {
                    skipped++
                    return@forEach
                }
                noveliaShelfGateway.putFavorite(url, book.origin, favoredId)
                moved++
            }
            moved to skipped
        }.onSuccess { (moved, skipped) ->
            val message = when {
                    moved == 0 && skipped > 0 -> context.getString(R.string.ui_msg_local_books_use_groups)
                    skipped > 0 -> context.getString(
                        R.string.ui_msg_moved_books_skipped_local,
                        moved,
                        skipped,
                    )
                    moved > 0 -> context.getString(R.string.ui_msg_moved_to_favorites)
                else -> null
            }
            if (message != null) {
                _effects.tryEmit(BookshelfManageScreenEffect.ShowMessage(message))
            }
        }.onError {
            _effects.tryEmit(
                BookshelfManageScreenEffect.ShowMessage(
                    context.getString(
                        R.string.ui_msg_move_favorites_failed_reason,
                        it.localizedMessage ?: context.getString(R.string.unknown_error),
                    )
                )
            )
        }
    }

    fun isLoggedIn(): Boolean = loggedIn

    private suspend fun refreshLoggedIn(): Boolean {
        val next = !authTokenProvider.accessToken().isNullOrBlank()
        loggedIn = next
        return next
    }

    fun createFavoredFolder(title: String, onCreated: (String?) -> Unit) {
        val kind = currentKind()
        execute {
            createNoveliaFavoredFolder(
                isLoggedIn = refreshLoggedIn(),
                folderStore = noveliaFavoredFolderStore,
                shelfGateway = noveliaShelfGateway,
                kind = kind,
                title = title,
            )
        }.onSuccess { onCreated(it) }.onError {
            _effects.tryEmit(
                BookshelfManageScreenEffect.ShowMessage(
                    createNoveliaFavoredFolderErrorMessage(context, it)
                )
            )
            onCreated(null)
        }
    }

    fun deleteFavoredFolder(
        folderId: String,
        mode: DeleteFolderMode = DeleteFolderMode.ONLY,
        targetFolderId: String? = null,
    ) {
        val kind = currentKind()
        execute {
            val books = collectNoveliaFolderBooks(bookRepository, kind, folderId)
            deleteNoveliaFavoredFolderWithMode(
                shelfGateway = noveliaShelfGateway,
                kind = kind,
                folderId = folderId,
                mode = mode,
                targetFolderId = targetFolderId,
                books = books,
            )
        }.onSuccess { result ->
            _effects.tryEmit(BookshelfManageScreenEffect.ShowMessage(result.toastMessage(context)))
        }.onError {
            _effects.tryEmit(
                BookshelfManageScreenEffect.ShowMessage(
                    it.localizedMessage ?: context.getString(R.string.ui_msg_delete_failed)
                )
            )
        }
    }

    private fun deleteBooks(bookUrls: Set<String>, deleteOriginal: Boolean) {
        if (bookUrls.isEmpty()) return
        execute {
            LocalConfig.deleteBookOriginal = deleteOriginal
            deleteBooksUseCase.execute(bookUrls, deleteOriginal)
        }.onSuccess { deletedBookUrls ->
            _uiState.update { it.copy(deleteBookOriginal = deleteOriginal) }
            deletedBookUrls.forEach { cacheCounts.remove(it) }
            _effects.tryEmit(
                BookshelfManageScreenEffect.ShowMessage(context.getString(R.string.ui_msg_delete_success))
            )
        }.onError {
            _effects.tryEmit(
                BookshelfManageScreenEffect.ShowMessage(
                    context.getString(
                        R.string.ui_msg_delete_failed_reason,
                        it.localizedMessage ?: context.getString(R.string.unknown_error),
                    )
                )
            )
        }
    }

    private fun removeFavorites(bookUrls: Set<String>) {
        if (bookUrls.isEmpty()) return
        execute {
            val books = bookUrls.mapNotNull { url ->
                val book = bookRepository.getBook(url) ?: return@mapNotNull null
                NoveliaFolderBookRef(book.bookUrl, book.origin)
            }
            removeNoveliaFavorites(
                isLoggedIn = refreshLoggedIn(),
                books = books,
            ) { noveliaShelfGateway.removeByBookUrl(it.bookUrl, it.origin) }
        }.onSuccess { result ->
            bookUrls.forEach { cacheCounts.remove(it) }
            _effects.tryEmit(
                BookshelfManageScreenEffect.ShowMessage(
                    when {
                        result.succeeded == 0 && result.failed > 0 ->
                            context.getString(R.string.ui_msg_remove_favorite_failed)
                        result.failed > 0 ->
                            context.getString(R.string.bookshelf_delete_partial, result.failed, result.total)
                        else -> context.getString(R.string.ui_msg_favorite_removed)
                    }
                )
            )
        }.onError {
            _effects.tryEmit(
                BookshelfManageScreenEffect.ShowMessage(
                    it.localizedMessage ?: context.getString(R.string.ui_msg_remove_favorite_failed)
                )
            )
        }
    }

    private fun clearCachesForBooks(bookUrls: Set<String>) {
        if (bookUrls.isEmpty()) return
        execute {
            clearBookCacheUseCase.execute(bookUrls)
        }.onSuccess { clearedBookUrls ->
            clearedBookUrls.forEach { bookUrl ->
                cacheCounts[bookUrl] = 0
                emitBookChanged(bookUrl)
            }
            _effects.tryEmit(
                BookshelfManageScreenEffect.ShowMessage(context.getString(R.string.ui_msg_cache_cleaned))
            )
        }.onError {
            _effects.tryEmit(
                BookshelfManageScreenEffect.ShowMessage(
                    context.getString(
                        R.string.ui_msg_clear_cache_failed_reason,
                        it.localizedMessage ?: context.getString(R.string.unknown_error),
                    )
                )
            )
        }
    }

    private fun moveBookOrder(fromIndex: Int, toIndex: Int) {
        val books = uiState.value.books
        if (fromIndex !in books.indices || toIndex !in books.indices || fromIndex == toIndex) {
            return
        }
        val reorderedBooks = books.toMutableList().apply { move(fromIndex, toIndex) }
        val isDescending = uiState.value.bookSortOrder == 1
        val maxOrder = reorderedBooks.size
        reorderedBooks.forEachIndexed { index, book ->
            book.order = if (isDescending) maxOrder - index else index + 1
        }
        _uiState.update {
            it.copy(
                books = reorderedBooks,
                cacheVersion = it.cacheVersion + 1
            )
        }
        execute {
            bookRepository.update(*reorderedBooks.toTypedArray())
        }.onError {
            _effects.tryEmit(
                BookshelfManageScreenEffect.ShowMessage(
                    context.getString(
                        R.string.ui_msg_sort_save_failed_reason,
                        it.localizedMessage ?: context.getString(R.string.unknown_error),
                    )
                )
            )
        }
    }

    private fun downloadBooks(bookUrls: Set<String>, downloadAllChapters: Boolean) {
        if (bookUrls.isEmpty()) return
        bookUrls.forEach { downloadFailureMessages.remove(it) }
        execute {
            batchCacheDownloadUseCase.execute(
                bookUrls = bookUrls,
                downloadAllChapters = downloadAllChapters,
                skipAudioBooks = true
            )
        }.onSuccess { count ->
            if (count > 0) {
                _effects.tryEmit(
                    BookshelfManageScreenEffect.ShowMessage(
                        context.getString(R.string.ui_msg_cache_queue_added, count)
                    )
                )
            } else {
                _effects.tryEmit(
                    BookshelfManageScreenEffect.ShowMessage(context.getString(R.string.ui_msg_no_cacheable_books))
                )
            }
            syncDownloadRunning()
        }.onError {
            _effects.tryEmit(
                BookshelfManageScreenEffect.ShowMessage(
                    context.getString(
                        R.string.ui_msg_batch_cache_failed_reason,
                        it.localizedMessage ?: context.getString(R.string.unknown_error),
                    )
                )
            )
        }
    }

    private fun clearCacheForBook(book: Book) {
        execute {
            clearBookCacheUseCase.execute(book.bookUrl)
        }.onSuccess { bookUrl ->
            bookUrl ?: return@onSuccess
            cacheCounts[bookUrl] = 0
            emitBookChanged(bookUrl)
        }
    }

    private fun emitBookChanged(bookUrl: String) {
        _uiState.update { it.copy(cacheVersion = it.cacheVersion + 1) }
        _effects.tryEmit(BookshelfManageScreenEffect.NotifyBookChanged(bookUrl))
    }

    private fun emitBooksChanged(bookUrls: Set<String>) {
        if (bookUrls.isEmpty()) return
        _uiState.update { it.copy(cacheVersion = it.cacheVersion + 1) }
    }

}

