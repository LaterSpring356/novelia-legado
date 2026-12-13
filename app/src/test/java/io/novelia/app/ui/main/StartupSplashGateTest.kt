// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupSplashGateTest {

    @Test
    fun keepsSplashUntilReadyAndReportsFullyDrawnOnce() {
        var now = 1_000L
        val gate = StartupSplashGate(timeoutMs = 650L, nowMs = { now })

        assertTrue(gate.shouldKeepSplash())
        assertFalse(gate.consumeReportFullyDrawn())

        now = 1_200L
        assertTrue(gate.shouldKeepSplash())

        gate.markReady()
        assertFalse(gate.shouldKeepSplash())
        assertTrue(gate.consumeReportFullyDrawn())
        assertFalse(gate.consumeReportFullyDrawn())
    }

    @Test
    fun releasesSplashAfterTimeoutFromFirstPollEvenAfterSlowInit() {
        var now = 2_000L
        val gate = StartupSplashGate(timeoutMs = 650L, nowMs = { now })

        // Simulate slow Application/Activity init before first OnPreDraw poll
        now = 4_000L
        assertTrue(gate.shouldKeepSplash())

        now = 4_649L
        assertTrue(gate.shouldKeepSplash())

        now = 4_650L
        assertFalse(gate.shouldKeepSplash())
        assertFalse(gate.consumeReportFullyDrawn())
    }
}
