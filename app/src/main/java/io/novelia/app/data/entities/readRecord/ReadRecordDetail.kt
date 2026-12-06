package io.novelia.app.data.entities.readRecord

import androidx.room.ColumnInfo
import androidx.room.Entity

@Entity(
    tableName = "readRecordDetail",
    primaryKeys = ["recordKey", "date"]
)
data class ReadRecordDetail(
    /** Novelia stable id (`providerId:novelId` / `wenku:novelId`) or a legacy-only key. */
    val recordKey: String = "",
    val bookName: String = "",
    @ColumnInfo(defaultValue = "")
    val bookAuthor: String = "",
    val date: String = "",

    // 当天阅读总时长
    @ColumnInfo(defaultValue = "0")
    var readTime: Long = 0L,

    // 当天阅读总字数
    @ColumnInfo(defaultValue = "0")
    var readWords: Long = 0L,
    // 当天第一次阅读时间
    @ColumnInfo(defaultValue = "0")
    var firstReadTime: Long = 0L,
    // 当天最后一次阅读时间
    @ColumnInfo(defaultValue = "0")
    var lastReadTime: Long = 0L
)

