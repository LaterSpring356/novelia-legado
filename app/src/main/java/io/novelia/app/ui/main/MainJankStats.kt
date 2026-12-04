// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main

import android.app.Activity
import android.util.Log
import androidx.metrics.performance.JankStats
import io.novelia.app.BuildConfig

/** Debug-only JankStats bridge for frame-quality evidence next to MainUiJankProbe events. */
object MainJankStats {
    private const val TAG = "MainJank"
    private var instance: JankStats? = null

    fun start(activity: Activity) {
        if (!BuildConfig.DEBUG || instance != null) return
        instance = JankStats.createAndTrack(activity.window) { frame ->
            if (frame.isJank) {
                Log.w(
                    TAG,
                    "jankStats duration=${frame.frameDurationUiNanos / 1_000_000.0}ms " +
                        "event=${MainUiJankProbe.currentEvent()}",
                )
            }
        }
    }

    fun stop() {
        instance?.isTrackingEnabled = false
        instance = null
    }
}
