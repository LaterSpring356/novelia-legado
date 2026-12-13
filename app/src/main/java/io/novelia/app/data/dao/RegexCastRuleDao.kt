// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.novelia.app.data.entities.RegexCastGroup
import io.novelia.app.data.entities.RegexCastRule

@Dao
interface RegexCastRuleDao {

    @Query("SELECT * FROM regex_cast_groups ORDER BY sortOrder, name COLLATE NOCASE")
    suspend fun getAllGroups(): List<RegexCastGroup>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroup(group: RegexCastGroup)

    @Query("SELECT * FROM regex_cast_rules ORDER BY sortOrder, name COLLATE NOCASE")
    suspend fun getAllRules(): List<RegexCastRule>

    @Query("SELECT * FROM regex_cast_rules WHERE enabled = 1 ORDER BY sortOrder, name COLLATE NOCASE")
    suspend fun getEnabledRules(): List<RegexCastRule>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: RegexCastRule)

    @Query("DELETE FROM regex_cast_rules WHERE id = :id")
    suspend fun deleteRule(id: String)
}
