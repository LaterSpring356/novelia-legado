// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.novelia.app.data.entities.BgmPoolEntity
import io.novelia.app.data.entities.BgmPoolMember
import io.novelia.app.data.entities.BgmSceneMark

@Dao
interface BgmPoolDao {

    @Query("SELECT * FROM bgm_pools ORDER BY sortOrder, name COLLATE NOCASE")
    suspend fun getAllPools(): List<BgmPoolEntity>

    @Query("SELECT COUNT(*) FROM bgm_pools")
    suspend fun poolCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPool(pool: BgmPoolEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPoolIgnore(pool: BgmPoolEntity): Long

    @Query("DELETE FROM bgm_pools WHERE name = :name")
    suspend fun deletePool(name: String)

    @Query("SELECT * FROM bgm_pool_members WHERE poolName = :poolName ORDER BY createdAt")
    suspend fun getMembers(poolName: String): List<BgmPoolMember>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMember(member: BgmPoolMember)

    @Query("DELETE FROM bgm_pool_members WHERE poolName = :poolName AND audioUri = :audioUri")
    suspend fun deleteMember(poolName: String, audioUri: String)

    @Query("DELETE FROM bgm_pool_members WHERE poolName = :poolName")
    suspend fun deleteMembersByPool(poolName: String)

    @Query(
        "SELECT * FROM bgm_scene_marks WHERE bookUrl = :bookUrl AND chapterIndex = :chapterIndex ORDER BY paragraphIndex"
    )
    suspend fun getSceneMarks(bookUrl: String, chapterIndex: Int): List<BgmSceneMark>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSceneMark(mark: BgmSceneMark)

    @Query("DELETE FROM bgm_scene_marks WHERE bookUrl = :bookUrl AND chapterIndex = :chapterIndex")
    suspend fun clearSceneMarks(bookUrl: String, chapterIndex: Int)
}
