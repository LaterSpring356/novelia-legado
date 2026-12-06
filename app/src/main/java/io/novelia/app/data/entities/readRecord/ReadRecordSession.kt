package io.novelia.app.data.entities.readRecord

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "readRecordSession")
data class ReadRecordSession(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** Stable book identity; display snapshots below may change independently. */
    val recordKey: String = "",
    val bookName: String = "",
    @ColumnInfo(defaultValue = "")
    val bookAuthor: String = "",

    /**
     * 最近一次阅读时的书籍副本 URL，仅作为展示/跳转快照。
     * 聚合身份使用 [recordKey]，换源、改书名或改作者都不会再拆成另一条历史。
     */
    @ColumnInfo(defaultValue = "")
    val bookUrl: String = "",

    // 一次阅读的开始/结束
    val startTime: Long = 0,
    val endTime: Long = 0,

    // 本次阅读的字数
    val words: Long = 0
)

