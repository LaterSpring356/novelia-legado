package io.novelia.app.domain.usecase

import io.novelia.app.domain.repository.BookDomainRepository

class RemoveBookGroupAssignmentUseCase(
    private val bookRepository: BookDomainRepository
) {

    suspend fun execute(groupId: Long) {
        bookRepository.removeGroupFromBooks(groupId)
    }
}

