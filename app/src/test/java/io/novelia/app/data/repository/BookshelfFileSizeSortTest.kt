// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository

import io.novelia.app.constant.BookType
import io.novelia.app.ui.main.bookshelf.BookShelfItem
import org.junit.Assert.assertEquals
import org.junit.Test

class BookshelfFileSizeSortTest {

    private val repository = BookshelfRepository()

    @Test
    fun `file size sort puts largest local books first by default descending`() {
        val books = listOf(book("small", 100), book("unknown", null), book("large", 300))

        val sorted = repository.sortBooks(books, group = null, sort = 6, sortOrder = 1)

        assertEquals(listOf("large", "small", "unknown"), sorted.map { it.bookUrl })
    }

    @Test
    fun `file size sort supports ascending and keeps unknown last`() {
        val books = listOf(book("small", 100), book("unknown", null), book("large", 300))

        val sorted = repository.sortBooks(books, group = null, sort = 6, sortOrder = 0)

        assertEquals(listOf("small", "large", "unknown"), sorted.map { it.bookUrl })
    }

    private fun book(name: String, size: Long?): BookShelfItem = BookShelfItem(
        bookUrl = name,
        name = name,
        author = "",
        origin = "",
        originName = "",
        coverUrl = null,
        customCoverUrl = null,
        durChapterTitle = null,
        durChapterTime = 0,
        durChapterPos = 0,
        latestChapterTitle = null,
        latestChapterTime = 0,
        lastCheckCount = 0,
        totalChapterNum = 1,
        durChapterIndex = 0,
        type = BookType.local,
        group = 0,
        order = 0,
        localFileSize = size,
    )
}