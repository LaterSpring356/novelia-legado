// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 多角色配音档案：同一本书下可为不同角色（或同名不同声音池）绑定音色与变声器预设。
 */
@Entity(
    tableName = "cast_characters",
    indices = [
        Index(value = ["bookUrl", "name", "poolLabel"], unique = true),
        Index(value = ["bookUrl"]),
    ],
)
data class CastCharacter(
    @PrimaryKey
    val id: String,
    val bookUrl: String,
    val name: String,
    val poolLabel: String,
    @ColumnInfo(defaultValue = "")
    val voiceId: String = "",
    @ColumnInfo(defaultValue = "")
    val voiceEffect: String = "",
    @ColumnInfo(defaultValue = "0")
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    var updatedAt: Long = System.currentTimeMillis(),
)

/** 书内角色记忆：记录 AI 或用户确认的角色别名与性别/声线特征，跨章节复用。 */
@Entity(
    tableName = "book_cast_memory",
    primaryKeys = ["bookUrl", "characterName"],
    indices = [Index(value = ["bookUrl"])],
)
data class BookCastMemory(
    val bookUrl: String,
    val characterName: String,
    val aliases: String = "",
    val poolLabel: String = "",
    val summary: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
)

/** 章节段落级角色分配：记录某书某章某段由哪个角色发声，以及段级变声器覆盖。 */
@Entity(
    tableName = "chapter_role_assignments",
    primaryKeys = ["bookUrl", "chapterIndex", "paragraphIndex"],
    indices = [Index(value = ["bookUrl", "chapterIndex"])],
)
data class ChapterRoleAssignment(
    val bookUrl: String,
    val chapterIndex: Int,
    val paragraphIndex: Int,
    val characterId: String,
    @ColumnInfo(defaultValue = "")
    val voiceEffect: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
)
