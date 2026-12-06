package io.novelia.app.ui.main.novelia.discover

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.settingItem.CompactDropdownSettingItem
import io.novelia.app.ui.widget.components.settingItem.CompactSliderSettingItem
import io.novelia.app.ui.widget.components.settingItem.CompactSwitchSettingItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverLayoutSheet(
    show: Boolean,
    section: DiscoverSection,
    onDismissRequest: () -> Unit,
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isWeb = section == DiscoverSection.Web
    val layout = DiscoverLayoutConfig.layout(isLandscape)
    val kindLabel = stringResource(
        if (isWeb) R.string.novelia_kind_web else R.string.novelia_kind_wenku
    )
    val orientationLabel = stringResource(
        if (isLandscape) R.string.screen_landscape else R.string.screen_portrait
    )

    AppModalBottomSheet(
        title = "${stringResource(R.string.layout_setting)} · $kindLabel",
        show = show,
        onDismissRequest = onDismissRequest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!isWeb) {
                CompactDropdownSettingItem(
                    title = stringResource(R.string.layout_mode),
                    description = orientationLabel,
                    selectedValue = layout.mode.toString(),
                    displayEntries = arrayOf(
                        stringResource(R.string.layout_mode_list),
                        stringResource(R.string.layout_mode_grid),
                    ),
                    entryValues = arrayOf("0", "1"),
                    onValueChange = {
                        DiscoverLayoutConfig.setLayoutMode(isLandscape, it.toInt())
                    },
                )
            }

            AnimatedVisibility(visible = !isWeb && layout.mode == 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactSliderSettingItem(
                        title = stringResource(R.string.number_rows_columns),
                        description = orientationLabel,
                        value = layout.gridColumns.toFloat(),
                        valueRange = 1f..15f,
                        steps = 14,
                        onValueChange = {
                            DiscoverLayoutConfig.setLayoutGridColumns(isLandscape, it.toInt())
                        },
                    )
                    CompactSliderSettingItem(
                        title = stringResource(R.string.grid_cover_width),
                        value = DiscoverLayoutConfig.gridCoverWidth.toFloat(),
                        valueRange = 40f..150f,
                        steps = 110,
                        onValueChange = { DiscoverLayoutConfig.gridCoverWidth = it.toInt() },
                    )
                }
            }

            AnimatedVisibility(visible = isWeb || layout.mode != 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactSliderSettingItem(
                        title = stringResource(R.string.number_rows_columns),
                        description = orientationLabel,
                        value = layout.listColumns.toFloat(),
                        valueRange = 1f..5f,
                        steps = 4,
                        onValueChange = {
                            DiscoverLayoutConfig.setLayoutListColumns(isLandscape, it.toInt())
                        },
                    )
                    if (!isWeb) {
                        CompactSliderSettingItem(
                            title = stringResource(R.string.list_cover_width),
                            value = DiscoverLayoutConfig.listCoverWidth.toFloat(),
                            valueRange = 40f..120f,
                            steps = 80,
                            onValueChange = { DiscoverLayoutConfig.listCoverWidth = it.toInt() },
                        )
                    }
                    CompactSwitchSettingItem(
                        title = stringResource(R.string.show_divider_line),
                        checked = DiscoverLayoutConfig.showDivider,
                        color = LegadoTheme.colorScheme.surface,
                        onCheckedChange = { DiscoverLayoutConfig.showDivider = it },
                    )
                }
            }

            CompactSliderSettingItem(
                title = stringResource(R.string.max_title_lines),
                value = DiscoverLayoutConfig.titleMaxLines.toFloat(),
                valueRange = 1f..5f,
                steps = 4,
                onValueChange = { DiscoverLayoutConfig.titleMaxLines = it.toInt() },
            )
            CompactSwitchSettingItem(
                title = stringResource(R.string.compact_title_font),
                checked = DiscoverLayoutConfig.titleSmallFont,
                color = LegadoTheme.colorScheme.surface,
                onCheckedChange = { DiscoverLayoutConfig.titleSmallFont = it },
            )
            if (!isWeb) {
                CompactSwitchSettingItem(
                    title = stringResource(R.string.cover_shadow),
                    checked = DiscoverLayoutConfig.coverShadow,
                    color = LegadoTheme.colorScheme.surface,
                    onCheckedChange = { DiscoverLayoutConfig.coverShadow = it },
                )
            }
            CompactSwitchSettingItem(
                title = stringResource(R.string.show_bookshelf_fast_scroller),
                checked = DiscoverLayoutConfig.fastScroller,
                color = LegadoTheme.colorScheme.surface,
                onCheckedChange = { DiscoverLayoutConfig.fastScroller = it },
            )
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}