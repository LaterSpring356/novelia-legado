package io.novelia.app.data.novelia

import io.novelia.app.data.dao.BookChapterDao
import io.novelia.app.data.dao.BookDao
import io.novelia.app.data.entities.Book
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.help.book.isNotShelf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.lang.reflect.Proxy

class NoveliaOfflineFavoriteTest {

    @Test
    fun `offline favorite inserts a shelf mirror with the selected folder`() = runTest {
        val inserted = mutableListOf<Book>()
        val repository = repository(existing = null, inserted = inserted)
        val summary = NoveliaBookSummary(stableId = "syosetu:1", title = "Offline")

        saveNoveliaOfflineFavorite(
            bookRepository = repository,
            summary = summary,
            kind = NoveliaContentKind.Web,
            favoredId = "folder-1",
        )

        assertEquals(1, inserted.size)
        assertEquals("folder-1", NoveliaShelfMerger.favoredIdOf(inserted.single()))
        assertFalse(inserted.single().isNotShelf)
    }

    @Test
    fun `offline favorite preserves existing reading progress`() = runTest {
        val url = NoveliaBookMirror.webBookUrl("syosetu", "1")
        val existing = Book(
            bookUrl = url,
            name = "Old title",
            author = "Author",
            durChapterIndex = 12,
            durChapterPos = 34,
            durChapterTitle = "Chapter",
        )
        val updated = mutableListOf<Book>()
        val repository = repository(existing = existing, updated = updated)

        saveNoveliaOfflineFavorite(
            bookRepository = repository,
            summary = NoveliaBookSummary(stableId = "syosetu:1", title = "New title"),
            kind = NoveliaContentKind.Web,
            favoredId = "default",
        )

        assertEquals(1, updated.size)
        assertEquals(12, updated.single().durChapterIndex)
        assertEquals(34, updated.single().durChapterPos)
        assertEquals("Chapter", updated.single().durChapterTitle)
    }

    private fun repository(
        existing: Book?,
        inserted: MutableList<Book> = mutableListOf(),
        updated: MutableList<Book> = mutableListOf(),
    ): BookRepository {
        val bookDao = Proxy.newProxyInstance(
            BookDao::class.java.classLoader,
            arrayOf(BookDao::class.java),
        ) { _, method, args ->
            when (method.name) {
                "getBook" -> if (args?.size == 1) existing else null
                "getMinOrder" -> -1
                "insert" -> {
                    @Suppress("UNCHECKED_CAST")
                    inserted += (args!![0] as Array<Book>).toList()
                    Unit
                }
                "update" -> {
                    @Suppress("UNCHECKED_CAST")
                    updated += (args!![0] as Array<Book>).toList()
                    Unit
                }
                else -> error("Unexpected BookDao method: ${method.name}")
            }
        } as BookDao
        val chapterDao = Proxy.newProxyInstance(
            BookChapterDao::class.java.classLoader,
            arrayOf(BookChapterDao::class.java),
        ) { _, method, _ ->
            error("Unexpected BookChapterDao method: ${method.name}")
        } as BookChapterDao
        return BookRepository(bookDao, chapterDao)
    }
}