package io.novelia.app.data.repository

import androidx.core.net.toUri
import io.novelia.app.domain.gateway.BackupRestoreGateway
import io.novelia.app.help.storage.Backup
import io.novelia.app.help.storage.Restore
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext
import splitties.init.appCtx

class BackupRestoreRepository : BackupRestoreGateway {

    override suspend fun backup(path: String?) {
        withContext(IO) {
            Backup.backupLocked(appCtx, path)
        }
    }

    override suspend fun restoreLocal(uri: String) {
        withContext(IO) {
            Restore.restore(appCtx, uri.toUri())
        }
    }
}
