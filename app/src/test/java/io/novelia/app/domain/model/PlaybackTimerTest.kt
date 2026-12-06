package io.novelia.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackTimerTest {

    @Test
    fun `timer presets clamp to supported ranges`() {
        assertEquals(0, PlaybackTimer.normalize(-1))
        assertEquals(180, PlaybackTimer.normalize(999))
        assertEquals(0, PlaybackTimer.normalizeChapters(-1))
        assertEquals(50, PlaybackTimer.normalizeChapters(999))
    }

    @Test
    fun `minute increment wraps only at maximum`() {
        assertEquals(10, PlaybackTimer.addIncrement(0))
        assertEquals(180, PlaybackTimer.addIncrement(170))
        assertEquals(0, PlaybackTimer.addIncrement(180))
    }
}
