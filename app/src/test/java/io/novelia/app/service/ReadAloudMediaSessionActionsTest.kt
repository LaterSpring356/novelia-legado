@file:Suppress("DEPRECATION")
// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.service

import android.support.v4.media.session.PlaybackStateCompat
import io.novelia.app.constant.IntentAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadAloudMediaSessionActionsTest {

    @Test
    fun `paragraph mode publishes sentence custom actions`() {
        val actions = readAloudMediaSessionActions(navigateByChapter = false)

        assertTrue(actions.playbackActions.has(PlaybackStateCompat.ACTION_REWIND))
        assertTrue(actions.playbackActions.has(PlaybackStateCompat.ACTION_FAST_FORWARD))
        assertFalse(actions.playbackActions.has(PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS))
        assertFalse(actions.playbackActions.has(PlaybackStateCompat.ACTION_SKIP_TO_NEXT))
        assertEquals(
            listOf(ACTION_PREV_SENTENCE, ACTION_NEXT_SENTENCE),
            actions.customActions.map { it.mediaAction },
        )
        assertEquals(
            listOf(IntentAction.prevParagraph, IntentAction.nextParagraph),
            actions.customActions.map { it.intentAction },
        )
        assertTrue(actions.customActions.none { it.mediaAction == it.intentAction })
    }

    @Test
    fun `chapter mode publishes skip actions without custom buttons`() {
        val actions = readAloudMediaSessionActions(navigateByChapter = true)

        assertTrue(actions.playbackActions.has(PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS))
        assertTrue(actions.playbackActions.has(PlaybackStateCompat.ACTION_SKIP_TO_NEXT))
        assertFalse(actions.playbackActions.has(PlaybackStateCompat.ACTION_REWIND))
        assertFalse(actions.playbackActions.has(PlaybackStateCompat.ACTION_FAST_FORWARD))
        assertTrue(actions.customActions.isEmpty())
    }

    @Test
    fun `base actions stay available in both modes`() {
        val required = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_STOP or
            PlaybackStateCompat.ACTION_SEEK_TO
        listOf(false, true).forEach { navigateByChapter ->
            val actions = readAloudMediaSessionActions(navigateByChapter)
            assertEquals(required, actions.playbackActions and required)
        }
    }

    private fun Long.has(action: Long): Boolean = this and action != 0L
}
