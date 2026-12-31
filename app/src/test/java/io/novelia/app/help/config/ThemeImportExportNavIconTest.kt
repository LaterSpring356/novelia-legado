// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.config

import android.app.Application
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ThemeImportExportNavIconTest {

    private lateinit var application: Application

    @Before
    fun setUp() {
        application = RuntimeEnvironment.getApplication()
        application.injectAsAppCtx()
        clearNavIcons()
    }

    @After
    fun tearDown() {
        clearNavIcons()
    }

    @Test
    fun `夜间导航图标随主题导出并恢复为应用私有资源`() {
        val source = File(application.cacheDir, "nav-icon-night-source.png").apply {
            writeText("night-home-icon")
        }
        ThemeConfig.navIconHomeNight = source.absolutePath
        ThemeConfig.navIconHomeNightSelected = source.absolutePath

        val exported = ThemeImportExport.exportFromCurrent()
        assertEquals(source.absolutePath, exported.navIconHomeNight)
        assertEquals(source.absolutePath, exported.navIconHomeNightSelected)
        assertTrue(exported.assets.orEmpty().containsKey("navIconHomeNight"))
        assertTrue(exported.assets.orEmpty().containsKey("navIconHomeNightSelected"))

        ThemeConfig.navIconHomeNight = ""
        ThemeConfig.navIconHomeNightSelected = ""
        ThemeImportExport.applyToThemeConfig(exported)

        val restored = File(ThemeConfig.navIconHomeNight)
        val restoredSelected = File(ThemeConfig.navIconHomeNightSelected)
        assertTrue(restored.isFile)
        assertTrue(restoredSelected.isFile)
        assertEquals("night-home-icon", restored.readText())
        assertEquals("night-home-icon", restoredSelected.readText())
        assertTrue(restored.canonicalPath.contains("nav_icons"))
    }

    private fun clearNavIcons() {
        ThemeConfig.navIconHome = ""
        ThemeConfig.navIconBookshelf = ""
        ThemeConfig.navIconExplore = ""
        ThemeConfig.navIconRank = ""
        ThemeConfig.navIconForum = ""
        ThemeConfig.navIconRss = ""
        ThemeConfig.navIconMy = ""
        ThemeConfig.navIconHomeSelected = ""
        ThemeConfig.navIconBookshelfSelected = ""
        ThemeConfig.navIconExploreSelected = ""
        ThemeConfig.navIconRssSelected = ""
        ThemeConfig.navIconMySelected = ""
        ThemeConfig.navIconHomeNight = ""
        ThemeConfig.navIconBookshelfNight = ""
        ThemeConfig.navIconExploreNight = ""
        ThemeConfig.navIconRankNight = ""
        ThemeConfig.navIconForumNight = ""
        ThemeConfig.navIconRssNight = ""
        ThemeConfig.navIconMyNight = ""
        ThemeConfig.navIconHomeNightSelected = ""
        ThemeConfig.navIconBookshelfNightSelected = ""
        ThemeConfig.navIconExploreNightSelected = ""
        ThemeConfig.navIconRssNightSelected = ""
        ThemeConfig.navIconMyNightSelected = ""
    }
}
