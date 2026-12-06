package io.novelia.app.domain.usecase.readRecord

import io.novelia.app.data.entities.readRecord.ReadRecord
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.domain.novelia.NoveliaWebReadHistoryItem
import io.novelia.app.ui.book.readRecord.ReadRecordBookUi
import io.novelia.app.ui.book.readRecord.ReadRecordFormatter
import io.novelia.app.ui.main.novelia.bookcard.NoveliaBookCardMapper
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class ResolvedReadRecordBook(
    val bookUrl: String,
    val origin: String,
    val titleJp: String? = null,
    val titleZh: String? = null,
    val coverPath: String? = null,
)

fun mergeReadRecordBooks(
    local: List<ReadRecord>,
    resolved: Map<String, ResolvedReadRecordBook?>,
    cloud: List<NoveliaWebReadHistoryItem>,
): List<ReadRecordBookUi> {
    val cloudByKey = LinkedHashMap<String, NoveliaWebReadHistoryItem>(cloud.size)
    cloud.forEach { item ->
        cloudByKey.putIfAbsent(webHistoryKey(item.providerId, item.novelId), item)
    }
    val usedCloud = HashSet<String>()
    val merged = ArrayList<Pair<Long, ReadRecordBookUi>>(local.size + cloud.size)
    local.forEach { record ->
        val book = resolved[record.recordKey]
        val cloudItem = cloudByKey[record.recordKey]
        if (cloudItem != null) {
            usedCloud += webHistoryKey(cloudItem.providerId, cloudItem.novelId)
        }
        val lastRead = maxLastRead(record.lastRead, cloudItem?.lastReadAt)
        merged += lastRead to localBookUi(
            record = record,
            book = book,
            cloud = cloudItem,
            lastRead = lastRead,
        )
    }
    cloud.forEach { item ->
        val key = webHistoryKey(item.providerId, item.novelId)
        if (key in usedCloud) return@forEach
        val lastRead = normalizeEpochMs(item.lastReadAt)
        merged += lastRead to cloudOnlyBookUi(item, lastRead)
    }
    return merged
        .sortedByDescending { it.first }
        .map { it.second }
}

fun localReadRecordBookUi(
    recordKey: String,
    name: String,
    author: String,
    book: ResolvedReadRecordBook?,
    infoLine: String,
    localRecord: ReadRecord? = null,
): ReadRecordBookUi {
    val titles = NoveliaBookCardMapper.bilingualTitles(
        book?.titleJp?.takeIf { it.isNotBlank() } ?: name,
        book?.titleZh,
    )
    return ReadRecordBookUi(
        key = recordKey.ifBlank { NoveliaBookMirror.legacyReadRecordKey(name, author) },
        name = name,
        author = author,
        bookUrl = book?.bookUrl,
        origin = book?.origin,
        titlePrimary = titles.first.ifBlank { name },
        titleSecondary = titles.second,
        coverPath = book?.coverPath,
        infoLine = infoLine,
        localRecord = localRecord,
    )
}

fun filterCloudReadHistory(
    cloud: List<NoveliaWebReadHistoryItem>,
    query: String,
): List<NoveliaWebReadHistoryItem> {
    if (query.isBlank()) return cloud
    return cloud.filter { item ->
        item.titleJp.contains(query, ignoreCase = true) ||
            item.titleZh.orEmpty().contains(query, ignoreCase = true)
    }
}

internal fun readRecordInfoLine(readTime: Long, lastRead: Long): String {
    val duration = if (readTime > 0) ReadRecordFormatter.formatDuration(readTime) else null
    val time = if (lastRead > 0) {
        LAST_READ_FORMAT.format(Instant.ofEpochMilli(lastRead))
    } else {
        null
    }
    return listOfNotNull(duration, time).joinToString(" • ")
}

private fun localBookUi(
    record: ReadRecord,
    book: ResolvedReadRecordBook?,
    cloud: NoveliaWebReadHistoryItem?,
    lastRead: Long,
): ReadRecordBookUi {
    val titles = NoveliaBookCardMapper.bilingualTitles(
        cloud?.titleJp?.takeIf { it.isNotBlank() }
            ?: book?.titleJp?.takeIf { it.isNotBlank() }
            ?: record.bookName,
        cloud?.titleZh ?: book?.titleZh,
    )
    return ReadRecordBookUi(
        key = record.recordKey,
        name = record.bookName,
        author = record.bookAuthor,
        bookUrl = book?.bookUrl,
        origin = book?.origin,
        titlePrimary = titles.first.ifBlank { record.bookName },
        titleSecondary = titles.second,
        coverPath = book?.coverPath,
        infoLine = readRecordInfoLine(record.readTime, lastRead),
        localRecord = record,
        cloudRecord = cloud,
    )
}

private fun cloudOnlyBookUi(
    item: NoveliaWebReadHistoryItem,
    lastRead: Long,
): ReadRecordBookUi {
    val titles = NoveliaBookCardMapper.bilingualTitles(item.titleJp, item.titleZh)
    val primary = titles.first.ifBlank { item.titleZh.orEmpty() }
    return ReadRecordBookUi(
        key = webHistoryKey(item.providerId, item.novelId),
        name = primary,
        author = "",
        bookUrl = NoveliaBookMirror.webBookUrl(item.providerId, item.novelId),
        origin = NoveliaBookMirror.ORIGIN_WEB,
        titlePrimary = primary,
        titleSecondary = titles.second,
        coverPath = null,
        infoLine = readRecordInfoLine(0L, lastRead),
        localRecord = null,
        cloudRecord = item,
    )
}

private fun webHistoryKey(providerId: String, novelId: String): String =
    NoveliaBookMirror.stableId(io.novelia.app.domain.novelia.NoveliaContentKind.Web, providerId, novelId)

private fun maxLastRead(localMs: Long, cloudEpoch: Long?): Long {
    return maxOf(localMs, normalizeEpochMs(cloudEpoch))
}

private fun normalizeEpochMs(raw: Long?): Long {
    if (raw == null || raw <= 0L) return 0L
    return NoveliaBookCardMapper.normalizeEpochMs(raw)
}

private val LAST_READ_FORMAT = DateTimeFormatter
    .ofPattern("yyyy-MM-dd HH:mm")
    .withZone(ZoneId.systemDefault())