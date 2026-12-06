// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import io.novelia.app.constant.PreferKey
import org.junit.Assert.assertEquals
import org.junit.Test

class AppUiConfigurationHyperOsMappingTest {

    @Test
    fun `hyper os and top bar preferences are restored`() {
        val preferences = mutablePreferencesOf(
            stringPreferencesKey(PreferKey.customContrast) to "High",
            stringPreferencesKey(PreferKey.topBarButtonStyle) to "liquid",
            booleanPreferencesKey(PreferKey.mergeTopBarActions) to true,
            booleanPreferencesKey(PreferKey.useHyperOs4Components) to true,
            booleanPreferencesKey(PreferKey.mochiTopBarLiquidGlass) to false,
            booleanPreferencesKey(PreferKey.mochiScrollEdgeBlurEnabled) to false,
        )

        val theme = preferences.toThemeSettings()

        assertEquals("High", theme.customContrast)
        assertEquals("liquid", theme.topBarButtonStyle)
        assertEquals(true, theme.mergeTopBarActions)
        assertEquals(true, theme.useHyperOs4Components)
        assertEquals(false, theme.mochiTopBarLiquidGlass)
        assertEquals(false, theme.mochiScrollEdgeBlurEnabled)
    }
}
