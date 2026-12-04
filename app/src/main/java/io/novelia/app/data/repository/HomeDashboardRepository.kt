package io.novelia.app.data.repository

import io.novelia.app.data.dao.BookDao
import io.novelia.app.data.dao.ReadRecordDao
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.readRecord.HomeRecentBookRow
import io.novelia.app.data.local.preferences.LocalPreferencesKeys
import io.novelia.app.data.local.preferences.LocalPreferencesRepository
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.WenkuVolumeBooks
import io.novelia.app.domain.gateway.HomeDashboardGateway
import io.novelia.app.domain.model.DEFAULT_HOME_DASHBOARD_SECTIONS
import io.novelia.app.domain.model.HomeDashboardSection
import io.novelia.app.domain.model.HomeReadingBook
import io.novelia.app.ui.main.bookshelf.BookShelfItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

class HomeDashboardRepository(
    private val readRecordDao: ReadRecordDao,
    private val localPreferencesRepository: LocalPreferencesRepository,
    private val bookDao: BookDao,
) : HomeDashboardGateway {

    override fun observeTotalReadBooks(): Flow<Int> =
        readRecordDao.observeTotalReadBookCount()

    override fun observeTotalReadTime(): Flow<Long> =
        readRecordDao.getTotalReadTime().map { it ?: 0L }

    override fun observeReadTime(date: String): Flow<Long> =
        readRecordDao.observeReadTimeByDate(date).map { it ?: 0L }

    override fun observeReadTimeByDateRange(startDate: String, endDate: String): Flow<Map<String, Long>> =
        readRecordDao.observeReadTimeByDateRange(startDate, endDate).map { rows ->
            rows.associate { it.date to it.readTime }
        }

    override fun observeRecentBooks(limit: Int): Flow<List<HomeReadingBook>> =
        readRecordDao.observeRecentHomeBooks(limit).map { rows ->
            rows.map { row ->
                val book = resolveRecentBook(row)
                row.toHomeReadingBook(book)
            }
        }.flowOn(Dispatchers.IO)

    override fun observeRecentlyAddedBooks(limit: Int): Flow<List<HomeReadingBook>> =
        bookDao.observeRecentlyAddedBooks(limit).map { items ->
            items.map { it.toHomeReadingBook() }
        }

    override fun observeDailyGoal(defaultValue: Int): Flow<Int> =
        localPreferencesRepository.getPreference(
            LocalPreferencesKeys.DAILY_READING_GOAL_MINUTES,
            defaultValue,
        )

    override fun observeSelectedSourceSetUrl(): Flow<String?> =
        localPreferencesRepository.getPreference(
            LocalPreferencesKeys.HOME_SOURCE_SET_URL,
            "",
        ).map { it.takeIf(String::isNotBlank) }

    override fun observeVisibleSections(): Flow<Set<HomeDashboardSection>> =
        localPreferencesRepository.getPreference(
            LocalPreferencesKeys.HOME_DASHBOARD_SECTIONS,
            DEFAULT_HOME_DASHBOARD_SECTIONS.joinToString(",") { it.storageValue },
        ).map(HomeDashboardSection::fromStorage)

    override suspend fun updateDailyGoal(minutes: Int) {
        localPreferencesRepository.updatePreference(
            LocalPreferencesKeys.DAILY_READING_GOAL_MINUTES,
            minutes,
        )
    }

    override suspend fun updateSelectedSourceSetUrl(sourceUrl: String) {
        localPreferencesRepository.updatePreference(
            LocalPreferencesKeys.HOME_SOURCE_SET_URL,
            sourceUrl,
        )
    }

    override suspend fun updateVisibleSections(sections: Set<HomeDashboardSection>) {
        localPreferencesRepository.updatePreference(
            LocalPreferencesKeys.HOME_DASHBOARD_SECTIONS,
            HomeDashboardSection.entries
                .filter(sections::contains)
                .joinToString(",") { it.storageValue },
        )
    }

    private fun resolveRecentBook(row: HomeRecentBookRow): Book? {
        NoveliaBookMirror.bookUrlForReadRecordKey(row.recordKey)
            ?.let(bookDao::getBook)
            ?.let { return it }
        return pickPreferredRecentBook(
            named = bookDao.findByName(row.recordName),
            author = row.recordAuthor,
        )
    }
}

private fun HomeRecentBookRow.toHomeReadingBook(book: Book? = null) = HomeReadingBook(
    bookUrl = book?.bookUrl ?: bookUrl,
    name = recordName,
    author = recordAuthor,
    origin = book?.origin ?: origin,
    coverPath = resolveRecentDisplayCover(book, this),
    chapterTitle = book?.durChapterTitle ?: chapterTitle,
    chapterProgress = recentChapterProgress(
        totalChapterNum = book?.totalChapterNum?.takeIf { it > 0 } ?: totalChapterNum,
        chapterIndex = book?.durChapterIndex ?: chapterIndex,
    ),
    originName = book?.originName ?: originName.orEmpty(),
    type = book?.type ?: type ?: 0,
    kind = book?.kind ?: kind,
    variable = book?.variable ?: variable,
    latestChapterTitle = book?.latestChapterTitle ?: latestChapterTitle,
    latestChapterTime = book?.latestChapterTime ?: latestChapterTime ?: 0L,
    totalChapterNum = book?.totalChapterNum ?: totalChapterNum ?: 0,
    durChapterIndex = book?.durChapterIndex ?: chapterIndex ?: 0,
    durChapterPos = book?.durChapterPos ?: durChapterPos ?: 0,
)

private fun resolveRecentDisplayCover(book: Book?, row: HomeRecentBookRow): String? {
    val origin = book?.origin ?: row.origin
    val ownCover = book?.getDisplayCover()
        ?: if (row.customCoverUrl.isNullOrEmpty()) row.coverUrl else row.customCoverUrl
    val parent = when (book?.origin) {
        NoveliaBookMirror.ORIGIN_WENKU_VOLUME -> WenkuVolumeBooks.parentOf(book)
        NoveliaBookMirror.ORIGIN_WENKU -> book
        else -> null
    }
    val volumeCovers = parent
        ?.let(WenkuVolumeBooks::volumesOf)
        ?.map { it.cover }
        .orEmpty()
    return resolveRecentBookCover(
        origin = origin,
        coverPath = ownCover,
        parentCoverPath = parent?.getDisplayCover(),
        volumeCovers = volumeCovers,
    )
}

private fun recentChapterProgress(totalChapterNum: Int?, chapterIndex: Int?): Float? {
    if (totalChapterNum == null || totalChapterNum <= 0 || chapterIndex == null) return null
    return (chapterIndex + 1)
        .coerceIn(0, totalChapterNum)
        .toFloat() / totalChapterNum
}

private fun BookShelfItem.toHomeReadingBook() = HomeReadingBook(
    bookUrl = bookUrl,
    name = name,
    author = author,
    origin = origin,
    coverPath = getDisplayCover(),
    chapterTitle = durChapterTitle,
    chapterProgress = if (totalChapterNum > 0) {
        (durChapterIndex + 1)
            .coerceIn(0, totalChapterNum)
            .toFloat() / totalChapterNum
    } else {
        null
    },
    originName = originName,
    type = type,
    kind = kind,
    variable = variable,
    latestChapterTitle = latestChapterTitle,
    latestChapterTime = latestChapterTime,
    totalChapterNum = totalChapterNum,
    durChapterIndex = durChapterIndex,
    durChapterPos = durChapterPos,
)