// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.constant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoveliaUpdatePolicyTest {

    @Test
    fun channelFilteringSeparatesStableBetaAndDev() {
        assertTrue(NoveliaCompliance.acceptsRelease("0.2.0", false, "0.1.0"))
        assertFalse(NoveliaCompliance.acceptsRelease("0.1.0-dev.b99dee1c3aba", true, "0.1.0"))
        assertFalse(NoveliaCompliance.acceptsRelease("0.2.0-beta.1", true, "0.1.0"))

        assertTrue(NoveliaCompliance.acceptsRelease("0.1.0-beta.2", true, "0.1.0-beta.1"))
        assertTrue(NoveliaCompliance.acceptsRelease("0.1.0", false, "0.1.0-beta.1"))
        assertFalse(NoveliaCompliance.acceptsRelease("0.1.0-dev.b99dee1c3aba", true, "0.1.0-beta.1"))

        assertTrue(NoveliaCompliance.acceptsRelease("0.1.0-dev.b99dee1c3aba", true, "0.1.0-dev.418f6199d5e4"))
        assertTrue(NoveliaCompliance.acceptsRelease("0.1.0-dev.b99dee1c3aba", true, "0.1.0_debug"))
        assertTrue(NoveliaCompliance.acceptsRelease("0.1.0", false, "0.1.0-dev.418f6199d5e4"))
    }

    @Test
    fun versionComparisonHandlesStableBetaDevAndDebug() {
        assertTrue(NoveliaCompliance.isNewerVersion("0.2.0", "0.1.0"))
        assertFalse(NoveliaCompliance.isNewerVersion("0.1.0", "0.1.0"))
        assertTrue(NoveliaCompliance.isNewerVersion("0.1.0", "0.1.0-beta.2"))
        assertTrue(NoveliaCompliance.isNewerVersion("0.1.0-beta.2", "0.1.0-beta.1"))
        assertFalse(NoveliaCompliance.isNewerVersion("0.1.0-beta.1", "0.1.0"))

        assertTrue(NoveliaCompliance.isNewerVersion("0.1.0-dev.b99dee1c3aba", "0.1.0-dev.418f6199d5e4"))
        assertFalse(NoveliaCompliance.isNewerVersion("0.1.0-dev.b99dee1c3aba", "0.1.0-dev.b99dee1c3aba"))
        assertTrue(NoveliaCompliance.isNewerVersion("0.1.0-dev.b99dee1c3aba", "0.1.0_debug"))
        assertTrue(NoveliaCompliance.isNewerVersion("0.1.0", "0.1.0-dev.b99dee1c3aba"))
    }

    @Test
    fun sourceCodeUrlUsesTreeForTaggedReleasesAndRootForLocalBuilds() {
        assertEquals(
            "https://github.com/LaterSpring356/novelia-legado/tree/0.1.0-dev.b99dee1c3aba",
            NoveliaCompliance.sourceCodeUrl("https://github.com/LaterSpring356/novelia-legado", "0.1.0-dev.b99dee1c3aba"),
        )
        assertEquals(
            "https://github.com/LaterSpring356/novelia-legado",
            NoveliaCompliance.sourceCodeUrl("https://github.com/LaterSpring356/novelia-legado", "0.1.0_debug"),
        )
    }

    @Test
    fun selectsBestApkAssetForDeviceAbiWithUniversalFallback() {
        val assets = listOf(
            "novelia-0.1.0-SHA256SUMS.txt" to "https://example.com/sums.txt",
            "novelia-0.1.0-armeabi-v7a.apk" to "https://example.com/v7a.apk",
            "novelia-0.1.0-arm64-v8a.apk" to "https://example.com/arm64.apk",
            "novelia-0.1.0-universal.apk" to "https://example.com/universal.apk",
        )
        assertEquals(
            "novelia-0.1.0-arm64-v8a.apk" to "https://example.com/arm64.apk",
            io.novelia.app.data.release.GitHubReleaseClient.selectBestApkAsset(assets, listOf("arm64-v8a", "armeabi-v7a")),
        )
        assertEquals(
            "novelia-0.1.0-universal.apk" to "https://example.com/universal.apk",
            io.novelia.app.data.release.GitHubReleaseClient.selectBestApkAsset(assets, listOf("x86_64")),
        )
    }
}
