package io.novelia.app.data.entities.readRecord

data class HomeRecentBookRow(
    val recordKey: String,
    val recordName: String,
    val recordAuthor: String,
    val bookUrl: String?,
    val origin: String?,
    val originName: String?,
    val coverUrl: String?,
    val customCoverUrl: String?,
    val chapterTitle: String?,
    val totalChapterNum: Int?,
    val chapterIndex: Int?,
    val type: Int?,
    val kind: String?,
    val variable: String?,
    val latestChapterTitle: String?,
    val latestChapterTime: Long?,
    val durChapterPos: Int?,
)


