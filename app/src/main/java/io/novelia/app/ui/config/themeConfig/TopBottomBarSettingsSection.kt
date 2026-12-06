// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.config.themeConfig

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.widget.components.settingItem.ClickableSettingItem
import io.novelia.app.ui.widget.components.settingItem.DropdownListSettingItem
import io.novelia.app.ui.widget.components.settingItem.SliderSettingItem
import io.novelia.app.ui.widget.components.settingItem.SwitchSettingItem

/** 外观页内联的顶栏、底栏与主界面几何设置。 */
@Composable
fun TopBottomBarSettingsSection(
    onShowStatusChanged: (Boolean) -> Unit,
    onOpenForumLayout: () -> Unit,
) {
    val isOxygenEngine =
        ThemeResolver.resolveComposeEngine(ThemeConfig.composeEngine) == ComposeEngine.Oxygen
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SwitchSettingItem(
            title = stringResource(R.string.show_status),
            checked = ThemeConfig.showStatusBar,
            onCheckedChange = onShowStatusChanged,
        )
        SwitchSettingItem(
            title = stringResource(R.string.show_swipe_animation),
            checked = ThemeConfig.swipeAnimation,
            onCheckedChange = { ThemeConfig.swipeAnimation = it },
        )
        if (isOxygenEngine) {
            SwitchSettingItem(
                title = stringResource(R.string.use_pager_top_bar),
                description = stringResource(R.string.use_pager_top_bar_summary),
                checked = ThemeConfig.usePagerTopBar,
                onCheckedChange = { ThemeConfig.usePagerTopBar = it },
            )
        }
        val pagerTopBarActive = isOxygenEngine && ThemeConfig.usePagerTopBar
        if (!pagerTopBarActive) {
            SwitchSettingItem(
                title = stringResource(R.string.show_bottom_nav),
                description = stringResource(R.string.be_swiped),
                checked = ThemeConfig.showBottomView,
                onCheckedChange = { ThemeConfig.showBottomView = it },
            )
            SwitchSettingItem(
                title = stringResource(R.string.floating_bottom_bar),
                description = stringResource(R.string.floating_bottom_bar_summary),
                checked = ThemeConfig.useFloatingBottomBar,
                onCheckedChange = { ThemeConfig.useFloatingBottomBar = it },
            )
            AnimatedVisibility(visible = ThemeConfig.useFloatingBottomBar) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SwitchSettingItem(
                        title = stringResource(R.string.floating_bottom_bar_liquid_glass),
                        description = stringResource(R.string.floating_bottom_bar_liquid_glass_summary),
                        checked = ThemeConfig.useFloatingBottomBarLiquidGlass,
                        onCheckedChange = { ThemeConfig.useFloatingBottomBarLiquidGlass = it },
                    )
                    SliderSettingItem(
                        title = stringResource(R.string.theme_config_bottom_bar_lens_radius),
                        description = stringResource(R.string.theme_config_bottom_bar_lens_radius_summary),
                        value = ThemeConfig.bottomBarLensRadius,
                        defaultValue = 24f,
                        valueRange = 0f..50f,
                        onValueChange = { ThemeConfig.bottomBarLensRadius = it },
                    )
                }
            }
        }
        DropdownListSettingItem(
            title = stringResource(R.string.tabletInterface),
            selectedValue = ThemeConfig.tabletInterface,
            displayEntries = stringArrayResource(R.array.tabletInterface),
            entryValues = stringArrayResource(R.array.tabletInterface_value),
            onValueChange = { ThemeConfig.tabletInterface = it },
        )
        DropdownListSettingItem(
            title = stringResource(R.string.multi_pane_layout),
            selectedValue = ThemeConfig.multiPaneMode,
            displayEntries = stringArrayResource(R.array.multi_pane_layout_entries),
            entryValues = stringArrayResource(R.array.multi_pane_layout_values),
            onValueChange = { ThemeConfig.multiPaneMode = it },
        )
        ClickableSettingItem(
            title = stringResource(R.string.forum_layout_settings),
            description = stringResource(R.string.forum_layout_settings_summary),
            onClick = onOpenForumLayout,
        )
    }
}
