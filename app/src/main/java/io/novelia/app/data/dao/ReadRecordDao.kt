package io.novelia.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.novelia.app.data.entities.readRecord.DateReadTimeRow
import io.novelia.app.data.entities.readRecord.HomeRecentBookRow
import io.novelia.app.data.entities.readRecord.ReadRecord
import io.novelia.app.data.entities.readRecord.ReadRecordDetail
import io.novelia.app.data.entities.readRecord.ReadRecordSession
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadRecordDao {

    @get:Query("select * from readRecord")
    val all: List<ReadRecord>

    @get:Query("select * from readRecordDetail")
    val allDetail: List<ReadRecordDetail>

    @get:Query("select * from readRecordSession")
    val allSession: List<ReadRecordSession>

    @Query("SELECT sum(readTime) FROM readRecord")
    fun getTotalReadTime(): Flow<Long?>

    @Query("SELECT COUNT(*) FROM readRecord")
    fun observeTotalReadBookCount(): Flow<Int>

    @Query("SELECT SUM(readTime) FROM readRecordDetail WHERE date = :date")
    fun observeReadTimeByDate(date: String): Flow<Long?>

    @Query(
        """
        SELECT date, SUM(readTime) AS readTime
        FROM readRecordDetail
        WHERE date BETWEEN :start AND :end
        GROUP BY date
        """
    )
    fun observeReadTimeByDateRange(start: String, end: String): Flow<List<DateReadTimeRow>>

    @Query(
        """
        SELECT
            recordKey,
            bookName AS recordName,
            bookAuthor AS recordAuthor,
            NULL AS bookUrl,
            NULL AS origin,
            NULL AS originName,
            NULL AS coverUrl,
            NULL AS customCoverUrl,
            NULL AS chapterTitle,
            NULL AS totalChapterNum,
            NULL AS chapterIndex,
            NULL AS type,
            NULL AS kind,
            NULL AS variable,
            NULL AS latestChapterTitle,
            NULL AS latestChapterTime,
            NULL AS durChapterPos
        FROM readRecord
        ORDER BY lastRead DESC
        LIMIT :limit
        """
    )
    fun observeRecentHomeBooks(limit: Int): Flow<List<HomeRecentBookRow>>

    @Query("select readTime from readRecord where recordKey = :recordKey")
    fun getReadTime(recordKey: String): Long?

    @Query("SELECT * FROM readRecord WHERE recordKey = :recordKey")
    suspend fun getReadRecord(recordKey: String): ReadRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vararg readRecord: ReadRecord)

    @Update
    suspend fun update(vararg record: ReadRecord)

    @Delete
    fun delete(vararg record: ReadRecord)

    @Query("delete from readRecord")
    fun clear()

    @Query("DELETE FROM readRecordDetail")
    fun clearDetails()

    @Query("DELETE FROM readRecordSession")
    fun clearSessions()

    @Query("delete from readRecord where bookName = :bookName and bookAuthor = :bookAuthor")
    fun deleteByName(bookName: String, bookAuthor: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDetail(detail: ReadRecordDetail)

    @Query("SELECT * FROM readRecordDetail WHERE recordKey = :recordKey AND date = :date")
    suspend fun getDetail(recordKey: String, date: String): ReadRecordDetail?

    @Query("SELECT DISTINCT date FROM readRecordDetail ORDER BY date DESC")
    fun getAllReadDates(): List<String>

    @Query("SELECT * FROM readRecordDetail WHERE date = :date")
    suspend fun getDetailsByDate(date: String): List<ReadRecordDetail>

    @Query("DELETE FROM readRecordDetail WHERE bookName = :bookName AND bookAuthor = :bookAuthor")
    fun deleteDetailByName(bookName: String, bookAuthor: String)

    @Query("SELECT * FROM readRecordSession WHERE recordKey = :recordKey ORDER BY endTime DESC LIMIT 1")
    suspend fun getLatestSessionByBook(recordKey: String): ReadRecordSession?

    @Update
    suspend fun updateSession(session: ReadRecordSession)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertSession(session: ReadRecordSession)

    @Query("SELECT * FROM readRecord ORDER BY lastRead DESC")
    fun getAllReadRecordsSortedByLastRead(): Flow<List<ReadRecord>>

    @Query(
        "SELECT * FROM readRecord WHERE bookName LIKE '%' || :query || '%' OR bookAuthor LIKE '%' || :query || '%' ORDER BY lastRead DESC"
    )
    fun searchReadRecordsByLastRead(query: String): Flow<List<ReadRecord>>

    /** Legacy rows may be merged manually; two distinct Novelia ids are different books. */
    @Query(
        """
        SELECT * FROM readRecord
        WHERE bookName = :bookName
            AND recordKey != :excludeRecordKey
            AND recordKey LIKE 'legacy:%'
        ORDER BY lastRead DESC
        """
    )
    suspend fun getLegacyReadRecordsByName(
        bookName: String,
        excludeRecordKey: String,
    ): List<ReadRecord>

    @Query(
        """
        SELECT * FROM readRecordSession
        WHERE recordKey = :recordKey
            AND STRFTIME('%Y-%m-%d', datetime(startTime/1000, 'unixepoch', 'localtime')) = :date
        ORDER BY startTime ASC
        """
    )
    suspend fun getSessionsByBookAndDate(recordKey: String, date: String): List<ReadRecordSession>

    @Query(
        """
        SELECT * FROM readRecordSession
        WHERE STRFTIME('%Y-%m-%d', datetime(startTime/1000, 'unixepoch', 'localtime')) = :date
        ORDER BY startTime ASC
        """
    )
    suspend fun getSessionsByDate(date: String): List<ReadRecordSession>

    @Query("SELECT * FROM readRecordSession WHERE bookUrl = :bookUrl ORDER BY startTime ASC")
    suspend fun getSessionsByBookUrl(bookUrl: String): List<ReadRecordSession>

    @Query(
        """
        UPDATE readRecordSession
        SET recordKey = :newRecordKey,
            bookUrl = :newBookUrl,
            bookName = :newBookName,
            bookAuthor = :newBookAuthor
        WHERE bookUrl = :oldBookUrl
        """
    )
    suspend fun reassignSessionOwnership(
        oldBookUrl: String,
        newRecordKey: String,
        newBookUrl: String,
        newBookName: String,
        newBookAuthor: String,
    )

    @Query(
        "SELECT * FROM readRecordDetail WHERE date = :date AND (bookName LIKE '%' || :query || '%' OR bookAuthor LIKE '%' || :query || '%')"
    )
    suspend fun searchDetailsByDate(date: String, query: String): List<ReadRecordDetail>

    @Query("DELETE FROM readRecordSession WHERE bookName = :bookName AND bookAuthor = :bookAuthor")
    fun deleteSessionByName(bookName: String, bookAuthor: String)

    @Query("SELECT * FROM readRecordDetail ORDER BY date DESC, lastReadTime DESC")
    fun getAllDetails(): Flow<List<ReadRecordDetail>>

    @Query(
        "SELECT * FROM readRecordDetail WHERE bookName LIKE '%' || :query || '%' OR bookAuthor LIKE '%' || :query || '%' ORDER BY date DESC, lastReadTime DESC"
    )
    fun searchDetails(query: String): Flow<List<ReadRecordDetail>>

    @Query("SELECT * FROM readRecordSession ORDER BY startTime ASC")
    fun getAllSessions(): Flow<List<ReadRecordSession>>

    @Query("SELECT * FROM readRecordSession WHERE recordKey = :recordKey")
    suspend fun getSessionsByBook(recordKey: String): List<ReadRecordSession>

    @Query("SELECT * FROM readRecordSession WHERE recordKey = :recordKey ORDER BY startTime DESC")
    fun getSessionsByBookFlow(recordKey: String): Flow<List<ReadRecordSession>>

    @Query("SELECT readTime FROM readRecord WHERE recordKey = :recordKey")
    fun getReadTimeFlow(recordKey: String): Flow<Long?>

    @Delete
    suspend fun deleteDetail(detail: ReadRecordDetail)

    @Query(
        """
        DELETE FROM readRecordSession
        WHERE recordKey = :recordKey
            AND STRFTIME('%Y-%m-%d', datetime(startTime/1000, 'unixepoch', 'localtime')) = :date
        """
    )
    suspend fun deleteSessionsByBookAndDate(recordKey: String, date: String)

    @Delete
    suspend fun deleteSession(session: ReadRecordSession)

    @Delete
    suspend fun deleteReadRecord(record: ReadRecord)

    @Query("DELETE FROM readRecordDetail WHERE recordKey = :recordKey")
    suspend fun deleteDetailsByBook(recordKey: String)

    @Query("DELETE FROM readRecordSession WHERE recordKey = :recordKey")
    suspend fun deleteSessionsByBook(recordKey: String)

    @Query("SELECT * FROM readRecordDetail WHERE recordKey = :recordKey")
    suspend fun getDetailsByBook(recordKey: String): List<ReadRecordDetail>
}
