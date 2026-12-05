// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.feature.reader.core.navigation

import io.novelia.app.data.entities.BookChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderInternalLinkResolverTest {

    private val chapters = listOf(
        chapter(0, "OEBPS/Text/part01.xhtml#ch1", "ch1"),
        chapter(1, "OEBPS/Text/part01.xhtml#ch2", "ch2"),
        chapter(2, "OEBPS/Text/part02.xhtml"),
    )

    @Test
    fun `relative chapter link resolves to its fragment chapter`() {
        assertEquals(
            1 to 0,
            ReaderInternalLinkResolver.resolve("part01.xhtml#ch2", chapters, currentChapterIndex = 0),
        )
    }

    @Test
    fun `fragment-only link resolves inside the current chapter file`() {
        assertEquals(
            0 to 0,
            ReaderInternalLinkResolver.resolve("#ch1", chapters, currentChapterIndex = 1),
        )
    }

    @Test
    fun `external and unsupported schemes do not become chapter jumps`() {
        assertNull(ReaderInternalLinkResolver.resolve("https://example.com", chapters, 0))
        assertNull(ReaderInternalLinkResolver.resolve("javascript:alert(1)", chapters, 0))
        assertEquals(
            ReaderInternalLinkResolver.LinkKind.EXTERNAL,
            ReaderInternalLinkResolver.classify("mailto:a@b"),
        )
    }

    private fun chapter(index: Int, url: String, fragment: String? = null) = BookChapter(
        index = index,
        url = url,
        bookUrl = "book",
        title = "chapter-$index",
        startFragmentId = fragment,
    )
}