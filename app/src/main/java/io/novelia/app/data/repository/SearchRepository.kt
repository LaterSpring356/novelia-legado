package io.novelia.app.data.repository

import io.novelia.app.data.AppDatabase
import io.novelia.app.data.entities.SearchBook
import io.novelia.app.data.entities.SearchKeyword
import io.novelia.app.domain.usecase.BookShelfKey
import io.novelia.app.ui.main.bookshelf.BookShelfItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

interface SearchRepository {
    val bookshelfKeys: Flow<Set<BookShelfKey>>

    fun searchBookshelf(query: String): Flow<List<BookShelfItem>>
    fun searchHistory(query: String): Flow<List<SearchKeyword>>

    suspend fun saveSearchKeyword(keyword: String)
    suspend fun deleteSearchKeyword(item: SearchKeyword)
    suspend fun clearSearchKeywords()
    suspend fun saveSearchBooks(books: List<SearchBook>)
    suspend fun saveSearchBook(book: SearchBook)
}

class SearchRepositoryImpl(
    private val appDb: AppDatabase,
) : SearchRepository {

    override val bookshelfKeys: Flow<Set<BookShelfKey>> = appDb.bookDao.flowBookShelf().map { books ->
        books.filterNot { it.isNotShelf }
            .map { book -> BookShelfKey(book.name, book.author, book.bookUrl) }
            .toSet()
    }

    override fun searchBookshelf(query: String): Flow<List<BookShelfItem>> {
        val keyword = query.trim()
        return if (keyword.isBlank()) {
            flowOf(emptyList())
        } else {
            appDb.bookDao.flowBookShelfSearch(keyword)
        }
    }

    override fun searchHistory(query: String): Flow<List<SearchKeyword>> {
        val keyword = query.trim()
        return if (keyword.isBlank()) {
            appDb.searchKeywordDao.flowByTime()
        } else {
            appDb.searchKeywordDao.flowSearch(keyword)
        }
    }

    override suspend fun saveSearchKeyword(keyword: String): Unit = withContext(Dispatchers.IO) {
        val key = keyword.trim()
        if (key.isBlank()) return@withContext

        appDb.searchKeywordDao.get(key)?.let { history ->
            history.usage += 1
            history.lastUseTime = System.currentTimeMillis()
            appDb.searchKeywordDao.update(history)
        } ?: appDb.searchKeywordDao.insert(SearchKeyword(word = key, usage = 1))
    }

    override suspend fun deleteSearchKeyword(item: SearchKeyword): Unit =
        withContext(Dispatchers.IO) {
        appDb.searchKeywordDao.delete(item)
    }

    override suspend fun clearSearchKeywords(): Unit = withContext(Dispatchers.IO) {
        appDb.searchKeywordDao.deleteAll()
    }

    override suspend fun saveSearchBooks(books: List<SearchBook>): Unit =
        withContext(Dispatchers.IO) {
        if (books.isNotEmpty()) {
            appDb.searchBookDao.insert(books)
        }
    }

    override suspend fun saveSearchBook(book: SearchBook): Unit = withContext(Dispatchers.IO) {
        appDb.searchBookDao.insert(book)
    }
}

