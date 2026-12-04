// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.widget.components.tabRow

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.domain.model.settings.ThemeSettings
import io.novelia.app.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class AppTabRowEngineMatrixTest(
    private val engineName: String,
    private val composeEngine: String,
    private val hyperOs4: Boolean,
) {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun tabsRenderAndSelectWithEngineContainer() {
        val titles = listOf(
            "全部", "科幻", "奇幻", "本地", "历史", "悬疑",
            "文学", "书单 08", "书单 09", "书单 10", "书单 11", "书单 12",
        )
        val selected = mutableIntStateOf(0)
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = composeEngine),
                    theme = ThemeSettings(useHyperOs4Components = hyperOs4),
                ),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Color.White)
                        .padding(12.dp)
                ) {
                    AppTabRow(
                        tabTitles = titles,
                        selectedTabIndex = selected.intValue,
                        onTabSelected = { selected.intValue = it },
                        horizontalPadding = 12.dp,
                    )
                }
            }
        }

        compose.onNodeWithText("历史").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("历史").assertIsSelected()
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun parameters() = listOf(
            arrayOf<Any>("material", "material", false),
            arrayOf<Any>("mochi", "mochi", false),
            arrayOf<Any>("coui", "coui", false),
            arrayOf<Any>("miuix", "miuix", false),
            arrayOf<Any>("miuix-hyperos4", "miuix", true),
        )
    }
}
