package io.novelia.app.data.tagdict

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tag_dict_source")
data class TagDictSourceEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val url: String,
    val enabled: Boolean = true,
    val entryCount: Int = 0,
    val lastUpdate: Long = 0L,
    val sortOrder: Int = 0,
)
