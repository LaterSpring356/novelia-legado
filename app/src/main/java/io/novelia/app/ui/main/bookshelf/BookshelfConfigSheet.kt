package io.novelia.app.ui.main.bookshelf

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.ui.config.bookshelfConfig.BookshelfChromeMode
import io.novelia.app.ui.config.bookshelfConfig.BookshelfConfig
import io.novelia.app.ui.config.bookshelfConfig.BookshelfHeaderStyle
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.divider.PillDivider
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.checkBox.CheckboxItem
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.settingItem.CompactClickableSettingItem
import io.novelia.app.ui.widget.components.settingItem.CompactDropdownSettingItem
import io.novelia.app.ui.widget.components.settingItem.CompactSliderSettingItem
import io.novelia.app.ui.widget.components.settingItem.CompactSwitchSettingItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookshelfConfigSheet(
    show: Boolean,
    onDismissRequest: () -> Unit,
    kind: NoveliaContentKind = NoveliaContentKind.Web,
    isLoggedIn: Boolean = false,
    onRefreshCache: () -> Unit = {},
    onIntent: (BookshelfIntent) -> Unit,
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isWeb = kind == NoveliaContentKind.Web
    var showTagContent by rememberSaveable { mutableStateOf(false) }
    val groupStyle = BookshelfConfig.bookGroupStyle
    val gridStyle by BookshelfConfig.bookshelfGridLayoutState
    val gridImmersive by BookshelfConfig.bookshelfGridImmersiveState
    val kindLabel = stringResource(
        if (isWeb) R.string.novelia_kind_web else R.string.novelia_kind_wenku
    )
    val sortEntries = listOf(
        0 to R.string.bookshelf_px_0,
        1 to R.string.bookshelf_px_1,
        2 to R.string.bookshelf_px_2,
        3 to R.string.bookshelf_px_3,
        6 to R.string.bookshelf_px_6,
    )

    AppModalBottomSheet(
        title = "${stringResource(R.string.bookshelf_layout)} · $kindLabel",
        show = show,
        onDismissRequest = onDismissRequest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CompactDropdownSettingItem(
                title = stringResource(R.string.group_style),
                selectedValue = groupStyle.toString(),
                displayEntries = stringArrayResource(R.array.group_style),
                entryValues = Array(stringArrayResource(R.array.group_style).size) { it.toString() },
                onValueChange = { BookshelfConfig.bookGroupStyle = it.toInt() }
            )

            CompactDropdownSettingItem(
                title = stringResource(R.string.sort),
                selectedValue = BookshelfConfig.bookshelfSort
                    .takeIf { current -> sortEntries.any { it.first == current } }
                    ?.toString()
                    ?: "0",
                displayEntries = sortEntries.map { stringResource(it.second) }.toTypedArray(),
                entryValues = sortEntries.map { it.first.toString() }.toTypedArray(),
                onValueChange = { BookshelfConfig.bookshelfSort = it.toInt() }
            )

            CompactDropdownSettingItem(
                title = stringResource(R.string.sort_order),
                selectedValue = BookshelfConfig.bookshelfSortOrder.toString(),
                displayEntries = arrayOf(
                    stringResource(R.string.ascending_order),
                    stringResource(R.string.descending_order)
                ),
                entryValues = arrayOf("0", "1"),
                onValueChange = { BookshelfConfig.bookshelfSortOrder = it.toInt() }
            )

            val tabLayout = BookshelfConfig.layout(BookshelfChromeMode.Tab, isLandscape)
            val folderLayout = BookshelfConfig.layout(BookshelfChromeMode.Folder, isLandscape)
            val layoutMode = tabLayout.mode
            val folderLayoutMode = folderLayout.mode
            val showGridAdaptiveSettings = !isWeb && (
                layoutMode == 1 || (groupStyle == 2 && folderLayoutMode == 1)
            )
            val showTitleSettings = isWeb ||
                layoutMode != 1 ||
                gridStyle != 2 ||
                (groupStyle == 2 && folderLayoutMode != 1)

            AnimatedVisibility(visible = !isWeb && groupStyle == 2) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {

                    PillDivider()

                    CompactDropdownSettingItem(
                        title = stringResource(R.string.folder_layout_mode),
                        description = stringResource(if (isLandscape) R.string.screen_landscape else R.string.screen_portrait),
                        selectedValue = folderLayoutMode.toString(),
                        displayEntries = arrayOf(stringResource(R.string.layout_mode_list), stringResource(R.string.layout_mode_grid)),
                        entryValues = arrayOf("0", "1"),
                        onValueChange = {
                            BookshelfConfig.setLayoutMode(
                                BookshelfChromeMode.Folder,
                                isLandscape,
                                it.toInt(),
                            )
                        }
                    )

                    AnimatedVisibility(
                        visible = folderLayoutMode == 1 &&
                            BookshelfConfig.bookshelfGridFixedColumns
                    ) {
                        CompactSliderSettingItem(
                            title = stringResource(R.string.number_rows_columns),
                            value = folderLayout.gridColumns.toFloat(),
                            valueRange = 1f..15f,
                            steps = 14,
                            onValueChange = {
                                BookshelfConfig.setLayoutGridColumns(
                                    BookshelfChromeMode.Folder,
                                    isLandscape,
                                    it.toInt(),
                                )
                            }
                        )
                    }

                    AnimatedVisibility(visible = folderLayoutMode != 1) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactSliderSettingItem(
                                title = stringResource(R.string.number_rows_columns),
                                value = folderLayout.listColumns.toFloat(),
                                valueRange = 1f..5f,
                                steps = 4,
                                onValueChange = {
                                    BookshelfConfig.setLayoutListColumns(
                                        BookshelfChromeMode.Folder,
                                        isLandscape,
                                        it.toInt(),
                                    )
                                }
                            )

                            CompactSliderSettingItem(
                                title = stringResource(R.string.list_cover_width),
                                value = BookshelfConfig.bookshelfListCoverWidth.toFloat(),
                                valueRange = 40f..120f,
                                steps = 80,
                                onValueChange = {
                                    BookshelfConfig.bookshelfListCoverWidth = it.toInt()
                                }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = groupStyle == 2 && folderLayoutMode == 0
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CompactDropdownSettingItem(
                                title = stringResource(R.string.folder_list_style),
                                selectedValue = BookshelfConfig.bookshelfGroupListStyle.toString(),
                                displayEntries = arrayOf(stringResource(R.string.group), stringResource(R.string.compact_list), stringResource(R.string.horizontal_cover_count)),
                                entryValues = arrayOf("0", "1", "2"),
                                onValueChange = {
                                    BookshelfConfig.bookshelfGroupListStyle = it.toInt()
                                }
                            )
                            AnimatedVisibility(visible = BookshelfConfig.bookshelfGroupListStyle == 2) {
                                CompactSliderSettingItem(
                                    title = stringResource(R.string.horizontal_cover_count),
                                    value = BookshelfConfig.bookshelfGroupCoverCount.toFloat(),
                                    valueRange = 1f..10f,
                                    steps = 9,
                                    onValueChange = {
                                        BookshelfConfig.bookshelfGroupCoverCount = it.toInt()
                                    }
                                )
                            }
                        }
                    }

                    PillDivider()
                }
            }

            if (!isWeb) {
                CompactDropdownSettingItem(
                    title = stringResource(R.string.layout_mode),
                    description = stringResource(if (isLandscape) R.string.screen_landscape else R.string.screen_portrait),
                    selectedValue = layoutMode.toString(),
                    displayEntries = arrayOf(
                        stringResource(R.string.layout_mode_list),
                        stringResource(R.string.layout_mode_grid)
                    ),
                    entryValues = arrayOf("0", "1"),
                    onValueChange = {
                        BookshelfConfig.setLayoutMode(
                            BookshelfChromeMode.Tab,
                            isLandscape,
                            it.toInt(),
                        )
                    }
                )
            }

            AnimatedVisibility(visible = !isWeb && layoutMode == 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactDropdownSettingItem(
                        title = stringResource(R.string.grid_style),
                        selectedValue = gridStyle.toString(),
                        displayEntries = stringArrayResource(R.array.bookshelf_grid_layout),
                        entryValues = Array(stringArrayResource(R.array.bookshelf_grid_layout).size) { it.toString() },
                        onValueChange = { BookshelfConfig.bookshelfGridLayout = it.toInt() },
                    )
                    AnimatedVisibility(visible = gridStyle != 0) {
                        CompactSwitchSettingItem(
                            title = stringResource(R.string.bookshelf_grid_immersive),
                            description = stringResource(R.string.bookshelf_grid_immersive_summary),
                            checked = gridImmersive,
                            color = LegadoTheme.colorScheme.surface,
                            onCheckedChange = { BookshelfConfig.bookshelfGridImmersive = it },
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showGridAdaptiveSettings) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactSwitchSettingItem(
                        title = stringResource(R.string.bookshelf_grid_fixed_columns),
                        description = stringResource(R.string.bookshelf_grid_fixed_columns_summary),
                        checked = BookshelfConfig.bookshelfGridFixedColumns,
                        color = LegadoTheme.colorScheme.surface,
                        onCheckedChange = BookshelfConfig::setGridFixedColumns,
                    )

                    CompactSwitchSettingItem(
                        title = stringResource(R.string.bookshelf_grid_fixed_cover_width),
                        description = stringResource(R.string.bookshelf_grid_fixed_cover_width_summary),
                        checked = BookshelfConfig.bookshelfGridFixedCoverWidth,
                        color = LegadoTheme.colorScheme.surface,
                        onCheckedChange = BookshelfConfig::setGridFixedCoverWidth,
                    )
                }
            }

            AnimatedVisibility(
                visible = !isWeb && layoutMode == 1
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedVisibility(visible = BookshelfConfig.bookshelfGridFixedColumns) {
                        CompactSliderSettingItem(
                            title = stringResource(R.string.number_rows_columns),
                            value = tabLayout.gridColumns.toFloat(),
                            valueRange = 1f..15f,
                            steps = 14,
                            onValueChange = {
                                BookshelfConfig.setLayoutGridColumns(
                                    BookshelfChromeMode.Tab,
                                    isLandscape,
                                    it.toInt(),
                                )
                            }
                        )
                    }

                    AnimatedVisibility(visible = BookshelfConfig.bookshelfGridFixedCoverWidth) {
                        CompactSliderSettingItem(
                            title = stringResource(R.string.grid_cover_width),
                            value = BookshelfConfig.bookshelfGridCoverWidth.toFloat(),
                            valueRange = 40f..150f,
                            steps = 110,
                            onValueChange = { BookshelfConfig.bookshelfGridCoverWidth = it.toInt() }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isWeb || layoutMode != 1
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactSwitchSettingItem(
                        title = stringResource(R.string.show_divider_line),
                        checked = BookshelfConfig.bookshelfShowDivider,
                        color = LegadoTheme.colorScheme.surface,
                        onCheckedChange = { BookshelfConfig.bookshelfShowDivider = it }
                    )

                    if (!isWeb) {
                        CompactSliderSettingItem(
                            title = stringResource(R.string.list_cover_width),
                            value = BookshelfConfig.bookshelfListCoverWidth.toFloat(),
                            valueRange = 40f..120f,
                            steps = 80,
                            onValueChange = { BookshelfConfig.bookshelfListCoverWidth = it.toInt() }
                        )

                        CompactSliderSettingItem(
                            title = stringResource(R.string.number_rows_columns),
                            value = tabLayout.listColumns.toFloat(),
                            valueRange = 1f..5f,
                            steps = 4,
                            onValueChange = {
                                BookshelfConfig.setLayoutListColumns(
                                    BookshelfChromeMode.Tab,
                                    isLandscape,
                                    it.toInt(),
                                )
                            }
                        )
                    }
                }
            }

            val headerStyleOptions = BookshelfHeaderStyle.entries
            val headerStyleLabels = headerStyleOptions.map { option ->
                stringResource(
                    when (option) {
                        BookshelfHeaderStyle.Hidden -> R.string.bookshelf_header_hidden
                        BookshelfHeaderStyle.Dimensional -> R.string.bookshelf_header_dimensional
                        BookshelfHeaderStyle.Diagonal -> R.string.bookshelf_header_diagonal
                    }
                )
            }.toTypedArray()
            CompactDropdownSettingItem(
                title = stringResource(R.string.home_header_style),
                selectedValue = BookshelfConfig.homeHeaderStyleValue,
                displayEntries = headerStyleLabels,
                entryValues = headerStyleOptions.map { it.storageValue }.toTypedArray(),
                onValueChange = { BookshelfConfig.homeHeaderStyleValue = it },
            )
            CompactDropdownSettingItem(
                title = stringResource(R.string.bookshelf_header_style),
                selectedValue = BookshelfConfig.bookshelfHeaderStyleValue,
                displayEntries = headerStyleLabels,
                entryValues = headerStyleOptions.map { it.storageValue }.toTypedArray(),
                onValueChange = { BookshelfConfig.bookshelfHeaderStyleValue = it },
            )

            AnimatedVisibility(visible = showTitleSettings) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactSliderSettingItem(
                        title = stringResource(R.string.max_title_lines),
                        value = BookshelfConfig.bookshelfTitleMaxLines.toFloat(),
                        valueRange = 1f..5f,
                        steps = 4,
                        onValueChange = { BookshelfConfig.bookshelfTitleMaxLines = it.toInt() }
                    )

                    CompactSwitchSettingItem(
                        title = stringResource(R.string.compact_title_font),
                        checked = BookshelfConfig.bookshelfTitleSmallFont,
                        color = LegadoTheme.colorScheme.surface,
                        onCheckedChange = { BookshelfConfig.bookshelfTitleSmallFont = it }
                    )
                }
            }

            if (!isWeb) {
                CompactSwitchSettingItem(
                    title = stringResource(R.string.cover_shadow),
                    checked = BookshelfConfig.bookshelfCoverShadow,
                    color = LegadoTheme.colorScheme.surface,
                    onCheckedChange = { BookshelfConfig.bookshelfCoverShadow = it }
                )
            }

            CompactSwitchSettingItem(
                title = stringResource(R.string.search_filter_first),
                description = stringResource(R.string.bookshelf_search_button_hint),
                checked = BookshelfConfig.bookshelfSearchActionDirectToSearch,
                color = LegadoTheme.colorScheme.surface,
                onCheckedChange = { BookshelfConfig.bookshelfSearchActionDirectToSearch = it }
            )

            CompactSwitchSettingItem(
                title = stringResource(R.string.show_book_count),
                checked = BookshelfConfig.showBookCount,
                color = LegadoTheme.colorScheme.surface,
                onCheckedChange = { BookshelfConfig.showBookCount = it }
            )

            CompactSwitchSettingItem(
                title = stringResource(R.string.show_tags),
                checked = BookshelfConfig.bookshelfShowTag,
                color = LegadoTheme.colorScheme.surface,
                onCheckedChange = { onIntent(BookshelfIntent.SetShowTags(it)) },
            )
            if (BookshelfConfig.bookshelfShowTag) {
                val selectedSources = listOfNotNull(
                    stringResource(R.string.bookshelf_tag_custom).takeIf { BookshelfConfig.bookshelfShowCustomTags },
                    stringResource(R.string.bookshelf_tag_categories).takeIf { BookshelfConfig.bookshelfShowSourceTags },
                    stringResource(R.string.bookshelf_tag_word_count).takeIf { BookshelfConfig.bookshelfShowWordCount },
                )
                CompactClickableSettingItem(
                    title = stringResource(R.string.bookshelf_tag_content),
                    description = selectedSources.joinToString(" · ").ifEmpty { stringResource(R.string.bookshelf_tag_none) },
                    onClick = { showTagContent = true },
                )
            }

            CompactSwitchSettingItem(
                title = stringResource(R.string.show_wait_up_count),
                checked = BookshelfConfig.showWaitUpCount,
                color = LegadoTheme.colorScheme.surface,
                onCheckedChange = { BookshelfConfig.showWaitUpCount = it }
            )

            CompactSwitchSettingItem(
                title = stringResource(R.string.show_bookshelf_fast_scroller),
                checked = BookshelfConfig.showBookshelfFastScroller,
                color = LegadoTheme.colorScheme.surface,
                onCheckedChange = { BookshelfConfig.showBookshelfFastScroller = it }
            )

            CompactSwitchSettingItem(
                title = stringResource(R.string.show_bookshelf_tab_menu),
                checked = BookshelfConfig.shouldShowExpandButton,
                color = LegadoTheme.colorScheme.surface,
                onCheckedChange = { BookshelfConfig.shouldShowExpandButton = it }
            )

            AnimatedVisibility(visible = isLoggedIn) {
                Column {
                    PillDivider()

                    CompactClickableSettingItem(
                        title = stringResource(R.string.refresh_shelf_cache),
                        description = stringResource(R.string.refresh_shelf_cache_summary),
                        onClick = onRefreshCache
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
        if (showTagContent) {
            BookshelfTagContentDialog(
                onIntent = onIntent,
                onDismiss = { showTagContent = false },
            )
        }
    }
}

@Composable
private fun BookshelfTagContentDialog(
    onIntent: (BookshelfIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    var customTags by rememberSaveable { mutableStateOf(BookshelfConfig.bookshelfShowCustomTags) }
    var sourceTags by rememberSaveable { mutableStateOf(BookshelfConfig.bookshelfShowSourceTags) }
    var wordCount by rememberSaveable { mutableStateOf(BookshelfConfig.bookshelfShowWordCount) }
    AppAlertDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.bookshelf_tag_content),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CheckboxItem(title = stringResource(R.string.bookshelf_tag_custom), checked = customTags,
                    onCheckedChange = { customTags = it })
                CheckboxItem(title = stringResource(R.string.bookshelf_tag_categories), checked = sourceTags,
                    onCheckedChange = { sourceTags = it })
                CheckboxItem(title = stringResource(R.string.bookshelf_tag_word_count), checked = wordCount,
                    onCheckedChange = { wordCount = it })
            }
        },
        onConfirm = {
            onIntent(BookshelfIntent.SetTagContent(customTags, sourceTags, wordCount))
            onDismiss()
        },
        onDismiss = onDismiss,
    )
}
