package io.novelia.app.data.repository

import io.novelia.app.data.dao.BookDao
import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.WenkuLocalLifecycle
import io.novelia.app.data.novelia.WenkuVolumeBooks
import io.novelia.app.domain.gateway.WenkuCleanupGateway
import io.novelia.app.domain.model.UnfavoritedWenkuCleanupResult
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.isNotShelf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class WenkuCleanupRepository(
    private val bookDao: BookDao,
) : WenkuCleanupGateway {

    override suspend fun clearUnfavorited(): UnfavoritedWenkuCleanupResult = withContext(Dispatchers.IO) {
        val books = bookDao.getBooksByOrigins(
            listOf(
                NoveliaBookMirror.ORIGIN_WENKU,
                NoveliaBookMirror.ORIGIN_WENKU_VOLUME,
            )
        )
        val plan = WenkuLocalLifecycle.planUnfavoritedWenkuWipe(books.toLifecycleRefs())

        var parentCount = 0
        plan.parentBookUrls.forEach { bookUrl ->
            val parent = bookDao.getBook(bookUrl) ?: return@forEach
            if (parent.origin != NoveliaBookMirror.ORIGIN_WENKU || !parent.isNotShelf) {
                return@forEach
            }
            BookHelp.clearCache(parent)
            bookDao.delete(parent)
            parentCount++
        }

        val currentBooks = bookDao.getBooksByOrigins(
            listOf(
                NoveliaBookMirror.ORIGIN_WENKU,
                NoveliaBookMirror.ORIGIN_WENKU_VOLUME,
            )
        )
        val currentPlan = WenkuLocalLifecycle.planUnfavoritedWenkuWipe(currentBooks.toLifecycleRefs())

        var volumeCount = 0
        plan.novelIds.intersect(currentPlan.novelIds.toSet()).forEach { novelId ->
            volumeCount += WenkuVolumeBooks.deleteByNovelId(novelId)
        }

        UnfavoritedWenkuCleanupResult(
            parentCount = parentCount,
            volumeCount = volumeCount,
        )
    }

    private fun List<Book>.toLifecycleRefs(): List<WenkuLocalLifecycle.BookRef> = map { book ->
        WenkuLocalLifecycle.BookRef(
            bookUrl = book.bookUrl,
            origin = book.origin,
            isNotShelf = book.isNotShelf,
            novelId = book.getVariable(NoveliaBookMirror.VAR_VOLUME_NOVEL_ID).ifBlank { null },
            parentBookUrl = book.getVariable(NoveliaBookMirror.VAR_PARENT_BOOK_URL).ifBlank { null },
        )
    }
}
