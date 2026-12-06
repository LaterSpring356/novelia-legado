package io.novelia.app.ui.main.novelia.forum

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.R
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.domain.novelia.ForumArticle
import io.novelia.app.ui.config.forumConfig.ForumLayoutSettingsSheet
import io.novelia.app.ui.theme.AppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ForumTabletLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun longerTitleProducesTallerCardWithoutFixedHeight() {
        val short = article(id = "short", title = "短标题")
        val long = article(
            id = "long",
            title = "这是一个用于验证平板论坛卡片自然高度的长标题，标题会在可用宽度内换行，但不会被固定高度裁切。",
        )

        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                Column(modifier = Modifier.width(320.dp).padding(16.dp)) {
                    ForumTabletArticleCard(
                        article = short,
                        titleMaxLines = 4,
                        onClick = {},
                        modifier = Modifier.testTag("short-card"),
                    )
                    ForumTabletArticleCard(
                        article = long,
                        titleMaxLines = 4,
                        onClick = {},
                        modifier = Modifier.testTag("long-card"),
                    )
                }
            }
        }

        val shortHeight = composeRule.onNodeWithTag("short-card")
            .fetchSemanticsNode()
            .size
            .height
        val longHeight = composeRule.onNodeWithTag("long-card")
            .fetchSemanticsNode()
            .size
            .height
        assertTrue("long card height $longHeight should exceed $shortHeight", longHeight > shortHeight)
    }

    @Test
    fun forumLayoutSettingsSheetIsAvailable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                ForumLayoutSettingsSheet(show = true, onDismissRequest = {})
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.forum_layout_settings))
            .fetchSemanticsNode()
        composeRule.onNodeWithText(context.getString(R.string.forum_tablet_layout_enabled))
            .fetchSemanticsNode()
    }

    private fun article(id: String, title: String): ForumArticle =
        ForumArticle(
            id = id,
            title = title,
            authorName = "tester",
            activeAt = 1_700_000_000_000L,
        )
}