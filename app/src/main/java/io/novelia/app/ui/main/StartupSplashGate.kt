// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main

import android.os.SystemClock
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 协调冷启动 SplashScreen 撤除时机与首屏数据就绪信号：
 * - 数据未就绪前短暂保留启动页，避免低端机露出空壳后再逐块拼装；
 * - 强制设置超时上限，确保任何异常路径或非首页入口都不会卡住启动页。
 */
internal class StartupSplashGate(
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    private val nowMs: () -> Long = { SystemClock.uptimeMillis() },
) {
    @Volatile
    private var firstPollAtMs: Long = -1L
    private val ready = AtomicBoolean(false)
    private val fullyDrawnReported = AtomicBoolean(false)

    fun markReady() {
        ready.set(true)
    }

    fun shouldKeepSplash(): Boolean {
        if (ready.get()) return false
        val now = nowMs()
        val start = firstPollAtMs.let { existing ->
            if (existing >= 0L) existing else now.also { firstPollAtMs = it }
        }
        return (now - start) < timeoutMs
    }

    fun consumeReportFullyDrawn(): Boolean {
        if (!ready.get()) return false
        return fullyDrawnReported.compareAndSet(false, true)
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS: Long = 650L
    }
}

internal val LocalStartupSplashGate = staticCompositionLocalOf<StartupSplashGate?> { null }
