package io.novelia.app.data.tagdict

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface TagDictDao {

    @Query("SELECT * FROM tag_dict")
    fun getAll(): List<TagDictEntity>

    @Query(
        """
        SELECT d.* FROM tag_dict d
        INNER JOIN tag_dict_source s ON s.id = d.sourceId
        WHERE s.enabled = 1
        """
    )
    fun getAllEnabled(): List<TagDictEntity>

    @Query("SELECT dst FROM tag_dict WHERE src = :src LIMIT 1")
    fun translateSrcToDst(src: String): String?

    @Query("SELECT * FROM tag_dict WHERE dst LIKE '%' || :query || '%' LIMIT 50")
    fun searchByDst(query: String): List<TagDictEntity>

    @Query("SELECT * FROM tag_dict WHERE src LIKE '%' || :query || '%' LIMIT 50")
    fun searchBySrc(query: String): List<TagDictEntity>

    @Query("SELECT * FROM tag_dict WHERE category = :category")
    fun getByCategory(category: String): List<TagDictEntity>

    @Query("SELECT DISTINCT category FROM tag_dict ORDER BY category")
    fun getAllCategories(): List<String>

    @Query("SELECT COUNT(*) FROM tag_dict")
    fun count(): Int

    @Query(
        """
        SELECT COUNT(*) FROM tag_dict d
        INNER JOIN tag_dict_source s ON s.id = d.sourceId
        WHERE s.enabled = 1
        """
    )
    fun countEnabled(): Int

    @Query("SELECT COUNT(*) FROM tag_dict WHERE sourceId = :sourceId")
    fun countBySource(sourceId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertAll(tags: List<TagDictEntity>)

    @Query("DELETE FROM tag_dict")
    fun deleteAll()

    @Query("DELETE FROM tag_dict WHERE sourceId = :sourceId")
    fun deleteBySource(sourceId: String)

    @Query("SELECT * FROM tag_dict_source ORDER BY sortOrder, name")
    fun getAllSources(): List<TagDictSourceEntity>

    @Query("SELECT * FROM tag_dict_source WHERE id = :id LIMIT 1")
    fun getSource(id: String): TagDictSourceEntity?

    @Query("SELECT * FROM tag_dict_source WHERE url = :url LIMIT 1")
    fun getSourceByUrl(url: String): TagDictSourceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertSource(source: TagDictSourceEntity)

    @Update
    fun updateSource(source: TagDictSourceEntity)

    @Query("DELETE FROM tag_dict_source WHERE id = :id")
    fun deleteSource(id: String)
}
