// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.novelia.app.data.entities.VoicePoolEntity
import io.novelia.app.data.entities.VoicePoolMember

@Dao
interface VoicePoolDao {

    @Query("SELECT * FROM voice_pools ORDER BY sortOrder, label COLLATE NOCASE")
    suspend fun getAllPools(): List<VoicePoolEntity>

    @Query("SELECT COUNT(*) FROM voice_pools")
    suspend fun poolCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPool(pool: VoicePoolEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPoolIgnore(pool: VoicePoolEntity): Long

    @Query("DELETE FROM voice_pools WHERE label = :label")
    suspend fun deletePool(label: String)

    @Query("SELECT * FROM voice_pool_members WHERE poolLabel = :poolLabel ORDER BY createdAt")
    suspend fun getMembers(poolLabel: String): List<VoicePoolMember>

    @Query("SELECT * FROM voice_pool_members ORDER BY poolLabel, createdAt")
    suspend fun getAllMembers(): List<VoicePoolMember>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMember(member: VoicePoolMember)

    @Query("DELETE FROM voice_pool_members WHERE poolLabel = :poolLabel AND voiceId = :voiceId")
    suspend fun deleteMember(poolLabel: String, voiceId: String)

    @Query("DELETE FROM voice_pool_members WHERE poolLabel = :poolLabel")
    suspend fun deleteMembersByPool(poolLabel: String)
}
