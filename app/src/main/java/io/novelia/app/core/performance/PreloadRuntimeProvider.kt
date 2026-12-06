// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.core.performance

import androidx.compose.runtime.snapshotFlow
import io.novelia.app.ui.config.performanceConfig.PerformanceConfig
import io.novelia.app.ui.main.MainUiWarmup
import io.novelia.app.ui.main.MainUiJankProbe
import io.novelia.performance.PreloadCoordinator
import io.novelia.performance.PreloadEventSink
import io.novelia.performance.PreloadPolicy
import io.novelia.performance.PreloadPolicyResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class PreloadRuntimeProvider(
    private val environment: AndroidPerformanceEnvironment,
    private val networkWarmup: NoveliaNetworkWarmup,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val initialEnvironment = environment.current()
    private val initialPolicy = PreloadPolicyResolver.resolve(
        mode = PerformanceConfig.preloadMode,
        environment = initialEnvironment,
        allowMeteredNetworkPrefetch = PerformanceConfig.preloadOnMeteredNetwork,
    )
    val coordinator = PreloadCoordinator(scope, initialPolicy)

    init {
        PreloadEventSink.listener = MainUiJankProbe::event
        scope.launch {
            combine(
                environment.observe(),
                snapshotFlow { PerformanceConfig.preloadMode },
                snapshotFlow { PerformanceConfig.preloadOnMeteredNetwork },
            ) { currentEnvironment, mode, allowMetered ->
                PreloadPolicyResolver.resolve(mode, currentEnvironment, allowMetered)
            }
                .distinctUntilChanged()
                .collect { policy ->
                    coordinator.updatePolicy(policy)
                    MainUiJankProbe.event(policy.logLine())
                }
        }
        scope.launch {
            MainUiJankProbe.event("network.warm.wait")
            MainUiWarmup.isWarm.first { it }
            MainUiJankProbe.event("network.warm.ready")
            delay(350)
            val policy = coordinator.policy.value
            if (policy.discoverImagePrefetchRows > 0 || policy.networkPagePrefetch > 0) {
                runCatching {
                    networkWarmup.warm(
                        includeWenku = policy.innerTabNeighborPrecompose > 0,
                    )
                }
            }
        }
    }

    fun currentPolicy(): PreloadPolicy = coordinator.policy.value
}

private fun PreloadPolicy.logLine(): String =
    "preload.policy mainNeighbors=$mainPageNeighborPrecompose keepAlive=$mainPageKeepAlive " +
        "innerNeighbors=$innerTabNeighborPrecompose innerKeepAlive=$innerTabKeepAlive " +
        "images=$discoverImagePrefetchRows networkPages=$networkPagePrefetch " +
        "readerNeighbors=$readerNeighborChapters readerImages=$readerImagePrefetchConcurrency"
