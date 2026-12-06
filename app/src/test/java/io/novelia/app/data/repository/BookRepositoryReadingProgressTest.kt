// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository

import android.app.Application
import androidx.room.Room
import io.novelia.app.data.AppDatabase
import io.novelia.app.data.entities.Book
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class BookRepositoryReadingProgressTest {
    private lateinit var application: Application
    private lateinit var database: AppDatabase
    private lateinit var repository: BookRepository

    @Before
    fun setUp() {
        application = RuntimeEnvironment.getApplication()
        application.injectAsAppCtx()
        database = Room.inMemoryDatabaseBuilder(application, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BookRepository(database.bookDao, database.bookChapterDao, database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun savingMetadataPreservesDatabaseReadingProgress() = runTest {
        val original = Book(
            bookUrl = "novelia://web/book-1",
            name = "Old title",
            author = "Author",
            durChapterIndex = 4,
            durChapterPos = 120,
            durChapterTitle = "Chapter 5",
            durChapterTime = 123_456L,
        )
        database.bookDao.insert(original)

        val edited = original.copy(
            name = "Renamed title",
            durChapterIndex = 0,
            durChapterPos = 0,
            durChapterTitle = null,
            durChapterTime = 1L,
        )
        repository.savePreservingReadingProgress(edited)

        val saved = requireNotNull(database.bookDao.getBook(original.bookUrl))
        assertEquals("Renamed title", saved.name)
        assertEquals(4, saved.durChapterIndex)
        assertEquals(120, saved.durChapterPos)
        assertEquals("Chapter 5", saved.durChapterTitle)
        assertEquals(123_456L, saved.durChapterTime)
    }

    @Test
    fun sameNameAndAuthorCopiesUpdateOnlyTheRequestedBookUrl() = runTest {
        val first = Book(
            bookUrl = "novelia://web/copy-a",
            name = "Same title",
            author = "Same author",
            durChapterIndex = 2,
            durChapterTitle = "A chapter",
        )
        val second = Book(
            bookUrl = "novelia://web/copy-b",
            name = "Same title",
            author = "Same author",
            durChapterIndex = 7,
            durChapterTitle = "B chapter",
        )
        database.bookDao.insert(first, second)

        repository.savePreservingReadingProgress(first.copy(name = "Renamed copy A"))

        val savedFirst = requireNotNull(database.bookDao.getBook(first.bookUrl))
        val savedSecond = requireNotNull(database.bookDao.getBook(second.bookUrl))
        assertEquals("Renamed copy A", savedFirst.name)
        assertEquals(2, savedFirst.durChapterIndex)
        assertEquals("Same title", savedSecond.name)
        assertEquals(7, savedSecond.durChapterIndex)
        assertEquals("B chapter", savedSecond.durChapterTitle)
    }
}
