// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.readaloud.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import io.novelia.app.constant.AppLog

/**
 * 独立背景音乐（BGM）循环播放器（Cast M4）：
 * 与主朗读播放器解耦，支持按场景切换音频、调节背景音量与安全释放。
 */
class ReadAloudBgmPlayer(private val context: Context) {

    private var player: ExoPlayer? = null
    private var currentUri: String? = null
    private var targetVolume: Float = 0.25f

    fun play(audioUri: String, volume: Float = targetVolume) {
        val clean = audioUri.trim()
        if (clean.isEmpty()) {
            stop()
            return
        }
        targetVolume = volume.coerceIn(0f, 1f)
        val exo = ensurePlayer()
        if (currentUri == clean && exo.isPlaying) {
            exo.volume = targetVolume
            return
        }
        runCatching {
            currentUri = clean
            exo.setMediaItem(MediaItem.fromUri(Uri.parse(clean)))
            exo.repeatMode = Player.REPEAT_MODE_ONE
            exo.volume = targetVolume
            exo.prepare()
            exo.play()
        }.onFailure {
            AppLog.putDebug("BGM 播放失败($clean): ${it.message}")
        }
    }

    fun setVolume(volume: Float) {
        targetVolume = volume.coerceIn(0f, 1f)
        player?.volume = targetVolume
    }

    fun pause() {
        player?.pause()
    }

    fun resume() {
        if (currentUri != null) {
            player?.play()
        }
    }

    fun stop() {
        currentUri = null
        player?.stop()
        player?.clearMediaItems()
    }

    fun release() {
        currentUri = null
        runCatching { player?.release() }
        player = null
    }

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        return ExoPlayer.Builder(context.applicationContext).build().also {
            it.repeatMode = Player.REPEAT_MODE_ONE
            player = it
        }
    }
}
