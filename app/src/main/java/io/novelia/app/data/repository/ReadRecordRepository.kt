package io.novelia.app.data.repository

import androidx.room.withTransaction
import cn.hutool.core.date.DatePattern
import cn.hutool.core.date.DateUtil
import io.novelia.app.data.AppDatabase
import io.novelia.app.data.dao.ReadRecordDao
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.readRecord.ReadRecord
import io.novelia.app.data.entities.readRecord.ReadRecordDetail
import io.novelia.app.data.entities.readRecord.ReadRecordSession
import io.novelia.app.data.entities.readRecord.ReadRecordTimelineDay
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.WenkuVolumeBooks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Date
import kotlin.math.max
import kotlin.math.min

class ReadRecordRepository(
    private val dao: ReadRecordDao,
    private val database: AppDatabase,
) {
    fun getTotalReadTime(): Flow<Long> = dao.getTotalReadTime().map { it ?: 0L }

    fun getLatestReadRecords(query: String = ""): Flow<List<ReadRecord>> {
        return if (query.isBlank()) {
            dao.getAllReadRecordsSortedByLastRead()
        } else {
            dao.searchReadRecordsByLastRead(query)
        }
    }

    fun getAllRecordDetails(query: String = ""): Flow<List<ReadRecordDetail>> {
        return if (query.isBlank()) {
            dao.getAllDetails()
        } else {
            dao.searchDetails(query)
        }
    }

    fun getAllSessions(): Flow<List<ReadRecordSession>> = dao.getAllSessions()

    fun getBookSessions(recordKey: String): Flow<List<ReadRecordSession>> =
        dao.getSessionsByBookFlow(recordKey)

    fun getBookTimelineDays(recordKey: String): Flow<List<ReadRecordTimelineDay>> {
        return getBookSessions(recordKey).map { sessions ->
            sessions.groupBy { DateUtil.format(Date(it.startTime), "yyyy-MM-dd") }
                .toSortedMap(compareByDescending { it })
                .map { (date, daySessions) ->
                    ReadRecordTimelineDay(
                        date = date,
                        sessions = daySessions.sortedByDescending { it.startTime }
                    )
                }
        }
    }

    fun getBookReadTime(recordKey: String): Flow<Long> =
        dao.getReadTimeFlow(recordKey).map { it ?: 0L }

    suspend fun getMergeCandidates(targetRecord: ReadRecord): List<ReadRecord> =
        dao.getLegacyReadRecordsByName(targetRecord.bookName, targetRecord.recordKey)

    suspend fun saveReadSession(newSession: ReadRecordSession) {
        if (newSession.endTime <= newSession.startTime) return
        val session = newSession.copy(
            recordKey = resolveRecordKey(
                recordKey = newSession.recordKey,
                bookUrl = newSession.bookUrl,
                bookName = newSession.bookName,
                bookAuthor = newSession.bookAuthor,
            )
        )
        database.withTransaction {
            if (session.bookUrl.isNotBlank() &&
                database.bookDao.getBook(session.bookUrl)?.disableReadRecord == true
            ) return@withTransaction

            val segments = session.durationByDate()
            dao.insertSession(session)
            segments.entries.forEachIndexed { index, (dateString, segmentDuration) ->
                if (segmentDuration <= 0) return@forEachIndexed
                val wordsDelta = if (index == 0) session.words else 0L
                updateReadRecordDetail(session, segmentDuration, wordsDelta, dateString)
            }
            updateReadRecord(session, session.endTime - session.startTime)
        }
    }

    private suspend fun resolveRecordKey(
        recordKey: String,
        bookUrl: String,
        bookName: String,
        bookAuthor: String,
    ): String {
        if (recordKey.isNotBlank() &&
            !recordKey.startsWith(NoveliaBookMirror.LEGACY_READ_RECORD_KEY_PREFIX)
        ) return recordKey

        val directUrl = bookUrl.trim()
        if (directUrl.isNotEmpty()) {
            NoveliaBookMirror.parseWebBookUrl(directUrl)?.let { (providerId, novelId) ->
                return NoveliaBookMirror.stableId(
                    io.novelia.app.domain.novelia.NoveliaContentKind.Web,
                    providerId,
                    novelId,
                )
            }
            NoveliaBookMirror.parseWenkuBookUrl(directUrl)?.let { novelId ->
                return NoveliaBookMirror.stableId(
                    io.novelia.app.domain.novelia.NoveliaContentKind.Wenku,
                    novelId,
                )
            }
            database.bookDao.getBook(directUrl)?.let { return WenkuVolumeBooks.readRecordKey(it) }
        }

        val book = pickPreferredRecentBook(
            named = database.bookDao.findByName(bookName),
            author = bookAuthor,
        )
        return book?.let(WenkuVolumeBooks::readRecordKey)
            ?: recordKey.takeIf { it.isNotBlank() }
            ?: NoveliaBookMirror.legacyReadRecordKey(bookName, bookAuthor)
    }

    private fun ReadRecordSession.durationByDate(): Map<String, Long> {
        if (endTime <= startTime) return emptyMap()
        val zone = java.time.ZoneId.systemDefault()
        var cursor = startTime
        val result = linkedMapOf<String, Long>()
        while (cursor < endTime) {
            val date = java.time.Instant.ofEpochMilli(cursor).atZone(zone).toLocalDate()
            val nextMidnight = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val segmentEnd = minOf(endTime, nextMidnight)
            result[date.toString()] = (result[date.toString()] ?: 0L) + (segmentEnd - cursor)
            cursor = segmentEnd
        }
        return result
    }

    suspend fun reassignBookReadSessions(oldBook: Book, newBook: Book) = withContext(Dispatchers.IO) {
        val oldSessions = dao.getSessionsByBookUrl(oldBook.bookUrl)
        if (oldSessions.isEmpty()) return@withContext
        val oldKey = WenkuVolumeBooks.readRecordKey(oldBook)
        val newKey = WenkuVolumeBooks.readRecordKey(newBook)
        val totalDuration = oldSessions.sumOf { it.duration() }
        val lastRead = oldSessions.maxOfOrNull { it.endTime }
        database.withTransaction {
            dao.reassignSessionOwnership(
                oldBookUrl = oldBook.bookUrl,
                newRecordKey = newKey,
                newBookUrl = newBook.bookUrl,
                newBookName = newBook.name,
                newBookAuthor = newBook.author,
            )
            if (oldKey == newKey) {
                updateReadRecordTotal(newKey, newBook.name, newBook.author)
            } else {
                adjustReadRecord(oldKey, oldBook.name, oldBook.author, -totalDuration, null)
                adjustReadRecord(newKey, newBook.name, newBook.author, totalDuration, lastRead)
            }
        }
    }

    private fun ReadRecordSession.duration(): Long = max(0L, endTime - startTime)

    private suspend fun adjustReadRecord(
        recordKey: String,
        bookName: String,
        bookAuthor: String,
        delta: Long,
        lastRead: Long?,
    ) {
        if (delta == 0L) return
        val existingRecord = dao.getReadRecord(recordKey)
        if (existingRecord != null) {
            dao.update(
                existingRecord.copy(
                    bookName = bookName,
                    bookAuthor = bookAuthor,
                    readTime = (existingRecord.readTime + delta).coerceAtLeast(0),
                    lastRead = max(existingRecord.lastRead, lastRead ?: existingRecord.lastRead),
                )
            )
        } else if (delta > 0) {
            dao.insert(
                ReadRecord(
                    recordKey = recordKey,
                    bookName = bookName,
                    bookAuthor = bookAuthor,
                    readTime = delta,
                    lastRead = lastRead ?: System.currentTimeMillis(),
                )
            )
        }
    }

    private suspend fun updateReadRecord(session: ReadRecordSession, durationDelta: Long) {
        if (durationDelta <= 0) return
        val existingRecord = dao.getReadRecord(session.recordKey)
        if (existingRecord != null) {
            dao.update(
                existingRecord.copy(
                    bookName = session.bookName,
                    bookAuthor = session.bookAuthor,
                    readTime = existingRecord.readTime + durationDelta,
                    lastRead = session.endTime
                )
            )
        } else {
            dao.insert(
                ReadRecord(
                    recordKey = session.recordKey,
                    bookName = session.bookName,
                    bookAuthor = session.bookAuthor,
                    readTime = durationDelta,
                    lastRead = session.endTime
                )
            )
        }
    }

    private suspend fun updateReadRecordDetail(
        session: ReadRecordSession,
        durationDelta: Long,
        wordsDelta: Long,
        dateString: String
    ) {
        if (durationDelta <= 0 && wordsDelta <= 0) return
        val existingDetail = dao.getDetail(session.recordKey, dateString)
        if (existingDetail != null) {
            existingDetail.readTime += durationDelta
            existingDetail.readWords += wordsDelta
            existingDetail.firstReadTime = min(existingDetail.firstReadTime, session.startTime)
            existingDetail.lastReadTime = max(existingDetail.lastReadTime, session.endTime)
            dao.insertDetail(existingDetail)
        } else {
            dao.insertDetail(
                ReadRecordDetail(
                    recordKey = session.recordKey,
                    bookName = session.bookName,
                    bookAuthor = session.bookAuthor,
                    date = dateString,
                    readTime = durationDelta,
                    readWords = wordsDelta,
                    firstReadTime = session.startTime,
                    lastReadTime = session.endTime
                )
            )
        }
    }

    suspend fun deleteDetail(detail: ReadRecordDetail) {
        database.withTransaction {
            dao.deleteDetail(detail)
            dao.deleteSessionsByBookAndDate(detail.recordKey, detail.date)
            updateReadRecordTotal(detail.recordKey, detail.bookName, detail.bookAuthor)
        }
    }

    suspend fun deleteSession(session: ReadRecordSession) {
        database.withTransaction {
            dao.deleteSession(session)

            val dateString = DateUtil.format(Date(session.startTime), "yyyy-MM-dd")
            val remainingSessions = dao.getSessionsByBookAndDate(session.recordKey, dateString)

            if (remainingSessions.isEmpty()) {
                dao.getDetail(session.recordKey, dateString)?.let { dao.deleteDetail(it) }
            } else {
                val totalTime = remainingSessions.sumOf { it.endTime - it.startTime }
                val totalWords = remainingSessions.sumOf { it.words }
                val firstRead = remainingSessions.minOf { it.startTime }
                val lastRead = remainingSessions.maxOf { it.endTime }

                val existingDetail = dao.getDetail(session.recordKey, dateString)
                dao.insertDetail(
                    existingDetail?.copy(
                        readTime = totalTime,
                        readWords = totalWords,
                        firstReadTime = firstRead,
                        lastReadTime = lastRead
                    ) ?: ReadRecordDetail(
                        recordKey = session.recordKey,
                        bookName = session.bookName,
                        bookAuthor = session.bookAuthor,
                        date = dateString,
                        readTime = totalTime,
                        readWords = totalWords,
                        firstReadTime = firstRead,
                        lastReadTime = lastRead,
                    )
                )
            }

            updateReadRecordTotal(session.recordKey, session.bookName, session.bookAuthor)
        }
    }

    private suspend fun updateReadRecordTotal(
        recordKey: String,
        bookName: String,
        bookAuthor: String,
    ) {
        val allRemainingSessions = dao.getSessionsByBook(recordKey)

        if (allRemainingSessions.isEmpty()) {
            dao.getReadRecord(recordKey)?.let { dao.deleteReadRecord(it) }
        } else {
            val totalTime = allRemainingSessions.sumOf { it.endTime - it.startTime }
            val lastRead = allRemainingSessions.maxOf { it.endTime }

            val existingRecord = dao.getReadRecord(recordKey)
            if (existingRecord == null) {
                dao.insert(
                    ReadRecord(
                        recordKey = recordKey,
                        bookName = bookName,
                        bookAuthor = bookAuthor,
                        readTime = totalTime,
                        lastRead = lastRead,
                    )
                )
            } else {
                dao.update(
                    existingRecord.copy(
                        bookName = bookName,
                        bookAuthor = bookAuthor,
                        readTime = totalTime,
                        lastRead = lastRead
                    )
                )
            }
        }
    }

    suspend fun deleteReadRecord(record: ReadRecord) {
        database.withTransaction {
            dao.deleteReadRecord(record)
            dao.deleteDetailsByBook(record.recordKey)
            dao.deleteSessionsByBook(record.recordKey)
        }
    }

    suspend fun mergeReadRecordInto(targetRecord: ReadRecord, sourceRecords: List<ReadRecord>) {
        database.withTransaction {
            sourceRecords.forEach { sourceRecord ->
                mergeSingleReadRecordInto(targetRecord, sourceRecord)
            }
        }
    }

    private suspend fun mergeSingleReadRecordInto(targetRecord: ReadRecord, sourceRecord: ReadRecord) {
        if (targetRecord.recordKey == sourceRecord.recordKey) return

        val source = dao.getReadRecord(sourceRecord.recordKey) ?: return
        val target = dao.getReadRecord(targetRecord.recordKey) ?: targetRecord

        dao.insert(
            target.copy(
                readTime = target.readTime + source.readTime,
                lastRead = max(target.lastRead, source.lastRead)
            )
        )

        val sourceDetails = dao.getDetailsByBook(source.recordKey)
        sourceDetails.forEach { detail ->
            val existingTargetDetail = dao.getDetail(target.recordKey, detail.date)
            if (existingTargetDetail == null) {
                dao.insertDetail(
                    detail.copy(
                        recordKey = target.recordKey,
                        bookName = target.bookName,
                        bookAuthor = target.bookAuthor,
                    )
                )
            } else {
                dao.insertDetail(
                    existingTargetDetail.copy(
                        readTime = existingTargetDetail.readTime + detail.readTime,
                        readWords = existingTargetDetail.readWords + detail.readWords,
                        firstReadTime = min(existingTargetDetail.firstReadTime, detail.firstReadTime),
                        lastReadTime = max(existingTargetDetail.lastReadTime, detail.lastReadTime)
                    )
                )
            }
        }
        dao.deleteDetailsByBook(source.recordKey)

        val sourceSessions = dao.getSessionsByBook(source.recordKey)
        sourceSessions.forEach { session ->
            dao.updateSession(
                session.copy(
                    recordKey = target.recordKey,
                    bookName = target.bookName,
                    bookAuthor = target.bookAuthor,
                )
            )
        }

        dao.deleteReadRecord(source)
        updateReadRecordTotal(target.recordKey, target.bookName, target.bookAuthor)
    }
}
