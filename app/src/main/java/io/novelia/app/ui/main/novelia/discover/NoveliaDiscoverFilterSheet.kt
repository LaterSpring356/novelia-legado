package io.novelia.app.ui.main.novelia.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.novelia.NoveliaWordCountFilter
import io.novelia.app.ui.book.search.NoveliaProviders
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.button.ToggleChip
import io.novelia.app.ui.widget.components.button.series.MediumPlainButton
import io.novelia.app.ui.widget.components.button.series.SmallPlainButton
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetActionStyle
import io.novelia.app.ui.widget.components.text.AppText

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoveliaDiscoverFilterSheet(
    show: Boolean,
    section: DiscoverSection,
    webFilter: DiscoverWebFilter,
    wenkuFilter: DiscoverWenkuFilter,
    canViewNsfw: Boolean,
    onDismissRequest: () -> Unit,
    onToggleProvider: (String) -> Unit,
    onInvertProviders: () -> Unit,
    onSetWebFilter: (type: Int?, level: Int?, translate: Int?, sort: Int?) -> Unit,
    onSetWordCount: (NoveliaWordCountFilter) -> Unit,
    onSetWenkuLevel: (Int) -> Unit,
    onReset: () -> Unit,
) {
    val webTypes = listOf(
        stringResource(R.string.ui_cloud_all),
        stringResource(R.string.ui_cloud_serial),
        stringResource(R.string.ui_cloud_completed),
        stringResource(R.string.ui_cloud_short),
    )
    val webLevels = buildList {
        add(stringResource(R.string.ui_cloud_all))
        add(stringResource(R.string.ui_cloud_general))
        if (canViewNsfw) add("R18")
    }
    val webTranslations = listOf(
        stringResource(R.string.ui_cloud_all),
        "GPT",
        "Sakura",
    )
    val webSorts = listOf(
        stringResource(R.string.ui_sort_updated),
        stringResource(R.string.ui_sort_clicks),
        stringResource(R.string.ui_sort_relevance),
    )
    val wenkuLevels = buildList {
        add(stringResource(R.string.ui_cloud_all_novels))
        add(stringResource(R.string.ui_cloud_light_novel))
        add(stringResource(R.string.ui_cloud_light_literature))
        add(stringResource(R.string.ui_cloud_literature))
        add(stringResource(R.string.ui_cloud_nonfiction))
        if (canViewNsfw) {
            add(stringResource(R.string.ui_cloud_r18_male))
            add(stringResource(R.string.ui_cloud_r18_female))
        }
    }
    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.screen),
        startSheetAction = SheetAction(
            onClick = onReset,
            text = stringResource(R.string.reset),
            style = SheetActionStyle.PLAIN,
        ),
        endSheetAction = SheetAction(
            onClick = onDismissRequest,
            icon = AppIcons.Check,
            contentDescription = stringResource(R.string.ok),
            style = SheetActionStyle.PLAIN,
        ),
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 4.dp)) {
            if (section == DiscoverSection.Web) {
                FilterSectionHeader(
                    title = stringResource(R.string.source_label),
                    trailing = {
                        SmallPlainButton(
                            onClick = onInvertProviders,
                            text = stringResource(R.string.invert_selection),
                        )
                    },
                )
                FilterChipRow {
                    NoveliaProviders.ALL.forEach { (id, label) ->
                        ToggleChip(
                            label = label,
                            selected = id in webFilter.providers,
                            onToggle = { onToggleProvider(id) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                FilterSectionHeader(title = stringResource(R.string.type_label))
                FilterChipRow {
                    webTypes.forEachIndexed { index, label ->
                        ToggleChip(
                            label = label,
                            selected = webFilter.type == index,
                            onToggle = { onSetWebFilter(index, null, null, null) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                FilterSectionHeader(title = stringResource(R.string.rating_label))
                FilterChipRow {
                    webLevels.forEachIndexed { index, label ->
                        ToggleChip(
                            label = label,
                            selected = webFilter.level == index,
                            onToggle = { onSetWebFilter(null, index, null, null) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                FilterSectionHeader(title = stringResource(R.string.translate))
                FilterChipRow {
                    webTranslations.forEachIndexed { index, label ->
                        ToggleChip(
                            label = label,
                            selected = webFilter.translate == index,
                            onToggle = { onSetWebFilter(null, null, index, null) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                FilterSectionHeader(title = stringResource(R.string.novelia_word_count_filter))
                AppText(
                    text = stringResource(R.string.novelia_word_count_filter_hint),
                    style = LegadoTheme.typography.bodySmall,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                )
                val wordCountLabels = stringArrayResource(R.array.novelia_word_count_filters)
                FilterChipRow {
                    NoveliaWordCountFilter.entries.forEachIndexed { index, filter ->
                        ToggleChip(
                            label = wordCountLabels[index],
                            selected = webFilter.wordCount == filter,
                            onToggle = { onSetWordCount(filter) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                FilterSectionHeader(title = stringResource(R.string.sort))
                FilterChipRow {
                    webSorts.forEachIndexed { index, label ->
                        ToggleChip(
                            label = label,
                            selected = webFilter.sort == index,
                            onToggle = { onSetWebFilter(null, null, null, index) },
                        )
                    }
                }
            } else {
                FilterSectionHeader(title = stringResource(R.string.rating_label))
                FilterChipRow {
                    wenkuLevels.forEachIndexed { index, label ->
                        ToggleChip(
                            label = label,
                            selected = wenkuFilter.level == index,
                            onToggle = { onSetWenkuLevel(index) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FilterSectionHeader(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppText(
            text = title,
            style = LegadoTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterChipRow(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        content()
    }
}
