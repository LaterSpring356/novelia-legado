// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository

import android.app.Application
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import io.novelia.app.data.local.preferences.LocalPreferencesKeys
import io.novelia.app.data.local.preferences.LocalPreferencesRepository
import io.novelia.app.data.local.preferences.localDataStore
import io.novelia.app.domain.novelia.NoveliaWordCountFilter
import io.novelia.app.domain.search.SearchEditMode
import io.novelia.app.ui.book.search.NoveliaProviders
import io.novelia.app.ui.main.novelia.discover.DiscoverSection
import io.novelia.app.ui.main.novelia.discover.DiscoverWebFilter
import io.novelia.app.ui.main.novelia.discover.DiscoverWenkuFilter
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SearchConfigStoreTest {

    private lateinit var app: Application
    private lateinit var preferences: LocalPreferencesRepository
    private lateinit var store: SearchConfigStore

    @Before
    fun setUp() = runBlocking {
        app = RuntimeEnvironment.getApplication()
        app.localDataStore.edit { it.clear() }
        preferences = LocalPreferencesRepository(app)
        store = SearchConfigStoreImpl(preferences)
    }

    @After
    fun tearDown(): Unit = runBlocking {
        app.localDataStore.edit { it.clear() }
    }

    @Test
    fun `round trips complete search config atomically`() = runBlocking {
        val config = SearchConfig(
            webFilter = DiscoverWebFilter(
                providers = setOf("syosetu", "kakuyomu").toImmutableSet(),
                type = 2,
                level = 2,
                translate = 1,
                sort = 2,
                wordCount = NoveliaWordCountFilter.Above1M,
            ),
            wenkuFilter = DiscoverWenkuFilter(level = 6),
            activeSection = DiscoverSection.Wenku,
            editMode = SearchEditMode.Advanced,
        )

        store.save(config)

        val snapshot = preferences.snapshot()
        assertEquals("syosetu,kakuyomu", snapshot[LocalPreferencesKeys.NOVELIA_SEARCH_PROVIDERS])
        assertEquals("2", snapshot[LocalPreferencesKeys.NOVELIA_SEARCH_LEVEL])
        assertEquals("6", snapshot[LocalPreferencesKeys.NOVELIA_SEARCH_WENKU_LEVEL])
        assertEquals("Wenku", snapshot[LocalPreferencesKeys.NOVELIA_SEARCH_ACTIVE_SECTION])
        assertEquals("Advanced", snapshot[LocalPreferencesKeys.NOVELIA_SEARCH_EDIT_MODE])
        assertEquals(config, store.load())
    }

    @Test
    fun `enqueued config survives caller leaving`() = runBlocking {
        val config = SearchConfig(
            activeSection = DiscoverSection.Wenku,
            editMode = SearchEditMode.Advanced,
        )

        store.enqueueSave(config)
        withTimeout(5_000) {
            while (store.load() != config) delay(10)
        }

        assertEquals(config, store.load())
    }
    @Test
    fun `invalid enum and integer values fall back safely`() = runBlocking {
        val values = linkedMapOf<Preferences.Key<*>, Any?>()
        values[LocalPreferencesKeys.NOVELIA_SEARCH_LEVEL] = "invalid"
        values[LocalPreferencesKeys.NOVELIA_SEARCH_WENKU_LEVEL] = "-1"
        values[LocalPreferencesKeys.NOVELIA_SEARCH_ACTIVE_SECTION] = "Unknown"
        values[LocalPreferencesKeys.NOVELIA_SEARCH_EDIT_MODE] = "Unknown"
        preferences.updatePreferences(values)

        val config = store.load()

        assertEquals(1, config.webFilter.level)
        assertEquals(0, config.wenkuFilter.level)
        assertEquals(DiscoverSection.Web, config.activeSection)
        assertEquals(SearchEditMode.Simple, config.editMode)
    }

    @Test
    fun `legacy filter keys remain compatible with web simple defaults`() = runBlocking {
        val values = linkedMapOf<Preferences.Key<*>, Any?>()
        values[LocalPreferencesKeys.NOVELIA_SEARCH_LEVEL] = "2"
        values[LocalPreferencesKeys.NOVELIA_SEARCH_WENKU_LEVEL] = "6"
        preferences.updatePreferences(values)

        val config = store.load()

        assertEquals(NoveliaProviders.DEFAULT_SELECTED, config.webFilter.providers)
        assertEquals(2, config.webFilter.level)
        assertEquals(6, config.wenkuFilter.level)
        assertEquals(DiscoverSection.Web, config.activeSection)
        assertEquals(SearchEditMode.Simple, config.editMode)
    }
}