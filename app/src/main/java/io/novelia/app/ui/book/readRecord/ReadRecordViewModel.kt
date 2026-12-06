package io.novelia.app.ui.book.readRecord

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.hutool.core.date.DateUtil
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.readRecord.ReadRecord
import io.novelia.app.data.entities.readRecord.ReadRecordDetail
import io.novelia.app.data.entities.readRecord.ReadRecordSession
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.data.repository.ReadRecordRepository
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaShelfRepository
import io.novelia.app.domain.novelia.NoveliaWebReadHistoryItem
import io.novelia.app.domain.usecase.readRecord.filterCloudReadHistory
import io.novelia.app.domain.usecase.readRecord.localReadRecordBookUi
import io.novelia.app.domain.usecase.readRecord.mergeReadRecordBooks
import io.novelia.app.model.cache.ReadHistoryMemoryCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date

data class ReadRecordUiState(
    val isLoading: Boolean = true,
    val totalReadTime: Long = 0,
    val groupedRecords: Map<String, List<ReadRecordDetail>> = emptyMap(),
    val timelineRecords: Map<String, List<ReadRecordSession>> = emptyMap(),
    val latestRecords: List<ReadRecord> = emptyList(),
    val latestBooks: List<ReadRecordBookUi> = emptyList(),
    val resolvedBooks: Map<String, ReadRecordBookUi> = emptyMap(),
    val selectedDate: LocalDate? = null,
    val searchKey: String? = null,
    val dailyReadCounts: Map<LocalDate, Int> = emptyMap(),
    val dailyReadTimes: Map<LocalDate, Long> = emptyMap(),
    val cloudHistoryAvailable: Boolean = false,
    val cloudHistoryPaused: Boolean = false,
    val cloudHistoryStateLoaded: Boolean = false,
    val cloudHistoryBusy: Boolean = false,
    val cloudHistoryError: String? = null,
)

private data class CloudHistoryStatus(
    val isAvailable: Boolean = false,
    val paused: Boolean = false,
    val stateLoaded: Boolean = false,
    val loading: Boolean = false,
    val updating: Boolean = false,
    val error: String? = null,
)

enum class DisplayMode {
    AGGREGATE,
    TIMELINE,
    LATEST
}

