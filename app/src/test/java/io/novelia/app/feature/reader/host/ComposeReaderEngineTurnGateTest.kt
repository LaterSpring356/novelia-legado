package io.novelia.app.feature.reader.host

import io.novelia.app.constant.BookType
import io.novelia.app.data.entities.Book
import io.novelia.app.feature.reader.core.model.ReaderPage
import io.novelia.app.feature.reader.core.model.ReaderPageId
import io.novelia.app.feature.reader.core.settings.ReaderSettingsSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposeReaderEngineTurnGateTest {

    private fun page(chapter: Int, index: Int) = ReaderPage(
        id = ReaderPageId(chapter, index),
        chapterTitle = "c$chapter",
        text = "t",
        widthPx = 1080,
        heightPx = 2280,
        contentTopPx = 0f,
        contentBottomPx = 2280f,
        elements = emptyList(),
        revision = 1,
    )

    private fun engineAt(host: NoveliaReaderWindow): ComposeReaderEngine {
        val engine = ComposeReaderEngine(
            Book(
                name = "test",
                author = "test",
                bookUrl = "test://book",
                origin = "test://origin",
                type = BookType.text,
            ),
            1080,
            2280,
            settings = ReaderSettingsSnapshot.default(),
        )
        ComposeReaderEngine::class.java.getDeclaredField("host").apply {
            isAccessible = true
            set(engine, host)
        }
        return engine
    }

    @Test
    fun nextGateDoesNotAdvanceWindowPointer() {
        val host = NoveliaReaderWindow(
            pagesByChapter = mapOf(
                0 to listOf(page(0, 0), page(0, 1)),
                1 to listOf(page(1, 0)),
            ),
            chapterCount = 2,
            chapterIndex = 0,
            pageIndex = 1,
        )

        assertTrue(engineAt(host).canTurnNextNow())
        assertEquals(0, host.chapterIndex)
        assertEquals(1, host.pageIndex)
    }

    @Test
    fun previousGateDoesNotRewindWindowPointer() {
        val host = NoveliaReaderWindow(
            pagesByChapter = mapOf(
                0 to listOf(page(0, 0)),
                1 to listOf(page(1, 0), page(1, 1)),
            ),
            chapterCount = 2,
            chapterIndex = 1,
            pageIndex = 0,
        )

        assertTrue(engineAt(host).canTurnPreviousNow())
        assertEquals(1, host.chapterIndex)
        assertEquals(0, host.pageIndex)
    }

    @Test
    fun bookEndGateRejectsWithoutMovingWindowPointer() {
        val host = NoveliaReaderWindow(
            pagesByChapter = mapOf(0 to listOf(page(0, 0))),
            chapterCount = 1,
            chapterIndex = 0,
            pageIndex = 0,
        )

        assertFalse(engineAt(host).canTurnNextNow())
        assertEquals(0, host.chapterIndex)
        assertEquals(0, host.pageIndex)
    }
}