// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.config.performanceConfig

import androidx.compose.runtime.Stable
import io.novelia.performance.PreloadEnvironment
import io.novelia.performance.PreloadMode
import io.novelia.performance.PreloadPolicy

@Stable
data class PerformanceSettingsUiState(
    val mode: PreloadMode = PreloadMode.AUTO,
    val allowMeteredNetworkPrefetch: Boolean = false,
    val hideDiscoverBanner: Boolean = true,
    val environment: PreloadEnvironment,
    val effectivePolicy: PreloadPolicy,
)

sealed interface PerformanceSettingsIntent {
    data class SetMode(val mode: PreloadMode) : PerformanceSettingsIntent
    data class SetAllowMeteredNetworkPrefetch(val enabled: Boolean) : PerformanceSettingsIntent
    data class SetHideDiscoverBanner(val enabled: Boolean) : PerformanceSettingsIntent
}