@OptIn(ExperimentalCoroutinesApi::class)
class ReadRecordViewModel(
    private val repository: ReadRecordRepository,
    private val bookRepository: BookRepository,
    private val sessionGateway: NoveliaSessionGateway,
    private val shelfRepository: NoveliaShelfRepository,
    private val historyCache: ReadHistoryMemoryCache,
) : ViewModel() {

    private val _displayMode = MutableStateFlow(DisplayMode.AGGREGATE)
    val displayMode = _displayMode.asStateFlow()
    private val _searchKey = MutableStateFlow("")
    private val _selectedDate = MutableStateFlow<LocalDate?>(null)
    private val bookCache = mutableMapOf<String, Book?>()
    private val cloudHistory = MutableStateFlow(historyCache.get().orEmpty())
    private val cloudHistoryStatus = MutableStateFlow(CloudHistoryStatus())

    init {
        viewModelScope.launch {
            sessionGateway.observeSession().collect { session ->
                if (session == null) {
                    historyCache.clear()
                    cloudHistory.value = emptyList()
                    cloudHistoryStatus.value = CloudHistoryStatus()
                } else {
                    historyCache.get()?.let { cloudHistory.value = it }
                    cloudHistoryStatus.update {
                        it.copy(isAvailable = true, loading = true, error = null)
                    }
                    refreshCloudHistory()
                }
            }
        }
    }

    private val loadedDataFlow = _searchKey
        .flatMapLatest { query ->
            combine(
                repository.getAllRecordDetails(query),
                repository.getLatestReadRecords(query),
                repository.getAllSessions(),
                repository.getTotalReadTime()
            ) { details, latest, sessions, totalTime ->
                LoadedData(totalTime, details, latest, sessions)
            }
        }

    val uiState: StateFlow<ReadRecordUiState> = combine(
        loadedDataFlow,
        _selectedDate,
        _searchKey,
        cloudHistory,
        cloudHistoryStatus,
    ) { data, selectedDate, searchKey, cloud, cloudStatus ->
        RawUi(data, selectedDate, searchKey, cloud, cloudStatus)
    }.mapLatest { raw ->
        raw.toUiState()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ReadRecordUiState(isLoading = true)
    )

    fun setSearchKey(query: String) {
        _searchKey.value = query
    }

    fun setDisplayMode(mode: DisplayMode) {
        _displayMode.value = mode
    }

    fun setSelectedDate(date: LocalDate?) {
        _selectedDate.value = date
    }

    fun toggleWebReadHistoryPaused() {
        val current = cloudHistoryStatus.value
        if (!current.isAvailable || current.loading || current.updating) return
        if (!current.stateLoaded) {
            viewModelScope.launch {
                cloudHistoryStatus.update { it.copy(loading = true, error = null) }
                refreshCloudHistory()
            }
            return
        }
        val nextPaused = !current.paused
        viewModelScope.launch {
            cloudHistoryStatus.update { it.copy(updating = true, error = null) }
            try {
                shelfRepository.setWebReadHistoryPaused(nextPaused)
                cloudHistoryStatus.update {
                    it.copy(paused = nextPaused, updating = false, error = null)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cloudHistoryStatus.update {
                    it.copy(updating = false, error = e.message.orEmpty())
                }
            }
        }
    }

    fun deleteWebReadHistory(item: NoveliaWebReadHistoryItem) {
        if (cloudHistoryStatus.value.updating) return
        viewModelScope.launch {
            cloudHistoryStatus.update { it.copy(updating = true, error = null) }
            try {
                shelfRepository.deleteWebReadHistory(item.providerId, item.novelId)
                val remaining = cloudHistory.value.filterNot {
                    it.providerId == item.providerId && it.novelId == item.novelId
                }
                cloudHistory.value = remaining
                historyCache.put(remaining)
                cloudHistoryStatus.update { it.copy(updating = false, error = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cloudHistoryStatus.update {
                    it.copy(updating = false, error = e.message.orEmpty())
                }
            }
        }
    }

    fun clearWebReadHistory() {
        if (cloudHistoryStatus.value.updating) return
        viewModelScope.launch {
            cloudHistoryStatus.update { it.copy(updating = true, error = null) }
            try {
                shelfRepository.clearWebReadHistory()
                cloudHistory.value = emptyList()
                historyCache.put(emptyList())
                cloudHistoryStatus.update { it.copy(updating = false, error = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cloudHistoryStatus.update {
                    it.copy(updating = false, error = e.message.orEmpty())
                }
            }
        }
    }

    private suspend fun refreshCloudHistory() {
        try {
            val paused = shelfRepository.isWebReadHistoryPaused()
            val page = shelfRepository.listWebReadHistory(
                page = 0,
                pageSize = CLOUD_HISTORY_PAGE_SIZE,
            )
            historyCache.put(page.items)
            cloudHistory.value = page.items
            cloudHistoryStatus.update {
                it.copy(
                    isAvailable = true,
                    paused = paused,
                    stateLoaded = true,
                    loading = false,
                    error = null,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            cloudHistoryStatus.update {
                it.copy(loading = false, error = e.message.orEmpty())
            }
        }
    }

    fun deleteDetail(detail: ReadRecordDetail) {
        viewModelScope.launch { repository.deleteDetail(detail) }
    }

    fun deleteSession(session: ReadRecordSession) {
        viewModelScope.launch { repository.deleteSession(session) }
    }

    fun deleteReadRecord(record: ReadRecord) {
        viewModelScope.launch { repository.deleteReadRecord(record) }
    }

    private fun mergeContinuousSessions(sessions: List<ReadRecordSession>): List<ReadRecordSession> {
        if (sessions.isEmpty()) return emptyList()
        val mergedList = mutableListOf<ReadRecordSession>()
        mergedList.add(sessions.first().copy())

        val gapLimit = 20 * 60 * 1000L

        for (i in 1 until sessions.size) {
            val current = sessions[i]
            val last = mergedList.last()
            if (current.recordKey == last.recordKey &&
                (current.startTime - last.endTime) <= gapLimit
            ) {
                mergedList[mergedList.lastIndex] = last.copy(endTime = current.endTime)
            } else {
                mergedList.add(current.copy())
            }
        }
        return mergedList
    }

    suspend fun getChapterTitle(bookName: String, bookAuthor: String, chapterIndexLong: Long): String? {
        return bookRepository.getChapterTitle(bookName, bookAuthor, chapterIndexLong.toInt())
    }

    suspend fun getBook(recordKey: String, bookName: String, bookAuthor: String): Book? {
        if (bookCache.containsKey(recordKey)) return bookCache[recordKey]
        val book = io.novelia.app.data.novelia.NoveliaBookMirror
            .bookUrlForReadRecordKey(recordKey)
            ?.let { bookRepository.getBook(it) }
            ?: bookRepository.findPreferred(bookName, bookAuthor)
        return book.also { bookCache[recordKey] = it }
    }

    suspend fun getBookCover(
        recordKey: String,
        bookName: String,
        bookAuthor: String,
    ): String? {
        return getBook(recordKey, bookName, bookAuthor)?.readRecordDisplayCover()
    }

    suspend fun getMergeCandidates(targetRecord: ReadRecord): List<ReadRecord> {
        return repository.getMergeCandidates(targetRecord)
    }

    fun mergeReadRecords(targetRecord: ReadRecord, sourceRecords: List<ReadRecord>) {
        if (sourceRecords.isEmpty()) return
        viewModelScope.launch {
            repository.mergeReadRecordInto(targetRecord, sourceRecords)
        }
    }

    private suspend fun RawUi.toUiState(): ReadRecordUiState {
        val dateStr = selectedDate?.format(DateTimeFormatter.ISO_LOCAL_DATE)

        val dailyCounts = data.details
            .groupBy { it.date }
            .mapKeys { LocalDate.parse(it.key, DateTimeFormatter.ISO_LOCAL_DATE) }
            .mapValues { it.value.size }

        val dailyTimes = data.sessions
            .groupBy { DateUtil.format(Date(it.startTime), "yyyy-MM-dd") }
            .mapKeys { LocalDate.parse(it.key, DateTimeFormatter.ISO_LOCAL_DATE) }
            .mapValues { (_, sessions) ->
                sessions.sumOf { (it.endTime - it.startTime).coerceAtLeast(0L) }
            }

        val filteredDetails = data.details.filter { detail ->
            dateStr == null || detail.date == dateStr
        }

        val timelineMap = data.sessions
            .asSequence()
            .filter { session ->
                val sDate = DateUtil.format(Date(session.startTime), "yyyy-MM-dd")
                (dateStr == null || sDate == dateStr) &&
                        (searchKey.isEmpty() ||
                                session.bookName.contains(searchKey, ignoreCase = true) ||
                                session.bookAuthor.contains(searchKey, ignoreCase = true))
            }
            .groupBy { DateUtil.format(Date(it.startTime), "yyyy-MM-dd") }
            .mapValues { (_, sessions) ->
                mergeContinuousSessions(sessions).reversed()
            }
            .toSortedMap(compareByDescending { it })

        val keys = LinkedHashSet<String>()
        val displayByKey = LinkedHashMap<String, Pair<String, String>>()
        data.latestRecords.forEach {
            keys += it.recordKey
            displayByKey.putIfAbsent(it.recordKey, it.bookName to it.bookAuthor)
        }
        filteredDetails.forEach {
            keys += it.recordKey
            displayByKey.putIfAbsent(it.recordKey, it.bookName to it.bookAuthor)
        }
        timelineMap.values.forEach { sessions ->
            sessions.forEach {
                keys += it.recordKey
                displayByKey.putIfAbsent(it.recordKey, it.bookName to it.bookAuthor)
            }
        }
        val resolved = keys.associateWith { recordKey ->
            val (name, author) = displayByKey[recordKey] ?: ("" to "")
            getBook(recordKey, name, author)?.toResolvedReadRecordBook()
        }
        val resolvedBooks = keys.associateWith { recordKey ->
            val (name, author) = displayByKey[recordKey] ?: ("" to "")
            localReadRecordBookUi(
                recordKey = recordKey,
                name = name,
                author = author,
                book = resolved[recordKey],
                infoLine = "",
            )
        }
        return ReadRecordUiState(
            isLoading = false,
            totalReadTime = data.totalReadTime,
            groupedRecords = filteredDetails.groupBy { it.date },
            timelineRecords = timelineMap,
            latestRecords = data.latestRecords,
            latestBooks = mergeReadRecordBooks(
                local = data.latestRecords,
                resolved = resolved,
                cloud = filterCloudReadHistory(cloud, searchKey),
            ),
            resolvedBooks = resolvedBooks,
            selectedDate = selectedDate,
            searchKey = searchKey,
            dailyReadCounts = dailyCounts,
            dailyReadTimes = dailyTimes,
            cloudHistoryAvailable = cloudStatus.isAvailable,
            cloudHistoryPaused = cloudStatus.paused,
            cloudHistoryStateLoaded = cloudStatus.stateLoaded,
            cloudHistoryBusy = cloudStatus.loading || cloudStatus.updating,
            cloudHistoryError = cloudStatus.error,
        )
    }

    private data class LoadedData(
        val totalReadTime: Long,
        val details: List<ReadRecordDetail>,
        val latestRecords: List<ReadRecord>,
        val sessions: List<ReadRecordSession>
    )

    private data class RawUi(
        val data: LoadedData,
        val selectedDate: LocalDate?,
        val searchKey: String,
        val cloud: List<NoveliaWebReadHistoryItem>,
        val cloudStatus: CloudHistoryStatus,
    )

    private companion object {
        const val CLOUD_HISTORY_PAGE_SIZE = 50
    }
}