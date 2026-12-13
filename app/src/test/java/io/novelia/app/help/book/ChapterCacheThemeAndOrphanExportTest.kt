// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.book

import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.ReadStyleResolver.ReadStyleMode
import io.novelia.app.ui.book.read.ReaderThemeRefresh
import io.novelia.app.data.repository.OrphanCacheTxtExporter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class ChapterCacheThemeAndOrphanExportTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun chapterCacheThemeFingerprintChangesAcrossModesAndColors() {
        val base = ReadBookConfig.Config(bgStr = "#FFFFFF", bgStrNight = "#000000")
        val day = ChapterCacheTheme(base, ReadStyleMode.Day)
        val night = ChapterCacheTheme(base, ReadStyleMode.Night)
        val eink = ChapterCacheTheme(base, ReadStyleMode.EInk)
        val tinted = ChapterCacheTheme(base.copy(bgStr = "#FAF0E6"), ReadStyleMode.Day)

        assertNotEquals(day.fingerprint, night.fingerprint)
        assertNotEquals(day.fingerprint, eink.fingerprint)
        assertNotEquals(day.fingerprint, tinted.fingerprint)
        assertTrue(ChapterCacheTheme.isHttpImage("https://example.test/a.png"))
        assertFalse(ChapterCacheTheme.isHttpImage("file:///local.png"))
    }

    @Test
    fun readerThemeRefreshDebouncesAndSkipsMatchingAppliedFingerprint() = runTest {
        val refresh = ReaderThemeRefresh(this)
        var calls = 0

        assertFalse(refresh.schedule("book-1", "fp-a", "fp-a", force = false) { calls++ })
        assertTrue(refresh.schedule("book-1", "fp-b", "fp-a", force = false) { calls++ })
        advanceTimeBy(100)
        assertTrue(refresh.schedule("book-1", "fp-c", "fp-a", force = false) { calls++ })
        advanceTimeBy(249)
        runCurrent()
        assertEquals(0, calls)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(1, calls)
    }

    @Test
    fun orphanCacheTxtExporterSanitizesNameAndExportsReadableNbFiles() {
        assertEquals("A_B_recovered.txt", OrphanCacheTxtExporter.sanitizeExportFileName("A/B: "))
        val dir = tempFolder.newFolder("orphans")
        val ch1 = dir.resolve("00001-a.nb").apply { writeText("First chapter body") }
        val ch2 = dir.resolve("00002-b.nb").apply { writeText("Second chapter body") }
        val nonNb = dir.resolve("ignore.tmp").apply { writeText("ignored") }
        val out = tempFolder.newFile("out.txt")

        val count = OrphanCacheTxtExporter.exportFilesToTxt("My Book", listOf(ch2, nonNb, ch1), out)
        assertEquals(2, count)
        val exported = out.readText()
        assertTrue(exported.contains("My Book"))
        assertTrue(exported.indexOf("First chapter body") < exported.indexOf("Second chapter body"))
        assertFalse(exported.contains("ignored"))
    }
}
