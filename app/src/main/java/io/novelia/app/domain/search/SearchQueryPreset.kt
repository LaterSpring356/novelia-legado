package io.novelia.app.domain.search

data class SearchQueryPreset(
    val id: String,
    val name: String,
    val queryRaw: String,
    val sortNumber: Int = 0,
    val updatedAt: Long = 0L,
)
