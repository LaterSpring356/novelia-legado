// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.domain.usecase

import androidx.room.withTransaction
import io.novelia.app.data.appDb
import io.novelia.app.data.dao.BookDao
import io.novelia.app.data.dao.BookSeriesAssignment
import io.novelia.app.data.dao.BookSeriesDao
import io.novelia.app.data.entities.BookSeries
import kotlinx.coroutines.flow.Flow

/** 书架手动系列收纳。系列名是主键；所有跨表变更在单个 Room 事务中完成。 */
class BookshelfSeriesUseCase(
    private val seriesDao: BookSeriesDao,
    private val bookDao: BookDao,
) {
    fun observeSeries(): Flow<List<BookSeries>> = seriesDao.flowAll()

    fun observeAssignments(): Flow<List<BookSeriesAssignment>> = bookDao.flowSeriesAssignments()

    suspend fun createSeries(
        rawName: String,
        bookUrls: Collection<String>,
        cover: String?,
    ): String {
        val name = normalizeName(rawName)
        require(name.isNotEmpty()) { "Series name is empty" }
        require(bookUrls.isNotEmpty()) { "Series must contain at least one book" }
        appDb.withTransaction {
            val existing = seriesDao.get(name)
            seriesDao.insert(existing?.copy(cover = existing.cover ?: cover) ?: BookSeries(name, cover))
            var order = bookDao.nextSeriesOrder(name)
            bookUrls.distinct().forEach { url ->
                bookDao.assignBookToSeries(url, name, order++)
            }
        }
        return name
    }

    suspend fun renameSeries(oldName: String, rawNewName: String): String {
        val newName = normalizeName(rawNewName)
        require(newName.isNotEmpty()) { "Series name is empty" }
        if (newName == oldName) return newName
        appDb.withTransaction {
            val old = seriesDao.get(oldName) ?: return@withTransaction
            require(seriesDao.get(newName) == null) { "Series already exists" }
            seriesDao.insert(old.copy(name = newName))
            bookDao.renameSeriesReferences(oldName, newName)
            seriesDao.delete(old)
        }
        return newName
    }

    suspend fun dissolveSeries(name: String) {
        appDb.withTransaction {
            val series = seriesDao.get(name) ?: return@withTransaction
            bookDao.clearSeries(name)
            seriesDao.delete(series)
        }
    }

    suspend fun removeBooksFromSeries(bookUrls: Collection<String>) {
        val urls = bookUrls.distinct()
        if (urls.isEmpty()) return
        bookDao.clearSeriesForBooks(urls)
    }

    suspend fun setCover(name: String, cover: String?) {
        seriesDao.setCover(name, cover)
    }

    private fun normalizeName(raw: String): String = raw.trim().take(80)
}
