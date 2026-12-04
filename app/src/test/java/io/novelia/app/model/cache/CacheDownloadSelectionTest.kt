package io.novelia.app.model.cache

import io.novelia.app.data.entities.BookChapter
import org.junit.Assert.assertEquals
import org.junit.Test

class CacheDownloadSelectionTest {

    @Test
    fun pendingSelectionExcludesVolumesAndCompleteCaches() {
        val chapters = listOf(
            BookChapter(url = "0", index = 0),
            BookChapter(url = "volume", index = 1, isVolume = true),
            BookChapter(url = "cached", index = 2),
            BookChapter(url = "3", index = 3),
        )

        val pending = chapters.pendingCacheChapterIndices { it.index == 2 }

        assertEquals(listOf(0, 3), pending)
    }
}
