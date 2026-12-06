// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import io.novelia.app.constant.PreferKey
import org.junit.Assert.assertEquals
import org.junit.Test

class AppUiConfigurationMappingTest {

    @Test
    fun `theme and navigation settings are restored into the root configuration`() {
        val preferences = mutablePreferencesOf(
            stringPreferencesKey(PreferKey.navIconHomeSelected) to "home-selected",
            stringPreferencesKey(PreferKey.navIconBookshelfSelected) to "shelf-selected",
            stringPreferencesKey(PreferKey.navIconExploreSelected) to "explore-selected",
            stringPreferencesKey(PreferKey.navIconRssSelected) to "rss-selected",
            stringPreferencesKey(PreferKey.navIconMySelected) to "my-selected",
            stringPreferencesKey(PreferKey.topBarButtonStyle) to "liquid",
            booleanPreferencesKey(PreferKey.mergeTopBarActions) to true,
            booleanPreferencesKey(PreferKey.usePagerTopBar) to true,
            booleanPreferencesKey(PreferKey.bookInfoFollowCoverColor) to false,
            stringPreferencesKey(PreferKey.bookInfoNetworkCoverBackground) to "off",
            stringPreferencesKey(PreferKey.bookInfoDefaultCoverBackground) to "blur",
            booleanPreferencesKey(PreferKey.disableSplicedColumnGroupCornerRadius) to true,
            booleanPreferencesKey(PreferKey.enableContainerBackgroundImage) to true,
            intPreferencesKey(PreferKey.appColumnBackgroundOpacity) to 72,
            intPreferencesKey(PreferKey.glassCardBackgroundOpacity) to 64,
            stringPreferencesKey(PreferKey.largeContainerBackgroundImageLight) to "large-light",
            stringPreferencesKey(PreferKey.largeContainerBackgroundImageDark) to "large-dark",
            stringPreferencesKey(PreferKey.itemBackgroundImageLight) to "item-light",
            stringPreferencesKey(PreferKey.itemBackgroundImageDark) to "item-dark",
            booleanPreferencesKey(PreferKey.eyeProtectionEnabled) to true,
            intPreferencesKey(PreferKey.colorTemperature) to 60,
            booleanPreferencesKey(PreferKey.eyeProtectionAutoNight) to true,
            booleanPreferencesKey(PreferKey.eyeProtectionSchedule) to true,
            stringPreferencesKey(PreferKey.eyeProtectionStartTime) to "21:30",
            stringPreferencesKey(PreferKey.eyeProtectionEndTime) to "06:30",
            booleanPreferencesKey(PreferKey.enableCustomTagColors) to true,
            stringPreferencesKey(PreferKey.customTagColors) to "[{\"textColor\":1}]",
            floatPreferencesKey(PreferKey.baseCardCornerRadius) to 12f,
            floatPreferencesKey(PreferKey.itemDividerWidth) to 2f,
        )

        val shell = preferences.toAppShellSettings()
        val theme = preferences.toThemeSettings()

        assertEquals("home-selected", shell.navIconHomeSelected)
        assertEquals("shelf-selected", shell.navIconBookshelfSelected)
        assertEquals("explore-selected", shell.navIconExploreSelected)
        assertEquals("rss-selected", shell.navIconRssSelected)
        assertEquals("my-selected", shell.navIconMySelected)
        assertEquals(true, shell.usePagerTopBar)
        assertEquals("liquid", theme.topBarButtonStyle)
        assertEquals(true, theme.mergeTopBarActions)
        assertEquals(false, theme.bookInfoFollowCoverColor)
        assertEquals("off", theme.bookInfoNetworkCoverBackground)
        assertEquals("blur", theme.bookInfoDefaultCoverBackground)
        assertEquals(true, theme.disableSplicedColumnGroupCornerRadius)
        assertEquals(true, theme.enableContainerBackgroundImage)
        assertEquals(72, theme.appColumnBackgroundOpacity)
        assertEquals(64, theme.glassCardBackgroundOpacity)
        assertEquals("large-light", theme.largeContainerBackgroundImageLight)
        assertEquals("large-dark", theme.largeContainerBackgroundImageDark)
        assertEquals("item-light", theme.itemBackgroundImageLight)
        assertEquals("item-dark", theme.itemBackgroundImageDark)
        assertEquals(true, theme.eyeProtectionEnabled)
        assertEquals(60, theme.colorTemperature)
        assertEquals(true, theme.eyeProtectionAutoNight)
        assertEquals(true, theme.eyeProtectionSchedule)
        assertEquals("21:30", theme.eyeProtectionStartTime)
        assertEquals("06:30", theme.eyeProtectionEndTime)
        assertEquals(true, theme.enableCustomTagColors)
        assertEquals("[{\"textColor\":1}]", theme.customTagColorsJson)
        assertEquals(12f, theme.baseCardCornerRadius)
        assertEquals(2f, theme.itemDividerWidth)
    }
}
