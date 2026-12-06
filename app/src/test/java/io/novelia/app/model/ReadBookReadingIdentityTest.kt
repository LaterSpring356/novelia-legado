// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.model

import io.novelia.app.data.entities.Book
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ReadBookReadingIdentityTest {
    private var previousBook: Book? = null

    @Before
    fun rememberCurrentBook() {
        previousBook = ReadBook.book
    }

    @After
    fun restoreCurrentBook() {
        ReadBook.book = previousBook
        ReadBook.chapterSize = 0
        ReadBook.simulatedChapterSize = 0
    }

    @Test
    fun sameNameAndAuthorWithDifferentUrlIsNotTheCurrentBook() {
        val current = Book(
            bookUrl = "novelia://web/current",
            name = "Same title",
            author = "Same author",
        )
        val otherCopy = Book(
            bookUrl = "novelia://web/other-copy",
            name = "Same title",
            author = "Same author",
        )
        ReadBook.book = current

        assertTrue(ReadBook.isCurrentBook(current))
        assertTrue(ReadBook.isCurrentBook(current.bookUrl))
        assertFalse(ReadBook.isCurrentBook(otherCopy))
        assertFalse(ReadBook.isCurrentBook(otherCopy.bookUrl))
    }

    @Test
    fun chapterRefreshUsesPreviousUrlWhenRuleRewritesCurrentBookUrl() {
        val original = Book(
            bookUrl = "novelia://web/old-url",
            name = "Book",
            author = "Author",
            totalChapterNum = 2,
        )
        ReadBook.book = original
        val rewritten = original.copy(
            bookUrl = "novelia://web/new-url",
            totalChapterNum = 9,
        )

        ReadBook.onChapterListUpdated(rewritten, original.bookUrl)

        assertSame(rewritten, ReadBook.book)
    }

    @Test
    fun chapterRefreshDoesNotReplaceCurrentBookWithSameNameCopy() {
        val current = Book(
            bookUrl = "novelia://web/current",
            name = "Same title",
            author = "Same author",
            totalChapterNum = 3,
        )
        val otherCopy = current.copy(
            bookUrl = "novelia://web/other-copy",
            totalChapterNum = 8,
        )
        ReadBook.book = current
        ReadBook.chapterSize = 3

        ReadBook.onChapterListUpdated(otherCopy)

        assertSame(current, ReadBook.book)
        assertTrue(ReadBook.chapterSize == 3)
    }
}
