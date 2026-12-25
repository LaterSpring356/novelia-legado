// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.novelia

import io.novelia.app.data.entities.Book
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.utils.GSON
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoveliaReaderShelfTargetTest {

    @Test
    fun `web book prefers itself in account favorites`() {
        val url = NoveliaBookMirror.webBookUrl("syosetu", "n1")
        val target = resolveNoveliaReaderShelfTarget(
            Book(bookUrl = url, name = "Web", origin = NoveliaBookMirror.ORIGIN_WEB),
        )
        assertEquals(NoveliaReaderShelfTarget(url, NoveliaBookMirror.ORIGIN_WEB, NoveliaContentKind.Web), target)
    }

    @Test
    fun `wenku volume targets parent novel`() {
        val parentUrl = NoveliaBookMirror.wenkuBookUrl("123")
        val volume = Book(
            bookUrl = "file:///wenku/123/v1.epub",
            name = "Parent · Volume",
            origin = NoveliaBookMirror.ORIGIN_WENKU_VOLUME,
            variable = GSON.toJson(
                mapOf(
                    NoveliaBookMirror.VAR_PARENT_BOOK_URL to parentUrl,
                    NoveliaBookMirror.VAR_VOLUME_NOVEL_ID to "123",
                ),
            ),
        )
        val target = resolveNoveliaReaderShelfTarget(volume)
        assertEquals(
            NoveliaReaderShelfTarget(parentUrl, NoveliaBookMirror.ORIGIN_WENKU, NoveliaContentKind.Wenku),
            target,
        )
    }

    @Test
    fun `wenku volume derives parent url from novel id when parent variable is missing`() {
        val volume = Book(
            bookUrl = "file:///wenku/456/v1.epub",
            name = "Volume",
            origin = NoveliaBookMirror.ORIGIN_WENKU_VOLUME,
            variable = GSON.toJson(mapOf(NoveliaBookMirror.VAR_VOLUME_NOVEL_ID to "456")),
        )
        val target = resolveNoveliaReaderShelfTarget(volume)
        assertEquals(NoveliaBookMirror.wenkuBookUrl("456"), target?.bookUrl)
        assertEquals(NoveliaContentKind.Wenku, target?.kind)
    }

    @Test
    fun `wenku parent book prefers itself in account favorites`() {
        val url = NoveliaBookMirror.wenkuBookUrl("123")
        val target = resolveNoveliaReaderShelfTarget(
            Book(bookUrl = url, name = "Wenku", origin = NoveliaBookMirror.ORIGIN_WENKU),
        )
        assertEquals(
            NoveliaReaderShelfTarget(url, NoveliaBookMirror.ORIGIN_WENKU, NoveliaContentKind.Wenku),
            target,
        )
    }

    @Test
    fun `wenku volume without parent identity cannot resolve cloud target`() {
        val volume = Book(
            bookUrl = "file:///wenku/unknown/v1.epub",
            name = "Volume",
            origin = NoveliaBookMirror.ORIGIN_WENKU_VOLUME,
        )
        assertNull(resolveNoveliaReaderShelfTarget(volume))
    }

    @Test
    fun `unsupported origins keep legacy local behavior`() {
        val book = Book(bookUrl = "local://book", name = "Local", origin = "local")
        assertNull(resolveNoveliaReaderShelfTarget(book))
    }
}
