package io.novelia.app.ui.book.searchContent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.SearchContentHistory
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.data.repository.SearchContentRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val isSearching: Boolean = false,
    val searchResults: List<SearchResult> = emptyList(),
    val durChapterIndex: Int = -1,
    val book: Book? = null,
    val error: Throwable? = null
)

sealed interface SearchContentState {
    data object Loading : SearchContentState
    data object History : SearchContentState
    data object EmptyResult : SearchContentState
    data class Error(val throwable: Throwable) : SearchContentState
}


class SearchContentViewModel(
    val bookUrl: String,
    initialSearchWord: String?,
    private val searchResultIndex: Int,
    private val bookRepository: BookRepository,
    private val searchContentRepository: SearchContentRepository
) : ViewModel() {

    private val restoredSession = if (initialSearchWord == null) {
        searchContentRepository.getLastSession(bookUrl)
    } else {
        null
    }

    private val _searchQuery = MutableStateFlow(initialSearchWord ?: restoredSession?.query.orEmpty())
    val searchQuery = _searchQuery.asStateFlow()

    private val _replaceEnabled = MutableStateFlow(restoredSession?.replaceEnabled ?: false)
    val replaceEnabled = _replaceEnabled.asStateFlow()

    private val _regexReplace = MutableStateFlow(restoredSession?.regexReplace ?: false)
    val regexReplace = _regexReplace.asStateFlow()

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState = _uiState.asStateFlow()

    private val _historyOnlyThisBook = MutableStateFlow(true)
    val historyOnlyThisBook = _historyOnlyThisBook.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val searchHistory = combine(_historyOnlyThisBook, _uiState) { onlyThisBook, uiState ->
        onlyThisBook to uiState.book
    }.flatMapLatest { (onlyThisBook, book) ->
        if (onlyThisBook && book != null) {
            appDb.searchContentHistoryDao.getByBook(book.name, book.author)
        } else {
            appDb.searchContentHistoryDao.getAll()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var hasAutoScrolled = false
    private var searchJob: Job? = null
    private var searchGeneration = 0L

    /**
     * 从阅读页选中文字进入时，这次查询是用户主动发起的，允许记入历史；
     * 其余情况（恢复上次会话、输入过程中的自动搜索）只做预览，不污染历史。
     */
    private var pendingSubmittedQuery = initialSearchWord

    init {
        initBook()
    }

    private fun initBook() {
        viewModelScope.launch {
            val book = bookRepository.getBook(bookUrl)
            val cachedResults = searchContentRepository.getCache(
                book,
                _searchQuery.value,
                _replaceEnabled.value,
                _regexReplace.value
            )

            _uiState.update {
                it.copy(
                book = book,
                    durChapterIndex = book?.durChapterIndex ?: -1,
                    searchResults = cachedResults ?: it.searchResults
                )
            }

            if ((cachedResults == null || cachedResults.isEmpty()) && _searchQuery.value.isNotBlank()) {
                executeSearch(recordHistory = pendingSubmittedQuery == _searchQuery.value)
            }
        }
    }

    fun onQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
        executeSearch()
    }

    /** 用户在输入法上按下「搜索」：确认这次查询并把关键词写入搜索历史。 */
    fun submitSearch(value: String) {
        pendingSubmittedQuery = value
        _searchQuery.value = value
        executeSearch(recordHistory = true)
    }

    fun toggleReplace(enabled: Boolean) {
        _replaceEnabled.value = enabled
        executeSearch()
    }

    fun toggleRegex(enabled: Boolean) {
        _regexReplace.value = enabled
        executeSearch()
    }

    fun toggleHistoryScope() {
        _historyOnlyThisBook.value = !_historyOnlyThisBook.value
    }

    /**
     * 执行一次全文搜索。
     *
     * [recordHistory] 只在用户确认搜索（输入法搜索键、从阅读页选中文字发起）时为 true：
     * 输入过程中的自动搜索只用于预览，早期实现会把拼音、半截词的中间态全部写进搜索历史。
     */
    private fun executeSearch(recordHistory: Boolean = false) {
        val generation = ++searchGeneration
        searchJob?.cancel()
        val query = _searchQuery.value
        val replace = _replaceEnabled.value
        val regex = _regexReplace.value

        if (query.isBlank()) {
            searchContentRepository.clearSession(bookUrl)
            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchResults = emptyList(),
                    error = null
                )
            }
            return
        }

        val book = _uiState.value.book
        searchContentRepository.beginSearch(book, query, replace, regex)
        _uiState.update {
            it.copy(isSearching = book != null, searchResults = emptyList(), error = null)
        }
        if (book == null) {
            return
        }
        if (recordHistory) pendingSubmittedQuery = null
        searchJob = viewModelScope.launch {
            searchContentRepository
                .search(book, query, replace, regex)
                .onStart {
                    if (generation == searchGeneration) {
                        if (recordHistory) saveSearchHistory(book, query)
                        _uiState.update { it.copy(isSearching = true, error = null) }
                    }
                }
                .onCompletion {
                    if (generation == searchGeneration) {
                        _uiState.update { it.copy(isSearching = false) }
                    }
                }
                .catch { e ->
                    if (generation == searchGeneration) {
                        _uiState.update { it.copy(isSearching = false, error = e) }
                    }
                }
                .collect { results ->
                    if (generation == searchGeneration) {
                        _uiState.update { it.copy(searchResults = results) }
                    }
                }
        }
    }

    private suspend fun saveSearchHistory(book: Book, query: String) {
        val history = appDb.searchContentHistoryDao.get(book.name, book.author, query)
            ?: SearchContentHistory(bookName = book.name, bookAuthor = book.author, query = query)
        history.time = System.currentTimeMillis()
        appDb.searchContentHistoryDao.insert(history)
    }

    fun deleteHistory(history: SearchContentHistory) {
        viewModelScope.launch {
            appDb.searchContentHistoryDao.delete(history.id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            val book = _uiState.value.book
            if (_historyOnlyThisBook.value && book != null) {
                appDb.searchContentHistoryDao.deleteByBook(book.name, book.author)
            } else {
                appDb.searchContentHistoryDao.deleteAll()
            }
        }
    }

    fun stopSearch() {
        searchGeneration++
        searchContentRepository.invalidateSearch()
        searchJob?.cancel()
        _uiState.update { it.copy(isSearching = false) }
    }

    fun shouldAutoScroll(): Boolean = searchResultIndex > 0 && !hasAutoScrolled

    fun markScrollDone() {
        hasAutoScrolled = true
    }

    fun onSearchResultClick(searchResult: SearchResult): Boolean {
        stopSearch()
        val results = uiState.value.searchResults
        val index = results.indexOf(searchResult)
        if (index < 0) return false
        SearchContentResult.emitResult(
            SearchContentResult.Result(
                bookUrl = bookUrl,
                searchResults = results,
                index = index,
                query = searchResult.query
            )
        )
        return true
    }
}

