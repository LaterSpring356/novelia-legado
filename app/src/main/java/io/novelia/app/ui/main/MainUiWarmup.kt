package io.novelia.app.ui.main

import io.novelia.app.ui.config.AppPreferenceSyncCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Separates Compose/ART first-frame warmup from Novelia heavy work
 * (cloud sync, neighbor-tab precomposition, auto TOC refresh).
 *
 * Marked warm after the first useful frames; until then only the active
 * destination should do expensive work.
 */
object MainUiWarmup {
    private val _isWarm = MutableStateFlow(false)
    val isWarm: StateFlow<Boolean> = _isWarm.asStateFlow()

    fun markWarm() {
        if (_isWarm.value) return
        _isWarm.value = true
        AppPreferenceSyncCoordinator.activate()
        MainUiJankProbe.event("MainUiWarmup.markWarm")
    }
}

