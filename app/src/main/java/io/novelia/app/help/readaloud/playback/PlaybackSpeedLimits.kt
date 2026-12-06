// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.readaloud.playback

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.DefaultAudioSink
import io.novelia.app.domain.model.readaloud.ReadAloudSpeedLimit

/** Playback-side speed ceilings shared by HTTP read-aloud and the player UI. */
@OptIn(UnstableApi::class)
object PlaybackSpeedLimits {
    const val SYSTEM_TTS_MAX = ReadAloudSpeedLimit.SYSTEM_TTS_MAX
    const val EXOPLAYER_MAX = DefaultAudioSink.MAX_PLAYBACK_SPEED

    fun clampSliderValue(value: Int, maxSpeed: Float): Int =
        ReadAloudSpeedLimit.clampSliderValue(value, maxSpeed)
}