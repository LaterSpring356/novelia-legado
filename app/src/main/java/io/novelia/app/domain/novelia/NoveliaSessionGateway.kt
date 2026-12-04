package io.novelia.app.domain.novelia

import kotlinx.coroutines.flow.Flow

interface NoveliaSessionGateway {
    suspend fun getSession(): NoveliaSession?

    /** Emits current session (or null) whenever auth state changes. */
    fun observeSession(): Flow<NoveliaSession?>
}

