package io.novelia.app.ui.widget.components.tabRow

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class AppTabRowTest(private val isScrollable: Boolean) {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyTabsReserveHeightAndRecoverWhenLoaded() {
        val titles = mutableStateOf(emptyList<String>())
        setContent {
            AppTabRow(
                tabTitles = titles.value,
                selectedTabIndex = 0,
                onTabSelected = {},
                modifier = Modifier.fillMaxWidth().testTag("tabs"),
                isScrollable = isScrollable,
            )
        }

        composeRule.onNodeWithTag("tabs").assertHeightIsEqualTo(48.dp)
        composeRule.runOnIdle { titles.value = listOf("All", "Local") }
        composeRule.onNodeWithText("All").assertIsSelected()

        composeRule.runOnIdle { titles.value = emptyList() }
        composeRule.onNodeWithTag("tabs").assertHeightIsEqualTo(48.dp)
    }

    @Test
    fun shrinkingTabsClampStaleSelection() {
        val titles = mutableStateOf(listOf("All", "Web", "Local"))
        setContent {
            AppTabRow(
                tabTitles = titles.value,
                selectedTabIndex = 2,
                onTabSelected = {},
                isScrollable = isScrollable,
            )
        }

        composeRule.onNodeWithText("Local").assertIsSelected()
        composeRule.runOnIdle { titles.value = listOf("All") }
        composeRule.onNodeWithText("All").assertIsSelected()
    }

    @Test
    fun negativeSelectionUsesFirstTab() {
        setContent {
            AppTabRow(
                tabTitles = listOf("All", "Local"),
                selectedTabIndex = -1,
                onTabSelected = {},
                isScrollable = isScrollable,
            )
        }

        composeRule.onNodeWithText("All").assertIsSelected()
    }

    @Test
    fun oversizedSelectionUsesLastTabAndPreservesClickIndex() {
        val clicks = mutableListOf<Int>()
        setContent {
            AppTabRow(
                tabTitles = listOf("All", "Local"),
                selectedTabIndex = 10,
                onTabSelected = clicks::add,
                isScrollable = isScrollable,
            )
        }

        composeRule.onNodeWithText("Local").assertIsSelected()
        composeRule.onNodeWithText("All").performClick()
        composeRule.runOnIdle { assertEquals(listOf(0), clicks) }
    }

    private fun setContent(content: @Composable () -> Unit) {
        composeRule.setContent {
            AppTheme(configuration = AppUiConfiguration(), content = content)
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "scrollable={0}")
        fun parameters() = listOf(arrayOf(true), arrayOf(false))
    }
}
