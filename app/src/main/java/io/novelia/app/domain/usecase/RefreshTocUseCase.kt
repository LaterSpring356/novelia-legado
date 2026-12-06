package io.novelia.app.domain.usecase

import io.novelia.app.constant.BookType
import io.novelia.app.data.entities.Book
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.addType
import io.novelia.app.help.book.removeType
import io.novelia.app.help.book.sync
import io.novelia.app.model.ReadBook
import io.novelia.app.model.webBook.NoveliaWebBook
import kotlinx.coroutines.ensureActive

class RefreshTocUseCase(
    private val bookRepository: BookRepository,
) {
    suspend fun execute(
        bookUrl: String,
        onSuccess: suspend (Book) -> Unit = {}
    ): Result<Unit> = kotlin.runCatching {
        val book = bookRepository.getBook(bookUrl) ?: throw Exception("Book not found")
        val oldBook = book.copy()
        if (book.tocUrl.isBlank()) {
            NoveliaWebBook.getBookInfo(book)
        }
        val toc = NoveliaWebBook.getChapterList(book)
        book.sync(oldBook)
        book.removeType(BookType.updateError)
        if (book.bookUrl == bookUrl) {
            bookRepository.update(book)
        } else {
            bookRepository.replace(oldBook, book)
            BookHelp.updateCacheFolder(oldBook, book)
        }
        bookRepository.deleteChaptersByBook(bookUrl)
        bookRepository.insertChapters(*toc.toTypedArray())
        ReadBook.onChapterListUpdated(book, bookUrl)
        onSuccess(book)
    }.onFailure {
        kotlin.coroutines.coroutineContext.ensureActive()
        bookRepository.getBook(bookUrl)?.let { book ->
            book.addType(BookType.updateError)
            bookRepository.update(book)
        }
    }
}

