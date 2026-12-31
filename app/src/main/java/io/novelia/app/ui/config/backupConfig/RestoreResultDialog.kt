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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.model.RestoreCategoryResult
import io.novelia.app.domain.model.RestoreCategoryStatus
import io.novelia.app.domain.model.RestoreOperationResult
import io.novelia.app.help.storage.BackupRestoreCategoryCatalog
import io.novelia.app.help.storage.formatQuickRestoreToast
import io.novelia.app.help.storage.messageRes
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.text.AppText

@Composable
internal fun RestoreResultDialog(
    result: RestoreOperationResult?,
    onDismiss: () -> Unit,
) {
    if (result == null) return
    val context = LocalContext.current
    AppAlertDialog(
        show = true,
        onDismissRequest = onDismiss,
        title = stringResource(
            if (result.success) R.string.restore_result_title else R.string.restore_result_partial
        ),
        confirmText = stringResource(R.string.ok),
        onConfirm = onDismiss,
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(result.formatQuickRestoreToast(context))
                HorizontalDivider()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(result.categories, key = { it.categoryId }) { category ->
                        RestoreResultRow(category)
                    }
                }
            }
        },
    )
}

@Composable
private fun RestoreResultRow(category: RestoreCategoryResult) {
    val label = BackupRestoreCategoryCatalog.displayNameById[category.categoryId]
        ?: category.categoryId
    val statusText = stringResource(
        when (category.status) {
            RestoreCategoryStatus.RESTORED -> R.string.restore_status_restored
            RestoreCategoryStatus.UNCHANGED -> R.string.restore_status_unchanged
            RestoreCategoryStatus.EMPTY -> R.string.restore_status_empty
            RestoreCategoryStatus.NOT_SELECTED -> R.string.restore_status_not_selected
            RestoreCategoryStatus.IGNORED -> R.string.restore_status_ignored
            RestoreCategoryStatus.FAILED -> R.string.restore_status_failed
        }
    )
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        AppText(stringResource(R.string.restore_result_category_line, label, statusText))
        category.failureReason?.let { reason ->
            AppText(stringResource(reason.messageRes()))
        }
        if (category.status == RestoreCategoryStatus.RESTORED) {
            AppText(
                stringResource(
                    R.string.restore_result_changes,
                    category.changes.addedCount,
                    category.changes.updatedCount,
                    category.changes.deletedCount,
                )
            )
        }
    }
}