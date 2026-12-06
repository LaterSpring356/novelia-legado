// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main.novelia.rank

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.domain.novelia.NoveliaDiscoverRepository
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NoveliaRankViewModel(
    providerId: String,
    typeId: String,
    private val repository: NoveliaDiscoverRepository,
) : ViewModel() {

    val descriptor: NoveliaRankDescriptor = requireNotNull(
        noveliaRankDescriptor(providerId, typeId)
    ) { "Unsupported Novelia rank: $providerId/$typeId" }

    private val _uiState = MutableStateFlow(
        NoveliaRankUiState(
            selectedGenre = descriptor.genreOptions.firstOrNull(),
            selectedRange = descriptor.rangeOptions.first(),
            selectedStatus = descriptor.statusOptions.first(),
        )
    )
    val uiState = _uiState.asStateFlow()

    private var loadJob: Job? = null

    fun onIntent(intent: NoveliaRankIntent) {
        when (intent) {
            NoveliaRankIntent.LoadInitial -> load(reset = true)
            NoveliaRankIntent.Refresh -> {
                repository.invalidateRankCache()
                load(reset = true, refreshing = true)
            }
            NoveliaRankIntent.LoadNextPage -> load(reset = false)
            NoveliaRankIntent.ShowFilters -> _uiState.update { it.copy(filterOpen = true) }
            NoveliaRankIntent.DismissFilters -> _uiState.update { it.copy(filterOpen = false) }
            NoveliaRankIntent.ResetFilters -> {
                _uiState.update {
                    it.copy(
                        selectedGenre = descriptor.genreOptions.firstOrNull(),
                        selectedRange = descriptor.rangeOptions.first(),
                        selectedStatus = descriptor.statusOptions.first(),
                    )
                }
                load(reset = true)
            }
            is NoveliaRankIntent.SetGenre -> {
                if (_uiState.value.selectedGenre == intent.value) return
                _uiState.update { it.copy(selectedGenre = intent.value) }
                load(reset = true)
            }
            is NoveliaRankIntent.SetRange -> {
                if (_uiState.value.selectedRange == intent.value) return
                _uiState.update { it.copy(selectedRange = intent.value) }
                load(reset = true)
            }
            is NoveliaRankIntent.SetStatus -> {
                if (_uiState.value.selectedStatus == intent.value) return
                _uiState.update { it.copy(selectedStatus = intent.value) }
                load(reset = true)
            }
        }
    }

    private fun load(
        reset: Boolean,
        refreshing: Boolean = false,
    ) {
        val current = _uiState.value
        if (!reset && (current.loading || current.refreshing || current.loadingMore || !current.hasMore)) return
        if (reset) loadJob?.cancel()

        val page = if (reset) 0 else current.page + 1
        _uiState.update {
            if (reset) {
                it.copy(
                    items = if (refreshing) it.items else persistentListOf(),
                    page = if (refreshing) it.page else -1,
                    hasMore = true,
                    loading = !refreshing,
                    refreshing = refreshing,
                    loadingMore = false,
                    error = null,
                )
            } else {
                it.copy(loadingMore = true, error = null)
            }
        }
        loadJob = viewModelScope.launch {
            try {
                val result = repository.listRank(
                    providerId = descriptor.providerId,
                    typeId = descriptor.typeId,
                    page = page,
                    pageSize = PAGE_SIZE,
                    genre = current.selectedGenre,
                    range = current.selectedRange,
                    status = current.selectedStatus,
                )
                _uiState.update { state ->
                    val items = if (reset) result.items else state.items + result.items
                    state.copy(
                        items = items.distinctBy { it.stableId }.toImmutableList(),
                        page = page,
                        hasMore = descriptor.tracksPage && result.items.size >= PAGE_SIZE,
                        loading = false,
                        refreshing = false,
                        loadingMore = false,
                        error = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        loadingMore = false,
                        error = e.message?.takeIf(String::isNotBlank) ?: "Rank load failed",
                    )
                }
            }
        }
    }

    private companion object {
        const val PAGE_SIZE = 20
    }
}
