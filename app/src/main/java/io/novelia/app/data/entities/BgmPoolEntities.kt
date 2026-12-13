// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** BGM 场景池（如「日常」「战斗」「悬疑」「抒情」）。 */
@Entity(
    tableName = "bgm_pools",
    indices = [Index(value = ["sortOrder"])],
)
data class BgmPoolEntity(
    @PrimaryKey
    val name: String,
    @ColumnInfo(defaultValue = "0")
    val sortOrder: Int = 0,
    @ColumnInfo(defaultValue = "1")
    val enabled: Boolean = true,
    @ColumnInfo(defaultValue = "0.25")
    val volume: Float = 0.25f,
    val createdAt: Long = System.currentTimeMillis(),
)

/** BGM 池中的本地音频 URI/路径成员。 */
@Entity(
    tableName = "bgm_pool_members",
    primaryKeys = ["poolName", "audioUri"],
    indices = [Index(value = ["poolName"])],
)
data class BgmPoolMember(
    val poolName: String,
    val audioUri: String,
    val title: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/** 章节段落级 BGM 场景标记。 */
@Entity(
    tableName = "bgm_scene_marks",
    primaryKeys = ["bookUrl", "chapterIndex", "paragraphIndex"],
    indices = [Index(value = ["bookUrl", "chapterIndex"])],
)
data class BgmSceneMark(
    val bookUrl: String,
    val chapterIndex: Int,
    val paragraphIndex: Int,
    val poolName: String,
    val updatedAt: Long = System.currentTimeMillis(),
)
