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
}
