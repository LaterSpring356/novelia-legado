package io.novelia.app.ui.main

import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import io.novelia.app.BuildConfig

/**
 * Debug-only main-thread frame probe for adb logcat:
 * `adb logcat -s MainJank:I *:S`
 *
 * Correlates slow frames with milestone [event] strings (warm, prewarm, App IO…).
 *
 * Uses Choreographer frameTimeNanos. Adaptive displays (e.g. S22 24Hz idle) produce
 * ~41ms intervals that are NOT jank — threshold is 48ms, continuous steady low-Hz
 * is summarized instead of spammed.
 */
object MainUiJankProbe {
    private const val TAG = "MainJank"
    /** Above common 24Hz (~41.7ms) idle refresh; catch real hitch / 60Hz misses. */
    private const val SLOW_FRAME_MS = 48.0
    private const val LOG_MIN_INTERVAL_MS = 500L
    private const val STEADY_SUMMARY_MS = 8_000L

    @Volatile
    private var lastEvent: String = "init"

    @Volatile
    private var lastFrameTimeNanos: Long = 0L

    @Volatile
    private var lastSlowLogUptimeMs: Long = 0L

    @Volatile
    private var lastSteadySummaryUptimeMs: Long = 0L

    @Volatile
    private var suppressedSlowCount: Int = 0

    @Volatile
    private var steadyLowHzCount: Int = 0

    @Volatile
    private var started = false

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            val prev = lastFrameTimeNanos
            if (prev != 0L) {
                val dtMs = (frameTimeNanos - prev) / 1_000_000.0
                val now = SystemClock.uptimeMillis()
                when {
                    // Real hitch: dropped frames / long work.
                    dtMs >= SLOW_FRAME_MS -> {
                        if (now - lastSlowLogUptimeMs >= LOG_MIN_INTERVAL_MS) {
                            val extra = if (suppressedSlowCount > 0) {
                                " (+$suppressedSlowCount suppressed)"
                            } else {
                                ""
                            }
                            Log.w(
                                TAG,
                                "slowFrame ${"%.0f".format(dtMs)}ms lastEvent=$lastEvent$extra",
                            )
                            lastSlowLogUptimeMs = now
                            suppressedSlowCount = 0
                        } else {
                            suppressedSlowCount++
                        }
                        steadyLowHzCount = 0
                    }
                    // 24–30Hz idle cadence (adaptive refresh), not main-thread jank.
                    dtMs in 33.0..47.9 -> {
                        steadyLowHzCount++
                        if (now - lastSteadySummaryUptimeMs >= STEADY_SUMMARY_MS &&
                            steadyLowHzCount >= 30
                        ) {
                            Log.i(
                                TAG,
                                "idleRefresh ~${"%.0f".format(dtMs)}ms x$steadyLowHzCount lastEvent=$lastEvent",
                            )
                            lastSteadySummaryUptimeMs = now
                            steadyLowHzCount = 0
                        }
                    }
                    else -> steadyLowHzCount = 0
                }
            }
            lastFrameTimeNanos = frameTimeNanos
            if (started) {
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }

    fun start() {
        if (!BuildConfig.DEBUG || started) return
        started = true
        lastFrameTimeNanos = 0L
        lastSlowLogUptimeMs = 0L
        lastSteadySummaryUptimeMs = 0L
        suppressedSlowCount = 0
        steadyLowHzCount = 0
        event("probe.start")
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun stop() {
        if (!started) return
        started = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        event("probe.stop")
    }

    fun event(msg: String) {
        if (!BuildConfig.DEBUG) return
        lastEvent = msg
        // JVM unit tests ship unmocked android.util.Log — never throw into callers.
        runCatching { Log.i(TAG, msg) }
    }

    fun currentEvent(): String = lastEvent

    /** Timed block for background milestones (still logs wall time). */
    inline fun <T> measure(label: String, block: () -> T): T {
        if (!BuildConfig.DEBUG) return block()
        val t0 = SystemClock.elapsedRealtime()
        event("$label.start")
        return try {
            block()
        } finally {
            val ms = SystemClock.elapsedRealtime() - t0
            event("$label.done ${ms}ms")
        }
    }
}

