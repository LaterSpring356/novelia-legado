// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.config.themeConfig

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.main.MainDestination
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.card.ReorderableSelectionItem
import io.novelia.app.ui.widget.components.settingItem.CompactDropdownSettingItem
import io.novelia.app.ui.widget.components.settingItem.CompactSwitchSettingItem
import io.novelia.app.ui.widget.components.settingItem.ClickableSettingItem
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.utils.move
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * 外观页内联的“首页与导航”区块。排序只在拖动期间维护本地顺序，拖动结束后持久化。
 */
@Composable
fun MainNavigationSettingsSection(
    onOpenNavIcons: () -> Unit,
) {
    val configuredOrder = MainDestination.ordered(ThemeConfig.mainNavigationOrder)
    var navigationItems by remember { mutableStateOf(configuredOrder) }
    val navigationListState = rememberLazyListState()
    val reorderableState =
        rememberReorderableLazyListState(navigationListState) { from, to ->
            navigationItems = navigationItems.toMutableList().apply {
                move(from.index, to.index)
            }
        }

    LaunchedEffect(configuredOrder, reorderableState.isAnyItemDragging) {
        if (!reorderableState.isAnyItemDragging) {
            navigationItems = configuredOrder
        }
    }
    LaunchedEffect(reorderableState.isAnyItemDragging) {
        if (!reorderableState.isAnyItemDragging) {
            ThemeConfig.mainNavigationOrder =
                navigationItems.joinToString(",") { it.route }
        }
    }

    fun updateVisibility(
        route: String,
        visible: Boolean,
        update: (Boolean) -> Unit,
    ) {
        update(visible)
        if (!visible && ThemeConfig.defaultHomePage == route) {
            ThemeConfig.defaultHomePage = MainDestination.Bookshelf.route
        }
    }

    val destinations = listOfNotNull(
        if (ThemeConfig.showHome) {
            stringResource(R.string.home) to MainDestination.Home.route
        } else {
            null
        },
        stringResource(R.string.bookshelf) to MainDestination.Bookshelf.route,
        if (ThemeConfig.showDiscovery) {
            stringResource(R.string.discovery) to MainDestination.Discover.route
        } else {
            null
        },
        if (ThemeConfig.showRank) {
            stringResource(R.string.rank) to MainDestination.Rank.route
        } else {
            null
        },
        if (ThemeConfig.showForum) {
            stringResource(R.string.forum) to MainDestination.Forum.route
        } else {
            null
        },
        stringResource(R.string.my) to MainDestination.My.route,
    )
    val selectedDefault = ThemeConfig.defaultHomePage.takeIf { route ->
        destinations.any { it.second == route }
    } ?: MainDestination.Bookshelf.route
    val customIconCount = listOf(
        ThemeConfig.navIconHome,
        ThemeConfig.navIconBookshelf,
        ThemeConfig.navIconExplore,
        ThemeConfig.navIconRank,
        ThemeConfig.navIconForum,
        ThemeConfig.navIconMy,
        ThemeConfig.navIconHomeSelected,
        ThemeConfig.navIconBookshelfSelected,
        ThemeConfig.navIconExploreSelected,
        ThemeConfig.navIconMySelected,
        ThemeConfig.navIconHomeNight,
        ThemeConfig.navIconBookshelfNight,
        ThemeConfig.navIconExploreNight,
        ThemeConfig.navIconRankNight,
        ThemeConfig.navIconForumNight,
        ThemeConfig.navIconMyNight,
        ThemeConfig.navIconHomeNightSelected,
        ThemeConfig.navIconBookshelfNightSelected,
        ThemeConfig.navIconExploreNightSelected,
        ThemeConfig.navIconMyNightSelected,
    ).count { it.isNotEmpty() }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        CompactSwitchSettingItem(
            title = stringResource(R.string.show_home),
            checked = ThemeConfig.showHome,
            onCheckedChange = {
                updateVisibility(MainDestination.Home.route, it) { visible ->
                    ThemeConfig.showHome = visible
                }
            },
        )
        CompactSwitchSettingItem(
            title = stringResource(R.string.show_discovery),
            checked = ThemeConfig.showDiscovery,
            onCheckedChange = {
                updateVisibility(MainDestination.Discover.route, it) { visible ->
                    ThemeConfig.showDiscovery = visible
                }
            },
        )
        CompactSwitchSettingItem(
            title = stringResource(R.string.show_rank),
            checked = ThemeConfig.showRank,
            onCheckedChange = {
                updateVisibility(MainDestination.Rank.route, it) { visible ->
                    ThemeConfig.showRank = visible
                }
            },
        )
        CompactSwitchSettingItem(
            title = stringResource(R.string.show_forum),
            checked = ThemeConfig.showForum,
            onCheckedChange = {
                updateVisibility(MainDestination.Forum.route, it) { visible ->
                    ThemeConfig.showForum = visible
                }
            },
        )
        CompactDropdownSettingItem(
            title = stringResource(R.string.default_home_page),
            selectedValue = selectedDefault,
            displayEntries = destinations.map { it.first }.toTypedArray(),
            entryValues = destinations.map { it.second }.toTypedArray(),
            onValueChange = { ThemeConfig.defaultHomePage = it },
        )
        ClickableSettingItem(
            title = stringResource(R.string.theme_config_nav_icons),
            description = if (customIconCount > 0) {
                stringResource(R.string.theme_config_nav_icons_custom_count, customIconCount)
            } else {
                stringResource(R.string.theme_config_nav_icons_default)
            },
            onClick = onOpenNavIcons,
        )
        AppText(
            text = stringResource(R.string.navigation_order),
            style = LegadoTheme.typography.titleSmallEmphasized,
            modifier = Modifier.padding(
                start = 16.dp,
                top = 16.dp,
                end = 16.dp,
                bottom = 8.dp,
            ),
        )
        LazyColumn(
            state = navigationListState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(
                items = navigationItems,
                key = { it.route },
            ) { destination ->
                ReorderableSelectionItem(
                    state = reorderableState,
                    key = destination.route,
                    title = stringResource(destination.labelId),
                    containerColor = LegadoTheme.colorScheme.surfaceContainerLow,
                )
            }
        }
    }
}
