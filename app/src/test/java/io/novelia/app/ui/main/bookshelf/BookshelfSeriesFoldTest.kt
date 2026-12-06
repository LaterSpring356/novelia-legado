// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.main.bookshelf

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Test

class BookshelfSeriesFoldTest {
    @Test
    fun collapsedSeriesHidesItsMemberBooks() {
        val first = book("first")
        val second = book("second")
        val other = book("other")
        val series = series("Saga", first, second)

        val folded = foldSeriesBooks(
            books = listOf(first, other, second),
            series = listOf(series),
            expandedSeriesIds = emptySet(),
        )

        assertEquals(listOf("other"), folded.map { it.book.bookUrl })
    }

    @Test
    fun expandedSeriesMovesMembersToTheFrontInSeriesOrder() {
        val first = book("first")
        val second = book("second")
        val other = book("other")
        val series = series("Saga", second, first)

        val folded = foldSeriesBooks(
            books = listOf(first, other, second),
            series = listOf(series),
            expandedSeriesIds = setOf("Saga"),
        )

        assertEquals(listOf("second", "first", "other"), folded.map { it.book.bookUrl })
    }

    @Test
    fun booksWithoutSeriesRemainUnchanged() {
        val one = book("one")
        val two = book("two")

        val folded = foldSeriesBooks(listOf(one, two), emptyList(), emptySet())

        assertEquals(listOf("one", "two"), folded.map { it.book.bookUrl })
    }

    private fun book(url: String): BookUiItem = BookUiItem(
        book = io.novelia.app.data.entities.Book(url).toShelfItem(),
        displayTags = persistentListOf(),
    )

    private fun series(name: String, vararg books: BookUiItem) = BookshelfSeriesUi(
        name = name,
        cover = null,
        books = books.toList().toImmutableList(),
    )
}
