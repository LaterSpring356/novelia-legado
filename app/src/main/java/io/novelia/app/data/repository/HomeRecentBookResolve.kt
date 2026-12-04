package io.novelia.app.data.repository

import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror

internal fun pickPreferredRecentBook(books: List<Book>): Book? =
    books.minWithOrNull(
        compareBy<Book> { recentBookOriginRank(it.origin) }
            .thenByDescending { it.durChapterTime }
            .thenBy { it.bookUrl },
    )

internal fun recentBookOriginRank(origin: String): Int = when (origin) {
    NoveliaBookMirror.ORIGIN_WEB, NoveliaBookMirror.ORIGIN_WENKU -> 0
    NoveliaBookMirror.ORIGIN_WENKU_VOLUME -> 2
    else -> 1
}

internal fun resolveRecentBookCover(
    origin: String?,
    coverPath: String?,
    parentCoverPath: String? = null,
    volumeCovers: List<String?> = emptyList(),
): String? {
    if (origin == NoveliaBookMirror.ORIGIN_WEB) return null
    coverPath?.takeIf { it.isNotBlank() }?.let { return it }
    parentCoverPath?.takeIf { it.isNotBlank() }?.let { return it }
    return volumeCovers.firstOrNull { !it.isNullOrBlank() }
}

internal fun pickPreferredRecentBook(
    named: List<Book>,
    author: String,
): Book? {
    val matchedAuthor = named.filter { it.author == author }
    return pickPreferredRecentBook(matchedAuthor.ifEmpty { named })
}