package io.novelia.app.ui.main.novelia.account

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.domain.novelia.NoveliaAuthRepository
import io.novelia.app.domain.novelia.NoveliaStrike
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
data class NoveliaStrikesUiState(
    val loading: Boolean = true,
    val items: ImmutableList<NoveliaStrike> = persistentListOf(),
    val latestStrikeId: Long = 0,
    val error: String? = null,
)

sealed interface NoveliaStrikesIntent {
    data object Load : NoveliaStrikesIntent
    data object Refresh : NoveliaStrikesIntent
}

class NoveliaStrikesViewModel(
    private val authRepository: NoveliaAuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoveliaStrikesUiState())
    val uiState = _uiState.asStateFlow()

    private var loadingJob: Job? = null

    fun onIntent(intent: NoveliaStrikesIntent) {
        when (intent) {
            NoveliaStrikesIntent.Load -> load()
            NoveliaStrikesIntent.Refresh -> load()
        }
    }

    private fun load() {
        if (loadingJob?.isActive == true) return
        loadingJob = viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            runCatching { authRepository.listStrikes(0) }
                .onSuccess { page ->
                    // 已读回执是尽力而为：失败不影响列表展示。
                    if (page.latestStrikeId > 0) {
                        runCatching { authRepository.markStrikesRead(page.latestStrikeId) }
                    }
                    _uiState.update {
                        it.copy(
                            loading = false,
                            items = page.items.toImmutableList(),
                            latestStrikeId = page.latestStrikeId,
                            error = null,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(loading = false, error = error.message)
                    }
                }
        }
    }
}
