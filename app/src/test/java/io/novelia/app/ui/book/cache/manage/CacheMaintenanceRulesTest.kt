package io.novelia.app.ui.book.cache.manage

import io.novelia.app.domain.model.CacheMaintenanceRules.findOrphanSubjects
import io.novelia.app.domain.model.CacheMaintenanceRules.parseStoredWordCount
import io.novelia.app.domain.model.CacheMaintenanceRules.subjectOfCachedEntry
import io.novelia.app.domain.model.CacheMaintenanceRules.sumWordCounts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.Locale

class CacheMaintenanceRulesTest {

    @Before
    fun setUp() {
        Locale.setDefault(Locale.US)
    }

    @Test
    fun `chapter directory nb and tracks share one legal subject`() {
        val legal = setOf("00001-aaa")
        val found = findOrphanSubjects(
            cachedEntryNames = listOf(
                "00001-aaa",
                "00001-aaa.nb",
                "00001-aaa.novelia.tracks.json",
                "00002-ghost",
                "00002-ghost.nb",
                "00002-ghost.novelia.tracks.json",
            ),
            legalSubjects = legal,
        )

        assertEquals(
            listOf(
                "00002-ghost",
                "00002-ghost.nb",
                "00002-ghost.novelia.tracks.json",
            ),
            found,
        )
    }

    @Test
    fun `cache suffixes are stripped longest first`() {
        assertEquals("00007-ghost", subjectOfCachedEntry("00007-ghost"))
        assertEquals("00007-ghost", subjectOfCachedEntry("00007-ghost.nb"))
        assertEquals("00007-ghost", subjectOfCachedEntry("00007-ghost.novelia.tracks.json"))
    }

    @Test
    fun `book image folder is never orphaned`() {
        assertEquals(
            listOf("00003-ghost.nb"),
            findOrphanSubjects(
                cachedEntryNames = listOf("images", "00003-ghost.nb"),
                legalSubjects = setOf("00001-live"),
            ),
        )
    }

    @Test
    fun `empty chapter list disables deletion candidates`() {
        assertEquals(
            emptyList<String>(),
            findOrphanSubjects(
                cachedEntryNames = listOf("00001-aaa.nb", "00002-bbb"),
                legalSubjects = emptySet(),
            ),
        )
    }

    @Test
    fun `stored word counts parse only trustworthy formats`() {
        assertEquals(1234, parseStoredWordCount("1234字"))
        assertEquals(123_000, parseStoredWordCount("12.3万字"))
        assertEquals(56, parseStoredWordCount("56"))
        assertEquals(1234, parseStoredWordCount("1,234 characters"))
        assertEquals(123_000, parseStoredWordCount("12.3万"))
        assertNull(parseStoredWordCount("约100万字"))
        assertNull(parseStoredWordCount("待统计"))
        assertNull(parseStoredWordCount(null))
    }

    @Test
    fun `sum clamps instead of overflowing`() {
        assertEquals(Int.MAX_VALUE, sumWordCounts(listOf(Int.MAX_VALUE, 1)))
        assertEquals(300, sumWordCounts(listOf(100, 200)))
    }

    @Test
    fun `format bytes keeps both MB and GB ranges stable`() {
        assertEquals("1.0 MB", formatBytes(1024L * 1024L))
        assertEquals("1.00 GB", formatBytes(1024L * 1024L * 1024L))
    }
}
