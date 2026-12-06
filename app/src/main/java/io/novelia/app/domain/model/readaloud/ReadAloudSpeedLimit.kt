// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.domain.model.readaloud

import kotlin.math.roundToInt

/** Pure conversion between the read-aloud slider value and its playback multiplier. */
object ReadAloudSpeedLimit {
    const val SYSTEM_TTS_MAX = 8.5f
    const val SLIDER_MAX = 80

    fun sliderMax(maxSpeed: Float): Int =
        ((maxSpeed * 10f) - 5f).roundToInt().coerceIn(0, SLIDER_MAX)

    fun clampSliderValue(value: Int, maxSpeed: Float): Int =
        value.coerceIn(0, sliderMax(maxSpeed))
}