// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.config

import androidx.lifecycle.SavedStateHandle
import io.novelia.app.R
import io.novelia.app.ui.main.MainRouteSettingsRead
import io.novelia.app.ui.main.MainRouteSettingsTheme
import java.util.Locale
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchViewModelTest {
    @Test
    fun `blank query returns no results`() {
        assertTrue(searchSettings(entries, " \n\t ").isEmpty())
    }

    @Test
    fun `all tokens match and title matches rank first`() {
        val titleMatch = SettingsSearchItem(
            title = "Reading font",
            groupTitle = "Theme",
            keywords = "typeface",
            route = MainRouteSettingsTheme,
        )
        val keywordMatch = SettingsSearchItem(
            title = "Reading interface",
            groupTitle = "Reading",
            keywords = "font size",
            route = MainRouteSettingsRead,
        )
        val results = searchSettings(
            entries = listOf(keywordMatch, titleMatch),
            query = "read font",
        )

        assertEquals(listOf(titleMatch, keywordMatch), results)
    }

    @Test
    fun `query survives recreation and localized index rebuilds results`() {
        val savedStateHandle = SavedStateHandle()
        val english = persistentListOf(
            SettingsSearchItem(
                title = "Font",
                groupTitle = "Theme",
                keywords = "typeface",
                route = MainRouteSettingsTheme,
            ),
        )
        val original = SettingsSearchViewModel(savedStateHandle)
        original.onIntent(SettingsSearchIntent.IndexChanged(english))
        original.onIntent(SettingsSearchIntent.QueryChanged("font"))
        assertEquals("Font", original.uiState.value.results.single().title)

        val recreated = SettingsSearchViewModel(savedStateHandle)
        recreated.onIntent(SettingsSearchIntent.IndexChanged(english))
        assertEquals("font", recreated.uiState.value.query)
        assertEquals("Font", recreated.uiState.value.results.single().title)

        val chinese = persistentListOf(
            SettingsSearchItem(
                title = "字体",
                groupTitle = "主题设置",
                keywords = "typeface",
                route = MainRouteSettingsTheme,
            ),
        )
        recreated.onIntent(SettingsSearchIntent.IndexChanged(chinese))
        assertTrue(recreated.uiState.value.results.isEmpty())
        recreated.onIntent(SettingsSearchIntent.QueryChanged("字体"))
        assertEquals("字体", recreated.uiState.value.results.single().title)
    }

    @Test
    fun `English matching is independent of system locale`() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            val entry = SettingsSearchItem(
                title = "LIGHT",
                groupTitle = "Theme",
                keywords = "",
                route = MainRouteSettingsTheme,
            )

            assertEquals(listOf(entry), searchSettings(listOf(entry), "light"))
        } finally {
            Locale.setDefault(previous)
        }
    }


    @Test
    fun `glass and engine settings are searchable`() {
        val targetTitles = setOf(
            R.string.compose_engine,
            R.string.top_bar_button_liquid_glass,
            R.string.floating_bottom_bar_liquid_glass,
        )
        val matches = SettingsSearchCatalog.entries.filter { it.titleRes in targetTitles }
        assertEquals(targetTitles, matches.map { it.titleRes }.toSet())
        assertTrue(matches.all { it.route == MainRouteSettingsTheme })
    }

    private val entries = listOf(
        SettingsSearchItem(
            title = "Font",
            groupTitle = "Theme",
            keywords = "typeface",
            route = MainRouteSettingsTheme,
        ),
        SettingsSearchItem(
            title = "Screen direction",
            groupTitle = "Reading",
            keywords = "orientation",
            route = MainRouteSettingsRead,
        ),
    )
}
