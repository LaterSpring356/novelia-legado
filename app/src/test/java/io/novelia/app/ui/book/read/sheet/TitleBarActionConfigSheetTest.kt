// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.read.sheet

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import coil.ImageLoader
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.book.read.ReadBookButtonConfigItem
import io.novelia.app.ui.book.read.ReadBookIntent
import io.novelia.app.ui.book.read.ReadMenuActionIds
import io.novelia.app.ui.theme.AppTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "en-rUS-w400dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class TitleBarActionConfigSheetTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication().also { it.injectAsAppCtx() }
        stopKoin()
        startKoin {
            modules(module {
                single { ImageLoader(context) }
                single<AppUiConfigurationGateway> {
                    val configuration = AppUiConfiguration()
                    object : AppUiConfigurationGateway {
                        override val currentConfiguration = configuration
                        override val configuration = MutableStateFlow(configuration)

                        override fun synchronizeSystemDarkTheme(isDarkTheme: Boolean) = Unit
                    }
                }
            })
        }
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun titleBarActionSheetKeepsOrderTogglesAndSaves() {
        var saved: List<ReadBookButtonConfigItem>? = null
        var dismissed = 0
        val items = ReadMenuActionIds.map { id ->
            ReadBookButtonConfigItem(
                id = id,
                enabled = id == "download" || id == "refresh",
            )
        }

        compose.setContent {
            AppTheme(configuration = AppUiConfiguration(), darkTheme = false) {
                TitleBarActionConfigSheet(
                    show = true,
                    items = items,
                    customIcons = emptyMap(),
                    onDismissRequest = { dismissed++ },
                    onIntent = { intent ->
                        if (intent is ReadBookIntent.SaveTitleBarActionConfig) {
                            saved = intent.items
                        }
                    },
                )
            }
        }

        compose.onNodeWithText("Offline cache").assertIsDisplayed()
        compose.onNodeWithText("Refresh").assertIsDisplayed()
        val downloadTop = compose.onNodeWithText("Offline cache")
            .getUnclippedBoundsInRoot().top
        val refreshTop = compose.onNodeWithText("Refresh")
            .getUnclippedBoundsInRoot().top
        assertTrue(downloadTop < refreshTop)

        compose.onNodeWithTag("button_icon_toggle_download").performClick()
        compose.onNodeWithText("Save").performClick()

        compose.runOnIdle {
            assertNotNull(saved)
            val items = saved!!
            assertFalse(items.first { it.id == "download" }.enabled)
            assertTrue(items.first { it.id == "refresh" }.enabled)
            assertTrue(items.map { it.id }.containsAll(ReadMenuActionIds))
            assertTrue(dismissed > 0)
        }
    }
}
