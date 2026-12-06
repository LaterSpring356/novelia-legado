package io.novelia.app.ui.main

import io.novelia.app.domain.model.PlaybackCapsuleSource
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadAloudEntryMatrixTest {

    @Test
    fun `read aloud capsule opens morph overlay`() {
        assertEquals(
            PlaybackPlayerEntry.ReadAloudOverlay,
            resolvePlaybackPlayerEntry(PlaybackCapsuleSource.ReadAloud),
        )
    }

    @Test
    fun `audio book opens the shared morph overlay`() {
        assertEquals(
            PlaybackPlayerEntry.AudioBookOverlay,
            resolvePlaybackPlayerEntry(PlaybackCapsuleSource.AudioBook),
        )
    }

    @Test
    fun `no playback source does not navigate`() {
        assertEquals(PlaybackPlayerEntry.None, resolvePlaybackPlayerEntry(null))
    }
}
