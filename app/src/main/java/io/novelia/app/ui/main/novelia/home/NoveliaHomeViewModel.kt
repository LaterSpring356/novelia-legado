package io.novelia.app.ui.main.novelia.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.api.toUserMessage
import io.novelia.app.domain.gateway.HomeDashboardGateway
import io.novelia.app.domain.model.HomeReadingBook
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NoveliaHomeViewModel(
    private val gateway: HomeDashboardGateway,
    private val getBook: suspend (String) -> Book?,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoveliaHomeUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<NoveliaHomeEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    init {
        observeContinueReading()
        observeRecentlyAdded()
        observeStatistics()
    }

    fun onIntent(intent: NoveliaHomeIntent) {
        when (intent) {
            NoveliaHomeIntent.Refresh -> {
                observeContinueReading()
                observeRecentlyAdded()
                observeStatistics()
            }
            is NoveliaHomeIntent.OpenBook -> openBook(intent.bookUrl)
            is NoveliaHomeIntent.OpenBookInfo -> openBookInfo(intent.bookUrl)
            NoveliaHomeIntent.OpenReadRecord ->
                _effects.tryEmit(NoveliaHomeEffect.OpenReadRecord)
            NoveliaHomeIntent.OpenReadRecordOverview ->
                _effects.tryEmit(NoveliaHomeEffect.OpenReadRecordOverview)
        }
    }

    private fun observeContinueReading() {
        viewModelScope.launch {
            gateway.observeRecentBooks(QUERY_LIMIT)
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            continueLoading = false,
                            continueError = e.toUserMessage(R.string.novelia_error_load_failed),
                        )
                    }
                }
                .collect { books ->
                    val hero = books.firstOrNull()
                    val (web, wenku) = books.drop(1).partition(::isWebCard)
                    _uiState.update {
                        it.copy(
                            continueHero = hero,
                            continueWeb = web.take(CONTINUE_WEB_LIMIT).toImmutableList(),
                            continueWenku = wenku.take(CONTINUE_WENKU_LIMIT).toImmutableList(),
                            continueLoading = false,
                            continueError = null,
                        )
                    }
                }
        }
    }

    private fun observeRecentlyAdded() {
        viewModelScope.launch {
            gateway.observeRecentlyAddedBooks(QUERY_LIMIT)
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            addedLoading = false,
                            addedError = e.toUserMessage(R.string.novelia_error_load_failed),
                        )
                    }
                }
                .collect { books ->
                    val (web, wenku) = books.partition(::isWebCard)
                    _uiState.update {
                        it.copy(
                            addedWeb = web.take(ADDED_LIMIT).toImmutableList(),
                            addedWenku = wenku.take(ADDED_LIMIT).toImmutableList(),
                            addedLoading = false,
                            addedError = null,
                        )
                    }
                }
        }
    }

    private fun observeStatistics() {
        viewModelScope.launch {
            gateway.observeTotalReadTime()
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            statisticsLoading = false,
                            statisticsError = e.toUserMessage(R.string.novelia_error_statistics_load_failed),
                        )
                    }
                }
                .collect { total ->
                    _uiState.update {
                        it.copy(
                            totalReadTimeMillis = total,
                            statisticsLoading = false,
                            statisticsError = null,
                        )
                    }
                }
        }
        viewModelScope.launch {
            gateway.observeTotalReadBooks()
                .catch { /* optional */ }
                .collect { count ->
                    _uiState.update { it.copy(totalReadBooks = count) }
                }
        }
    }

    private fun openBook(bookUrl: String) {
        viewModelScope.launch {
            getBook(bookUrl)?.let { book ->
                _effects.emit(NoveliaHomeEffect.OpenBook(book))
            }
        }
    }

    private fun openBookInfo(bookUrl: String) {
        val book = findBook(bookUrl) ?: return
        _effects.tryEmit(
            NoveliaHomeEffect.OpenBookInfo(
                name = book.name,
                author = book.author,
                bookUrl = bookUrl,
                origin = book.origin,
                coverPath = book.coverPath,
            )
        )
    }

    private fun findBook(bookUrl: String): HomeReadingBook? {
        val state = _uiState.value
        return listOfNotNull(state.continueHero)
            .plus(state.continueWeb)
            .plus(state.continueWenku)
            .plus(state.addedWeb)
            .plus(state.addedWenku)
            .firstOrNull { it.bookUrl == bookUrl }
    }

    private companion object {
        const val QUERY_LIMIT = 20
        const val CONTINUE_WEB_LIMIT = 3
        const val CONTINUE_WENKU_LIMIT = 4
        const val ADDED_LIMIT = 3

        fun isWebCard(book: HomeReadingBook): Boolean =
            book.origin == NoveliaBookMirror.ORIGIN_WEB
    }
}
