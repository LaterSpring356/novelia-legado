package io.novelia.app.domain.model

/** Identifiers only: chapter text is fetched by existing tools, never sent on opening chat. */
data class AiReadingContext(
    val bookUrl: String,
    val bookName: String,
    val bookAuthor: String = "",
    val chapterIndex: Int? = null,
    val chapterTitle: String = "",
)
