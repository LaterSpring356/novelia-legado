// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

@Immutable
data class RestoreChangeStats(
    val addedCount: Int = 0,
    val updatedCount: Int = 0,
    val deletedCount: Int = 0,
)

enum class RestoreCategoryStatus {
    RESTORED,
    UNCHANGED,
    EMPTY,
    NOT_SELECTED,
    IGNORED,
    FAILED,
}

enum class RestoreFailureReason {
    INVALID_BACKUP,
    INVALID_CATEGORY_DATA,
    MISSING_PAYLOAD,
    FILE_ACCESS,
    STORAGE,
    DATABASE,
    CONFIG,
    RESOURCE,
    UNKNOWN,
}

enum class BackupConfigKeyStatus {
    WRITTEN,
    IGNORED,
    UNSUPPORTED,
    WRITE_FAILED,
    DEFAULT,
    NOT_SET,
}

@Immutable
data class BackupConfigKeyReport(
    val statuses: ImmutableMap<String, BackupConfigKeyStatus> = persistentMapOf(),
)

@Immutable
data class RestoreCategoryResult(
    val categoryId: String,
    val backupCount: Int = 0,
    val beforeCount: Int = 0,
    val afterCount: Int = 0,
    val status: RestoreCategoryStatus,
    val failureReason: RestoreFailureReason? = null,
    val changes: RestoreChangeStats = RestoreChangeStats(),
)

@Immutable
data class RestoreOperationResult(
    val success: Boolean,
    val categories: ImmutableList<RestoreCategoryResult> = persistentListOf(),
    val failureReason: RestoreFailureReason? = null,
    val configKeys: BackupConfigKeyReport = BackupConfigKeyReport(),
)