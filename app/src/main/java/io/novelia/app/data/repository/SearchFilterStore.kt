package io.novelia.app.data.repository

import io.novelia.app.data.local.preferences.LocalPreferencesKeys
import io.novelia.app.data.local.preferences.LocalPreferencesRepository
import io.novelia.app.ui.book.search.NoveliaProviders
import io.novelia.app.domain.novelia.NoveliaWordCountFilter
import io.novelia.app.ui.main.novelia.discover.DiscoverWebFilter
import io.novelia.app.ui.main.novelia.discover.DiscoverWenkuFilter
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.first

interface SearchFilterStore {
    suspend fun loadWeb(): DiscoverWebFilter
    suspend fun loadWenku(): DiscoverWenkuFilter
    suspend fun saveWeb(filter: DiscoverWebFilter)
    suspend fun saveWenku(filter: DiscoverWenkuFilter)
}

class SearchFilterStoreImpl(
    private val preferences: LocalPreferencesRepository,
) : SearchFilterStore {

    override suspend fun loadWeb(): DiscoverWebFilter {
        val rawProviders = preferences.getPreference(LocalPreferencesKeys.NOVELIA_SEARCH_PROVIDERS, "").first()
        val providers = rawProviders.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { NoveliaProviders.DEFAULT_SELECTED.toList() }
            .toImmutableSet()
        return DiscoverWebFilter(
            providers = providers,
            type = preferences.getPreference(LocalPreferencesKeys.NOVELIA_SEARCH_TYPE, "0").first().toIntOrNull() ?: 0,
            level = preferences.getPreference(LocalPreferencesKeys.NOVELIA_SEARCH_LEVEL, "1").first().toIntOrNull() ?: 1,
            translate = preferences.getPreference(LocalPreferencesKeys.NOVELIA_SEARCH_TRANSLATE, "0").first().toIntOrNull() ?: 0,
            sort = preferences.getPreference(LocalPreferencesKeys.NOVELIA_SEARCH_SORT, "0").first().toIntOrNull() ?: 0,
            wordCount = preferences.getPreference(LocalPreferencesKeys.NOVELIA_SEARCH_WORD_COUNT, "").first().let { name ->
                NoveliaWordCountFilter.entries.firstOrNull { it.name == name } ?: NoveliaWordCountFilter.Any
            },
        )
    }

    override suspend fun loadWenku(): DiscoverWenkuFilter {
        val level = preferences.getPreference(LocalPreferencesKeys.NOVELIA_SEARCH_WENKU_LEVEL, "0").first()
            .toIntOrNull() ?: 0
        return DiscoverWenkuFilter(level = level)
    }

    override suspend fun saveWeb(filter: DiscoverWebFilter) {
        preferences.updatePreference(
            LocalPreferencesKeys.NOVELIA_SEARCH_PROVIDERS,
            filter.providers.joinToString(","),
        )
        preferences.updatePreference(LocalPreferencesKeys.NOVELIA_SEARCH_TYPE, filter.type.toString())
        preferences.updatePreference(LocalPreferencesKeys.NOVELIA_SEARCH_LEVEL, filter.level.toString())
        preferences.updatePreference(LocalPreferencesKeys.NOVELIA_SEARCH_TRANSLATE, filter.translate.toString())
        preferences.updatePreference(LocalPreferencesKeys.NOVELIA_SEARCH_SORT, filter.sort.toString())
        preferences.updatePreference(LocalPreferencesKeys.NOVELIA_SEARCH_WORD_COUNT, filter.wordCount.name)
    }

    override suspend fun saveWenku(filter: DiscoverWenkuFilter) {
        preferences.updatePreference(LocalPreferencesKeys.NOVELIA_SEARCH_WENKU_LEVEL, filter.level.toString())
    }
}

class MemorySearchFilterStore(
    var web: DiscoverWebFilter = DiscoverWebFilter.Default,
    var wenku: DiscoverWenkuFilter = DiscoverWenkuFilter.Default,
) : SearchFilterStore {
    override suspend fun loadWeb(): DiscoverWebFilter = web
    override suspend fun loadWenku(): DiscoverWenkuFilter = wenku
    override suspend fun saveWeb(filter: DiscoverWebFilter) {
        web = filter
    }
    override suspend fun saveWenku(filter: DiscoverWenkuFilter) {
        wenku = filter
    }
}
