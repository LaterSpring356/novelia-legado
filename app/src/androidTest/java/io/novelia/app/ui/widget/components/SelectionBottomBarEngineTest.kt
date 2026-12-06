// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.widget.components

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
import io.novelia.app.ui.widget.components.coui.LocalCouiPageBackdrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class SelectionBottomBarEngineTest {

    @get:Rule
    val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test
    fun couiUsesNativeToolbarOrMaterialFallback() {
        val contentBackdropSeen = mutableStateOf(false)
        val overlayBackdropSeen = mutableStateOf(false)
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = "coui"),
                ),
            ) {
                AppScaffold(
                    overlay = {
                        overlayBackdropSeen.value = LocalCouiPageBackdrop.current != null
                        SelectionBottomBar(
                            modifier = Modifier.testTag("selection_bar"),
                            onSelectAll = {},
                            onSelectInvert = {},
                            primaryAction = ActionItem(
                                text = "Delete",
                                icon = Icons.Default.Delete,
                                onClick = {},
                            ),
                            secondaryActions = listOf(
                                ActionItem(
                                    text = "Remove",
                                    icon = Icons.Default.Delete,
                                    onClick = {},
                                ),
                            ),
                        )
                    },
                ) {
                    contentBackdropSeen.value = LocalCouiPageBackdrop.current != null
                }
            }
        }

        compose.runOnIdle {
            assertFalse(contentBackdropSeen.value)
            assertEquals(
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                overlayBackdropSeen.value,
            )
        }
        val expectedHeight = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) 48.dp else 64.dp
        compose.onNodeWithTag("selection_bar").assertHeightIsEqualTo(expectedHeight)
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.more_menu)).performClick()
        compose.onNodeWithText("Remove").assertExists()
    }
}