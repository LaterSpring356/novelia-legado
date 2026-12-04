package io.novelia.app.data.repository

import io.novelia.app.data.dao.BookDao
import io.novelia.app.domain.gateway.LocalBookGateway
import io.novelia.app.model.localBook.LocalBook

class LocalBookRepository(
    private val bookDao: BookDao
) : LocalBookGateway {
    override suspend fun deleteBook(bookUrl: String, deleteOriginal: Boolean) {
        val book = bookDao.getBook(bookUrl) ?: return
        LocalBook.deleteBook(book, deleteOriginal)
    }
}

