package io.novelia.app.ui.main.novelia.forum

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.novelia.ForumSort
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.button.ToggleChip
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.text.AppText

/**
 * 列表筛选面板：排序 + 标签。三个分类各自持有自己的筛选值，故这里只渲染「当前分类」的 [state]。
 * 标签维度为空的分类（公告/反馈）只显示排序。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ForumFilterSheet(
    show: Boolean,
    state: ForumCategoryState,
    onDismissRequest: () -> Unit,
    onSortChange: (ForumSort) -> Unit,
    onTagChange: (Int?) -> Unit,
) {
    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.forum_filter_title),
    ) {
        Column(modifier = Modifier.padding(horizontal = 4.dp)) {
            FilterSectionHeader(title = stringResource(R.string.forum_filter_sort))
            FilterChipRow {
                ForumSort.entries.forEach { option ->
                    ToggleChip(
                        label = stringResource(option.labelRes),
                        selected = state.sort == option,
                        onToggle = { onSortChange(option) },
                    )
                }
            }

            if (state.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                FilterSectionHeader(title = stringResource(R.string.forum_filter_tags))
                FilterChipRow {
                    ToggleChip(
                        label = stringResource(R.string.forum_tag_all),
                        selected = state.selectedTagId == null,
                        onToggle = { onTagChange(null) },
                    )
                    state.tags.forEach { tag ->
                        ToggleChip(
                            label = tag.name,
                            selected = state.selectedTagId == tag.id,
                            onToggle = { onTagChange(tag.id) },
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
