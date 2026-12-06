package io.novelia.app.ui.book.readRecord

import io.novelia.app.data.entities.readRecord.ReadRecord
import io.novelia.app.domain.novelia.NoveliaWebReadHistoryItem

data class ReadRecordBookUi(
    val key: String,
    val name: String,
    val author: String,
    val bookUrl: String? = null,
    val origin: String? = null,
    val titlePrimary: String,
    val titleSecondary: String? = null,
    val coverPath: String? = null,
    val infoLine: String = "",
    val localRecord: ReadRecord? = null,
    val cloudRecord: NoveliaWebReadHistoryItem? = null,
) {
    val hasLocalRecord: Boolean get() = localRecord != null
}

fun ReadRecordBookUi.withInfoLine(infoLine: String): ReadRecordBookUi =
    if (this.infoLine == infoLine) this else copy(infoLine = infoLine)