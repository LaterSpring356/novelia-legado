// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository

import android.app.Application
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import io.novelia.app.constant.PreferKey
import kotlinx.coroutines.flow.first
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
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ReadSettingsMappingTest {

    private lateinit var context: Application

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication().also { it.injectAsAppCtx() }
    }

    @After
    fun tearDown() = runBlocking {
        clearReadButtonKeys()
    }

    @Test
    fun `空快照四类阅读菜单配置默认为空串`() {
        val repository = createRepository()
        val preferences = with(repository) {
            mutablePreferencesOf().toReadPreferences()
        }

        assertEquals("", preferences.titleBarButtons)
        assertEquals("", preferences.bottomBarButtons)
        assertEquals("", preferences.titleBarActions)
        assertEquals("", preferences.moreActionsConfig)
    }

    @Test
    fun `应用辞典设置映射到 ReadPreferences`() {
        val repository = createRepository()
        val datastorePreferences = mutablePreferencesOf(
            booleanPreferencesKey(PreferKey.externalDictDirectLaunch) to true,
            stringPreferencesKey(PreferKey.externalDictApp) to "com.example.dict/com.example.Main",
        )
        val preferences = with(repository) {
            datastorePreferences.toReadPreferences()
        }

        assertEquals(true, preferences.externalDictDirectLaunch)
        assertEquals(
            "com.example.dict/com.example.Main",
            preferences.externalDictApp,
        )
    }

    @Test
    fun `四类阅读菜单配置逐字段映射到 ReadPreferences`() {
        val repository = createRepository()
        val datastorePreferences = mutablePreferencesOf(
            stringPreferencesKey(PreferKey.titleBarButtons) to "search,true;catalog,false",
            stringPreferencesKey(PreferKey.bottomBarButtons) to "read_aloud,true",
            stringPreferencesKey(PreferKey.titleBarActions) to "download,true;refresh,false",
            stringPreferencesKey(PreferKey.moreActionsConfig) to "refresh,false;download,true",
        )

        val preferences = with(repository) {
            datastorePreferences.toReadPreferences()
        }

        assertEquals("search,true;catalog,false", preferences.titleBarButtons)
        assertEquals("read_aloud,true", preferences.bottomBarButtons)
        assertEquals("download,true;refresh,false", preferences.titleBarActions)
        assertEquals("refresh,false;download,true", preferences.moreActionsConfig)
    }

    @Test
    fun `四类阅读菜单配置 setter 写入 DataStore 并可由 preferences 读回`() = runBlocking {
        withTimeout(15_000) {
            clearReadButtonKeys()
            val repository = createRepository()

            repository.setTitleBarButtons("search,true;catalog,false")
            repository.setBottomBarButtons("read_aloud,true")
            repository.setTitleBarActions("download,true;refresh,false")
            repository.setMoreActionsConfig("refresh,false;download,true")

            val preferences = repository.preferences.first()
            assertEquals("search,true;catalog,false", preferences.titleBarButtons)
            assertEquals("read_aloud,true", preferences.bottomBarButtons)
            assertEquals("download,true;refresh,false", preferences.titleBarActions)
            assertEquals("refresh,false;download,true", preferences.moreActionsConfig)
        }
    }

    private fun createRepository(): ReadSettingsRepository =
        ReadSettingsRepository(context, SettingsRepository(context))

    private suspend fun clearReadButtonKeys() {
        context.dataStore.edit { preferences ->
            preferences.remove(stringPreferencesKey(PreferKey.titleBarButtons))
            preferences.remove(stringPreferencesKey(PreferKey.bottomBarButtons))
            preferences.remove(stringPreferencesKey(PreferKey.titleBarActions))
            preferences.remove(stringPreferencesKey(PreferKey.moreActionsConfig))
        }
    }
}
