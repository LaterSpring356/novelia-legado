package io.novelia.app.ui.main.novelia.account

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.domain.novelia.NoveliaForumRepository
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
data class NoveliaBlacklistUiState(
    val loading: Boolean = true,
    val ids: ImmutableList<String> = persistentListOf(),
    val pendingId: String? = null,
    val error: String? = null,
)

sealed interface NoveliaBlacklistIntent {
    data object Load : NoveliaBlacklistIntent
    data object Refresh : NoveliaBlacklistIntent
    data class Unblock(val id: String) : NoveliaBlacklistIntent
}

sealed interface NoveliaBlacklistEffect {
    data class RequireLogin(val target: String) : NoveliaBlacklistEffect
}

class NoveliaBlacklistViewModel(
    private val repository: NoveliaForumRepository,
    private val sessionGateway: NoveliaSessionGateway,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoveliaBlacklistUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<NoveliaBlacklistEffect>(extraBufferCapacity = 8)
    val effects = _effects.asSharedFlow()

    private var loadingJob: Job? = null

    fun onIntent(intent: NoveliaBlacklistIntent) {
        when (intent) {
            NoveliaBlacklistIntent.Load -> load()
            NoveliaBlacklistIntent.Refresh -> load()
            is NoveliaBlacklistIntent.Unblock -> unblock(intent.id)
        }
    }

    private fun load() {
        if (loadingJob?.isActive == true) return
        loadingJob = viewModelScope.launch {
            if (sessionGateway.getSession()?.accessToken.isNullOrBlank()) {
                _uiState.update { it.copy(loading = false, error = null) }
                _effects.tryEmit(NoveliaBlacklistEffect.RequireLogin(TARGET))
                return@launch
            }
            _uiState.update { it.copy(loading = true, error = null) }
            runCatching { repository.listBlockedUserIds() }
                .onSuccess { ids ->
                    _uiState.update {
                        it.copy(loading = false, ids = ids.sorted().toImmutableList(), error = null)
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(loading = false, error = error.message)
                    }
                }
        }
    }

    private fun unblock(id: String) {
        if (_uiState.value.pendingId != null) return
        if (!_uiState.value.ids.contains(id)) return
        viewModelScope.launch {
            // 先乐观移除，失败再回滚并给出错误。
            _uiState.update {
                it.copy(
                    ids = it.ids.filterNot { blocked -> blocked == id }.toImmutableList(),
                    pendingId = id,
                    error = null,
                )
            }
            runCatching { repository.setBlockedUser(id, blocked = false) }
                .onSuccess {
                    _uiState.update { it.copy(pendingId = null) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            pendingId = null,
                            ids = if (it.ids.contains(id)) it.ids else (it.ids + id).toImmutableList(),
                            error = error.message,
                        )
                    }
                }
        }
    }

    private companion object {
        const val TARGET = "account/blacklist"
    }
}
