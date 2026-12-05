package io.novelia.app.domain.usecase

import io.novelia.app.constant.BookType
import io.novelia.app.data.dao.BookChapterDao
import io.novelia.app.data.dao.BookDao
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.repository.ReadRecordRepository
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.removeType
import io.novelia.app.model.ReadBook
import kotlinx.coroutines.runBlocking

data class BookMigrationOptions(
    val migrateChapters: Boolean = true,
    val migrateReadingProgress: Boolean = true,
    val migrateGroup: Boolean = true,
    val migrateCover: Boolean = true,
    val migrateCategory: Boolean = true,
    val migrateRemark: Boolean = true,
    val migrateAuthor: Boolean = true,
    val migrateReadConfig: Boolean = true,
    val deleteDownloadedChapters: Boolean = false,
)

data class ReplaceShelfBookResult(
    val oldBookUrl: String,
    val book: Book,
)

class ReplaceShelfBookUseCase(
    private val bookDao: BookDao,
    private val bookChapterDao: BookChapterDao,
    private val readRecordRepository: ReadRecordRepository,
) {

    fun applyMigration(
        oldBook: Book,
        newBook: Book,
        chapters: List<BookChapter>,
        options: BookMigrationOptions,
    ): Book {
        oldBook.migrateInto(newBook, chapters, options)
        newBook.removeType(BookType.updateError)
        return newBook
    }

    fun changeTo(
        oldBook: Book,
        newBook: Book,
        chapters: List<BookChapter>,
        options: BookMigrationOptions,
    ): ReplaceShelfBookResult {
        val oldBookUrl = oldBook.bookUrl
        applyMigration(oldBook, newBook, chapters, options)
        if (options.deleteDownloadedChapters) {
            BookHelp.clearCache(oldBook)
        } else if (oldBook.bookUrl != newBook.bookUrl) {
            BookHelp.updateCacheFolder(oldBook, newBook)
        }
        bookChapterDao.delByBook(oldBook.bookUrl)
        bookDao.delete(oldBook)
        bookDao.insert(newBook)
        if (options.migrateChapters) {
            bookChapterDao.insert(*chapters.toTypedArray())
            ReadBook.onChapterListUpdated(newBook, oldBookUrl)
        }
        // 旧书已从书架删除，它的阅读会话必须跟着改挂到新副本，否则新副本的时长会从零开始。
        runBlocking { readRecordRepository.reassignBookReadSessions(oldBook, newBook) }
        return ReplaceShelfBookResult(oldBookUrl, newBook)
    }

}
