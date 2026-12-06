package io.novelia.app.model.cache

import org.junit.Assert.assertEquals
import org.junit.Test

class CacheRetryBackoffTest {

    @Test
    fun backoffGrowsWithAttemptAndStaysBounded() {
        assertEquals(1_000L, cacheRetryBackoffMs(1))
        assertEquals(2_000L, cacheRetryBackoffMs(2))
        assertEquals(4_000L, cacheRetryBackoffMs(3))
        assertEquals(4_000L, cacheRetryBackoffMs(99))
    }

    @Test
    fun onlyRetryableAttemptsWaitAndFinalAttemptDoesNotStall() {
        assertEquals(0L, cacheRetryDelayMs(0))
        assertEquals(1_000L, cacheRetryDelayMs(1))
        assertEquals(2_000L, cacheRetryDelayMs(2))
        assertEquals(0L, cacheRetryDelayMs(CACHE_DOWNLOAD_RETRY_LIMIT))
        assertEquals(0L, cacheRetryDelayMs(CACHE_DOWNLOAD_RETRY_LIMIT + 1))
    }

    @Test
    fun retryLimitIsSharedByQueueAndReaderPreload() {
        assertEquals(3, CACHE_DOWNLOAD_RETRY_LIMIT)
    }
}
