package io.novelia.app.help.config

import io.novelia.app.constant.BookType
import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 主接缝：Novelia 作品身份与 purge 保留规则（票 01）。
 */
class NoveliaRetentionPolicyTest {

    @Test
    fun `product shelf origins are web and wenku only`() {
        assertTrue(NoveliaBookMirror.isProductShelfOrigin(NoveliaBookMirror.ORIGIN_WEB))
        assertTrue(NoveliaBookMirror.isProductShelfOrigin(NoveliaBookMirror.ORIGIN_WENKU))
        assertFalse(NoveliaBookMirror.isProductShelfOrigin(NoveliaBookMirror.ORIGIN_WENKU_VOLUME))
        assertFalse(NoveliaBookMirror.isProductShelfOrigin(BookType.localTag))
        assertFalse(NoveliaBookMirror.isProductShelfOrigin("https://example.com/source"))
    }

    @Test
    fun `technical volume origin is wenku volume only`() {
        assertTrue(NoveliaBookMirror.isTechnicalVolumeOrigin(NoveliaBookMirror.ORIGIN_WENKU_VOLUME))
        assertFalse(NoveliaBookMirror.isTechnicalVolumeOrigin(NoveliaBookMirror.ORIGIN_WENKU))
        assertFalse(NoveliaBookMirror.isTechnicalVolumeOrigin(BookType.localTag))
    }

    @Test
    fun `purge retains novelia product books and technical volumes`() {
        assertTrue(isSupported(book(NoveliaBookMirror.ORIGIN_WEB)))
        assertTrue(isSupported(book(NoveliaBookMirror.ORIGIN_WENKU)))
        assertTrue(
            isSupported(
                book(
                    origin = NoveliaBookMirror.ORIGIN_WENKU_VOLUME,
                    type = BookType.text or BookType.local or BookType.notShelf,
                ),
            ),
        )
    }

    @Test
    fun `purge removes independent local books`() {
        assertFalse(
            isSupported(
                book(origin = BookType.localTag, type = BookType.text or BookType.local),
            ),
        )
        assertFalse(
            isSupported(
                book(
                    origin = BookType.webDavTag + "https://dav.example/a.epub",
                    type = BookType.text or BookType.local,
                ),
            ),
        )
    }

    @Test
    fun `purge removes non-novelia book-source books`() {
        assertFalse(
            isSupported(
                book(origin = "https://legacy.example/source", type = BookType.text),
            ),
        )
    }

    private fun isSupported(book: Book) = NoveliaBookMirror.isRetainedThroughPurge(book.origin)

    private fun book(origin: String, type: Int = BookType.text): Book =
        Book(
            bookUrl = "url-$origin",
            name = "n",
            origin = origin,
            originName = "o",
            type = type,
        )
}