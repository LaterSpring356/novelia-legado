// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.domain.usecase

import io.novelia.app.domain.gateway.BackupRestoreGateway
import io.novelia.app.domain.model.BackupRestoreProgress
import io.novelia.app.domain.model.RestoreMode
import io.novelia.app.domain.model.RestoreOperationResult
import io.novelia.app.domain.model.RestorePreview
import kotlinx.coroutines.flow.Flow

class BackupRestoreUseCase(
    private val gateway: BackupRestoreGateway,
) {
    val progressEvents: Flow<BackupRestoreProgress>
        get() = gateway.progressEvents

    suspend fun backup(path: String?) {
        gateway.backup(path)
    }

    suspend fun previewBackup(uri: String): RestorePreview =
        gateway.previewBackup(uri)

    suspend fun restoreLocal(
        uri: String,
        selectedCategories: Set<String>? = null,
        mode: RestoreMode = RestoreMode.USE_BACKUP,
        categoryModes: Map<String, RestoreMode> = emptyMap(),
    ): RestoreOperationResult = gateway.restoreLocal(uri, selectedCategories, mode, categoryModes)
}