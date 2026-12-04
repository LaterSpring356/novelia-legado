package io.novelia.app.ui.config.searchPreset

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.data.repository.SearchQueryPresetStore
import io.novelia.app.domain.search.SearchQueryPreset
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SearchPresetConfigViewModel(
    application: Application,
    private val presetStore: SearchQueryPresetStore,
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(SearchPresetConfigUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<SearchPresetConfigEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    init {
        viewModelScope.launch {
            presetStore.observe().collect { presets ->
                _uiState.update { it.copy(presets = presets.toImmutableList()) }
            }
        }
    }

    fun onIntent(intent: SearchPresetConfigIntent) {
        when (intent) {
            SearchPresetConfigIntent.ShowAddEditor -> {
                _uiState.update { it.copy(editor = SearchPresetEditor()) }
            }
            is SearchPresetConfigIntent.ShowEditEditor -> {
                val preset = _uiState.value.presets.firstOrNull { it.id == intent.id } ?: return
                _uiState.update {
                    it.copy(
                        editor = SearchPresetEditor(
                            id = preset.id,
                            name = preset.name,
                            queryRaw = preset.queryRaw,
                        ),
                    )
                }
            }
            SearchPresetConfigIntent.DismissEditor -> {
                _uiState.update { it.copy(editor = null) }
            }
            is SearchPresetConfigIntent.SaveEditor -> saveEditor(intent.name, intent.queryRaw)
            is SearchPresetConfigIntent.ConfirmDelete -> {
                _uiState.update { it.copy(deletingId = intent.id) }
            }
            SearchPresetConfigIntent.DismissDelete -> {
                _uiState.update { it.copy(deletingId = null) }
            }
            is SearchPresetConfigIntent.Delete -> {
                _uiState.update { it.copy(deletingId = null) }
                viewModelScope.launch {
                    presetStore.delete(intent.id)
                }
            }
            is SearchPresetConfigIntent.SetImportSheetVisible -> {
                _uiState.update { it.copy(showImportSheet = intent.visible) }
            }
            is SearchPresetConfigIntent.ImportText -> importText(intent.text)
            SearchPresetConfigIntent.Export -> exportAll()
            SearchPresetConfigIntent.ShareAll -> share(ids = null)
            is SearchPresetConfigIntent.ShareOne -> share(ids = listOf(intent.id))
        }
    }

    private fun saveEditor(name: String, queryRaw: String) {
        val trimmedName = name.trim()
        val trimmedQuery = queryRaw.trim()
        val app = getApplication<Application>()
        if (trimmedName.isEmpty()) {
            _effects.tryEmit(
                SearchPresetConfigEffect.ShowMessage(app.getString(R.string.search_query_preset_name_required)),
            )
            return
        }
        if (trimmedQuery.isEmpty()) {
            _effects.tryEmit(
                SearchPresetConfigEffect.ShowMessage(app.getString(R.string.search_query_preset_query_required)),
            )
            return
        }
        val editor = _uiState.value.editor ?: return
        viewModelScope.launch {
            runCatching {
                presetStore.upsert(
                    SearchQueryPreset(
                        id = editor.id.orEmpty(),
                        name = trimmedName,
                        queryRaw = trimmedQuery,
                    ),
                )
            }.onSuccess {
                _uiState.update { it.copy(editor = null) }
            }.onFailure {
                _effects.tryEmit(
                    SearchPresetConfigEffect.ShowMessage(it.localizedMessage ?: "ERROR"),
                )
            }
        }
    }

    private fun importText(text: String) {
        viewModelScope.launch {
            runCatching { presetStore.importJson(text) }
                .onSuccess { count ->
                    _uiState.update { it.copy(showImportSheet = false) }
                    _effects.tryEmit(
                        SearchPresetConfigEffect.ShowMessage(
                            getApplication<Application>().getString(
                                R.string.search_query_preset_import_result,
                                count,
                            ),
                        ),
                    )
                }
                .onFailure {
                    _effects.tryEmit(
                        SearchPresetConfigEffect.ShowMessage(it.localizedMessage ?: "ERROR"),
                    )
                }
        }
    }

    private fun exportAll() {
        viewModelScope.launch {
            runCatching { presetStore.exportJson() }
                .onSuccess { json ->
                    _effects.tryEmit(
                        SearchPresetConfigEffect.ExportJson(
                            json = json,
                            fileName = "novelia-search-presets.json",
                        ),
                    )
                }
                .onFailure {
                    _effects.tryEmit(
                        SearchPresetConfigEffect.ShowMessage(it.localizedMessage ?: "ERROR"),
                    )
                }
        }
    }

    private fun share(ids: Collection<String>?) {
        viewModelScope.launch {
            runCatching { presetStore.exportJson(ids) }
                .onSuccess { json ->
                    val title = getApplication<Application>().getString(R.string.search_query_preset_setting)
                    _effects.tryEmit(SearchPresetConfigEffect.ShareJson(json = json, title = title))
                }
                .onFailure {
                    _effects.tryEmit(
                        SearchPresetConfigEffect.ShowMessage(it.localizedMessage ?: "ERROR"),
                    )
                }
        }
    }
}
