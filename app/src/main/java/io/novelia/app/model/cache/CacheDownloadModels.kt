package io.novelia.app.model.cache

import io.novelia.app.data.entities.BookChapter

/** 单章缓存失败的最大重试次数：缓存队列与阅读页预下载共用同一口径。 */
const val CACHE_DOWNLOAD_RETRY_LIMIT = 3

/**
 * 第 [attempt] 次失败后的退避时长（attempt 从 1 开始）。
 *
 * 上限压在 4 秒：独占 FIFO 下重试中的书仍占着队首，退避过长会让后面的书干等。
 */
internal fun cacheRetryBackoffMs(attempt: Int): Long = when (attempt) {
    1 -> 1_000L
    2 -> 2_000L
    else -> 4_000L
}

/** 本次失败后仍会重试时返回退避时长；用满次数或非法序号返回 0，避免最后一次空等。 */
internal fun cacheRetryDelayMs(attempt: Int): Long =
    if (attempt in 1 until CACHE_DOWNLOAD_RETRY_LIMIT) cacheRetryBackoffMs(attempt) else 0L

/** 只保留真正需要缓存的章节：卷名和已完整缓存的章节不进入下载队列。 */
internal fun Iterable<BookChapter>.pendingCacheChapterIndices(
    isComplete: (BookChapter) -> Boolean,
): List<Int> = asSequence()
    .filterNot { it.isVolume }
    .filterNot(isComplete)
    .map { it.index }
    .toList()

data class CacheDownloadRequest(
    val bookUrl: String,
    val selection: ChapterSelection,
    val source: CacheDownloadSource = CacheDownloadSource.Manual,
)

sealed interface ChapterSelection {
    data class Range(val start: Int, val end: Int) : ChapterSelection
    data class Indices(val values: Set<Int>) : ChapterSelection
    data class Single(val index: Int) : ChapterSelection
}

enum class CacheDownloadSource {
    Manual,
    Batch,
    ReadPreload,
}

data class CacheDownloadCandidate(
    val bookUrl: String,
    val chapterIndex: Int,
)

data class CacheDownloadQueueSnapshot(
    val waitingCount: Int,
)

data class CacheDownloadState(
    val isRunning: Boolean = false,
    val totalWaiting: Int = 0,
    val totalRunning: Int = 0,
    val totalPaused: Int = 0,
    val totalSuccess: Int = 0,
    val totalFailure: Int = 0,
    val books: Map<String, CacheBookDownloadState> = emptyMap(),
)

data class CacheBookDownloadState(
    val bookUrl: String,
    val waitingCount: Int = 0,
    val runningIndices: Set<Int> = emptySet(),
    val pausedIndices: Set<Int> = emptySet(),
    val failedIndices: Set<Int> = emptySet(),
    val successCount: Int = 0,
    val failureMessage: String? = null,
)

