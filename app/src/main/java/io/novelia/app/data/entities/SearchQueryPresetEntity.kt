package io.novelia.app.data.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import io.novelia.app.domain.search.SearchQueryPreset

@Entity(
    tableName = "novelia_search_query_presets",
    indices = [Index(value = ["sortNumber"]), Index(value = ["name"])],
)
data class SearchQueryPresetEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val queryRaw: String,
    val sortNumber: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    fun toDomain(): SearchQueryPreset = SearchQueryPreset(
        id = id,
        name = name,
        queryRaw = queryRaw,
        sortNumber = sortNumber,
        updatedAt = updatedAt,
    )
}

fun SearchQueryPreset.toEntity(): SearchQueryPresetEntity = SearchQueryPresetEntity(
    id = id,
    name = name,
    queryRaw = queryRaw,
    sortNumber = sortNumber,
    updatedAt = updatedAt,
)
