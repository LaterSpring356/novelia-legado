package io.novelia.app.data.tagdict

import androidx.room.Entity

@Entity(
    tableName = "tag_dict",
    primaryKeys = ["src", "sourceId"],
)
data class TagDictEntity(
    val src: String,
    val dst: String,
    val category: String,
    val sourceId: String = DEFAULT_SOURCE_ID,
) {
    companion object {
        const val DEFAULT_SOURCE_ID = "default"
    }
}
