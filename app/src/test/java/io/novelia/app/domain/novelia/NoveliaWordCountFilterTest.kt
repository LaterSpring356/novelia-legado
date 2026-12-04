package io.novelia.app.domain.novelia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoveliaWordCountFilterTest {
    @Test
    fun `ranges cover boundaries exactly once`() {
        listOf(0, 99_999, 100_000, 499_999, 500_000, 999_999, 1_000_000, Int.MAX_VALUE).forEach { count ->
            assertEquals(1, NoveliaWordCountFilter.entries.drop(1).count { it.matches(count) })
        }
        assertTrue(NoveliaWordCountFilter.From100KTo500K.matches(100_000))
        assertFalse(NoveliaWordCountFilter.From100KTo500K.matches(500_000))
    }

    @Test
    fun `missing word counts are not treated as short books`() {
        assertTrue(NoveliaWordCountFilter.Any.matches(null))
        assertTrue(NoveliaWordCountFilter.entries.drop(1).none { it.matches(null) || it.matches(-1) })
    }

    @Test
    fun `empty filtered page still has more when original page was full`() {
        val page = NoveliaPage<String>(emptyList(), pageNumber = 5000, unfilteredItemCount = 20)
        assertTrue(page.hasMore(20))
        assertFalse(page.copy(unfilteredItemCount = 3).hasMore(20))
    }
}
