// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.data.release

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
)

object GitHubReleaseClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun latestRelease(repositoryUrl: String): GitHubReleaseInfo? {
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
                throw IOException("GitHub Releases HTTP ${response.code}")
            }
            val releases = JSONArray(response.body.string())
            for (index in 0 until releases.length()) {
                val release = releases.optJSONObject(index) ?: continue
                if (release.optBoolean("draft")) continue
                val tagName = release.optString("tag_name").trim()
                if (tagName.isEmpty()) continue
                return GitHubReleaseInfo(
                    tagName = tagName,
                    title = release.optString("name").ifBlank { tagName },
                    body = release.optString("body").trim(),
                    htmlUrl = release.optString("html_url"),
                    prerelease = release.optBoolean("prerelease"),
                    publishedAt = release.optString("published_at"),
                )
            }
        }
        return null
    }
}
