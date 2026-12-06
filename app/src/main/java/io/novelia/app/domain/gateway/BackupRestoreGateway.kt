package io.novelia.app.domain.gateway

interface BackupRestoreGateway {
    suspend fun backup(path: String?)
    suspend fun restoreLocal(uri: String)
}
