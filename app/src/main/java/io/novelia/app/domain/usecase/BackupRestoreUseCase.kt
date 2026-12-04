package io.novelia.app.domain.usecase

import io.novelia.app.domain.gateway.BackupRestoreGateway

class BackupRestoreUseCase(
    private val gateway: BackupRestoreGateway,
) {
    suspend fun backup(path: String?) {
        gateway.backup(path)
    }

    suspend fun restoreLocal(uri: String) {
        gateway.restoreLocal(uri)
    }
}

