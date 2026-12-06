package io.novelia.app.domain.usecase

import io.novelia.app.domain.gateway.LocalBookGateway
import io.novelia.app.domain.model.BookGroupAssignment
import io.novelia.app.domain.model.CacheableBook
import io.novelia.app.domain.model.DeletableBook
import io.novelia.app.domain.repository.BookDomainRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DeleteBooksUseCaseTest {

    @Test
    fun `local delete does not unfavorite cloud books`() = runTest {
        val repo = RecordingBookRepo(
            listOf(
                DeletableBook("local", "loc_book", isLocal = true),
                DeletableBook("cloud", "novelia_web", isLocal = false),
            )
        )
        val local = RecordingLocalBookGateway()
        val deleted = DeleteBooksUseCase(repo, local)
            .execute(setOf("local", "cloud"), deleteOriginal = false)
        assertEquals(listOf("local", "cloud"), deleted)
        assertEquals(listOf("local"), local.deleted)
        assertEquals(setOf("local", "cloud"), repo.deletedBooks)
        assertEquals(listOf("local", "cloud"), repo.deletedChapters)
    }

    private class RecordingBookRepo(
        private val books: List<DeletableBook>,
    ) : BookDomainRepository {
        val deletedBooks = mutableSetOf<String>()
        val deletedChapters = mutableListOf<String>()

        override suspend fun getCacheableBooks(bookUrls: Set<String>): List<CacheableBook> = emptyList()
        override suspend fun getDeletableBooks(bookUrls: Set<String>): List<DeletableBook> =
            books.filter { it.bookUrl in bookUrls }
        override suspend fun getBookGroupAssignments(bookUrls: Set<String>): List<BookGroupAssignment> = emptyList()
        override suspend fun updateBookGroups(assignments: List<BookGroupAssignment>) = Unit
        override suspend fun removeGroupFromBooks(groupId: Long) = Unit
        override suspend fun deleteBooks(bookUrls: Set<String>) {
            deletedBooks += bookUrls
        }
        override suspend fun deleteChaptersByBook(bookUrl: String) {
            deletedChapters += bookUrl
        }
    }

    private class RecordingLocalBookGateway : LocalBookGateway {
        val deleted = mutableListOf<String>()
        override suspend fun deleteBook(bookUrl: String, deleteOriginal: Boolean) {
            deleted += bookUrl
        }
    }

}
