package io.novelia.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.novelia.app.data.entities.NoveliaSearchHistory
import kotlinx.coroutines.flow.Flow

@Dao
interface NoveliaSearchHistoryDao {

    @Query("SELECT * FROM novelia_search_history ORDER BY lastUseTime DESC")
    fun flowByTime(): Flow<List<NoveliaSearchHistory>>

    @Query("SELECT * FROM novelia_search_history ORDER BY lastUseTime DESC")
    fun getAll(): List<NoveliaSearchHistory>

    @Query("SELECT * FROM novelia_search_history WHERE fingerprint = :fingerprint LIMIT 1")
    fun get(fingerprint: String): NoveliaSearchHistory?

    @Query("SELECT COUNT(*) FROM novelia_search_history")
    fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(item: NoveliaSearchHistory)

    @Update
    fun update(item: NoveliaSearchHistory)

    @Delete
    fun delete(item: NoveliaSearchHistory)

    @Query("DELETE FROM novelia_search_history")
    fun deleteAll()
}
