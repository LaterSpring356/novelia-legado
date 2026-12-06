package io.novelia.app.ui.main.novelia.forum

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoveliaForumEntryTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun forumOpensWithProductionKoinBindings() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val firstCategory = context.getString(ForumCategory.Novel.labelRes)

        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                NoveliaForumListScreen()
            }
        }

        composeRule.onNodeWithText(firstCategory).assertIsSelected()
    }
}
