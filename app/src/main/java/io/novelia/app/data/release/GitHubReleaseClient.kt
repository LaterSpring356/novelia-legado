// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.data.release

import android.os.Build
import io.novelia.app.BuildConfig
import io.novelia.app.constant.NoveliaCompliance
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray

data class GitHubReleaseInfo(
    val tagName: String,
    val title: String,
    val body: String,
    val htmlUrl: String,
    val prerelease: Boolean,
    val publishedAt: String,
    val downloadUrl: String = "",
    val fileName: String = "",
)

object GitHubReleaseClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    internal fun selectBestApkAsset(
        assets: List<Pair<String, String>>,
        supportedAbis: List<String>,
    ): Pair<String, String>? {
        val apkAssets = assets.filter { (name, url) ->
            name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()
        }
        if (apkAssets.isEmpty()) return null
        for (abi in supportedAbis) {
            if (abi.isBlank()) continue
            apkAssets.firstOrNull { (name, _) -> name.contains(abi, ignoreCase = true) }
                ?.let { return it }
        }
        apkAssets.firstOrNull { (name, _) -> name.contains("universal", ignoreCase = true) }
            ?.let { return it }
        return apkAssets.first()
    }

    fun latestRelease(
        repositoryUrl: String,
        currentVersion: String = BuildConfig.VERSION_NAME,
    ): GitHubReleaseInfo? {
        val repository = repositoryUrl
            .trim()
            .removeSuffix(".git")
            .removePrefix("https://github.com/")
            .removePrefix("git@github.com:")
            .trim('/')
        if (repository.isBlank() || '/' !in repository) return null

        val request = Request.Builder()
            .url("https://api.github.com/repos/$repository/releases?per_page=30")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "NoveliaLegado")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val message = if (response.code == 403 && response.header("X-RateLimit-Remaining") == "0") {
                    "GitHub API 限流（403），请稍后再试或切换网络"
                } else {
                    "GitHub Releases HTTP ${response.code}"
                }
                throw IOException(message)
            }
            val releases = JSONArray(response.body.string())
            val supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty()
            for (index in 0 until releases.length()) {
                val release = releases.optJSONObject(index) ?: continue
                if (release.optBoolean("draft")) continue
                val tagName = release.optString("tag_name").trim()
                if (tagName.isEmpty()) continue
                val prerelease = release.optBoolean("prerelease")
                if (!NoveliaCompliance.acceptsRelease(tagName, prerelease, currentVersion)) continue

                val assetsJson = release.optJSONArray("assets")
                val assets = buildList {
                    if (assetsJson != null) {
                        for (i in 0 until assetsJson.length()) {
                            val asset = assetsJson.optJSONObject(i) ?: continue
                            val name = asset.optString("name").trim()
                            val url = asset.optString("browser_download_url").trim()
                            if (name.isNotEmpty() && url.isNotEmpty()) {
                                add(name to url)
                            }
                        }
                    }
                }
                val bestApk = selectBestApkAsset(assets, supportedAbis)

                return GitHubReleaseInfo(
                    tagName = tagName,
                    title = release.optString("name").ifBlank { tagName },
                    body = release.optString("body").trim(),
                    htmlUrl = release.optString("html_url"),
                    prerelease = prerelease,
                    publishedAt = release.optString("published_at"),
                    downloadUrl = bestApk?.second.orEmpty(),
                    fileName = bestApk?.first.orEmpty(),
                )
            }
        }
        return null
    }
}
