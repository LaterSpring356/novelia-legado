package io.novelia.app.ui.welcome

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.R
import io.novelia.app.data.novelia.NoveliaWebLanguageMode
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class WelcomeScreenTest(private val engine: String, private val fontScale: Float) {
    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun readingPreferencesAreVisibleAndDispatchChanges() {
        val intents = mutableListOf<WelcomeIntent>()
        content(WelcomeUiState(loading = false, step = 1), intents::add)
        composeRule.onNodeWithText(context.getString(R.string.welcome_language_jp)).performClick()
        assertEquals(WelcomeIntent.SetLanguage(NoveliaWebLanguageMode.Jp), intents.last())
        composeRule.onNodeWithText(context.getString(R.string.welcome_preview)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.welcome_next)).assertIsDisplayed().performClick()
        assertEquals(WelcomeIntent.Next, intents.last())
        capture("reading")
    }

    @Test
    fun tutorialPracticeRespondsAndFinishStaysAccessible() {
        val state = mutableStateOf(WelcomeUiState(loading = false, step = 2))
        val intents = mutableListOf<WelcomeIntent>()
        composeRule.setContent {
            AppTheme(configuration = configuration()) {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                ) {
                    WelcomeScreen(state.value) { intent ->
                        intents += intent
                        when (intent) {
                            is WelcomeIntent.PracticeTurnPage -> state.value = state.value.copy(practicePage = 2)
                            WelcomeIntent.PracticeToggleMenu -> state.value = state.value.copy(practiceMenuVisible = true)
                            else -> Unit
                        }
                    }
                }
            }
        }
        composeRule.onNodeWithText(context.getString(R.string.welcome_practice_next)).performScrollTo().performClick()
        composeRule.onNodeWithText(context.getString(R.string.welcome_practice_page, 2)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.welcome_practice_menu)).performClick()
        composeRule.onNodeWithText(context.getString(R.string.welcome_practice_menu_open)).performScrollTo().assertIsDisplayed()
        capture("tutorial")
        composeRule.onNodeWithText(context.getString(R.string.welcome_display_summary)).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.welcome_finish)).assertIsDisplayed().performClick()
        assertEquals(WelcomeIntent.Next, intents.last())
    }

    private fun content(state: WelcomeUiState, onIntent: (WelcomeIntent) -> Unit) {
        composeRule.setContent {
            AppTheme(configuration = configuration()) {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                ) {
                    WelcomeScreen(state, onIntent)
                }
            }
        }
    }

    private fun configuration() = AppUiConfiguration(appShell = AppShellSettings(composeEngine = engine))

    private fun capture(name: String) {
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        File(context.externalCacheDir, "welcome-$name-$engine-$fontScale.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "engine={0},fontScale={1}")
        fun configurations() = listOf(arrayOf<Any>("material", 1f), arrayOf<Any>("material", 1.6f), arrayOf<Any>("miuix", 1f))
    }
}
