// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.config.backupConfig

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.model.RestoreMode
import io.novelia.app.domain.model.RestorePreview
import io.novelia.app.help.storage.BackupRestoreCategoryCatalog
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.series.MediumTonalButton
import io.novelia.app.ui.widget.components.checkBox.CheckboxItem
import io.novelia.app.ui.widget.components.text.AppText

@Composable
internal fun RestorePreviewDialog(
    show: Boolean,
    preview: RestorePreview?,
    selectedCategories: Set<String>,
    mode: RestoreMode,
    onSelectedCategoriesChange: (Set<String>) -> Unit,
    onModeChange: (RestoreMode) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!show || preview == null) return
    val ids = BackupRestoreCategoryCatalog.allCategoryIds.filter { it in preview.categories }
    val backupItemCount = preview.categories.values.sum()
    AppAlertDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.restore_preview_title),
        confirmText = stringResource(
            if (mode == RestoreMode.CLEAR_THEN_RESTORE) {
                R.string.restore_clear_confirm_action
            } else {
                R.string.restore
            }
        ),
        confirmEnabled = selectedCategories.isNotEmpty(),
        dismissText = stringResource(R.string.cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (preview.legacyFormat) {
                    AppText(stringResource(R.string.restore_preview_legacy))
                }
                AppText(
                    stringResource(
                        R.string.restore_preview_summary,
                        ids.size,
                        backupItemCount,
                    )
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RestoreModeButton(
                        text = stringResource(R.string.restore_mode_merge),
                        selected = mode == RestoreMode.USE_BACKUP,
                        onClick = { onModeChange(RestoreMode.USE_BACKUP) },
                    )
                    RestoreModeButton(
                        text = stringResource(R.string.restore_mode_keep),
                        selected = mode == RestoreMode.KEEP_APPLICATION,
                        onClick = { onModeChange(RestoreMode.KEEP_APPLICATION) },
                    )
                    RestoreModeButton(
                        text = stringResource(R.string.restore_mode_clear),
                        selected = mode == RestoreMode.CLEAR_THEN_RESTORE,
                        onClick = { onModeChange(RestoreMode.CLEAR_THEN_RESTORE) },
                    )
                }
                HorizontalDivider()
                if (ids.isEmpty()) {
                    AppText(stringResource(R.string.restore_preview_empty))
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(ids, key = { it }) { id ->
                            val count = preview.categories[id] ?: 0
                            val applicationCount = preview.applicationCounts[id] ?: 0
                            val unavailable = id in preview.missingCategories ||
                                id in preview.invalidCategories
                            val ignored = id in preview.ignoredCategories
                            val label = BackupRestoreCategoryCatalog.displayNameById[id] ?: id
                            CheckboxItem(
                                title = label,
                                checked = id in selectedCategories,
                                enabled = !unavailable && !ignored,
                                description = when {
                                    unavailable -> stringResource(R.string.restore_fail)
                                    ignored -> stringResource(R.string.restore_ignore)
                                    id in preview.emptyCategories -> stringResource(R.string.restore_preview_empty)
                                    else -> stringResource(
                                        R.string.restore_category_counts,
                                        applicationCount,
                                        count,
                                    )
                                },
                                onCheckedChange = { checked ->
                                    onSelectedCategoriesChange(
                                        if (checked) selectedCategories + id
                                        else selectedCategories - id
                                    )
                                },
                            )
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun RestoreModeButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    MediumTonalButton(
        text = text,
        selected = selected,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    )
}