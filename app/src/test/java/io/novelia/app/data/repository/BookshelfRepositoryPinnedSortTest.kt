package io.novelia.app.data.repository

import io.novelia.app.data.entities.BookGroup
import io.novelia.app.help.book.withPinnedVariable
import io.novelia.app.ui.main.bookshelf.BookShelfItem
import org.junit.Assert.assertEquals
import org.junit.Test

class BookshelfRepositoryPinnedSortTest {

    private val repo = BookshelfRepository()

    private fun item(
        url: String,
        name: String,
        durChapterTime: Long = 0L,
        latestChapterTime: Long = 0L,
        author: String = "",
        order: Int = 0,
        variable: String? = null,
    ) = BookShelfItem(
        bookUrl = url,
        name = name,
        author = author,
        origin = "",
        originName = "",
        coverUrl = null,
        customCoverUrl = null,
        durChapterTitle = null,
        durChapterTime = durChapterTime,
        durChapterPos = 0,
        latestChapterTitle = null,
        latestChapterTime = latestChapterTime,
        lastCheckCount = 0,
        totalChapterNum = 0,
        durChapterIndex = 0,
        type = 0,
        group = 0L,
        order = order,
        canUpdate = true,
        variable = variable,
    )

    @Test
    fun `pinned book sorts first regardless of sort mode`() {
        val pinned = item("a", "Alpha", durChapterTime = 100L, variable = withPinnedVariable(null, true))
        val normal = item("b", "Bravo", durChapterTime = 200L)
        val books = listOf(normal, pinned)

        // default sort (by durChapterTime, ascending): normal(200) would come first without pin
        val sorted = repo.sortBooks(books, null, sort = 0, sortOrder = 0)
        assertEquals("a", sorted.first().bookUrl)
    }

    @Test
    fun `pinned books maintain relative order among themselves`() {
        val pinned1 = item("a", "Alpha", durChapterTime = 100L, variable = withPinnedVariable(null, true))
        val pinned2 = item("b", "Bravo", durChapterTime = 50L, variable = withPinnedVariable(null, true))
        val normal = item("c", "Charlie", durChapterTime = 300L)
        val books = listOf(normal, pinned2, pinned1)

        // ascending by durChapterTime: pinned2(50) < pinned1(100) < normal(300)
        val sorted = repo.sortBooks(books, null, sort = 0, sortOrder = 0)
        assertEquals(listOf("b", "a", "c"), sorted.map { it.bookUrl })
    }

    @Test
    fun `no pinned books uses original sort`() {
        val b1 = item("a", "Alpha", durChapterTime = 300L)
        val b2 = item("b", "Bravo", durChapterTime = 100L)
        val books = listOf(b1, b2)

        val sorted = repo.sortBooks(books, null, sort = 0, sortOrder = 0)
        assertEquals(listOf("b", "a"), sorted.map { it.bookUrl })
    }

    @Test
    fun `removed comprehensive and author sorts fall back to reading time`() {
        val b1 = item(
            "a",
            "Alpha",
            durChapterTime = 300L,
            latestChapterTime = 1L,
            author = "Amy",
        )
        val b2 = item(
            "b",
            "Bravo",
            durChapterTime = 100L,
            latestChapterTime = 999L,
            author = "Zed",
        )
        val books = listOf(b1, b2)
        val byReadingTime = listOf("b", "a")

        assertEquals(byReadingTime, repo.sortBooks(books, null, sort = 4, sortOrder = 0).map { it.bookUrl })
        assertEquals(byReadingTime, repo.sortBooks(books, null, sort = 5, sortOrder = 0).map { it.bookUrl })
    }

    @Test
    fun `equal reading times keep a stable order when rows are reinserted`() {
        val a = item("a", "Alpha", durChapterTime = 100L)
        val b = item("b", "Bravo", durChapterTime = 100L)

        assertEquals(
            listOf("a", "b"),
            repo.sortBooks(listOf(b, a), null, sort = 0, sortOrder = 1).map { it.bookUrl },
        )
        assertEquals(
            listOf("a", "b"),
            repo.sortBooks(listOf(a, b), null, sort = 0, sortOrder = 1).map { it.bookUrl },
        )
    }
}
