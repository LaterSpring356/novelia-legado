package io.novelia.app.domain.gateway

import io.novelia.app.domain.model.UnfavoritedWenkuCleanupResult

interface WenkuCleanupGateway {
    suspend fun clearUnfavorited(): UnfavoritedWenkuCleanupResult
}
