// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.domain.model

import androidx.compose.runtime.Immutable

enum class BackupRestoreStage {
    PREPARE,
    EXPORT_DATABASE,
    GENERATE_MANIFEST,
    GENERATE_ZIP,
    WRITE_LOCAL,
    READ_BACKUP,
    RESTORE_DATABASE,
    RESTORE_CONFIG,
    RESTORE_RESOURCES,
    REFRESH_RUNTIME,
    COMPLETE,
}

@Immutable
data class BackupRestoreProgress(
    val operationId: String,
    val stage: BackupRestoreStage,
    val current: Int = 0,
    val total: Int = 0,
    val warnings: Int = 0,
    val failures: Int = 0,
    val category: String? = null,
    val categoryCurrent: Int = 0,
    val categoryTotal: Int = 0,
)
