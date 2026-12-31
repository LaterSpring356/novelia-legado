// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository

import androidx.core.net.toUri
import io.novelia.app.domain.gateway.BackupRestoreGateway
import io.novelia.app.domain.model.BackupRestoreProgress
import io.novelia.app.domain.model.RestoreMode
import io.novelia.app.domain.model.RestoreOperationResult
import io.novelia.app.domain.model.RestorePreview
import io.novelia.app.help.storage.Backup
import io.novelia.app.help.storage.BackupRestoreProgressBus
import io.novelia.app.help.storage.Restore
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import splitties.init.appCtx

class BackupRestoreRepository : BackupRestoreGateway {

    override val progressEvents: Flow<BackupRestoreProgress>
        get() = BackupRestoreProgressBus.events

    override suspend fun backup(path: String?) {
        withContext(IO) {
            Backup.backupLocked(appCtx, path)
        }
    }

    override suspend fun previewBackup(uri: String): RestorePreview = withContext(IO) {
        Restore.preview(appCtx, uri.toUri())
    }

    override suspend fun restoreLocal(
        uri: String,
        selectedCategories: Set<String>?,
        mode: RestoreMode,
        categoryModes: Map<String, RestoreMode>,
    ): RestoreOperationResult = withContext(IO) {
        Restore.restore(
            context = appCtx,
            uri = uri.toUri(),
            mode = mode,
            selectedCategories = selectedCategories,
            categoryModes = categoryModes,
        )
    }
}