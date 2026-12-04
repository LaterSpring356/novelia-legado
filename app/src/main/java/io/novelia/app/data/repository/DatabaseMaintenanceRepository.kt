package io.novelia.app.data.repository

import io.novelia.app.data.AppDatabase
import io.novelia.app.domain.gateway.DatabaseMaintenanceGateway

class DatabaseMaintenanceRepository(
    private val appDatabase: AppDatabase
) : DatabaseMaintenanceGateway {
    override fun shrink() {
        appDatabase.openHelper.writableDatabase.execSQL("VACUUM")
    }
}

