package io.novelia.app.ui.widget.components

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import coil.ImageLoader
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.book.read.ReadAloudCapsule
import io.novelia.app.ui.book.read.ReadBookButtonConfigItem
import io.novelia.app.ui.book.read.ReadBookIntent
import io.novelia.app.ui.book.read.ReadBookMenuBar
import io.novelia.app.ui.book.read.ReadBookMenuState
import io.novelia.app.ui.book.read.ReadBookUiState
import io.novelia.app.ui.book.read.ReadMenuConfig
import io.novelia.app.ui.book.read.sheet.readMenuButtonInfos
import io.novelia.app.ui.book.readaloud.ReadAloudBarCapsule
import io.novelia.app.ui.theme.AppTheme
import io.novelia.app.ui.widget.components.button.series.MediumAnimatedButton
import io.novelia.app.ui.widget.components.button.series.SmallAnimatedButton
import io.novelia.app.ui.widget.components.icon.AppIcons
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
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
class AccessibilitySemanticsTest {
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
    fun animatedButtonsKeepOneStableNameWhileTheirVisualTextComesAndGoes() {
        var clicks = 0
        show {
            Column {
                SmallAnimatedButton(
                    checked = false,
                    onCheckedChange = { clicks++ },
                    icon = AppIcons.Search,
                    text = "Visual label",
                    contentDescription = "Search books",
                    modifier = Modifier.testTag("small"),
                )
                MediumAnimatedButton(
                    checked = false,
                    onCheckedChange = { clicks++ },
                    icon = AppIcons.Search,
                    text = "Search sources",
                    modifier = Modifier.testTag("medium"),
                )
            }
        }

        fun assertNames() {
            compose.onNodeWithTag("small")
                .assertContentDescriptionEquals("Search books")
                .assertHasClickAction()
            compose.onNodeWithTag("medium")
                .assertContentDescriptionEquals("Search sources")
                .assertHasClickAction()
        }

        assertNames()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("small").performClick()
        compose.onNodeWithTag("medium").performClick()
        compose.mainClock.advanceTimeBy(300)
        assertNames()
        compose.mainClock.advanceTimeBy(1_500)
        assertNames()
        compose.runOnIdle { assertEquals(2, clicks) }
    }

    @Test
    fun floatingReadAloudCapsuleNamesTheBookAndAllControls() {
        var bookName by mutableStateOf("Book")
        var opens = 0
        var pauses = 0
        var stops = 0
        show {
            ReadAloudCapsule(
                bookName = bookName,
                author = null,
                coverPath = null,
                sourceOrigin = null,
                isPaused = true,
                offsetXDp = 0f,
                offsetYDp = 0f,
                progress = 0.5f,
                autoCollapse = false,
                onPositionChanged = { _, _ -> },
                onTogglePause = { pauses++ },
                onStop = { stops++ },
                onOpenPlayer = { opens++ },
                onWindowPositionChanged = { _, _, _ -> },
            )
        }

        compose.onNodeWithContentDescription("Open player for Book")
            .assertIsDisplayed()
            .assertHasClickAction()
            .performClick()
        compose.onNodeWithContentDescription("Resume read aloud")
            .assertHasClickAction()
            .performClick()
        compose.onNodeWithContentDescription("Stop read aloud")
            .assertHasClickAction()
            .performClick()
        compose.runOnIdle {
            assertEquals(1, opens)
            assertEquals(1, pauses)
            assertEquals(1, stops)
            bookName = "Next book"
        }
        compose.onNodeWithContentDescription("Open player for Next book")
            .assertHasClickAction()
        compose.onNodeWithContentDescription("Open player for Book")
            .assertDoesNotExist()
    }

    @Test
    fun homeReadAloudCapsuleExposesClickAndLongClickWithAStableName() {
        show {
            ReadAloudBarCapsule(
                bookName = "Book",
                author = null,
                coverPath = null,
                sourceOrigin = null,
                progress = 0.5f,
                onOpenPlayer = {},
                modifier = Modifier.testTag("read-aloud-bar"),
            )
        }

        compose.onNodeWithContentDescription("Open player for Book")
            .assertHasClickAction()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.OnLongClick))
    }

    @Test
    fun readingMenuDismissLayerHasAUsefulNameAndInvokesDismiss() {
        var lastIntent: ReadBookIntent? = null
        show {
            ReadBookMenuBar(
                state = ReadBookUiState(
                    menuState = ReadBookMenuState(visible = true),
                ),
                onIntent = { lastIntent = it },
            )
        }

        compose.onNodeWithContentDescription("Close reading menu")
            .assertHasClickAction()
            .performClick()
        compose.runOnIdle { assertEquals(ReadBookIntent.HideMenu, lastIntent) }
    }

    @Test
    fun activeReaderMenuButtonExposesItsSelectedState() {
        val context = RuntimeEnvironment.getApplication()
        val translateLabel = readMenuButtonInfos(context)
            .single { it.id == "translate" }
            .label
        show {
            ReadBookMenuBar(
                state = ReadBookUiState(
                    translationMode = true,
                    menuState = ReadBookMenuState(visible = true),
                    menuConfig = ReadMenuConfig(
                        bottomBarButtons = persistentListOf(
                            ReadBookButtonConfigItem("translate", enabled = true),
                        ),
                    ),
                ),
                onIntent = {},
            )
        }

        compose.onNodeWithContentDescription(translateLabel)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
            .assertHasClickAction()
    }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                content()
            }
        }
    }
}
