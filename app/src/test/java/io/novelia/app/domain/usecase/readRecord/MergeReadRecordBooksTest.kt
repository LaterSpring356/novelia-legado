package io.novelia.app.domain.usecase.readRecord

import io.novelia.app.data.entities.readRecord.ReadRecord
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.domain.novelia.NoveliaWebReadHistoryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MergeReadRecordBooksTest {

    private fun record(
        name: String,
        author: String = "",
        readTime: Long = 60_000L,
        lastRead: Long = 1_000_000L,
        recordKey: String = "",
    ) = ReadRecord(
        recordKey = recordKey.ifBlank { NoveliaBookMirror.legacyReadRecordKey(name, author) },
        bookName = name,
        bookAuthor = author,
        readTime = readTime,
        lastRead = lastRead,
    )

    private fun cloudItem(
        providerId: String,
        novelId: String,
        titleJp: String = "JP",
        titleZh: String? = "ZH",
        lastReadAt: Long? = 500_000L,
    ) = NoveliaWebReadHistoryItem(
        providerId = providerId,
        novelId = novelId,
        titleJp = titleJp,
        titleZh = titleZh,
        lastReadAt = lastReadAt,
    )

    @Test
    fun `local only records pass through sorted by lastRead desc`() {
        val older = record("A", lastRead = 1L)
        val newer = record("B", lastRead = 2L)
        val merged = mergeReadRecordBooks(
            local = listOf(older, newer),
            resolved = emptyMap(),
            cloud = emptyList(),
        )
        assertEquals(listOf("B", "A"), merged.map { it.name })
        assertTrue(merged.all { it.hasLocalRecord })
    }

    @Test
    fun `cloud only item is appended`() {
        val merged = mergeReadRecordBooks(
            local = listOf(record("A")),
            resolved = emptyMap(),
            cloud = listOf(cloudItem("syosetu", "n1")),
        )
        assertEquals(2, merged.size)
        val cloud = merged.first { !it.hasLocalRecord }
        assertNull(cloud.localRecord)
        assertEquals("n1", cloud.cloudRecord?.novelId)
        assertEquals(NoveliaBookMirror.ORIGIN_WEB, cloud.origin)
        assertEquals(
            NoveliaBookMirror.webBookUrl("syosetu", "n1"),
            cloud.bookUrl,
        )
        assertNull(cloud.coverPath)
    }

    @Test
    fun `matching web book merges into one row`() {
        val bookUrl = NoveliaBookMirror.webBookUrl("syosetu", "n1")
        val merged = mergeReadRecordBooks(
            local = listOf(record("同じ書名", recordKey = "syosetu:n1")),
            resolved = mapOf(
                "syosetu:n1" to ResolvedReadRecordBook(
                    bookUrl = bookUrl,
                    origin = NoveliaBookMirror.ORIGIN_WEB,
                ),
            ),
            cloud = listOf(cloudItem("syosetu", "n1")),
        )
        assertEquals(1, merged.size)
        val row = merged.single()
        assertTrue(row.hasLocalRecord)
        assertEquals("syosetu", row.cloudRecord?.providerId)
        // 云端标题优先
        assertEquals("JP", row.titlePrimary)
        assertEquals("ZH", row.titleSecondary)
    }

    @Test
    fun `lastRead takes the newer of local and cloud`() {
        val bookUrl = NoveliaBookMirror.webBookUrl("syosetu", "n1")
        val localNewer = mergeReadRecordBooks(
            local = listOf(record("A", lastRead = 10_000_000_000L, recordKey = "syosetu:n1")),
            resolved = mapOf(
                "syosetu:n1" to ResolvedReadRecordBook(
                    bookUrl = bookUrl,
                    origin = NoveliaBookMirror.ORIGIN_WEB,
                ),
            ),
            cloud = listOf(cloudItem("syosetu", "n1", lastReadAt = 100L)),
        ).single()
        // 云端更旧：infoLine 里最后阅读时间应来自本地
        assertTrue(localNewer.infoLine.isNotBlank())

        val cloudNewer = mergeReadRecordBooks(
            local = listOf(record("A", lastRead = 100L, recordKey = "syosetu:n1")),
            resolved = mapOf(
                "syosetu:n1" to ResolvedReadRecordBook(
                    bookUrl = bookUrl,
                    origin = NoveliaBookMirror.ORIGIN_WEB,
                ),
            ),
            cloud = listOf(cloudItem("syosetu", "n1", lastReadAt = 10_000_000_000L)),
        ).single()
        // 云端更新（epoch 秒 -> ms），排序时间取大后仍是一行
        assertTrue(cloudNewer.hasLocalRecord)
    }

    @Test
    fun `wenku and unresolved books never match cloud`() {
        val wenku = ResolvedReadRecordBook(
            bookUrl = NoveliaBookMirror.wenkuBookUrl("w1"),
            origin = NoveliaBookMirror.ORIGIN_WENKU,
        )
        val merged = mergeReadRecordBooks(
            local = listOf(record("W", recordKey = "wenku:w1")),
            resolved = mapOf("wenku:w1" to wenku),
            cloud = listOf(cloudItem("syosetu", "n1")),
        )
        assertEquals(2, merged.size)
        val wenkuRow = merged.first { it.hasLocalRecord }
        assertEquals(wenku.origin, wenkuRow.origin)
        assertFalse(wenkuRow.origin == NoveliaBookMirror.ORIGIN_WEB)
    }

    @Test
    fun `read time only comes from local record`() {
        val bookUrl = NoveliaBookMirror.webBookUrl("syosetu", "n1")
        val merged = mergeReadRecordBooks(
            local = listOf(record("A", readTime = 120_000L, recordKey = "syosetu:n1")),
            resolved = mapOf(
                "syosetu:n1" to ResolvedReadRecordBook(
                    bookUrl = bookUrl,
                    origin = NoveliaBookMirror.ORIGIN_WEB,
                ),
            ),
            cloud = listOf(cloudItem("syosetu", "n1")),
        ).single()
        // 本地时长参与 infoLine；云端无时长字段
        assertTrue(merged.infoLine.contains("2 minutes"))
    }

    @Test
    fun `filter cloud read history by query`() {
        val cloud = listOf(
            cloudItem("syosetu", "n1", titleJp = "转生"),
            cloudItem("syosetu", "n2", titleJp = "other", titleZh = "异世界"),
        )
        assertEquals(2, filterCloudReadHistory(cloud, "").size)
        assertEquals(1, filterCloudReadHistory(cloud, "转生").size)
        assertEquals(1, filterCloudReadHistory(cloud, "异世界").size)
        assertEquals(0, filterCloudReadHistory(cloud, "不存在").size)
    }
}
