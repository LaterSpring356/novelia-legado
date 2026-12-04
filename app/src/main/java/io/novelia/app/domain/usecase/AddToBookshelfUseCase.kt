package io.novelia.app.domain.usecase

import io.novelia.app.constant.BookType
import io.novelia.app.data.entities.SearchBook
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.domain.model.BookshelfConflict
import io.novelia.app.help.book.removeType

sealed interface AddToBookshelfResult {
    /** 已直接加入书架。 */
    data object Added : AddToBookshelfResult

    /** 发现疑似同一作品，需要用户先选择共存还是迁移。 */
    data class Conflict(val conflict: BookshelfConflict) : AddToBookshelfResult
}

class AddToBookshelfUseCase(
    private val bookRepository: BookRepository,
    private val findBookshelfConflictUseCase: FindBookshelfConflictUseCase,
) {

    suspend fun execute(book: SearchBook): AddToBookshelfResult {
        val b = book.toBook()
        findBookshelfConflictUseCase.execute(b)?.let { conflict ->
            return AddToBookshelfResult.Conflict(conflict)
        }
        b.removeType(BookType.notShelf)
        if (b.order == 0) {
            b.order = bookRepository.getMinOrder() - 1
        }
        bookRepository.insert(b)
        return AddToBookshelfResult.Added
    }
}
