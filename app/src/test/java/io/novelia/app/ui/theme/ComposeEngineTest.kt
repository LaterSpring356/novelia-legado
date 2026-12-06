package io.novelia.app.ui.theme

import io.novelia.app.ui.config.themeConfig.isMiuixMonetSettingAvailable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposeEngineTest {

    @Test
    fun `resolves persisted engine strings case insensitively`() {
        assertEquals(ComposeEngine.Material, ThemeResolver.resolveComposeEngine("material"))
        assertEquals(ComposeEngine.Miuix, ThemeResolver.resolveComposeEngine("MIUIX"))
        assertEquals(ComposeEngine.Mochi, ThemeResolver.resolveComposeEngine("Mochi"))
        assertEquals(ComposeEngine.Oxygen, ThemeResolver.resolveComposeEngine("Oxygen"))
    }

    @Test
    fun `miuix monet setting is scoped to miuix`() {
        assertTrue(isMiuixMonetSettingAvailable(ComposeEngine.Miuix))
        assertFalse(isMiuixMonetSettingAvailable(ComposeEngine.Material))
        assertFalse(isMiuixMonetSettingAvailable(ComposeEngine.Mochi))
        assertFalse(isMiuixMonetSettingAvailable(ComposeEngine.Coui))
        assertFalse(isMiuixMonetSettingAvailable(ComposeEngine.Oxygen))
    }

    @Test
    fun `built in palette ignores stale miuix monet for other engines`() {
        assertTrue(useBuiltInPaletteFor(ComposeEngine.Oxygen, AppThemeMode.GR))
        assertTrue(useBuiltInPaletteFor(ComposeEngine.Oxygen, AppThemeMode.Dynamic))
        assertTrue(useBuiltInPaletteFor(ComposeEngine.Coui, AppThemeMode.Dynamic))
        assertFalse(useBuiltInPaletteFor(ComposeEngine.Coui, AppThemeMode.Custom))
        assertFalse(useBuiltInPaletteFor(ComposeEngine.Miuix, AppThemeMode.Dynamic))
    }

    @Test
    fun `unknown engine falls back to material`() {
        assertEquals(ComposeEngine.Material, ThemeResolver.resolveComposeEngine("unknown"))
        assertEquals(ComposeEngine.Material, ThemeResolver.resolveComposeEngine(""))
    }
}
