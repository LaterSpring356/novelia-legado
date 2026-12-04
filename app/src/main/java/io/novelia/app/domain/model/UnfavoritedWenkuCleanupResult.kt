package io.novelia.app.domain.model

data class UnfavoritedWenkuCleanupResult(
    val parentCount: Int,
    val volumeCount: Int,
) {
    val isEmpty: Boolean
        get() = parentCount == 0 && volumeCount == 0
}
