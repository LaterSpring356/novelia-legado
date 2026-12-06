package io.novelia.app.ui.config.forumConfig

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.settingItem.CompactDropdownSettingItem
import io.novelia.app.ui.widget.components.settingItem.CompactSwitchSettingItem

@Composable
fun ForumLayoutSettingsSheet(
    show: Boolean,
    onDismissRequest: () -> Unit,
) {
    val feedColumnEntries = stringArrayResource(R.array.forum_feed_columns)
    val feedColumnValues = stringArrayResource(R.array.forum_feed_columns_value)
    val titleLineEntries = stringArrayResource(R.array.forum_feed_title_lines)
    val titleLineValues = stringArrayResource(R.array.forum_feed_title_lines_value)
    val splitWidthEntries = stringArrayResource(R.array.forum_detail_split_widths)
    val splitWidthValues = stringArrayResource(R.array.forum_detail_split_widths_value)
    val commentWidthEntries = stringArrayResource(R.array.forum_comment_pane_widths)
    val commentWidthValues = stringArrayResource(R.array.forum_comment_pane_widths_value)
    val articleWidthEntries = stringArrayResource(R.array.forum_article_max_widths)
    val articleWidthValues = stringArrayResource(R.array.forum_article_max_widths_value)

    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.forum_layout_settings),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            CompactSwitchSettingItem(
                title = stringResource(R.string.forum_tablet_layout_enabled),
                description = stringResource(R.string.forum_tablet_layout_enabled_summary),
                checked = ForumLayoutConfig.tabletLayoutEnabled,
                onCheckedChange = { ForumLayoutConfig.tabletLayoutEnabled = it },
            )

            AnimatedVisibility(visible = ForumLayoutConfig.tabletLayoutEnabled) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CompactDropdownSettingItem(
                        title = stringResource(R.string.forum_feed_columns),
                        description = stringResource(R.string.forum_feed_columns_summary),
                        selectedValue = ForumLayoutConfig.feedColumnMode.value,
                        displayEntries = feedColumnEntries,
                        entryValues = feedColumnValues,
                        onValueChange = {
                            ForumLayoutConfig.feedColumnMode = ForumFeedColumnMode.fromValue(it)
                        },
                    )
                    CompactDropdownSettingItem(
                        title = stringResource(R.string.forum_feed_title_lines),
                        description = stringResource(R.string.forum_feed_title_lines_summary),
                        selectedValue = ForumLayoutConfig.feedTitleMaxLines.toString(),
                        displayEntries = titleLineEntries,
                        entryValues = titleLineValues,
                        onValueChange = { raw ->
                            raw.toIntOrNull()?.let { ForumLayoutConfig.feedTitleMaxLines = it }
                        },
                    )
                    CompactSwitchSettingItem(
                        title = stringResource(R.string.forum_detail_two_pane_enabled),
                        description = stringResource(R.string.forum_detail_two_pane_enabled_summary),
                        checked = ForumLayoutConfig.detailTwoPaneEnabled,
                        onCheckedChange = { ForumLayoutConfig.detailTwoPaneEnabled = it },
                    )

                    AnimatedVisibility(visible = ForumLayoutConfig.detailTwoPaneEnabled) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CompactDropdownSettingItem(
                                title = stringResource(R.string.forum_detail_split_min_width),
                                description = stringResource(R.string.forum_detail_split_min_width_summary),
                                selectedValue = ForumLayoutConfig.detailTwoPaneMinWidthDp.toString(),
                                displayEntries = splitWidthEntries,
                                entryValues = splitWidthValues,
                                onValueChange = { raw ->
                                    raw.toIntOrNull()?.let {
                                        ForumLayoutConfig.detailTwoPaneMinWidthDp = it
                                    }
                                },
                            )
                            CompactDropdownSettingItem(
                                title = stringResource(R.string.forum_comment_pane_width),
                                description = stringResource(R.string.forum_comment_pane_width_summary),
                                selectedValue = ForumLayoutConfig.commentPaneWidthDp.toString(),
                                displayEntries = commentWidthEntries,
                                entryValues = commentWidthValues,
                                onValueChange = { raw ->
                                    raw.toIntOrNull()?.let {
                                        ForumLayoutConfig.commentPaneWidthDp = it
                                    }
                                },
                            )
                            CompactDropdownSettingItem(
                                title = stringResource(R.string.forum_article_max_width),
                                description = stringResource(R.string.forum_article_max_width_summary),
                                selectedValue = ForumLayoutConfig.articleMaxWidthDp.toString(),
                                displayEntries = articleWidthEntries,
                                entryValues = articleWidthValues,
                                onValueChange = { raw ->
                                    raw.toIntOrNull()?.let {
                                        ForumLayoutConfig.articleMaxWidthDp = it
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}