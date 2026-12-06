package io.novelia.app.help.coil

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class CoverFetcherFailCacheTest {

    @Test
    fun cancellation_isNotCachedAsFailure() {
        assertFalse(CoverFetcher.shouldCacheFailure(CancellationException("disposed")))
        assertFalse(CoverFetcher.shouldCacheFailure(IOException("Canceled")))
        assertFalse(CoverFetcher.shouldCacheFailure(IOException("Cronet Request Canceled")))
    }

    @Test
    fun realFailures_areCached() {
        assertTrue(CoverFetcher.shouldCacheFailure(IOException("404")))
        assertTrue(CoverFetcher.shouldCacheFailure(IOException("WiFi not available, loadOnlyWifi enabled")))
        assertTrue(CoverFetcher.shouldCacheFailure(RuntimeException("boom")))
    }

    @Test
    fun publicHttp_usesDefaultStreamingFetcher() {
        assertFalse(
            CoverFetcher.shouldUseCoverFetcher(
                scheme = "https",
                url = "https://p.sda1.dev/34/abc/image.png",
            ),
        )
        assertFalse(
            CoverFetcher.shouldUseCoverFetcher(
                scheme = "http",
                url = "http://cdn.example.com/a.webp",
            ),
        )
    }

    @Test
    fun dataUri_usesCoverFetcher() {
        assertTrue(
            CoverFetcher.shouldUseCoverFetcher(
                scheme = "data",
                url = "data:image/png;base64,abc",
            ),
        )
    }

    @Test
    fun privateHttp_staysOnCoverFetcherToBlock() {
        assertTrue(
            CoverFetcher.shouldUseCoverFetcher(
                scheme = "http",
                url = "http://127.0.0.1/a.png",
            ),
        )
        assertTrue(
            CoverFetcher.shouldUseCoverFetcher(
                scheme = "https",
                url = "https://192.168.1.8/secret.png",
            ),
        )
    }

    @Test
    fun markFailed_skipsUntilTtl_butClearResets() {
        CoverFetcher.clearFailCache()
        val url = "https://example.com/volume-cover.jpg"
        assertFalse(CoverFetcher.isFailed(url))
        CoverFetcher.markFailed(url)
        assertTrue(CoverFetcher.isFailed(url))
        CoverFetcher.clearFailCache()
        assertFalse(CoverFetcher.isFailed(url))
    }
}
