// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository

import androidx.datastore.preferences.core.Preferences
import io.novelia.app.data.local.preferences.LocalPreferencesKeys
import io.novelia.app.data.local.preferences.LocalPreferencesRepository
import io.novelia.app.domain.novelia.NoveliaWordCountFilter
import io.novelia.app.domain.search.SearchEditMode
import io.novelia.app.ui.book.search.NoveliaProviders
import io.novelia.app.ui.main.novelia.discover.DiscoverSection
import io.novelia.app.ui.main.novelia.discover.DiscoverWebFilter
import io.novelia.app.ui.main.novelia.discover.DiscoverWenkuFilter
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

data class SearchConfig(
    val webFilter: DiscoverWebFilter = DiscoverWebFilter.Default,
    val wenkuFilter: DiscoverWenkuFilter = DiscoverWenkuFilter.Default,
    val activeSection: DiscoverSection = DiscoverSection.Web,
    val editMode: SearchEditMode = SearchEditMode.Simple,
)

interface SearchConfigStore {
    suspend fun load(): SearchConfig
    suspend fun save(config: SearchConfig)
    fun enqueueSave(config: SearchConfig)
}

class SearchConfigStoreImpl(
    private val preferences: LocalPreferencesRepository,
    private val saveScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : SearchConfigStore {

    private val pendingSave = MutableStateFlow<SearchConfig?>(null)

    init {
        saveScope.launch {
            pendingSave.collect { config ->
                if (config != null) saveNow(config)
            }
        }
    }

    override suspend fun load(): SearchConfig {
        val snapshot = preferences.snapshot()
        val providers = snapshot[LocalPreferencesKeys.NOVELIA_SEARCH_PROVIDERS]
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { NoveliaProviders.DEFAULT_SELECTED.toList() }
            .toImmutableSet()
        val wordCount = snapshot[LocalPreferencesKeys.NOVELIA_SEARCH_WORD_COUNT]
            ?.let { name -> NoveliaWordCountFilter.entries.firstOrNull { it.name == name } }
            ?: NoveliaWordCountFilter.Any
        return SearchConfig(
            webFilter = DiscoverWebFilter(
                providers = providers,
                type = snapshot.nonNegativeInt(LocalPreferencesKeys.NOVELIA_SEARCH_TYPE, 0),
                level = snapshot.nonNegativeInt(LocalPreferencesKeys.NOVELIA_SEARCH_LEVEL, 1),
                translate = snapshot.nonNegativeInt(LocalPreferencesKeys.NOVELIA_SEARCH_TRANSLATE, 0),
                sort = snapshot.nonNegativeInt(LocalPreferencesKeys.NOVELIA_SEARCH_SORT, 0),
                wordCount = wordCount,
            ),
            wenkuFilter = DiscoverWenkuFilter(
                level = snapshot.nonNegativeInt(LocalPreferencesKeys.NOVELIA_SEARCH_WENKU_LEVEL, 0),
            ),
            activeSection = snapshot[LocalPreferencesKeys.NOVELIA_SEARCH_ACTIVE_SECTION]
                ?.let { value -> DiscoverSection.entries.firstOrNull { it.name == value } }
                ?: DiscoverSection.Web,
            editMode = snapshot[LocalPreferencesKeys.NOVELIA_SEARCH_EDIT_MODE]
                ?.let { value -> SearchEditMode.entries.firstOrNull { it.name == value } }
                ?: SearchEditMode.Simple,
        )
    }

    override suspend fun save(config: SearchConfig) {
        saveNow(config)
    }

    override fun enqueueSave(config: SearchConfig) {
        pendingSave.value = config
    }

    private suspend fun saveNow(config: SearchConfig) {
        val values = linkedMapOf<Preferences.Key<*>, Any?>()
        values[LocalPreferencesKeys.NOVELIA_SEARCH_PROVIDERS] =
            config.webFilter.providers.joinToString(",")
        values[LocalPreferencesKeys.NOVELIA_SEARCH_TYPE] = config.webFilter.type.toString()
        values[LocalPreferencesKeys.NOVELIA_SEARCH_LEVEL] = config.webFilter.level.toString()
        values[LocalPreferencesKeys.NOVELIA_SEARCH_TRANSLATE] = config.webFilter.translate.toString()
        values[LocalPreferencesKeys.NOVELIA_SEARCH_SORT] = config.webFilter.sort.toString()
        values[LocalPreferencesKeys.NOVELIA_SEARCH_WORD_COUNT] = config.webFilter.wordCount.name
        values[LocalPreferencesKeys.NOVELIA_SEARCH_WENKU_LEVEL] = config.wenkuFilter.level.toString()
        values[LocalPreferencesKeys.NOVELIA_SEARCH_ACTIVE_SECTION] = config.activeSection.name
        values[LocalPreferencesKeys.NOVELIA_SEARCH_EDIT_MODE] = config.editMode.name
        preferences.updatePreferences(values)
    }
}

private fun Preferences.nonNegativeInt(
    key: Preferences.Key<String>,
    fallback: Int,
): Int = this[key]
    ?.toIntOrNull()
    ?.takeIf { it >= 0 }
    ?: fallback

class MemorySearchConfigStore(
    var config: SearchConfig = SearchConfig(),
) : SearchConfigStore {
    override suspend fun load(): SearchConfig = config

    override suspend fun save(config: SearchConfig) {
        this.config = config
    }

    override fun enqueueSave(config: SearchConfig) {
        this.config = config
    }
}