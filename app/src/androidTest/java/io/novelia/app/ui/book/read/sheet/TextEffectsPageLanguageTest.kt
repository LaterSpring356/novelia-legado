// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.read.sheet

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.R
import io.novelia.app.data.novelia.NoveliaWebLanguageMode
import io.novelia.app.data.novelia.NoveliaWebReaderSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.book.read.ReadBookIntent
import io.novelia.app.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TextEffectsPageLanguageTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun languageChoiceUpdatesCurrentBookSettings() {
        var captured: ReadBookIntent? = null
        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                TextEffectsPage(
                    onOpenShadowSet = {},
                    onOpenUnderlineConfig = {},
                    onOpenHighlightRule = {},
                    onOpenFontSelect = {},
                    onOpenSecondaryFontSelect = {},
                    showReadingLanguage = true,
                    noveliaWebReaderSettings = NoveliaWebReaderSettings(
                        language = NoveliaWebLanguageMode.ZhJp,
                    ),
                    onIntent = { captured = it },
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.welcome_language_jp))
            .performClick()

        composeRule.runOnIdle {
            val intent = captured
            assertTrue(
                "language choice must update the current book, was $intent",
                intent is ReadBookIntent.UpdateNoveliaWebReaderSettings,
            )
            assertEquals(
                NoveliaWebLanguageMode.Jp,
                (intent as ReadBookIntent.UpdateNoveliaWebReaderSettings).settings.language,
            )
        }
    }

    @Test
    fun languageChoiceHiddenWhenLanguageIsFixedByBookVersion() {
        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                TextEffectsPage(
                    onOpenShadowSet = {},
                    onOpenUnderlineConfig = {},
                    onOpenHighlightRule = {},
                    onOpenFontSelect = {},
                    onOpenSecondaryFontSelect = {},
                    showReadingLanguage = false,
                    noveliaWebReaderSettings = NoveliaWebReaderSettings(
                        language = NoveliaWebLanguageMode.ZhJp,
                    ),
                    onIntent = {},
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.welcome_language))
            .assertDoesNotExist()
    }
}