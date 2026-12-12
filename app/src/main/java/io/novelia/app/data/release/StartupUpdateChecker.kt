// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.data.release

import android.content.Context
import io.novelia.app.BuildConfig
import io.novelia.app.constant.NoveliaCompliance
import io.novelia.app.utils.defaultSharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

object StartupUpdateChecker {
    private const val PREF_IGNORED_TAG = "startup_update_ignored_tag"
    private const val PREF_LAST_CHECK_MS = "startup_update_last_check_ms"
    private const val CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L

    private val checkedThisProcess = AtomicBoolean(false)
    private val _pendingUpdate = MutableStateFlow<GitHubReleaseInfo?>(null)
    val pendingUpdate: StateFlow<GitHubReleaseInfo?> = _pendingUpdate.asStateFlow()

    suspend fun checkOnceAfterWarmup(context: Context) {
        if (!checkedThisProcess.compareAndSet(false, true)) return
        val prefs = context.defaultSharedPreferences
        val now = System.currentTimeMillis()
        val lastCheck = prefs.getLong(PREF_LAST_CHECK_MS, 0L)
        if (lastCheck > 0L && (now - lastCheck) < CHECK_INTERVAL_MS) return

        val release = withContext(Dispatchers.IO) {
            runCatching {
                GitHubReleaseClient.latestRelease(
                    repositoryUrl = BuildConfig.SOURCE_CODE_URL,
                    currentVersion = BuildConfig.VERSION_NAME,
                )
            }.getOrNull()
        } ?: return

        prefs.edit().putLong(PREF_LAST_CHECK_MS, now).apply()

        val ignoredTag = prefs.getString(PREF_IGNORED_TAG, null)
        if (ignoredTag == release.tagName) return
        if (!NoveliaCompliance.isNewerVersion(release.tagName, BuildConfig.VERSION_NAME)) return

        _pendingUpdate.value = release
    }

    fun dismiss() {
        _pendingUpdate.value = null
    }

    fun ignoreVersion(context: Context, tagName: String) {
        context.defaultSharedPreferences
            .edit()
            .putString(PREF_IGNORED_TAG, tagName)
            .apply()
        _pendingUpdate.value = null
    }
}
