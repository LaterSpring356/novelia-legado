package io.novelia.app.ui.widget.components.text

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test

class MarkdownTableScrollTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun wideMarkdownTableProvidesHorizontalScrolling() {
        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration()) {
                Box(modifier = Modifier.width(320.dp)) {
                    MarkdownBlock(
                        content = """
                            | 符号 | 效果 | 示例 |
                            | ---- | ---- | ---- |
                            | `\|` | 连接搜索词，表示“或”的关系 | 关键词甲 \\| 关键词乙 |
                            | `$` | 放在搜索词结尾，表示用于严格匹配标签 | 标签$ |
                        """.trimIndent(),
                    )
                }
            }
        }

        composeRule
            .onNodeWithTag("markdown-table-scroll")
            .assert(hasScrollAction())
    }
}