package io.novelia.app.domain.usecase

import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.ShelfBookSummary
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.domain.model.BookMatchKey
import io.novelia.app.domain.model.BookshelfConflict
import io.novelia.app.domain.model.ConflictBookSummary
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 加入书架前的重复检测（上游 be4c339caf）。
 *
 * 判定规则：
 * - 书名经 [BookMatchKey.of] 规范化后相同；
 * - 作者经规范化后相同；任一方作者为空时视为疑似，仅按书名判定；
 * - 已下架的作品（带 notShelf 标记）不算冲突（由 DAO 过滤）。
 */
class FindBookshelfConflictUseCase(
    private val bookRepository: BookRepository,
) {

    suspend fun execute(incoming: Book): BookshelfConflict? = withContext(Dispatchers.IO) {
        val name = BookMatchKey.of(incoming.name)
        val author = BookMatchKey.of(incoming.author)
        if (name.isBlank()) return@withContext null
        val candidates = bookRepository.getShelfBookSummaries()
            .filter { it.bookUrl != incoming.bookUrl }
            .filter { BookMatchKey.of(it.name) == name }
            .filter { BookMatchKey.authorCompatible(author, BookMatchKey.of(it.author)) }
            .sortedByDescending { it.durChapterTime }
            .map { it.toConflictSummary() }
        if (candidates.isEmpty()) return@withContext null
        BookshelfConflict(
            incoming = incoming.toConflictSummary(),
            candidates = candidates.toImmutableList(),
        )
    }

    private fun Book.toConflictSummary() = ConflictBookSummary(
        bookUrl = bookUrl,
        name = name,
        author = author,
        coverUrl = coverUrl,
        customCoverUrl = customCoverUrl,
        origin = origin,
        sourceName = originName.ifBlank { origin },
        totalChapterNum = totalChapterNum,
        latestChapterTitle = latestChapterTitle,
    )

    private fun ShelfBookSummary.toConflictSummary() = ConflictBookSummary(
        bookUrl = bookUrl,
        name = name,
        author = author,
        coverUrl = coverUrl,
        customCoverUrl = customCoverUrl,
        origin = origin,
        sourceName = originName.ifBlank { origin },
        totalChapterNum = totalChapterNum,
        latestChapterTitle = latestChapterTitle,
    )
}
