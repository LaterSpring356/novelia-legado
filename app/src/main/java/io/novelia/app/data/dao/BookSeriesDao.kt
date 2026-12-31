// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.novelia.app.data.entities.BookSeries
import kotlinx.coroutines.flow.Flow

data class BookSeriesAssignment(
    val bookUrl: String,
    val seriesId: String,
    val seriesOrder: Int,
)

@Dao
interface BookSeriesDao {
    @Query("SELECT * FROM book_series ORDER BY name COLLATE NOCASE")
    fun flowAll(): Flow<List<BookSeries>>

    @Query("SELECT * FROM book_series ORDER BY name COLLATE NOCASE")
    suspend fun all(): List<BookSeries>

    @Query("SELECT * FROM book_series WHERE name = :name")
    suspend fun get(name: String): BookSeries?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(series: BookSeries)

    @Query("UPDATE book_series SET cover = :cover WHERE name = :name")
    suspend fun setCover(name: String, cover: String?)

    @Delete
    suspend fun delete(series: BookSeries)

    @Query("DELETE FROM book_series")
    suspend fun deleteAll()
}
