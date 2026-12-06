package io.novelia.app.domain.usecase

import io.novelia.app.domain.gateway.AppStartupGateway

class AppStartupMaintenanceUseCase(
    private val appStartupGateway: AppStartupGateway
) {

    suspend fun deleteNotShelfBooks() {
        appStartupGateway.deleteNotShelfBooks()
    }

    suspend fun ensureDefaultHttpTts() {
        appStartupGateway.ensureDefaultHttpTts()
    }
}

