// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import android.content.Context
import io.novelia.app.R
import io.novelia.app.domain.model.RestoreOperationResult
import io.novelia.app.domain.model.RestoreCategoryStatus
import io.novelia.app.domain.model.RestoreFailureReason

internal fun RestoreFailureReason?.messageRes(): Int = when (this) {
    RestoreFailureReason.INVALID_BACKUP,
    RestoreFailureReason.INVALID_CATEGORY_DATA,
    RestoreFailureReason.MISSING_PAYLOAD -> R.string.invalid_format
    RestoreFailureReason.FILE_ACCESS,
    RestoreFailureReason.STORAGE -> R.string.backup_error
    RestoreFailureReason.DATABASE,
    RestoreFailureReason.CONFIG,
    RestoreFailureReason.RESOURCE,
    RestoreFailureReason.UNKNOWN,
    null -> R.string.restore_error
}

internal fun RestoreOperationResult.formatQuickRestoreToast(context: Context): String {
    if (success) return context.getString(R.string.restore_success)
    val hasSuccessful = categories.any {
        it.status == RestoreCategoryStatus.RESTORED || it.status == RestoreCategoryStatus.UNCHANGED
    }
    val reason = failureReason?.let { context.getString(it.messageRes()) }
    return when {
        !reason.isNullOrBlank() -> context.getString(
            if (hasSuccessful) R.string.restore_fail_with_error else R.string.restore_fail_with_error,
            reason,
        )
        hasSuccessful -> context.getString(R.string.restore_fail)
        else -> context.getString(R.string.restore_fail)
    }
}
