package io.novelia.app.ui.main.novelia.forum

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.R
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.domain.novelia.ForumComment
import io.novelia.app.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test

class ForumCommentReplyPreviewTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun fourRepliesShowFirstThreeThenExpand() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val replies = (1..4).map { index ->
            ForumComment(
                id = "reply-$index",
                authorName = "reply-$index",
                content = "回复内容 $index",
                rootId = "root",
            )
        }
        val root = ForumComment(
            id = "root",
            authorName = "root-author",
            content = "顶层评论",
            replyCount = replies.size,
            replies = replies,
        )

        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                ForumCommentThread(
                    comment = root,
                    blacklist = emptySet(),
                    canReply = false,
                    onReply = { _, _ -> },
                    onBlock = null,
                    onUnblock = null,
                )
            }
        }

        composeRule.onNodeWithText("回复内容 1").assertExists()
        composeRule.onNodeWithText("回复内容 2").assertExists()
        composeRule.onNodeWithText("回复内容 3").assertExists()
        composeRule.onNodeWithText("回复内容 4").assertDoesNotExist()

        composeRule
            .onNodeWithText(context.getString(R.string.forum_expand_replies, replies.size))
            .performClick()

        composeRule.onNodeWithText("回复内容 4").assertExists()
    }
}
