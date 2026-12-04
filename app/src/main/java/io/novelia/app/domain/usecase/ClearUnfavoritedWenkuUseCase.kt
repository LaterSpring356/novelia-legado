package io.novelia.app.domain.usecase

import io.novelia.app.domain.gateway.WenkuCleanupGateway
import io.novelia.app.domain.model.UnfavoritedWenkuCleanupResult

class ClearUnfavoritedWenkuUseCase(
    private val wenkuCleanupGateway: WenkuCleanupGateway,
) {
    suspend fun execute(): UnfavoritedWenkuCleanupResult {
        return wenkuCleanupGateway.clearUnfavorited()
    }
}
