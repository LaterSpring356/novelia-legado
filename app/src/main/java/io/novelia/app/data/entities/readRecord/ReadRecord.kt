package io.novelia.app.data.entities.readRecord

import androidx.room.ColumnInfo
import androidx.room.Entity

@Entity(tableName = "readRecord", primaryKeys = ["recordKey"])
data class ReadRecord(
    /** Novelia stable id (`providerId:novelId` / `wenku:novelId`) or a legacy-only key. */
    var recordKey: String = "",
    var bookName: String = "",
    @ColumnInfo(defaultValue = "")
    var bookAuthor: String = "",
    @ColumnInfo(defaultValue = "0")
    var readTime: Long = 0L,
    @ColumnInfo(defaultValue = "0")
    var lastRead: Long = System.currentTimeMillis()
)
