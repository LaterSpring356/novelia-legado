package io.novelia.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.novelia.app.data.entities.SearchQueryPresetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchQueryPresetDao {

    @Query("SELECT * FROM novelia_search_query_presets ORDER BY sortNumber ASC, updatedAt DESC")
    fun observeAll(): Flow<List<SearchQueryPresetEntity>>

    @Query("SELECT * FROM novelia_search_query_presets ORDER BY sortNumber ASC, updatedAt DESC")
    suspend fun getAll(): List<SearchQueryPresetEntity>

    @Query("SELECT * FROM novelia_search_query_presets WHERE id = :id LIMIT 1")
    suspend fun get(id: String): SearchQueryPresetEntity?

    @Query("SELECT name FROM novelia_search_query_presets")
    suspend fun getAllNames(): List<String>

    @Query("SELECT COALESCE(MAX(sortNumber), -1) FROM novelia_search_query_presets")
    suspend fun maxSortNumber(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SearchQueryPresetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<SearchQueryPresetEntity>)

    @Update
    suspend fun update(item: SearchQueryPresetEntity)

    @Delete
    suspend fun delete(item: SearchQueryPresetEntity)

    @Query("DELETE FROM novelia_search_query_presets WHERE id = :id")
    suspend fun deleteById(id: String)
}
