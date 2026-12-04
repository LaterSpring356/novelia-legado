package io.novelia.app.data.repository

import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.ui.main.home.HomeRecentBookUi
import io.novelia.app.ui.main.home.displayCoverPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeRecentBookResolveTest {

    @Test
    fun `web origin never shows a cover`() {
        assertNull(
            resolveRecentBookCover(
                origin = NoveliaBookMirror.ORIGIN_WEB,
                coverPath = "https://example.com/cover.jpg",
                parentCoverPath = "parent.jpg",
                volumeCovers = listOf("vol.jpg"),
            )
        )
        assertNull(
            HomeRecentBookUi(
                bookUrl = "web-1",
                name = "想绑在我身边。",
                author = "だずん",
                origin = NoveliaBookMirror.ORIGIN_WEB,
                coverPath = "https://example.com/cover.jpg",
                chapterTitle = null,
                chapterProgress = null,
            ).displayCoverPath()
        )
    }

    @Test
    fun `wenku uses own cover then parent then volume cover`() {
        assertEquals(
            "own.jpg",
            resolveRecentBookCover(
                origin = NoveliaBookMirror.ORIGIN_WENKU,
                coverPath = "own.jpg",
                parentCoverPath = "parent.jpg",
            ),
        )
        assertEquals(
            "parent.jpg",
            resolveRecentBookCover(
                origin = NoveliaBookMirror.ORIGIN_WENKU_VOLUME,
                coverPath = "",
                parentCoverPath = "parent.jpg",
            ),
        )
        assertEquals(
            "vol-2.jpg",
            resolveRecentBookCover(
                origin = NoveliaBookMirror.ORIGIN_WENKU,
                coverPath = null,
                parentCoverPath = null,
                volumeCovers = listOf("", "vol-2.jpg"),
            ),
        )
    }

    @Test
    fun `prefers novelia product book over volume and name-only fallback`() {
        val web = book("web", NoveliaBookMirror.ORIGIN_WEB, author = "だずん")
        val volume = book(
            "vol",
            NoveliaBookMirror.ORIGIN_WENKU_VOLUME,
            author = "だずん",
            durChapterTime = 9L,
        )
        val other = book("local", "local", author = "other")

        assertEquals(web, pickPreferredRecentBook(listOf(volume, web, other), "だずん"))
        assertEquals(volume, pickPreferredRecentBook(listOf(volume, other), "だずん"))
        assertEquals(other, pickPreferredRecentBook(listOf(other), "missing-author"))
    }

    private fun book(
        url: String,
        origin: String,
        author: String,
        durChapterTime: Long = 1L,
    ) = Book(
        bookUrl = url,
        name = "想绑在我身边。",
        author = author,
        origin = origin,
        durChapterTime = durChapterTime,
    )
}