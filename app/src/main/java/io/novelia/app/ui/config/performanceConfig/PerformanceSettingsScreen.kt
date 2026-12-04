// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.config.performanceConfig

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.ui.theme.adaptiveContentPadding
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.SplicedColumnGroup
import io.novelia.app.ui.widget.components.settingItem.CompactDropdownSettingItem
import io.novelia.app.ui.widget.components.settingItem.CompactSwitchSettingItem
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.performance.DevicePerformanceTier
import io.novelia.performance.PreloadMode
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerformanceSettingsScreen(
    onBackClick: () -> Unit,
    viewModel: PerformanceSettingsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    val modeLabels = arrayOf(
        stringResource(R.string.preload_mode_auto),
        stringResource(R.string.preload_mode_saver),
        stringResource(R.string.preload_mode_balanced),
        stringResource(R.string.preload_mode_smooth),
    )
    val modeValues = PreloadMode.entries.map { it.name }.toTypedArray()

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.performance_preload),
                scrollBehavior = scrollBehavior,
                navigationIcon = { TopBarNavigationButton(onClick = onBackClick) },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = adaptiveContentPadding(
                top = padding.calculateTopPadding(),
                bottom = 120.dp,
            ),
        ) {
            item {
                SplicedColumnGroup {
                    CompactDropdownSettingItem(
                        title = stringResource(R.string.preload_mode),
                        description = stringResource(R.string.preload_mode_summary),
                        selectedValue = state.mode.name,
                        displayEntries = modeLabels,
                        entryValues = modeValues,
                        onValueChange = { value ->
                            val mode = PreloadMode.entries.firstOrNull { it.name == value }
                                ?: PreloadMode.AUTO
                            viewModel.onIntent(PerformanceSettingsIntent.SetMode(mode))
                        },
                    )
                    CompactSwitchSettingItem(
                        title = stringResource(R.string.preload_allow_metered),
                        checked = state.allowMeteredNetworkPrefetch,
                        onCheckedChange = {
                            viewModel.onIntent(
                                PerformanceSettingsIntent.SetAllowMeteredNetworkPrefetch(it),
                            )
                        },
                    )
                    CompactSwitchSettingItem(
                        title = stringResource(R.string.preload_hide_discover_banner),
                        checked = state.hideDiscoverBanner,
                        onCheckedChange = {
                            viewModel.onIntent(
                                PerformanceSettingsIntent.SetHideDiscoverBanner(it),
                            )
                        },
                    )
                }
            }

            item {
                SplicedColumnGroup(title = stringResource(R.string.preload_effective)) {
                    val tier = when (state.environment.tier) {
                        DevicePerformanceTier.LOW -> stringResource(R.string.preload_device_low)
                        DevicePerformanceTier.STANDARD -> stringResource(R.string.preload_device_standard)
                        DevicePerformanceTier.HIGH -> stringResource(R.string.preload_device_high)
                    }
                    val network = if (state.environment.meteredNetwork) {
                        stringResource(R.string.preload_network_metered)
                    } else {
                        stringResource(R.string.preload_network_unmetered)
                    }
                    val powerSave = if (state.environment.powerSaveMode) {
                        stringResource(R.string.preload_power_save_on)
                    } else {
                        stringResource(R.string.preload_power_save_off)
                    }
                    AppText(
                        text = stringResource(
                            R.string.preload_effective_summary,
                            tier,
                            network,
                            powerSave,
                            state.effectivePolicy.mainPageKeepAlive,
                            state.effectivePolicy.discoverImagePrefetchRows,
                            state.effectivePolicy.networkPagePrefetch,
                        ),
                        style = LegadoTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}
