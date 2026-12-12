// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 正则分角色规则分组。 */
@Entity(
    tableName = "regex_cast_groups",
    indices = [Index(value = ["sortOrder"])],
)
data class RegexCastGroup(
    @PrimaryKey
    val id: String,
    val name: String,
    @ColumnInfo(defaultValue = "0")
    val sortOrder: Int = 0,
    @ColumnInfo(defaultValue = "1")
    val enabled: Boolean = true,
)

/**
 * 正则分角色规则：按正则表达式匹配正文片段，指定专用音色、变声器预设或并行音效。
 */
@Entity(
    tableName = "regex_cast_rules",
    indices = [Index(value = ["groupId", "sortOrder"])],
)
data class RegexCastRule(
    @PrimaryKey
    val id: String,
    val groupId: String = "default",
    val name: String,
    val pattern: String,
    /** 目标音色 ID，空表示沿用当前说话人。 */
    @ColumnInfo(defaultValue = "")
    val voiceId: String = "",
    /** 变声器预设名，空表示不变声。 */
    @ColumnInfo(defaultValue = "")
    val voiceEffect: String = "",
    /** 触发音效路径或标识，空表示无音效。 */
    @ColumnInfo(defaultValue = "")
    val soundEffect: String = "",
    /** 命中文字是否跳过朗读（仅播音效）。 */
    @ColumnInfo(defaultValue = "0")
    val muteText: Boolean = false,
    @ColumnInfo(defaultValue = "1")
    val enabled: Boolean = true,
    @ColumnInfo(defaultValue = "0")
    val sortOrder: Int = 0,
)
