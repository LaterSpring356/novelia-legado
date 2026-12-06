package io.novelia.app.data.repository

import io.novelia.app.data.AppDatabase
import io.novelia.app.domain.gateway.AppStartupGateway
import io.novelia.app.help.DefaultData

class AppStartupRepository(
    private val appDatabase: AppDatabase
) : AppStartupGateway {

    override suspend fun deleteNotShelfBooks() {
        appDatabase.bookDao.deleteNotShelfBook()
    }

    override suspend fun ensureDefaultHttpTts() {
        if (appDatabase.httpTTSDao.count == 0) {
            appDatabase.httpTTSDao.insert(*DefaultData.httpTTS.toTypedArray())
        }
    }
}

