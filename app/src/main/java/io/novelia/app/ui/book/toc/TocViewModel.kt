package io.novelia.app.ui.book.toc

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.Immutable

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.base.BaseRuleViewModel
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.entities.Bookmark
import io.novelia.app.data.entities.ReplaceRule
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.NoveliaChapterTitles
import io.novelia.app.data.novelia.NoveliaWebLanguageMode
import io.novelia.app.data.repository.ReadSettingsRepository
import io.novelia.app.domain.usecase.CacheBookChaptersUseCase
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.ContentProcessor
import io.novelia.app.help.book.isLocal
import io.novelia.app.help.bookmark.BookmarkExporter
import io.novelia.app.help.config.AppConfig
import io.novelia.app.model.CacheBook
import io.novelia.app.model.ReadBook
import io.novelia.app.model.cache.CacheBookDownloadState
import io.novelia.app.model.localBook.LocalBook
import io.novelia.app.model.webBook.NoveliaWebBook
import io.novelia.app.ui.widget.components.importComponents.BaseImportUiState
import io.novelia.app.ui.widget.components.list.ListUiState
import io.novelia.app.ui.widget.components.list.SelectableItem
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class TocItemUi(
    override val id: Int,
    val title: String,
    val tag: String?,
    val isVolume: Boolean,
    val tocLevel: Int,
    val isVip: Boolean,
    val isPay: Boolean,
    val isDur: Boolean,
    val isSelected: Boolean,
    val downloadState: DownloadState,
    val wordCount: String?
) : SelectableItem<Int>

@Immutable
data class TocBookmarkItemUi(
    val id: Long,
    val chapterIndex: Int,
    val chapterPos: Int,
    val content: String,
    val chapterName: String,
    val isDur: Boolean,
    val raw: Bookmark
)

data class TocActionState(
    override val items: List<TocItemUi> = emptyList(),
    override val selectedIds: Set<Int> = emptySet(),
    override val searchKey: String = "",
    override val isSearch: Boolean = false,
    override val isLoading: Boolean = false,
    val downloadSummary: String = "",
    val useReplace: Boolean = false,
    val showWordCount: Boolean = true,
) : ListUiState<TocItemUi>

data class TocDomainItem(
    val chapter: BookChapter,
    val displayTitle: String,
    val downloadState: DownloadState,
    val secondaryTitle: String? = null,
)

private data class DownloadContext(
    val downloadState: CacheBookDownloadState?,
    val cachedChapterIndices: Set<Int>
)

private data class TocUiConfig(
    val collapsedVolumes: Set<Int>,
    val useReplace: Boolean,
    val showWordCount: Boolean,
    val isReverse: Boolean,
    /** Novelia Web 语言 wire；非 Web 书为 null。变更时触发目录标题重排。 */
    val noveliaLanguageWire: String?,
)

private data class TocPreferences(
    val useReplace: Boolean,
    val showWordCount: Boolean
)

private data class TitleCacheKey(
    val bookUrl: String,
    val useReplace: Boolean,
    val rulesFingerprint: Int,
    val chineseConverterType: Int,
    val chapterCount: Int
)

