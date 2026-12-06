package io.novelia.app.ui.config.searchPreset

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.data.repository.SearchQueryPresetStore
import io.novelia.app.domain.search.SearchQueryCompiler
import io.novelia.app.domain.search.SearchQueryPreset
import io.novelia.app.domain.search.SearchCommittedQuery
import io.novelia.app.domain.search.SearchEditMode
import io.novelia.app.domain.tagdict.TagDictEntry
import io.novelia.app.domain.tagdict.TagDictRepository
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SearchPresetEditViewModel(
    application: Application,
    private val presetStore: SearchQueryPresetStore,
    private val tagDictRepository: TagDictRepository,
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(SearchPresetEditUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<SearchPresetEditEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    private var initializedKey: String? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            refreshTagUi()
            tagDictRepository.changes.collect { refreshTagUi() }
        }
    }

    fun onIntent(intent: SearchPresetEditIntent) {
        when (intent) {
            is SearchPresetEditIntent.Initialize -> initialize(intent)
            is SearchPresetEditIntent.UpdateName -> {
                _uiState.update { it.copy(name = intent.name) }
            }
            is SearchPresetEditIntent.UpdateQuery -> setQuery(
                queryRaw = intent.queryRaw,
                cursor = intent.cursor.coerceIn(0, intent.queryRaw.length),
                programmatic = false,
            )
            is SearchPresetEditIntent.SetInsertAsExclude -> {
                _uiState.update { it.copy(insertAsExclude = intent.exclude) }
            }
            is SearchPresetEditIntent.InsertTag -> insertTag(intent.entry)
            is SearchPresetEditIntent.InsertOperator -> insertOperator(intent.operator)
            SearchPresetEditIntent.Save -> save()
            SearchPresetEditIntent.OpenTagDict -> {
                _effects.tryEmit(SearchPresetEditEffect.NavigateToTagDict)
            }
        }
    }

    private fun initialize(intent: SearchPresetEditIntent.Initialize) {
        val key = "${intent.presetId.orEmpty()}\u0001${intent.initialName}\u0001${intent.initialQuery}"
        if (initializedKey == key) return
        initializedKey = key
        val presetId = intent.presetId?.takeIf { it.isNotBlank() }
        if (presetId == null) {
            _uiState.update {
                it.copy(
                    presetId = null,
                    name = intent.initialName,
                    isNew = true,
                    loading = false,
                )
            }
            setQuery(
                queryRaw = intent.initialQuery,
                cursor = intent.initialQuery.length,
                programmatic = true,
            )
            return
        }
        _uiState.update { it.copy(loading = true, presetId = presetId, isNew = false) }
        viewModelScope.launch {
            val preset = withContext(Dispatchers.IO) {
                presetStore.observe().first().firstOrNull { it.id == presetId }
            }
            if (preset == null) {
                _effects.tryEmit(
                    SearchPresetEditEffect.ShowMessage(
                        getApplication<Application>().getString(R.string.error),
                    ),
                )
                _effects.tryEmit(SearchPresetEditEffect.NavigateBack)
                return@launch
            }
            _uiState.update {
                it.copy(
                    presetId = preset.id,
                    name = preset.name,
                    loading = false,
                    isNew = false,
                )
            }
            setQuery(
                queryRaw = preset.queryRaw,
                cursor = preset.queryRaw.length,
                programmatic = true,
            )
        }
    }

    private fun setQuery(queryRaw: String, cursor: Int, programmatic: Boolean) {
        val safeCursor = cursor.coerceIn(0, queryRaw.length)
        val preview = normalizePreview(queryRaw)
        _uiState.update {
            it.copy(
                queryRaw = queryRaw,
                cursor = safeCursor,
                normalizedPreview = preview,
                queryRevision = if (programmatic) it.queryRevision + 1 else it.queryRevision,
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            val suggestions = suggestTags(queryRaw, safeCursor)
            val dictCount = tagDictRepository.count()
            // Ignore stale suggestion jobs if the user already typed further.
            if (_uiState.value.queryRaw != queryRaw || _uiState.value.cursor != safeCursor) return@launch
            _uiState.update {
                it.copy(
                    tagSuggestions = suggestions.toImmutableList(),
                    tagDictCount = dictCount,
                )
            }
        }
    }

    private fun insertTag(entry: TagDictEntry) {
        val state = _uiState.value
        val cursor = state.cursor.coerceIn(0, state.queryRaw.length)
        val token = tokenAt(state.queryRaw, cursor)
        val tagBody = if (state.insertAsExclude) "-${entry.src}$" else "${entry.src}$"
        val insertion = "$tagBody "
        val next: String
        val nextCursor: Int
        if (token != null) {
            next = state.queryRaw.replaceRange(token.first, token.second, insertion)
            nextCursor = token.first + insertion.length
        } else {
            next = state.queryRaw.substring(0, cursor) + insertion + state.queryRaw.substring(cursor)
            nextCursor = cursor + insertion.length
        }
        setQuery(queryRaw = next, cursor = nextCursor, programmatic = true)
    }

    private fun insertOperator(operator: String) {
        val state = _uiState.value
        val raw = state.queryRaw
        val cursor = state.cursor.coerceIn(0, raw.length)
        val before = raw.substring(0, cursor)
        val after = raw.substring(cursor)
        val piece = when (operator) {
            "|" -> if (before.isNotEmpty() && !before.last().isWhitespace() && before.last() != '|' && before.last() != '(') {
                "|"
            } else if (before.isEmpty()) {
                ""
            } else {
                "|"
            }
            "(" -> if (before.isNotEmpty() && !before.last().isWhitespace() && before.last() != '(' && before.last() != '|') {
                " ("
            } else {
                "("
            }
            ")" -> ")"
            "-" -> if (before.isNotEmpty() && !before.last().isWhitespace()) " -" else "-"
            else -> operator
        }
        if (piece.isEmpty()) return
        val next = before + piece + after
        setQuery(queryRaw = next, cursor = before.length + piece.length, programmatic = true)
    }

    private fun save() {
        val state = _uiState.value
        val name = state.name.trim()
        val queryRaw = state.queryRaw.trim()
        val app = getApplication<Application>()
        if (name.isEmpty()) {
            _effects.tryEmit(
                SearchPresetEditEffect.ShowMessage(app.getString(R.string.search_query_preset_name_required)),
            )
            return
        }
        if (queryRaw.isEmpty()) {
            _effects.tryEmit(
                SearchPresetEditEffect.ShowMessage(app.getString(R.string.search_query_preset_query_required)),
            )
            return
        }
        viewModelScope.launch {
            runCatching {
                presetStore.upsert(
                    SearchQueryPreset(
                        id = state.presetId.orEmpty(),
                        name = name,
                        queryRaw = queryRaw,
                    ),
                )
            }.onSuccess {
                _effects.tryEmit(SearchPresetEditEffect.NavigateBack)
            }.onFailure {
                _effects.tryEmit(
                    SearchPresetEditEffect.ShowMessage(it.localizedMessage ?: "ERROR"),
                )
            }
        }
    }

    private fun refreshTagUi() {
        val state = _uiState.value
        val suggestions = suggestTags(state.queryRaw, state.cursor)
        _uiState.update {
            it.copy(
                tagDictCount = tagDictRepository.count(),
                tagSuggestions = suggestions.toImmutableList(),
                normalizedPreview = normalizePreview(state.queryRaw),
            )
        }
    }

    private fun suggestTags(query: String, cursor: Int): List<TagDictEntry> {
        val token = tokenAt(query, cursor)?.let { query.substring(it.first, it.second) }
            ?: return emptyList()
        val cleaned = token.trim().trimStart('|', '-').trimEnd('$')
        if (cleaned.isEmpty() || cleaned.startsWith('"') || cleaned == "(" || cleaned == ")") {
            return emptyList()
        }
        if (token.endsWith('$')) return emptyList()
        return tagDictRepository.searchByDstFuzzy(cleaned, 20)
    }

    private fun normalizePreview(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return SearchQueryCompiler.toApiQuery(
            SearchCommittedQuery(mode = SearchEditMode.Advanced, advancedRaw = trimmed),
        )
    }

    companion object {
        /**
         * Inclusive [start, end) range of the token touching [cursor].
         * If cursor sits on a boundary, prefer the token to the left (being edited).
         */
        fun tokenAt(raw: String, cursor: Int): Pair<Int, Int>? {
            if (raw.isEmpty()) return null
            val index = cursor.coerceIn(0, raw.length)
            val probe = when {
                index > 0 && (index == raw.length || raw[index].isTokenBoundary()) -> index - 1
                index < raw.length && !raw[index].isTokenBoundary() -> index
                index > 0 -> index - 1
                else -> return null
            }
            if (raw[probe].isTokenBoundary()) return null
            var start = probe
            while (start > 0 && !raw[start - 1].isTokenBoundary()) start--
            var end = probe + 1
            while (end < raw.length && !raw[end].isTokenBoundary()) end++
            if (start >= end) return null
            return start to end
        }

        /** @deprecated use [tokenAt]; kept for older call sites/tests naming. */
        fun currentToken(raw: String): Pair<Int, Int>? = tokenAt(raw, raw.length)

        private fun Char.isTokenBoundary(): Boolean =
            isWhitespace() || this == '|' || this == '(' || this == ')'
    }
}
