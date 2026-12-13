// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.readaloud.effect

import io.novelia.app.data.entities.VoiceEffectPreset
import io.novelia.app.help.readaloud.playback.PlaybackSpeedLimits
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 锁住两层倍率钳制：
 * - 变声器预设自己的倍率在 0.5..2.0；
 * - 最终播放倍率仍能到朗读语速滑块的上限（系统 TTS 8.5×、ExoPlayer 8.0×）。
 */
class VoiceEffectAudioSpeedTest {

    private fun preset(speed: Float = 1f, pitch: Float = 1f) =
        VoiceEffectPreset(name = "effect", speed = speed, pitch = pitch)

    @Test
    fun globalSpeedAbovePresetRangeIsPreserved() {
        assertEquals(8.5f, VoiceEffectAudio.speedOf(null, 8.5f), 0.0001f)
    }

    @Test
    fun presetSpeedMultipliesGlobalSpeed() {
        assertEquals(4.375f, VoiceEffectAudio.speedOf(preset(speed = 1.25f), 3.5f), 0.0001f)
    }

    @Test
    fun presetFactorIsClampedBeforeMultiply() {
        assertEquals(8.5f, VoiceEffectAudio.speedOf(preset(speed = 5f), 8.5f), 0.0001f)
    }

    @Test
    fun playbackParametersUseTheSameFinalSpeedAndClampedPitch() {
        val params = VoiceEffectAudio.parameters(preset(speed = 2f, pitch = 4f), 8.5f)
        assertEquals(8.5f, params.speed, 0.0001f)
        assertEquals(VoiceEffectAudio.MAX_PITCH, params.pitch, 0.0001f)
    }

    @Test
    fun exoPlayerLimitClampsFinalSpeed() {
        assertEquals(
            8f,
            VoiceEffectAudio.speedOf(preset(speed = 2f), 8.5f, PlaybackSpeedLimits.EXOPLAYER_MAX),
            0.0001f,
        )
    }

    @Test
    fun exoPlayerParametersUseTheSinkLimit() {
        assertEquals(
            8f,
            VoiceEffectAudio.parameters(
                preset(speed = 2f),
                8.5f,
                PlaybackSpeedLimits.EXOPLAYER_MAX,
            ).speed,
            0.0001f,
        )
    }
}
