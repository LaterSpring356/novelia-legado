package io.novelia.app.ui.book.readRecord

import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.domain.usecase.readRecord.ResolvedReadRecordBook
import io.novelia.app.domain.usecase.readRecord.localReadRecordBookUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadRecordBookCardTest {

    @Test
    fun `web books never expose a cover path`() {
        val book = Book(
            bookUrl = "web-1",
            origin = NoveliaBookMirror.ORIGIN_WEB,
            name = "Web",
            coverUrl = "https://example.com/cover.png",
        )
        assertNull(book.readRecordCoverPath())
    }

    @Test
    fun `wenku books expose real cover`() {
        val book = Book(
            bookUrl = "wenku-1",
            origin = NoveliaBookMirror.ORIGIN_WENKU,
            name = "Wenku",
            coverUrl = "https://example.com/cover.png",
        )
        assertEquals("https://example.com/cover.png", book.readRecordCoverPath())
    }

    @Test
    fun `blank wenku cover is omitted`() {
        val book = Book(
            bookUrl = "wenku-2",
            origin = NoveliaBookMirror.ORIGIN_WENKU,
            name = "Wenku",
            coverUrl = "",
        )
        assertNull(book.readRecordCoverPath())
    }

    @Test
    fun `wenku falls back to parent then volume cover`() {
        val book = Book(
            bookUrl = "wenku-3",
            origin = NoveliaBookMirror.ORIGIN_WENKU_VOLUME,
            name = "Wenku",
            coverUrl = "",
        )
        assertEquals(
            "parent.jpg",
            book.readRecordCoverPath(parentCoverPath = "parent.jpg"),
        )
        assertEquals(
            "vol.jpg",
            book.readRecordCoverPath(
                parentCoverPath = "",
                volumeCovers = listOf("", "vol.jpg"),
            ),
        )
    }

    @Test
    fun `resolved web book maps to bilingual card without tags or meta`() {
        val ui = localReadRecordBookUi(
            recordKey = "syosetu:n1",
            name = "想绑在我身边。",
            author = "たずん",
            book = ResolvedReadRecordBook(
                bookUrl = NoveliaBookMirror.webBookUrl("syosetu", "n1"),
                origin = NoveliaBookMirror.ORIGIN_WEB,
                titleJp = "想绑在我身边。",
                titleZh = "想把我绑在身边的",
                coverPath = null,
            ),
            infoLine = "阅读时长: 25秒",
        )
        assertEquals("想绑在我身边。", ui.titlePrimary)
        assertEquals("想把我绑在身边的", ui.titleSecondary)
        assertNull(ui.coverPath)
        assertEquals("阅读时长: 25秒", ui.infoLine)
    }

    @Test
    fun `resolved wenku book keeps display cover in card ui`() {
        val ui = localReadRecordBookUi(
            recordKey = "wenku:w1",
            name = "文库书",
            author = "作者",
            book = ResolvedReadRecordBook(
                bookUrl = NoveliaBookMirror.wenkuBookUrl("w1"),
                origin = NoveliaBookMirror.ORIGIN_WENKU,
                titleJp = "文库书",
                titleZh = null,
                coverPath = "https://example.com/parent.png",
            ),
            infoLine = "阅读时长: 2分钟",
        )
        assertEquals("https://example.com/parent.png", ui.coverPath)
        assertEquals("阅读时长: 2分钟", ui.infoLine)
    }

    @Test
    fun `unresolved book falls back to record name`() {
        val ui = localReadRecordBookUi(
            recordKey = "legacy:只有台账的书|",
            name = "只有台账的书",
            author = "",
            book = null,
            infoLine = "",
        )
        assertEquals("只有台账的书", ui.titlePrimary)
        assertNull(ui.titleSecondary)
        assertNull(ui.coverPath)
        assertTrue(ui.infoLine.isEmpty())
    }

    @Test
    fun `withInfoLine replaces only info line`() {
        val ui = localReadRecordBookUi(
            recordKey = "legacy:A|",
            name = "A",
            author = "",
            book = null,
            infoLine = "old",
        )
        val updated = ui.withInfoLine("new")
        assertEquals("new", updated.infoLine)
        assertEquals(ui.titlePrimary, updated.titlePrimary)
        assertEquals(ui.key, updated.key)
    }
}