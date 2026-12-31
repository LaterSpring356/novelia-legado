// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import io.novelia.app.constant.PreferKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AppUiConfigurationRepositoryTest {

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `后台换色立即生效且待处理的偏好更新不会覆盖系统模式`() = runTest {
        val preferences = MutableStateFlow<Preferences>(mutablePreferencesOf())
        val repository = AppUiConfigurationRepository(preferences, backgroundScope)
        runCurrent()

        preferences.value = mutablePreferencesOf(intPreferencesKey(PreferKey.cPrimary) to 0x123456)
        repository.synchronizeSystemDarkTheme(true)
        assertEquals(true, repository.currentConfiguration.isDarkTheme)
        assertEquals(true, repository.configuration.value.isDarkTheme)
        runCurrent()
        assertEquals(0x123456, repository.currentConfiguration.theme.customPrimary)
        assertEquals(true, repository.currentConfiguration.isDarkTheme)

        repository.synchronizeSystemDarkTheme(false)
        assertEquals(false, repository.currentConfiguration.isDarkTheme)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `固定亮暗不随系统变动切回跟随后使用最新模式`() = runTest {
        val key = stringPreferencesKey(PreferKey.themeMode)
        val preferences = MutableStateFlow<Preferences>(mutablePreferencesOf(key to "1"))
        val repository = AppUiConfigurationRepository(preferences, backgroundScope)
        repository.synchronizeSystemDarkTheme(true)
        runCurrent()
        assertEquals(false, repository.currentConfiguration.isDarkTheme)

        preferences.value = mutablePreferencesOf(key to "0")
        runCurrent()
        assertEquals(true, repository.currentConfiguration.isDarkTheme)
        preferences.value = mutablePreferencesOf(key to "2")
        runCurrent()
        repository.synchronizeSystemDarkTheme(false)
        assertEquals(true, repository.currentConfiguration.isDarkTheme)
        preferences.value = mutablePreferencesOf(key to "0")
        runCurrent()
        assertEquals(false, repository.currentConfiguration.isDarkTheme)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `导航图标日夜字段完整映射到应用外壳配置`() = runTest {
        val keys = listOf(
            PreferKey.navIconHome,
            PreferKey.navIconBookshelf,
            PreferKey.navIconExplore,
            PreferKey.navIconRank,
            PreferKey.navIconForum,
            PreferKey.navIconRss,
            PreferKey.navIconMy,
            PreferKey.navIconHomeSelected,
            PreferKey.navIconBookshelfSelected,
            PreferKey.navIconExploreSelected,
            PreferKey.navIconRssSelected,
            PreferKey.navIconMySelected,
            PreferKey.navIconHomeNight,
            PreferKey.navIconBookshelfNight,
            PreferKey.navIconExploreNight,
            PreferKey.navIconRankNight,
            PreferKey.navIconForumNight,
            PreferKey.navIconRssNight,
            PreferKey.navIconMyNight,
            PreferKey.navIconHomeNightSelected,
            PreferKey.navIconBookshelfNightSelected,
            PreferKey.navIconExploreNightSelected,
            PreferKey.navIconRssNightSelected,
            PreferKey.navIconMyNightSelected,
        )
        val preferences = mutablePreferencesOf(
            *keys.map { key ->
                stringPreferencesKey(key) to "path-$key"
            }.toTypedArray(),
        )
        val repository = AppUiConfigurationRepository(
            MutableStateFlow<Preferences>(preferences),
            backgroundScope,
        )
        runCurrent()

        val shell = repository.currentConfiguration.appShell
        assertEquals("path-${PreferKey.navIconHome}", shell.navIconHome)
        assertEquals("path-${PreferKey.navIconBookshelf}", shell.navIconBookshelf)
        assertEquals("path-${PreferKey.navIconExplore}", shell.navIconExplore)
        assertEquals("path-${PreferKey.navIconRank}", shell.navIconRank)
        assertEquals("path-${PreferKey.navIconForum}", shell.navIconForum)
        assertEquals("path-${PreferKey.navIconRss}", shell.navIconRss)
        assertEquals("path-${PreferKey.navIconMy}", shell.navIconMy)
        assertEquals("path-${PreferKey.navIconHomeSelected}", shell.navIconHomeSelected)
        assertEquals("path-${PreferKey.navIconBookshelfSelected}", shell.navIconBookshelfSelected)
        assertEquals("path-${PreferKey.navIconExploreSelected}", shell.navIconExploreSelected)
        assertEquals("path-${PreferKey.navIconRssSelected}", shell.navIconRssSelected)
        assertEquals("path-${PreferKey.navIconMySelected}", shell.navIconMySelected)
        assertEquals("path-${PreferKey.navIconHomeNight}", shell.navIconHomeNight)
        assertEquals("path-${PreferKey.navIconBookshelfNight}", shell.navIconBookshelfNight)
        assertEquals("path-${PreferKey.navIconExploreNight}", shell.navIconExploreNight)
        assertEquals("path-${PreferKey.navIconRankNight}", shell.navIconRankNight)
        assertEquals("path-${PreferKey.navIconForumNight}", shell.navIconForumNight)
        assertEquals("path-${PreferKey.navIconRssNight}", shell.navIconRssNight)
        assertEquals("path-${PreferKey.navIconMyNight}", shell.navIconMyNight)
        assertEquals("path-${PreferKey.navIconHomeNightSelected}", shell.navIconHomeNightSelected)
        assertEquals(
            "path-${PreferKey.navIconBookshelfNightSelected}",
            shell.navIconBookshelfNightSelected,
        )
        assertEquals(
            "path-${PreferKey.navIconExploreNightSelected}",
            shell.navIconExploreNightSelected,
        )
        assertEquals("path-${PreferKey.navIconRssNightSelected}", shell.navIconRssNightSelected)
        assertEquals("path-${PreferKey.navIconMyNightSelected}", shell.navIconMyNightSelected)
    }
}
