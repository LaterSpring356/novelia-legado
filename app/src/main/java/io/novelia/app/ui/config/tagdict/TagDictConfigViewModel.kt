package io.novelia.app.ui.config.tagdict

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.data.tagdict.TagDictImportResult
import io.novelia.app.data.tagdict.TagDictImportService
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TagDictConfigViewModel(
    application: Application,
    private val importService: TagDictImportService,
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(TagDictConfigUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<TagDictConfigEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    init {
        onIntent(TagDictConfigIntent.Refresh)
    }

    fun onIntent(intent: TagDictConfigIntent) {
        when (intent) {
            TagDictConfigIntent.Refresh -> refresh()
            TagDictConfigIntent.CheckUpdate -> importFromUrl()
            is TagDictConfigIntent.SetSourceUrl -> saveAndImport(intent.url)
            is TagDictConfigIntent.ImportText -> importText(intent.text, intent.sourceId)
            is TagDictConfigIntent.UpdateSource -> importFromUrl { importService.updateSource(intent.id) }
            is TagDictConfigIntent.SetUrlDialogVisible -> {
                _uiState.update { it.copy(showUrlDialog = intent.visible) }
            }
            is TagDictConfigIntent.SetImportSheetVisible -> {
                _uiState.update { it.copy(showImportSheet = intent.visible) }
            }
            TagDictConfigIntent.Export -> exportDictionary()
            is TagDictConfigIntent.SetSourceEnabled -> {
                viewModelScope.launch {
                    importService.setSourceEnabled(intent.id, intent.enabled)
                    refresh()
                }
            }
            is TagDictConfigIntent.EditSource -> {
                _uiState.update { it.copy(editingSourceId = intent.id) }
            }
            TagDictConfigIntent.DismissEditSource -> {
                _uiState.update { it.copy(editingSourceId = null) }
            }
            is TagDictConfigIntent.SaveSource -> {
                _uiState.update { it.copy(editingSourceId = null, importing = true) }
                viewModelScope.launch {
                    runCatching {
                        importService.updateSource(intent.id, intent.name, intent.url)
                    }.onSuccess { result ->
                        refresh()
                        emitImportResult(result)
                    }.onFailure { emitError(it) }
                    _uiState.update { it.copy(importing = false) }
                }
            }
            is TagDictConfigIntent.ConfirmDeleteSource -> {
                _uiState.update { it.copy(deletingSourceId = intent.id) }
            }
            TagDictConfigIntent.DismissDeleteSource -> {
                _uiState.update { it.copy(deletingSourceId = null) }
            }
            is TagDictConfigIntent.DeleteSource -> {
                _uiState.update { it.copy(deletingSourceId = null) }
                viewModelScope.launch {
                    importService.deleteSource(intent.id)
                    refresh()
                }
            }
        }
    }

    private fun exportDictionary() {
        viewModelScope.launch {
            runCatching { importService.exportJson() }
                .onSuccess { _effects.tryEmit(TagDictConfigEffect.ExportJson(it)) }
                .onFailure { emitError(it) }
        }
    }

    private fun refresh() {
        viewModelScope.launch {
            runCatching { importService.loadMeta() }
                .onSuccess { meta ->
                    _uiState.update {
                        it.copy(
                            count = meta.count,
                            sourceUrl = meta.sourceUrl,
                            lastUpdate = meta.lastUpdate,
                            sources = meta.sources.toImmutableList(),
                        )
                    }
                }
                .onFailure { emitError(it) }
        }
    }

    private fun saveAndImport(url: String) {
        if (url.isBlank()) {
            viewModelScope.launch {
                importService.updateSourceUrl("")
                refresh()
            }
            return
        }
        importFromUrl { importService.saveSourceAndImport(url) }
    }

    private fun importFromUrl(
        block: suspend () -> TagDictImportResult = { importService.importFromConfiguredUrl() },
    ) {
        if (_uiState.value.importing) return
        viewModelScope.launch {
            _uiState.update { it.copy(importing = true) }
            runCatching { block() }
                .onSuccess { result ->
                    refresh()
                    emitImportResult(result)
                }
                .onFailure { emitError(it) }
            _uiState.update { it.copy(importing = false) }
        }
    }

    private fun importText(text: String, sourceId: String? = null) {
        if (text.isBlank() || _uiState.value.importing) return
        viewModelScope.launch {
            _uiState.update { it.copy(importing = true, showImportSheet = false, showUrlDialog = false) }
            runCatching {
                if (sourceId != null) {
                    importService.replaceSourceText(sourceId, text)
                } else if (text.startsWith("http://") || text.startsWith("https://")) {
                    importService.saveSourceAndImport(text)
                } else {
                    importService.importFromText(text)
                }
            }.onSuccess { result ->
                refresh()
                emitImportResult(result)
            }.onFailure { emitError(it) }
            _uiState.update { it.copy(importing = false) }
        }
    }

    private fun emitImportResult(result: TagDictImportResult) {
        _effects.tryEmit(
            TagDictConfigEffect.ShowMessage(
                getApplication<Application>().getString(
                    R.string.tag_dict_import_result,
                    result.imported,
                    result.skipped,
                    result.elapsedMs,
                )
            )
        )
    }

    private fun emitError(error: Throwable) {
        _effects.tryEmit(
            TagDictConfigEffect.ShowMessage(error.localizedMessage ?: error.javaClass.simpleName)
        )
    }
}
