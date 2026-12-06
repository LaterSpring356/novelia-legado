// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.performance

enum class PreloadMode {
    AUTO,
    SAVER,
    BALANCED,
    SMOOTH,
}

enum class DevicePerformanceTier {
    LOW,
    STANDARD,
    HIGH,
}

data class PreloadEnvironment(
    val tier: DevicePerformanceTier,
    val meteredNetwork: Boolean,
    val powerSaveMode: Boolean,
)

data class PreloadPolicy(
    val mainPageNeighborPrecompose: Int,
    val mainPageKeepAlive: Int,
    val innerTabNeighborPrecompose: Int,
    val innerTabKeepAlive: Int,
    val discoverImagePrefetchRows: Int,
    val shelfAdjacentGroups: Int,
    val networkPagePrefetch: Int,
    val warmFallbackDelayMs: Long,
    val postWarmSyncDelayMs: Long,
    val readerNeighborChapters: Int,
    val readerScrollLookahead: Int,
    val readerImagePrefetchConcurrency: Int,
    val allowMeteredNetworkPrefetch: Boolean,
)

object PreloadPolicyResolver {

    private val saver = PreloadPolicy(
        mainPageNeighborPrecompose = 0,
        mainPageKeepAlive = 2,
        innerTabNeighborPrecompose = 0,
        innerTabKeepAlive = 1,
        discoverImagePrefetchRows = 0,
        shelfAdjacentGroups = 0,
        networkPagePrefetch = 0,
        warmFallbackDelayMs = 5_000,
        postWarmSyncDelayMs = 6_000,
        readerNeighborChapters = 0,
        readerScrollLookahead = 0,
        readerImagePrefetchConcurrency = 1,
        allowMeteredNetworkPrefetch = false,
    )

    private val balanced = PreloadPolicy(
        mainPageNeighborPrecompose = 1,
        mainPageKeepAlive = 4,
        innerTabNeighborPrecompose = 1,
        innerTabKeepAlive = 2,
        discoverImagePrefetchRows = 1,
        shelfAdjacentGroups = 1,
        networkPagePrefetch = 0,
        warmFallbackDelayMs = 3_500,
        postWarmSyncDelayMs = 2_500,
        readerNeighborChapters = 1,
        readerScrollLookahead = 0,
        readerImagePrefetchConcurrency = 2,
        allowMeteredNetworkPrefetch = false,
    )

    private val smooth = PreloadPolicy(
        mainPageNeighborPrecompose = 1,
        mainPageKeepAlive = 6,
        innerTabNeighborPrecompose = 1,
        innerTabKeepAlive = 3,
        discoverImagePrefetchRows = 2,
        shelfAdjacentGroups = 1,
        networkPagePrefetch = 1,
        warmFallbackDelayMs = 2_000,
        postWarmSyncDelayMs = 1_500,
        readerNeighborChapters = 1,
        readerScrollLookahead = 1,
        readerImagePrefetchConcurrency = 2,
        allowMeteredNetworkPrefetch = false,
    )

    fun resolve(
        mode: PreloadMode,
        environment: PreloadEnvironment,
        allowMeteredNetworkPrefetch: Boolean,
    ): PreloadPolicy {
        val preset = when (mode) {
            PreloadMode.AUTO -> when (environment.tier) {
                DevicePerformanceTier.LOW -> saver
                DevicePerformanceTier.STANDARD,
                DevicePerformanceTier.HIGH,
                -> balanced
            }
            PreloadMode.SAVER -> saver
            PreloadMode.BALANCED -> balanced
            PreloadMode.SMOOTH -> smooth
        }
        return preset.copy(
            allowMeteredNetworkPrefetch = allowMeteredNetworkPrefetch,
        ).constrain(environment)
    }

    private fun PreloadPolicy.constrain(environment: PreloadEnvironment): PreloadPolicy {
        var result = this
        if (environment.powerSaveMode) {
            result = result.copy(
                discoverImagePrefetchRows = (result.discoverImagePrefetchRows - 1).coerceAtLeast(0),
                networkPagePrefetch = 0,
                postWarmSyncDelayMs = maxOf(result.postWarmSyncDelayMs, 6_000),
                readerScrollLookahead = 0,
                readerImagePrefetchConcurrency = 1,
            )
        }
        if (environment.meteredNetwork && !allowMeteredNetworkPrefetch) {
            result = result.copy(
                discoverImagePrefetchRows = 0,
                networkPagePrefetch = 0,
                shelfAdjacentGroups = 0,
                readerScrollLookahead = 0,
                readerImagePrefetchConcurrency = 0,
            )
        }
        return result
    }
}
