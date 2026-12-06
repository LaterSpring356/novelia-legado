package io.novelia.app.ui.widget.components.text

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MarkdownLinkClickTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tappingInlineLinkInvokesLinkHandler() {
        val openedUrl = AtomicReference<String?>()
        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                SelectionContainer {
                    MarkdownBlock(
                        content = "[打开示例网站](https://example.com/path)",
                        onClickLink = openedUrl::set,
                    )
                }
            }
        }

        composeRule
            .onNodeWithText("打开示例网站")
            .performTouchInput { click() }

        composeRule.waitUntil(timeoutMillis = 2_000) {
            openedUrl.get() != null
        }
        assertEquals("https://example.com/path", openedUrl.get())
    }
}
