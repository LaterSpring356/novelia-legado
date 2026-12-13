// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.read

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 阅读器可见窗口的尾部配色刷新控制器（上游 936e786d70）：
 * 250ms 防抖合并连续主题切换，同一本书同指纹不重复刷新。
 */
internal class ReaderThemeRefresh(private val scope: CoroutineScope) {
    private var job: Job? = null
    private var pendingBook: String? = null
    private var pendingFingerprint: String? = null

    fun schedule(
        bookUrl: String,
        fingerprint: String,
        appliedFingerprint: String?,
        force: Boolean,
        refresh: suspend () -> Unit,
    ): Boolean {
        val pending = job?.isActive == true && pendingBook == bookUrl
        if (pending && fingerprint == pendingFingerprint) return true
        cancel()
        if (!force && !pending && fingerprint == appliedFingerprint) return false
        pendingBook = bookUrl
        pendingFingerprint = fingerprint
        job = scope.launch {
            delay(250)
            refresh()
        }
        return true
    }

    fun cancel() {
        job?.cancel()
        job = null
        pendingBook = null
        pendingFingerprint = null
    }
}
