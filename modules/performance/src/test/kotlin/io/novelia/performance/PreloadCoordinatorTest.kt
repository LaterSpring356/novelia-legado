// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.performance

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PreloadCoordinatorTest {

    private val policy = PreloadPolicyResolver.resolve(
        PreloadMode.BALANCED,
        PreloadEnvironment(DevicePerformanceTier.STANDARD, false, false),
        allowMeteredNetworkPrefetch = false,
    )

    @Test
    fun `new intent cancels delayed work from the previous generation`() = runTest {
        val coordinator = PreloadCoordinator(this, policy)
        var completed = false
        val old = coordinator.beginIntent("first")
        coordinator.schedule("rank.next", old, 100) { completed = true }
        val current = coordinator.beginIntent("second")

        advanceTimeBy(200)
        runCurrent()

        assertEquals(false, completed)
        assertEquals(true, coordinator.isCurrent(current))
    }

    @Test
    fun `stale tokens cannot schedule work`() = runTest {
        val coordinator = PreloadCoordinator(this, policy)
        val old = coordinator.beginIntent("first")
        coordinator.beginIntent("second")

        val job = coordinator.schedule("stale", old, 0) { error("must not run") }

        assertNull(job)
    }
}
