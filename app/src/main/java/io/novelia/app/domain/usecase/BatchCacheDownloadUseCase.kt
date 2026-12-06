package io.novelia.app.domain.usecase

import io.novelia.app.domain.gateway.BookCacheDownloadGateway
import io.novelia.app.domain.model.CacheableBook
import io.novelia.app.domain.repository.BookDomainRepository
import io.novelia.app.model.cache.CacheDownloadRequest
import io.novelia.app.model.cache.CacheDownloadSource
import io.novelia.app.model.cache.ChapterSelection

class BatchCacheDownloadUseCase(
    private val bookRepository: BookDomainRepository,
    private val bookCacheDownloadGateway: BookCacheDownloadGateway
) {

    suspend fun execute(
        bookUrls: Set<String>,
        downloadAllChapters: Boolean,
        skipAudioBooks: Boolean = false
    ): Int {
        if (bookUrls.isEmpty()) return 0
        val requests = bookRepository.getCacheableBooks(bookUrls).mapNotNull { book ->
            createRequestIfNeeded(book, downloadAllChapters, skipAudioBooks)
        }
        bookCacheDownloadGateway.start(requests)
        return requests.size
    }

    private fun createRequestIfNeeded(
        book: CacheableBook,
        downloadAllChapters: Boolean,
        skipAudioBooks: Boolean
    ): CacheDownloadRequest? {
        if (book.isLocal) return null
        if (skipAudioBooks && book.isAudio) return null
        val startIndex = if (downloadAllChapters) 0 else book.durChapterIndex
        val endIndex = book.lastChapterIndex
        if (endIndex < startIndex) return null
        return CacheDownloadRequest(
            bookUrl = book.bookUrl,
            selection = ChapterSelection.Range(startIndex, endIndex),
            source = CacheDownloadSource.Batch,
        )
    }
}

