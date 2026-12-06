package io.novelia.app.domain.tagdict

data class TagDictSource(
    val id: String,
    val name: String,
    val url: String,
    val enabled: Boolean,
    val entryCount: Int,
    val lastUpdate: Long,
)
