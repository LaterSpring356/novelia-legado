package io.novelia.app.data.repository

import io.novelia.app.data.AppDatabase
import io.novelia.app.data.appDb
import io.novelia.app.data.dao.BookChapterDao
import io.novelia.app.data.dao.BookDao
import io.novelia.app.data.dao.GroupBookCount
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.entities.ShelfBookSummary
import io.novelia.app.help.book.applyTagGroupRulesForBook
import io.novelia.app.ui.main.bookshelf.BookShelfItem
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

class BookRepository(
    private val bookDao: BookDao,
    private val bookChapterDao: BookChapterDao,
    private val database: AppDatabase? = null,
) {
    private val databaseOrAppDb: AppDatabase
        get() = database ?: appDb

    fun flowChapters(bookUrl: String): Flow<List<BookChapter>> =
        bookChapterDao.getChapterListFlow(bookUrl).distinctUntilChanged()

    /** Read the latest config in the transaction; never overwrite playback progress. */
    suspend fun setTtsEngine(bookUrl: String, japanese: Boolean, value: String?): Book? =
        withContext(Dispatchers.IO) {
            databaseOrAppDb.withTransaction {
                val book = bookDao.getBook(bookUrl) ?: return@withTransaction null
                val config = (book.readConfig ?: Book.ReadConfig()).copy()
                if (japanese) config.ttsEngineJp = value else config.ttsEngine = value
                bookDao.updateReadConfig(bookUrl, config)
                book.copy(readConfig = config)
            }
        }

    fun getAllBooks(): Flow<List<Book>> {
        return bookDao.flowAll()
    }

    fun flowShelfBookUrls(origins: List<String>): Flow<List<String>> =
        bookDao.flowShelfBookUrls(origins).distinctUntilChanged()

    suspend fun getBookCoverByNameAndAuthor(bookName: String, bookAuthor: String): String? {
        return withContext(Dispatchers.IO) {
            bookDao.getBook(bookName, bookAuthor)?.getDisplayCover()
        }
    }

    suspend fun getChapterTitle(bookName: String, bookAuthor: String, chapterIndex: Int): String? {
        return withContext(Dispatchers.IO) {
            val book = bookDao.getBook(bookName, bookAuthor)
            val bookUrl = book?.bookUrl
            if (bookUrl.isNullOrEmpty()) return@withContext null

            bookChapterDao.getChapterTitleByUrlAndIndex(bookUrl, chapterIndex)
        }
    }

    suspend fun getBook(bookUrl: String): Book? {
        return withContext(Dispatchers.IO) {
            bookDao.getBook(bookUrl)
        }
    }

    /** 最近阅读的一本书（私密闸门与阅读器用同一回退规则，上游 7b1e90e02a） */
    suspend fun getLastReadBook(): Book? {
        return withContext(Dispatchers.IO) {
            bookDao.lastReadBook
        }
    }

    /** 书架轻量投影（上游 be4c339caf）：加入书架查重用，避免整本实体入内存。 */
    suspend fun getShelfBookSummaries(): List<ShelfBookSummary> {
        return withContext(Dispatchers.IO) {
            bookDao.getShelfBookSummaries()
        }
    }

    suspend fun getBook(name: String, author: String): Book? {
        return withContext(Dispatchers.IO) {
            bookDao.getBook(name, author)
        }
    }

    /**
     * 元数据保存与阅读进度写入可能并发。
     * 在同一事务内按 bookUrl 重读，保留数据库中最新的阅读进度。
     */
    suspend fun savePreservingReadingProgress(book: Book) = withContext(Dispatchers.IO) {
        databaseOrAppDb.withTransaction {
            bookDao.getBook(book.bookUrl)?.let { saved ->
                book.durChapterIndex = saved.durChapterIndex
                book.durChapterPos = saved.durChapterPos
                book.durChapterTitle = saved.durChapterTitle
                book.durChapterTime = saved.durChapterTime
            }
            applyTagGroupRulesForBook(book, databaseOrAppDb)
            if (bookDao.has(book.bookUrl)) {
                bookDao.update(book)
            } else {
                book.stampAddedAtIfMissing()
                bookDao.insert(book)
            }
        }
    }

    suspend fun findPreferred(name: String, author: String): Book? {
        return withContext(Dispatchers.IO) {
            pickPreferredRecentBook(
                named = bookDao.findByName(name),
                author = author,
            )
        }
    }

    fun flowBookShelfByGroup(groupId: Long): Flow<List<BookShelfItem>> {
        return bookDao.flowBookShelfByGroup(groupId)
    }

    fun flowSystemGroupCounts(): Flow<List<GroupBookCount>> {
        return bookDao.flowSystemGroupCounts()
    }

    fun flowAllBookShelfCount(): Flow<Int> {
        return bookDao.flowAllBookShelfCount()
    }

    fun flowUserGroupBookCount(groupId: Long): Flow<Int> {
        return bookDao.flowUserGroupBookCount(groupId)
    }

    fun flowGroupPreview(groupId: Long): Flow<List<BookShelfItem>> {
        return bookDao.flowGroupPreview(groupId)
    }

    suspend fun getChapterCount(bookUrl: String): Int {
        return withContext(Dispatchers.IO) {
            bookChapterDao.getChapterCount(bookUrl)
        }
    }

    suspend fun getVolumeCount(bookUrl: String): Int {
        return withContext(Dispatchers.IO) {
            bookChapterDao.getVolumeCount(bookUrl)
        }
    }

    suspend fun update(vararg book: Book) {
        withContext(Dispatchers.IO) {
            bookDao.update(*book)
        }
    }

    suspend fun getMinOrder(): Int {
        return withContext(Dispatchers.IO) {
            bookDao.minOrder
        }
    }

    /** 单列更新，避免用详情页快照覆盖阅读器并发保存的进度。 */
    suspend fun setReadRecordDisabled(bookUrl: String, disabled: Boolean): Book? =
        withContext(Dispatchers.IO) {
            appDb.withTransaction {
                bookDao.setReadRecordDisabled(bookUrl, disabled)
                bookDao.getBook(bookUrl)
            }
        }

    suspend fun insert(vararg book: Book) {
        if (book.isEmpty()) return
        val now = System.currentTimeMillis()
        book.forEach { it.stampAddedAtIfMissing(now) }
        withContext(Dispatchers.IO) {
            bookDao.insert(*book)
        }
    }

    suspend fun delete(vararg book: Book) {
        withContext(Dispatchers.IO) {
            bookDao.delete(*book)
        }
    }

    suspend fun getBooksByOrigins(origins: List<String>): List<Book> {
        return withContext(Dispatchers.IO) {
            bookDao.getBooksByOrigins(origins)
        }
    }

    suspend fun insertChapters(vararg chapters: BookChapter) {
        withContext(Dispatchers.IO) {
            bookChapterDao.insert(*chapters)
        }
    }

    suspend fun getHasUpdateBooks(): List<Book> {
        return withContext(Dispatchers.IO) {
            bookDao.hasUpdateBooks
        }
    }

    suspend fun replace(oldBook: Book, newBook: Book) {
        withContext(Dispatchers.IO) {
            bookDao.replace(oldBook, newBook)
        }
    }

    suspend fun deleteChaptersByBook(bookUrl: String) {
        withContext(Dispatchers.IO) {
            bookChapterDao.delByBook(bookUrl)
        }
    }

    /**
     * Apply multiple shelf merge plans in a single Room transaction so observers
     * invalidate once instead of once per insert/update/delete batch.
     */
    suspend fun applyShelfMergePlans(
        plans: List<Triple<List<Book>, List<Book>, List<Book>>>,
        onBeforeDelete: ((Book) -> Unit)? = null,
    ) {
        if (plans.all { (i, u, d) -> i.isEmpty() && u.isEmpty() && d.isEmpty() }) return
        withContext(Dispatchers.IO) {
            appDb.withTransaction {
                for ((inserts, updates, deletes) in plans) {
                    for (book in deletes) {
                        onBeforeDelete?.invoke(book)
                        bookChapterDao.delByBook(book.bookUrl)
                    }
                    if (deletes.isNotEmpty()) {
                        bookDao.delete(*deletes.toTypedArray())
                    }
                    if (inserts.isNotEmpty()) {
                        val now = System.currentTimeMillis()
                        inserts.forEach { it.stampAddedAtIfMissing(now) }
                        bookDao.insert(*inserts.toTypedArray())
                    }
                    if (updates.isNotEmpty()) {
                        bookDao.update(*updates.toTypedArray())
                    }
                }
            }
        }
    }

}

