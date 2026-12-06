// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.read

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.novelia.app.constant.ReadMenuBlurMode
import io.novelia.app.R
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import splitties.init.injectAsAppCtx

@RunWith(AndroidJUnit4::class)
class ReadBookMenuBarEngineTest {

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setUp() {
        ApplicationProvider.getApplicationContext<android.app.Application>()
            .injectAsAppCtx()
    }

    @Test
    fun readerMenuRendersForEveryComposeEngine() {
        var engine by mutableStateOf("material")
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = engine),
                ),
            ) {
                ReadBookMenuBar(
                    state = ReadBookUiState(
                        bookName = "Engine matrix book",
                        chapterName = "Chapter 1",
                        chapterSize = 12,
                        menuState = ReadBookMenuState(visible = true),
                        menuConfig = ReadMenuConfig(
                            showTitleBarIcons = true,
                            showMenuIcon = true,
                            readMenuFloatingBottomBar = true,
                            readMenuTopBarBlurMode = ReadMenuBlurMode.LiquidGlass,
                            readMenuBottomBarBlurMode = ReadMenuBlurMode.LiquidGlass,
                            readMenuTopBarLiquidGlassButtons = true,
                            readMenuBottomBarLiquidGlassButtons = true,
                            readMenuFloatingIconLiquidGlass = true,
                            readMenuTopBarTitleCapsule = true,
                        ),
                    ),
                    onIntent = {},
                )
            }
        }

        val closeLabel = ApplicationProvider.getApplicationContext<Context>()
            .getString(R.string.a11y_close_read_menu)
        listOf("material", "mochi", "miuix", "coui").forEach { nextEngine ->
            engine = nextEngine
            compose.waitForIdle()
            compose.onNodeWithContentDescription(closeLabel)
                .assertExists("reader menu missing for engine=$nextEngine")
        }
    }
}
