// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.config

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import java.util.Locale
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal class SettingsSearchViewModel(
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private var entries: List<SettingsSearchItem> = emptyList()

    private val _uiState = MutableStateFlow(
        SettingsSearchUiState(query = savedStateHandle[QueryKey] ?: ""),
    )
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<SettingsSearchEffect>(extraBufferCapacity = 8)
    val effects = _effects.asSharedFlow()

    fun onIntent(intent: SettingsSearchIntent) {
        when (intent) {
            is SettingsSearchIntent.QueryChanged -> {
                savedStateHandle[QueryKey] = intent.query
                _uiState.update {
                    it.copy(
                        query = intent.query,
                        results = searchSettings(entries, intent.query).toPersistentList(),
                    )
                }
            }

            is SettingsSearchIntent.IndexChanged -> {
                entries = intent.entries
                _uiState.update {
                    it.copy(results = searchSettings(entries, it.query).toPersistentList())
                }
            }

            is SettingsSearchIntent.OpenSetting -> {
                _effects.tryEmit(SettingsSearchEffect.OpenSetting(intent.route))
            }
        }
    }

    private companion object {
        const val QueryKey = "settingsSearchQuery"
    }
}

/** Every query token must match; title matches rank ahead of group and keyword matches. */
internal fun searchSettings(
    entries: List<SettingsSearchItem>,
    query: String,
): List<SettingsSearchItem> {
    val normalized = query.trim().lowercase(Locale.ROOT)
    if (normalized.isEmpty()) return emptyList()
    val tokens = normalized.split(Regex("\\s+")).distinct()
    return entries.mapIndexedNotNull { index, entry ->
        val title = entry.title.lowercase(Locale.ROOT)
        val group = entry.groupTitle.lowercase(Locale.ROOT)
        val keywords = entry.keywords.lowercase(Locale.ROOT)
        var score = when {
            title == normalized -> 1000
            title.startsWith(normalized) -> 400
            else -> 0
        }
        for (token in tokens) {
            score += when {
                token in title -> 100
                token in keywords -> 60
                token in group -> 10
                else -> return@mapIndexedNotNull null
            }
        }
        RankedSettingsSearchItem(entry, score, index)
    }.sortedWith(
        compareByDescending<RankedSettingsSearchItem> { it.score }
            .thenBy { it.catalogIndex },
    ).map { it.entry }
}

private data class RankedSettingsSearchItem(
    val entry: SettingsSearchItem,
    val score: Int,
    val catalogIndex: Int,
)
