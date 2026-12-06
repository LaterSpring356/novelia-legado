package io.novelia.app.ui.book.cache.manage

import android.app.Application
import androidx.room.Room
import io.novelia.app.constant.BookType
import io.novelia.app.data.AppDatabase
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.repository.BookCacheMaintenanceRepository
import io.novelia.app.help.book.BookHelp
import io.novelia.app.model.ReadBook
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CacheMaintenanceRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: BookCacheMaintenanceRepository
    private lateinit var book: Book

    @Before
    fun setUp() {
        val application = RuntimeEnvironment.getApplication()
        application.injectAsAppCtx()
        db = Room.inMemoryDatabaseBuilder(application, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BookCacheMaintenanceRepository(db.bookDao, db.bookChapterDao)
        book = Book(
            bookUrl = "https://example.test/book/cache-maintenance",
            tocUrl = "https://example.test/book/cache-maintenance",
            origin = "test",
            originName = "Test",
            name = "Cache maintenance",
            author = "Tester",
            type = BookType.text,
            durChapterIndex = 0,
            durChapterPos = 123,
        )
        db.bookDao.insert(book)
    }

    @After
    fun tearDown() {
        ReadBook.book = null
        db.close()
        bookDir().deleteRecursively()
    }

    @Test
    fun `scan and delete cover nb tracks directories and images safely`() = runBlocking {
        val liveChapter = chapter(index = 0, title = "live")
        db.bookChapterDao.insert(liveChapter)
        val liveSubject = liveChapter.getFileName().substringBeforeLast('.')
        val orphanChapter = chapter(index = 7, title = "orphan")
        val orphanSubject = orphanChapter.getFileName().substringBeforeLast('.')

        writeFile("$liveSubject.nb", "live")
        writeFile("$liveSubject.novelia.tracks.json", "{}")
        writeFile("$orphanSubject.nb", "orphan text")
        writeFile("$orphanSubject.novelia.tracks.json", "{}")
        File(bookDir(), orphanSubject).mkdirs()
        File(bookDir(), "$orphanSubject/images").mkdirs()
        File(bookDir(), "$orphanSubject/images/0.jpg").writeText("image")
        File(bookDir(), "images").mkdirs()

        val group = repository.scanOrphanedChapters().single()
        assertEquals(
            setOf("$orphanSubject.nb", "$orphanSubject.novelia.tracks.json", orphanSubject),
            group.entryNames.toSet(),
        )
        assertTrue(group.containsImages)
        assertTrue(group.bytes > 0)

        val deleted = repository.deleteOrphanedChapters(book.bookUrl, group.entryNames.toSet())
        assertEquals(3, deleted.deletedEntries)
        assertFalse(File(bookDir(), "$orphanSubject.nb").exists())
        assertFalse(File(bookDir(), "$orphanSubject.novelia.tracks.json").exists())
        assertFalse(File(bookDir(), orphanSubject).exists())
        assertTrue(File(bookDir(), "$liveSubject.nb").exists())
        assertTrue(File(bookDir(), "$liveSubject.novelia.tracks.json").exists())
        assertTrue(File(bookDir(), "images").exists())
    }

    @Test
    fun `delete rechecks the current toc`() = runBlocking {
        db.bookChapterDao.insert(chapter(index = 0, title = "stable"))
        val revived = chapter(index = 4, title = "revived")
        val revivedSubject = revived.getFileName().substringBeforeLast('.')
        writeFile("$revivedSubject.nb", "now legal")

        val group = repository.scanOrphanedChapters().single()
        db.bookChapterDao.insert(revived)
        val deleted = repository.deleteOrphanedChapters(book.bookUrl, group.entryNames.toSet())

        assertEquals(0, deleted.deletedEntries)
        assertTrue(File(bookDir(), "$revivedSubject.nb").exists())
    }

    @Test
    fun `busy book is skipped by scan and delete`() = runBlocking {
        writeFile("00009-orphan.nb", "orphan")
        ReadBook.book = book

        assertTrue(repository.scanOrphanedChapters().isEmpty())
        val deleted = repository.deleteOrphanedChapters(book.bookUrl, setOf("00009-orphan.nb"))
        assertEquals(1, deleted.skippedBooks)
        assertTrue(File(bookDir(), "00009-orphan.nb").exists())
    }

    @Test
    fun `recount writes chapter and book only when every chapter is solved`() = runBlocking {
        val first = chapter(index = 0, title = "first")
        val second = chapter(index = 1, title = "second")
        db.bookChapterDao.insert(first, second)
        writeFile(first.getFileName(), "<p>first chapter text</p>")

        val target = repository.scanRecountTargets().single()
        assertEquals(1, target.recountableChapters)
        assertEquals(1, target.unsolvedChapters)

        val partial = repository.recountWordCounts(setOf(book.bookUrl))
        assertEquals(1, partial.updatedChapters)
        assertEquals(0, partial.updatedBooks)
        assertNull(db.bookDao.getBook(book.bookUrl)?.wordCount)
        assertNotNull(db.bookChapterDao.getChapter(book.bookUrl, 0)?.wordCount)

        writeFile(second.getFileName(), "<p>second chapter text</p>")
        val complete = repository.recountWordCounts(setOf(book.bookUrl))
        assertEquals(1, complete.updatedChapters)
        assertEquals(1, complete.updatedBooks)
        assertNotNull(db.bookDao.getBook(book.bookUrl)?.wordCount)
        assertEquals(123, db.bookDao.getBook(book.bookUrl)?.durChapterPos)
    }

    @Test
    fun `cancel before recount stops chapter writes`() = runBlocking {
        val chapters = (0..8).map { index -> chapter(index, "chapter $index") }
        db.bookChapterDao.insert(*chapters.toTypedArray())
        chapters.forEach { chapter ->
            writeFile(chapter.getFileName(), "<p>${chapter.title} content</p>")
        }

        var job: Job? = null
        job = launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            repository.recountWordCounts(setOf(book.bookUrl)) { _, _ -> job?.cancel() }
        }
        job.start()
        job.join()

        assertTrue(job.isCancelled)
        assertNull(db.bookChapterDao.getChapter(book.bookUrl, 0)?.wordCount)
        assertNull(db.bookDao.getBook(book.bookUrl)?.wordCount)
    }

    @Test
    fun `recovery preview maps an orphan to the current renamed chapter`() = runBlocking {
        val current = chapter(index = 7, title = "renamed")
        db.bookChapterDao.insert(current)
        val oldChapter = chapter(index = 7, title = "old title")
        val orphanName = oldChapter.getFileName()
        writeFile(orphanName, "cached body")

        val preview = repository.previewOrphanRecovery(book.bookUrl, setOf(orphanName))
        val item = preview.items.single()
        assertEquals(7, item.chapterIndex)
        assertEquals("renamed", item.chapterTitle)
        assertFalse(item.conflict)
        assertEquals("cached body", item.sourcePreview)

        val recovered = repository.recoverOrphanedChapters(book.bookUrl, setOf(orphanName))
        assertEquals(1, recovered.restoredEntries)
        assertEquals(0, recovered.skippedConflicts)
        assertEquals("cached body", File(bookDir(), current.getFileName()).readText())
        assertFalse(File(bookDir(), orphanName).exists())
    }

    @Test
    fun `recovery never overwrites an existing target`() = runBlocking {
        val current = chapter(index = 3, title = "current")
        db.bookChapterDao.insert(current)
        writeFile(current.getFileName(), "new body")
        val oldChapter = chapter(index = 3, title = "old")
        val orphanName = oldChapter.getFileName()
        writeFile(orphanName, "old body")

        val preview = repository.previewOrphanRecovery(book.bookUrl, setOf(orphanName))
        val item = preview.items.single()
        assertTrue(item.conflict)
        assertFalse(item.identical)

        val recovered = repository.recoverOrphanedChapters(book.bookUrl, setOf(orphanName))
        assertEquals(0, recovered.restoredEntries)
        assertEquals(1, recovered.skippedConflicts)
        assertEquals("new body", File(bookDir(), current.getFileName()).readText())
        assertEquals("old body", File(bookDir(), orphanName).readText())
    }

    private fun chapter(index: Int, title: String) = BookChapter(
        url = "https://example.test/chapter/$index",
        title = title,
        bookUrl = book.bookUrl,
        index = index,
    )

    private fun bookDir(): File = File(BookHelp.cachePath, book.getFolderName())

    private fun writeFile(name: String, content: String) {
        val file = File(bookDir(), name)
        file.parentFile?.mkdirs()
        file.writeText(content)
    }
}