@OptIn(ExperimentalCoroutinesApi::class)
class TocViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle,
    private val cacheBookChaptersUseCase: CacheBookChaptersUseCase,
    private val readSettingsRepository: ReadSettingsRepository
) : BaseRuleViewModel<TocItemUi, TocDomainItem, Int, TocActionState>(
    application,
    initialState = TocActionState()
) {

    private val bookUrlFlow = MutableStateFlow(savedStateHandle.get<String?>("bookUrl"))
    val bookState = bookUrlFlow
        .filterNotNull()
        .flatMapLatest { url ->
            appDb.bookDao.flowGetBook(url)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun initialize(bookUrl: String) {
        if (bookUrlFlow.value != bookUrl) {
            bookUrlFlow.value = bookUrl
        }
    }

    init {
        bookState
            .filterNotNull()
            .distinctUntilChanged { old, new -> old.bookUrl == new.bookUrl }
            .onEach { book -> ensureNoveliaBilingualToc(book) }
            .launchIn(viewModelScope)
    }

    val isSplitLongChapter: Boolean get() = bookState.value?.getSplitLongChapter() ?: false

    private val _collapsedVolumes = MutableStateFlow<Set<Int>>(emptySet())
    val collapsedVolumes = _collapsedVolumes.asStateFlow()

    val downloadSummary: StateFlow<String> =
        CacheBook.downloadSummaryFlow
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                ""
            )

    private val _cachedChapterIndices: StateFlow<Set<Int>> = bookState.filterNotNull()
        .flatMapLatest { book ->
            flow {
                var cached: Set<Int> = appDb.bookChapterDao.getChapterList(book.bookUrl)
                    .filter { chapter ->
                        chapter.isVolume || withContext(Dispatchers.IO) {
                            BookHelp.isChapterCacheComplete(book, chapter)
                        }
                    }
                    .mapTo(mutableSetOf()) { it.index }
                emit(cached)
                CacheBook.cacheSuccessFlow
                    .filter { it.bookUrl == book.bookUrl }
                    .collect { chapter ->
                        cached = if (chapter.isVolume ||
                            withContext(Dispatchers.IO) {
                                BookHelp.isChapterCacheComplete(book, chapter)
                            }
                        ) {
                            cached + chapter.index
                        } else {
                            cached - chapter.index
                        }
                        emit(cached)
                    }
            }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptySet()
        )

    val bookmarkUiList: StateFlow<List<TocBookmarkItemUi>> =
        combine(
            bookState.filterNotNull(),
            _searchKey
        ) { book, query ->
            book to query
        }
            .flatMapLatest { (book, query) ->
                appDb.bookmarkDao
                    .flowByBook(book.name, book.author)
                    .map { list ->
                        list
                            .asSequence()
                            .filter {
                                query.isBlank() ||
                                        it.content.contains(query, ignoreCase = true)
                            }
                            .map { bookmark ->
                                TocBookmarkItemUi(
                                    id = bookmark.time,
                                    chapterIndex = bookmark.chapterIndex,
                                    chapterPos = bookmark.chapterPos,
                                    content = bookmark.content,
                                    chapterName = bookmark.chapterName,
                                    isDur = bookmark.chapterIndex == book.durChapterIndex,
                                    raw = bookmark
                                )
                            }
                            .toList()
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

    private val reverseFlow =
        bookState.map { it?.getReverseToc() ?: false }
            .distinctUntilChanged()

    /** 语言设置变更后需重算目录主/副标题（toUiItem 侧 layout）。 */
    private val noveliaLanguageFlow =
        bookState
            .map { book ->
                book?.takeIf { it.origin == NoveliaBookMirror.ORIGIN_WEB }
                    ?.getNoveliaWebReaderSettings()
                    ?.language
                    ?.wire
            }
            .distinctUntilChanged()

    private val tocPreferences = readSettingsRepository.preferences
        .map {
            TocPreferences(
                useReplace = it.tocUiUseReplace,
                showWordCount = it.tocCountWords
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = TocPreferences(useReplace = false, showWordCount = true)
        )

    private val downloadContextFlow = combine(
        bookState.filterNotNull().map { it.bookUrl }.distinctUntilChanged(),
        CacheBook.downloadStateFlow,
        _cachedChapterIndices
    ) { bookUrl, state, cached ->
        DownloadContext(state.books[bookUrl], cached)
    }

    private val uiConfigFlow = combine(
        _collapsedVolumes,
        tocPreferences,
        reverseFlow,
        noveliaLanguageFlow,
    ) { collapsed, tocPreferences, isReverse, noveliaLanguageWire ->
        TocUiConfig(
            collapsedVolumes = collapsed,
            useReplace = tocPreferences.useReplace,
            showWordCount = tocPreferences.showWordCount,
            isReverse = isReverse,
            noveliaLanguageWire = noveliaLanguageWire,
        )
    }

    private val titleReplaceCache = MutableStateFlow<Map<Int, String>>(emptyMap())
    private var titleCacheJob: Job? = null
    private var lastTitleCacheKey: TitleCacheKey? = null

    override val rawDataFlow: Flow<List<TocDomainItem>> = combine(
        bookState.filterNotNull().map { it.bookUrl }.distinctUntilChanged()
            .flatMapLatest { appDb.bookChapterDao.getChapterListFlow(it) },
        downloadContextFlow,
        uiConfigFlow,
        titleReplaceCache
    ) { originalChapters, downloadCtx, config, cachedTitles ->
        val book = bookState.value ?: return@combine emptyList()

        val normalizedChapters = originalChapters.normalizeFlatTocLevels()
        val processedChapters = if (config.isReverse) {
            normalizedChapters.reverseTocHierarchy()
        } else {
            normalizedChapters
        }

        val replaceRules = if (config.useReplace && book.getUseReplaceRule()) {
            ContentProcessor.get(book.name, book.origin).getTitleReplaceRules()
        } else emptyList()

        updateTitleReplaceCacheIfNeeded(
            book = book,
            chapters = processedChapters,
            replaceRules = replaceRules,
            useReplace = config.useReplace
        )

        val noveliaLanguage = if (book.origin == NoveliaBookMirror.ORIGIN_WEB) {
            config.noveliaLanguageWire?.let(NoveliaWebLanguageMode::fromWire)
                ?: book.getNoveliaWebReaderSettings().language
        } else null

        fun domainTitles(chapter: BookChapter): Pair<String, String?> {
            if (noveliaLanguage != null) {
                return NoveliaChapterTitles.tocTitles(chapter, noveliaLanguage)
            }
            val baseTitle = if (book.origin == NoveliaBookMirror.ORIGIN_WEB) {
                NoveliaChapterTitles.tocTitles(chapter, NoveliaWebLanguageMode.ZhJp).first
            } else {
                chapter.getDisplayTitle(useReplace = false)
            }
            return (cachedTitles[chapter.index] ?: baseTitle) to chapter.tag
        }

        if (book.isLocal) {
            return@combine processedChapters.map { chapter ->
                val (title, secondaryTitle) = domainTitles(chapter)
                TocDomainItem(
                    chapter = chapter,
                    displayTitle = title,
                    downloadState = DownloadState.LOCAL,
                    secondaryTitle = secondaryTitle,
                )
            }
        }

        val runningIndices = downloadCtx.downloadState?.runningIndices.orEmpty()
        val errorIndices = downloadCtx.downloadState?.failedIndices.orEmpty()
        val cachedChapterIndices = downloadCtx.cachedChapterIndices

        processedChapters.map { chapter ->
            val downloadState = when {
                chapter.index in runningIndices -> DownloadState.DOWNLOADING
                chapter.index in errorIndices -> DownloadState.ERROR
                chapter.index in cachedChapterIndices -> DownloadState.SUCCESS
                else -> DownloadState.NONE
            }
            val (title, secondaryTitle) = domainTitles(chapter)

            TocDomainItem(
                chapter = chapter,
                displayTitle = title,
                downloadState = downloadState,
                secondaryTitle = secondaryTitle,
            )
        }

    }.flowOn(Dispatchers.Default)

    val useReplace get() = tocPreferences.value.useReplace
    val showWordCount get() = tocPreferences.value.showWordCount

    override fun filterData(data: List<TocDomainItem>, key: String): List<TocDomainItem> {
        val collapsed = _collapsedVolumes.value
        return if (key.isBlank()) {
            filterCollapsedToc(data, collapsed)
        } else {
            val searched = filterSearchedToc(data, key) { item, query ->
                item.displayTitle.contains(query, true) ||
                    item.chapter.tag?.contains(query, true) == true ||
                    item.chapter.getVariable(NoveliaBookMirror.VAR_CHAPTER_TITLE_ZH)
                        .contains(query, true)
            }
            filterCollapsedToc(searched, collapsed)
        }
    }

    override fun composeUiState(
        items: List<TocItemUi>,
        selectedIds: Set<Int>,
        isSearch: Boolean,
        isUploading: Boolean,
        importState: BaseImportUiState<TocDomainItem>
    ): TocActionState {

        val durIndex = bookState.value?.durChapterIndex ?: -1

        val updatedItems = items.map { uiItem ->
            uiItem.copy(
                isSelected = uiItem.id in selectedIds,
                isDur = uiItem.id == durIndex
            )
        }

        return TocActionState(
            items = updatedItems,
            selectedIds = selectedIds,
            searchKey = _searchKey.value,
            isSearch = isSearch,
            isLoading = isUploading,
            downloadSummary = downloadSummary.value,
            useReplace = tocPreferences.value.useReplace,
            showWordCount = tocPreferences.value.showWordCount,
        )
    }

    override fun TocDomainItem.toUiItem(): TocItemUi {
        val wordCountText = if (showWordCount) {
            chapter.wordCount
        } else {
            null
        }
        return TocItemUi(
            id = chapter.index,
            title = displayTitle,
            tag = secondaryTitle,
            isVolume = chapter.isVolume,
            tocLevel = chapter.tocLevel,
            isVip = chapter.isVip,
            isPay = chapter.isPay,
            isDur = false,
            isSelected = false,
            downloadState = downloadState,
            wordCount = wordCountText
        )
    }

    override fun ruleItemToEntity(item: TocItemUi): TocDomainItem {
        throw NotImplementedError("TOC 不需要向后反转实体")
    }

    override suspend fun generateJson(entities: List<TocDomainItem>) = ""
    override fun parseImportRules(text: String): List<TocDomainItem> = emptyList()
    override fun hasChanged(newRule: TocDomainItem, oldRule: TocDomainItem) = false
    override suspend fun findOldRule(newRule: TocDomainItem) = null
    override fun saveImportedRules() {}

    fun reverseToc() = execute {
        val currentBook = bookState.value ?: return@execute
        val currentConfig = currentBook.readConfig ?: Book.ReadConfig()
        val newConfig = currentConfig.copy(reverseToc = !currentConfig.reverseToc)
        val newBook = currentBook.copy(readConfig = newConfig)
        appDb.bookDao.update(newBook)
        //bookState.value = newBook
    }

    fun toggleUseReplace() {
        viewModelScope.launch {
            readSettingsRepository.setTocUiUseReplace(!tocPreferences.value.useReplace)
        }
    }

    fun toggleShowWordCount() {
        viewModelScope.launch {
            readSettingsRepository.setTocCountWords(!tocPreferences.value.showWordCount)
        }
    }

    fun toggleVolume(volumeIndex: Int) {
        _collapsedVolumes.update { current ->
            if (current.contains(volumeIndex)) current - volumeIndex else current + volumeIndex
        }
    }

    fun expandAllVolumes() {
        _collapsedVolumes.value = emptySet()
    }

    fun collapseAllVolumes() = execute {
        val bookUrl = bookState.value?.bookUrl ?: return@execute
        val volumes =
            appDb.bookChapterDao.getChapterList(bookUrl).filter { it.isVolume }.map { it.index }
                .toSet()
        _collapsedVolumes.value = volumes
    }

    fun selectAll() {
        setSelection(uiState.value.items.map { it.id }.toSet())
    }

    fun invertSelection() {
        val allIds = uiState.value.items.map { it.id }.toSet()
        setSelection(allIds - _selectedIds.value)
    }

    fun clearSelection() {
        setSelection(emptySet())
    }

    fun selectFromLast() {
        val currentItems = uiState.value.items
        val maxSelectedId = _selectedIds.value.maxOrNull() ?: return
        val maxIndex = currentItems.indexOfFirst { it.id == maxSelectedId }
        if (maxIndex == -1) return
        setSelection(_selectedIds.value + currentItems.drop(maxIndex + 1).map { it.id })
    }

    fun saveTocRegex(newRegex: String) {
        val book = bookState.value ?: return
        book.tocUrl = newRegex
        upBookTocRule(book) { error ->
            if (error != null) {
                context.toastOnUi(
                    context.getString(R.string.toc_rule_update_failed, error.localizedMessage)
                )
            }
            else {
                context.toastOnUi(R.string.toc_rule_updated)
                if (ReadBook.book?.bookUrl == book.bookUrl) ReadBook.upMsg(null)
            }
        }
    }

    fun toggleSplitLongChapter() {
        val book = bookState.value ?: return
        val newState = !isSplitLongChapter
        book.setSplitLongChapter(newState)
        upBookTocRule(book) { error ->
            if (error != null) {
                context.toastOnUi(context.getString(R.string.setting_failed, error.localizedMessage))
            } else {
                context.toastOnUi(
                    if (newState) R.string.split_long_chapters_enabled
                    else R.string.split_long_chapters_disabled
                )
            }
        }
    }

    private suspend fun ensureNoveliaBilingualToc(book: Book) {
        if (book.origin != NoveliaBookMirror.ORIGIN_WEB) return
        val chapters = withContext(Dispatchers.IO) {
            appDb.bookChapterDao.getChapterList(book.bookUrl)
        }
        val sample = chapters.firstOrNull { !it.isVolume } ?: return
        // Old caches lack VAR_CHAPTER_TITLE_JP; refresh once to persist JP/ZH variables + tag.
        if (sample.getVariable(NoveliaBookMirror.VAR_CHAPTER_TITLE_JP).isNotBlank()) return
        runCatching {
            withContext(Dispatchers.IO) {
                val refreshed = NoveliaWebBook.getChapterList(book)
                appDb.bookChapterDao.delByBook(book.bookUrl)
                appDb.bookChapterDao.insert(*refreshed.toTypedArray())
            }
        }
    }

    private fun upBookTocRule(book: Book, complete: (Throwable?) -> Unit) {
        _isUploading.value = true
        execute {
            appDb.bookDao.update(book)
            LocalBook.getChapterList(book).let { chapters ->
                appDb.bookChapterDao.delByBook(book.bookUrl)
                appDb.bookChapterDao.insert(*chapters.toTypedArray())
                appDb.bookDao.update(book)
                ReadBook.onChapterListUpdated(book)
                //bookState.value = book
            }
        }.onSuccess {
            _isUploading.value = false
            complete.invoke(null)
        }.onError {
            _isUploading.value = false
            complete.invoke(it)
        }
    }

    fun exportCurrentBookBookmarks(fileUri: Uri, isMd: Boolean) = viewModelScope.launch {
        try {
            val book = bookState.value ?: return@launch
            val bookmarks = appDb.bookmarkDao.getByBook(book.name, book.author)
            if (bookmarks.isEmpty()) {
                context.toastOnUi(R.string.no_bookmarks_to_export)
                return@launch
            }
            BookmarkExporter.exportToUri(
                context = getApplication(), fileUri = fileUri, bookmarks = bookmarks,
                isMd = isMd, bookName = book.name, author = book.author
            )
            context.toastOnUi(R.string.save_success)
        } catch (e: Exception) {
            context.toastOnUi(context.getString(R.string.save_failed_with_error, e.message))
        }
    }

    fun updateBookmark(bookmark: Bookmark) =
        viewModelScope.launch(Dispatchers.IO) { appDb.bookmarkDao.insert(bookmark) }

    fun deleteBookmark(bookmark: Bookmark) =
        viewModelScope.launch(Dispatchers.IO) { appDb.bookmarkDao.delete(bookmark) }

    fun addBookmarksForSelected() = viewModelScope.launch(Dispatchers.IO) {
        val book = bookState.value ?: return@launch
        val selectedItems = uiState.value.items
            .asSequence()
            .filter { it.id in uiState.value.selectedIds }
            .filterNot { it.isVolume }
            .toList()

        if (selectedItems.isEmpty()) {
            context.toastOnUi(R.string.select_chapters)
            return@launch
        }

        val bookmarks = selectedItems.map { item ->
            Bookmark(
                bookName = book.name,
                bookAuthor = book.author,
                chapterIndex = item.id,
                chapterPos = 0,
                chapterName = item.title,
                bookText = "",
                content = ""
            )
        }

        appDb.bookmarkDao.insert(*bookmarks.toTypedArray())
        context.toastOnUi(context.getString(R.string.bookmarks_added_count, bookmarks.size))
        withContext(Dispatchers.Main) {
            clearSelection()
        }
    }

    fun downloadSelected() {
        val book = bookState.value ?: return
        val indices = uiState.value.selectedIds.toList()
        if (indices.isEmpty()) return
        execute {
            cacheBookChaptersUseCase.execute(book.bookUrl, indices)
        }.onSuccess { count ->
            getApplication<Application>().toastOnUi(
                context.getString(R.string.start_downloading_chapters, count)
            )
            clearSelection()
        }
    }

    fun downloadChapter(index: Int) {
        val book = bookState.value ?: return
        execute {
            cacheBookChaptersUseCase.execute(book.bookUrl, listOf(index))
        }.onSuccess {
            getApplication<Application>().toastOnUi(R.string.start_downloading_chapter)
        }
    }

    fun downloadAll() {
        val book = bookState.value ?: return
        val targetIndices = uiState.value.items
            .filter { !it.isVolume && it.downloadState != DownloadState.SUCCESS }
            .map { it.id }

        if (targetIndices.isEmpty()) {
            getApplication<Application>().toastOnUi(R.string.all_chapters_cached)
            return
        }

        execute {
            cacheBookChaptersUseCase.execute(book.bookUrl, targetIndices)
        }.onSuccess { count ->
            getApplication<Application>().toastOnUi(
                context.getString(R.string.start_downloading_remaining_chapters, count)
            )
        }
    }

    private fun updateTitleReplaceCacheIfNeeded(
        book: Book,
        chapters: List<BookChapter>,
        replaceRules: List<ReplaceRule>,
        useReplace: Boolean
    ) {
        val shouldUseReplace = useReplace && book.getUseReplaceRule() && replaceRules.isNotEmpty()
        if (!shouldUseReplace) {
            titleCacheJob?.cancel()
            titleCacheJob = null
            lastTitleCacheKey = null
            if (titleReplaceCache.value.isNotEmpty()) {
                titleReplaceCache.value = emptyMap()
            }
            return
        }

        val rulesFingerprint = replaceRules.fold(1) { acc, rule ->
            var hash = acc
            hash = 31 * hash + rule.id.hashCode()
            hash = 31 * hash + rule.pattern.hashCode()
            hash = 31 * hash + rule.replacement.hashCode()
            hash = 31 * hash + rule.isRegex.hashCode()
            hash = 31 * hash + rule.timeoutMillisecond.hashCode()
            hash
        }

        val key = TitleCacheKey(
            bookUrl = book.bookUrl,
            useReplace = true,
            rulesFingerprint = rulesFingerprint,
            chineseConverterType = AppConfig.chineseConverterType,
            chapterCount = chapters.size
        )

        val isJobActive = titleCacheJob?.isActive == true
        if (key == lastTitleCacheKey && (isJobActive || titleReplaceCache.value.isNotEmpty())) {
            return
        }

        lastTitleCacheKey = key
        titleCacheJob?.cancel()
        titleReplaceCache.value = emptyMap()
        titleCacheJob = viewModelScope.launch(Dispatchers.Default) {
            val newCache = HashMap<Int, String>(chapters.size)
            chapters.forEach { chapter ->
                newCache[chapter.index] = chapter.getDisplayTitle(replaceRules, true)
            }
            titleReplaceCache.value = newCache
        }
    }
}

