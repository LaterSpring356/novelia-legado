package io.novelia.app.domain.usecase

import io.novelia.app.domain.gateway.DatabaseMaintenanceGateway

class ShrinkDatabaseUseCase(
    private val databaseMaintenanceGateway: DatabaseMaintenanceGateway
) {
    fun execute() {
        databaseMaintenanceGateway.shrink()
    }
}

