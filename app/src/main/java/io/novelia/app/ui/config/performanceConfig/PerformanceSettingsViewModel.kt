// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.config.performanceConfig

import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.core.performance.AndroidPerformanceEnvironment
import io.novelia.performance.PreloadEnvironment
import io.novelia.performance.PreloadPolicyResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class PerformanceSettingsViewModel(
    private val environment: AndroidPerformanceEnvironment,
) : ViewModel() {
    private val initialEnvironment = environment.current()
    private val _uiState = MutableStateFlow(initialEnvironment.toUiState())
    val uiState: StateFlow<PerformanceSettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                environment.observe(),
                snapshotFlow { PerformanceConfig.preloadMode },
                snapshotFlow { PerformanceConfig.preloadOnMeteredNetwork },
                snapshotFlow { PerformanceConfig.hideDiscoverBanner },
            ) { currentEnvironment, mode, allowMetered, hideDiscoverBanner ->
                PerformanceSettingsUiState(
                    mode = mode,
                    allowMeteredNetworkPrefetch = allowMetered,
                    hideDiscoverBanner = hideDiscoverBanner,
                    environment = currentEnvironment,
                    effectivePolicy = PreloadPolicyResolver.resolve(
                        mode = mode,
                        environment = currentEnvironment,
                        allowMeteredNetworkPrefetch = allowMetered,
                    ),
                )
            }.collect { _uiState.value = it }
        }
    }

    fun onIntent(intent: PerformanceSettingsIntent) {
        when (intent) {
            is PerformanceSettingsIntent.SetMode -> PerformanceConfig.preloadMode = intent.mode
            is PerformanceSettingsIntent.SetAllowMeteredNetworkPrefetch -> {
                PerformanceConfig.preloadOnMeteredNetwork = intent.enabled
            }
            is PerformanceSettingsIntent.SetHideDiscoverBanner -> {
                PerformanceConfig.hideDiscoverBanner = intent.enabled
            }
        }
    }
}

private fun PreloadEnvironment.toUiState(): PerformanceSettingsUiState {
    val mode = PerformanceConfig.preloadMode
    val allowMetered = PerformanceConfig.preloadOnMeteredNetwork
    return PerformanceSettingsUiState(
        mode = mode,
        allowMeteredNetworkPrefetch = allowMetered,
        hideDiscoverBanner = PerformanceConfig.hideDiscoverBanner,
        environment = this,
        effectivePolicy = PreloadPolicyResolver.resolve(mode, this, allowMetered),
    )
}
