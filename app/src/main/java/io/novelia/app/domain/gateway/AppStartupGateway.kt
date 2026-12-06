package io.novelia.app.domain.gateway

interface AppStartupGateway {
    suspend fun deleteNotShelfBooks()
    suspend fun ensureDefaultHttpTts()
}

