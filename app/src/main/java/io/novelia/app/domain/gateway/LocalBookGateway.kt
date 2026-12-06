package io.novelia.app.domain.gateway

interface LocalBookGateway {
    suspend fun deleteBook(bookUrl: String, deleteOriginal: Boolean)
}

