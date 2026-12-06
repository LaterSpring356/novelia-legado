package io.novelia.app.model.cache

import io.novelia.app.constant.BookType
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.novelia.NoveliaBookMirror
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BookInfoMemoryCacheTest {

    @Test
    fun `unshelved novelia cloud book is cached with chapters`() {
        val cache = BookInfoMemoryCache()
        val book = Book(
            bookUrl = NoveliaBookMirror.webBookUrl("syosetu", "n123"),
            tocUrl = NoveliaBookMirror.webBookUrl("syosetu", "n123"),
            origin = NoveliaBookMirror.ORIGIN_WEB,
            name = "雲の上",
            intro = "intro",
            variable = """{"${NoveliaBookMirror.VAR_POINTS}":"12"}""",
        )
        val chapters = listOf(
            BookChapter(url = "chapter/1", title = "1", bookUrl = book.bookUrl, index = 0),
        )

        cache.putBook(book)
        cache.putChapters(book.bookUrl, chapters)

        val cached = cache.get(book.bookUrl)
        assertNotNull(cached)
        assertEquals(book.name, cached!!.book.name)
        assertEquals(book.intro, cached.book.intro)
        assertEquals(book.variable, cached.book.variable)
        assertEquals(1, cached.chapters?.size)
        assertEquals("1", cached.chapters?.single()?.title)
    }

    @Test
    fun `unshelved wenku book caches empty chapter list`() {
        val cache = BookInfoMemoryCache()
        val book = Book(
            bookUrl = NoveliaBookMirror.wenkuBookUrl("abc"),
            origin = NoveliaBookMirror.ORIGIN_WENKU,
            name = "文库",
        )

        cache.putBook(book)
        cache.putChapters(book.bookUrl, emptyList())

        val cached = cache.get(book.bookUrl)
        assertNotNull(cached)
        assertEquals(emptyList<BookChapter>(), cached!!.chapters)
    }

    @Test
    fun `empty url and web file are not cached`() {
        val cache = BookInfoMemoryCache()
        cache.putBook(Book(bookUrl = "", name = "missing"))
        cache.putBook(
            Book(
                bookUrl = "https://example.com/file.epub",
                name = "file",
                type = BookType.webFile,
            ),
        )

        assertNull(cache.get(""))
        assertNull(cache.get("https://example.com/file.epub"))
    }
}