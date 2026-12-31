// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.domain.gateway

import io.novelia.app.domain.model.BackupRestoreProgress
import io.novelia.app.domain.model.RestoreMode
import io.novelia.app.domain.model.RestoreOperationResult
import io.novelia.app.domain.model.RestorePreview
import kotlinx.coroutines.flow.Flow

interface BackupRestoreGateway {
    val progressEvents: Flow<BackupRestoreProgress>
    suspend fun backup(path: String?)
    suspend fun previewBackup(uri: String): RestorePreview
    suspend fun restoreLocal(
        uri: String,
        selectedCategories: Set<String>? = null,
        mode: RestoreMode = RestoreMode.USE_BACKUP,
        categoryModes: Map<String, RestoreMode> = emptyMap(),
    ): RestoreOperationResult
}