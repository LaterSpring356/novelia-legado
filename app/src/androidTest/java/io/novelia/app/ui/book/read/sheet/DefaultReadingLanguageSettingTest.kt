package io.novelia.app.ui.book.read.sheet

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.R
import io.novelia.app.data.novelia.NoveliaWebLanguageMode
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DefaultReadingLanguageSettingTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun languageChoicesMatchOnboardingAndDispatchSelection() {
        val selected = mutableStateOf(NoveliaWebLanguageMode.ZhJp)
        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                DefaultReadingLanguageSetting(
                    language = selected.value,
                    onLanguageChange = { selected.value = it },
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.welcome_language))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.welcome_language_zh_jp))
            .assertIsSelected()

        composeRule.onNodeWithText(context.getString(R.string.welcome_language_jp))
            .performClick()

        composeRule.runOnIdle {
            assertEquals(NoveliaWebLanguageMode.Jp, selected.value)
        }
        composeRule.onNodeWithText(context.getString(R.string.welcome_language_jp))
            .assertIsSelected()
    }
}