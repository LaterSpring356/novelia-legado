// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 声音池：把同一性别/年龄/气质的音色归组（如「男青年」「女少女」「旁白」），
 * 供多角色配音自动或手动分配。
 */
@Entity(
    tableName = "voice_pools",
    indices = [Index(value = ["sortOrder"])],
)
data class VoicePoolEntity(
    @PrimaryKey
    val label: String,
    @ColumnInfo(defaultValue = "0")
    val sortOrder: Int = 0,
    @ColumnInfo(defaultValue = "1")
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

/** 声音池中的具体音色成员（绑定系统 TTS 或 HTTP TTS 引擎标识）。 */
@Entity(
    tableName = "voice_pool_members",
    primaryKeys = ["poolLabel", "voiceId"],
    indices = [Index(value = ["poolLabel"])],
)
data class VoicePoolMember(
    val poolLabel: String,
    val voiceId: String,
    val displayName: String = "",
    @ColumnInfo(defaultValue = "0")
    val weight: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
)
