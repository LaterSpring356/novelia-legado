// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.theme

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class CouiComposeEngineTest {

    @Test
    @Config(sdk = [32], application = Application::class)
    fun `native blur is unavailable below android 13`() {
        assertFalse(ThemeResolver.isBlurSupported())
        assertFalse(ThemeResolver.isCouiSupported())
    }

    @Test
    @Config(sdk = [33], application = Application::class)
    fun `blur exists before coui becomes available`() {
        assertTrue(ThemeResolver.isBlurSupported())
        assertFalse(ThemeResolver.isCouiSupported())
    }

    @Test
    @Config(sdk = [34], application = Application::class)
    fun `coui requires both blur and android 14`() {
        assertTrue(ThemeResolver.isBlurSupported())
        assertTrue(ThemeResolver.isCouiSupported())
    }

    @Test
    @Config(sdk = [33], application = Application::class)
    fun `coui falls back to material below android 14`() {
        assertEquals(ComposeEngine.Material, ThemeResolver.resolveComposeEngine("coui"))
    }

    @Test
    @Config(sdk = [34], application = Application::class)
    fun `coui resolves from android 14`() {
        assertEquals(ComposeEngine.Coui, ThemeResolver.resolveComposeEngine("coui"))
    }
}
