package io.novelia.app.data.repository

import io.novelia.app.data.dao.BookDao
import io.novelia.app.domain.gateway.BookCacheCleanupGateway
import io.novelia.app.help.book.BookHelp

class BookCacheCleanupRepository(
    private val bookDao: BookDao
) : BookCacheCleanupGateway {

    override fun clearAll() {
        BookHelp.clearCache()
    }

    override suspend fun clear(bookUrl: String): Boolean {
        val book = bookDao.getBook(bookUrl) ?: return false
        BookHelp.clearCache(book)
        return true
    }
}

