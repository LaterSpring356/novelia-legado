// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.domain.model.readaloud

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadAloudSpeedLimitTest {

    @Test
    fun `system TTS exposes the full slider range`() {
        assertEquals(80, ReadAloudSpeedLimit.sliderMax(8.5f))
        assertEquals(80, ReadAloudSpeedLimit.clampSliderValue(80, 8.5f))
    }

    @Test
    fun `HTTP playback is capped below the system TTS ceiling`() {
        assertEquals(75, ReadAloudSpeedLimit.sliderMax(8.0f))
        assertEquals(75, ReadAloudSpeedLimit.clampSliderValue(80, 8.0f))
        assertEquals(42, ReadAloudSpeedLimit.clampSliderValue(42, 8.0f))
    }
}