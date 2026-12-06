package io.novelia.app.data.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "novelia_search_history",
    indices = [Index(value = ["fingerprint"], unique = true)],
)
data class NoveliaSearchHistory(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val fingerprint: String,
    val mode: String,
    val keyword: String,
    val tagsJson: String,
    val advancedRaw: String,
    val tab: String,
    val lastUseTime: Long = System.currentTimeMillis(),
)
