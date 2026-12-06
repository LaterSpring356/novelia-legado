// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PreloadPolicyResolverTest {

    @Test
    fun `classifies low ram and memory bounds`() {
        assertEquals(DevicePerformanceTier.LOW, DevicePerformanceClassifier.classify(true, 512))
        assertEquals(DevicePerformanceTier.LOW, DevicePerformanceClassifier.classify(false, 160))
        assertEquals(DevicePerformanceTier.STANDARD, DevicePerformanceClassifier.classify(false, 256))
        assertEquals(DevicePerformanceTier.HIGH, DevicePerformanceClassifier.classify(false, 384))
    }

    @Test
    fun `auto uses saver on low tier and balanced otherwise`() {
        val low = PreloadPolicyResolver.resolve(
            PreloadMode.AUTO,
            PreloadEnvironment(DevicePerformanceTier.LOW, false, false),
            allowMeteredNetworkPrefetch = false,
        )
        val standard = PreloadPolicyResolver.resolve(
            PreloadMode.AUTO,
            PreloadEnvironment(DevicePerformanceTier.STANDARD, false, false),
            allowMeteredNetworkPrefetch = false,
        )

        assertEquals(0, low.mainPageNeighborPrecompose)
        assertEquals(1, standard.mainPageNeighborPrecompose)
        assertEquals(0, standard.networkPagePrefetch)
    }

    @Test
    fun `metered network disables speculative requests unless explicitly allowed`() {
        val blocked = PreloadPolicyResolver.resolve(
            PreloadMode.SMOOTH,
            PreloadEnvironment(DevicePerformanceTier.HIGH, true, false),
            allowMeteredNetworkPrefetch = false,
        )
        val allowed = PreloadPolicyResolver.resolve(
            PreloadMode.SMOOTH,
            PreloadEnvironment(DevicePerformanceTier.HIGH, true, false),
            allowMeteredNetworkPrefetch = true,
        )

        assertEquals(0, blocked.networkPagePrefetch)
        assertEquals(0, blocked.discoverImagePrefetchRows)
        assertEquals(1, allowed.networkPagePrefetch)
        assertEquals(2, allowed.discoverImagePrefetchRows)
    }

    @Test
    fun `power saver reduces optional work`() {
        val policy = PreloadPolicyResolver.resolve(
            PreloadMode.SMOOTH,
            PreloadEnvironment(DevicePerformanceTier.STANDARD, false, true),
            allowMeteredNetworkPrefetch = false,
        )

        assertEquals(1, policy.discoverImagePrefetchRows)
        assertEquals(0, policy.networkPagePrefetch)
        assertEquals(0, policy.readerScrollLookahead)
        assertEquals(1, policy.readerImagePrefetchConcurrency)
        assertFalse(policy.allowMeteredNetworkPrefetch)
    }
}
