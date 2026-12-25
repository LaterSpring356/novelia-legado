// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.read.sheet

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import coil.ImageLoader
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.book.read.MoreActionIds
import io.novelia.app.ui.book.read.ReadBookButtonConfigItem
import io.novelia.app.ui.book.read.ReadBookIntent
import io.novelia.app.ui.book.read.ReadBookUiState
import io.novelia.app.ui.book.read.ReadMenuConfig
import io.novelia.app.ui.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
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
class ReaderMoreActionsSheetTest {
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
    fun moreActionsSheetUsesConfiguredOrderTogglesAndSaves() {
        var saved: List<ReadBookButtonConfigItem>? = null
        val state = ReadBookUiState(
            isLocalBook = false,
            menuConfig = ReadMenuConfig(
                moreActionItems = persistentListOf(
                    ReadBookButtonConfigItem("download", enabled = true),
                    ReadBookButtonConfigItem("refresh", enabled = true),
                ),
            ),
        )

        compose.setContent {
            AppTheme(configuration = AppUiConfiguration(), darkTheme = false) {
                ReaderMoreActionsSheet(
                    show = true,
                    state = state,
                    onIntent = { intent ->
                        if (intent is ReadBookIntent.SaveMoreActionsConfig) {
                            saved = intent.items
                        }
                    },
                    onDismissRequest = {},
                )
            }
        }

        compose.onNodeWithText("Offline cache").assertIsDisplayed()
        compose.onNodeWithText("Refresh all chapters").assertIsDisplayed()
        val downloadLeft = compose.onNodeWithText("Offline cache")
            .getUnclippedBoundsInRoot().left
        val refreshLeft = compose.onNodeWithText("Refresh all chapters")
            .getUnclippedBoundsInRoot().left
        assertTrue(downloadLeft < refreshLeft)

        openMoreActionsEditor()
        compose.onNodeWithTag("more_actions_toggle_refresh").performClick()
        compose.onNodeWithText("Save").performClick()

        compose.runOnIdle {
            assertNotNull(saved)
            val items = saved!!
            assertEquals("download", items[0].id)
            assertEquals("refresh", items[1].id)
            assertTrue(items[0].enabled)
            assertFalse(items[1].enabled)
            assertEquals(MoreActionIds.toSet(), items.map { it.id }.toSet())
        }
    }

    @Test
    fun emptyMoreActionsConfigShowsApplicableDefaults() {
        val state = ReadBookUiState(
            isLocalBook = false,
            menuConfig = ReadMenuConfig(moreActionItems = persistentListOf()),
        )

        compose.setContent {
            AppTheme(configuration = AppUiConfiguration(), darkTheme = false) {
                ReaderMoreActionsSheet(
                    show = true,
                    state = state,
                    onIntent = {},
                    onDismissRequest = {},
                )
            }
        }

        compose.onNodeWithText("Offline cache").assertIsDisplayed()
        compose.onNodeWithText("Refresh all chapters").assertIsDisplayed()
    }

    private fun openMoreActionsEditor() {
        val pager = compose.onNodeWithTag("more_actions_pager")
        repeat(4) {
            if (compose.onAllNodesWithText("Configure More Actions").fetchSemanticsNodes().isNotEmpty()) {
                compose.onNodeWithText("Configure More Actions").performClick()
                compose.waitForIdle()
                return
            }
            pager.performTouchInput { swipeLeft() }
            compose.waitForIdle()
        }
        error("更多操作配置入口不可达")
    }
}
