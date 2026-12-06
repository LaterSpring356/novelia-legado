// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.config.performanceConfig

import androidx.compose.runtime.State
import io.novelia.app.constant.PreferKey
import io.novelia.app.ui.config.prefStateDelegate
import io.novelia.performance.PreloadMode

object PerformanceConfig {
    private val preloadModeDelegate = prefStateDelegate(
        PreferKey.preloadMode,
        PreloadMode.SMOOTH.name,
    )
    private var preloadModeName by preloadModeDelegate

    var preloadMode: PreloadMode
        get() = PreloadMode.entries.firstOrNull { it.name == preloadModeName } ?: PreloadMode.AUTO
        set(value) {
            preloadModeName = value.name
        }

    val preloadModeState: State<String> get() = preloadModeDelegate.state

    var preloadOnMeteredNetwork by prefStateDelegate(
        PreferKey.preloadOnMeteredNetwork,
        true,
    )

    private val hideDiscoverBannerDelegate = prefStateDelegate(
        PreferKey.preloadHideDiscoverBanner,
        true,
    )
    var hideDiscoverBanner by hideDiscoverBannerDelegate

    val hideDiscoverBannerState: State<Boolean> get() = hideDiscoverBannerDelegate.state
}
