package io.novelia.app.data.novelia

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 卷仓仅云端：ensure 决策不再因「挂载本地 epub」短路。
 */
class WenkuVolumeCloudOnlyTest {

    @Test
    fun needsCloudEpubEnsure_skipsWhenCacheMatchesFingerprint() {
        assertFalse(
            WenkuVolumeBooks.needsCloudEpubEnsure(
                epubExists = true,
                epubLength = 1024L,
                currentFingerprint = "jp",
                desiredFingerprint = "jp",
                legacyLocalSourceUri = null,
            ),
        )
    }

    @Test
    fun needsCloudEpubEnsure_whenMissingOrEmptyOrFingerprintMismatch() {
        assertTrue(
            WenkuVolumeBooks.needsCloudEpubEnsure(
                epubExists = false,
                epubLength = 0L,
                currentFingerprint = "",
                desiredFingerprint = "jp",
            ),
        )
        assertTrue(
            WenkuVolumeBooks.needsCloudEpubEnsure(
                epubExists = true,
                epubLength = 0L,
                currentFingerprint = "jp",
                desiredFingerprint = "jp",
            ),
        )
        assertTrue(
            WenkuVolumeBooks.needsCloudEpubEnsure(
                epubExists = true,
                epubLength = 100L,
                currentFingerprint = "jp",
                desiredFingerprint = "zh|mixed|sakura",
            ),
        )
    }

    @Test
    fun needsCloudEpubEnsure_legacyMountedUriForcesCloudPath() {
        // 旧挂载 URI 即使指纹一致也要重走云端缓存，忽略用户文件柜
        assertTrue(
            WenkuVolumeBooks.needsCloudEpubEnsure(
                epubExists = true,
                epubLength = 2048L,
                currentFingerprint = "jp",
                desiredFingerprint = "jp",
                legacyLocalSourceUri = "content://com.android.providers.downloads/document/42",
            ),
        )
        assertTrue(
            WenkuVolumeBooks.needsCloudEpubEnsure(
                epubExists = true,
                epubLength = 2048L,
                currentFingerprint = "jp",
                desiredFingerprint = "jp",
                legacyLocalSourceUri = "file:///sdcard/Books/vol1.epub",
            ),
        )
    }
}