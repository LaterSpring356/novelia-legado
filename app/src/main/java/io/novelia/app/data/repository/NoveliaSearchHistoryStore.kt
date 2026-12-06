package io.novelia.app.data.repository

import io.novelia.app.data.dao.NoveliaSearchHistoryDao
import io.novelia.app.data.dao.SearchKeywordDao
import io.novelia.app.data.entities.NoveliaSearchHistory
import io.novelia.app.data.entities.SearchKeyword
import io.novelia.app.domain.search.SearchCommittedQuery
import io.novelia.app.domain.search.SearchEditMode
import io.novelia.app.domain.search.SearchTag
import io.novelia.app.domain.search.SearchTagPolarity
import io.novelia.app.ui.main.novelia.discover.DiscoverSection
import io.novelia.app.utils.GSON
import io.novelia.app.utils.fromJsonArray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

interface NoveliaSearchHistoryStore {
    fun observe(): Flow<List<SearchCommittedQuery>>
    suspend fun save(query: SearchCommittedQuery)
    suspend fun delete(query: SearchCommittedQuery)
    suspend fun clear()
}

class NoveliaSearchHistoryStoreImpl(
    private val historyDao: NoveliaSearchHistoryDao,
    private val keywordDao: SearchKeywordDao,
) : NoveliaSearchHistoryStore {

    private val importLock = Mutex()
    @Volatile
    private var imported = false

    override fun observe(): Flow<List<SearchCommittedQuery>> {
        return flow {
            ensureImported()
            emitAll(historyDao.flowByTime().map { rows -> rows.map { it.toQuery() } })
        }
    }

    override suspend fun save(query: SearchCommittedQuery): Unit = withContext(Dispatchers.IO) {
        if (query.isEmpty) return@withContext
        ensureImported()
        val now = System.currentTimeMillis()
        val fingerprint = query.historyFingerprint
        val existing = historyDao.get(fingerprint)
        if (existing != null) {
            historyDao.update(existing.copy(lastUseTime = now))
        } else {
            historyDao.insert(query.toEntity(now))
        }
    }

    override suspend fun delete(query: SearchCommittedQuery): Unit = withContext(Dispatchers.IO) {
        historyDao.get(query.historyFingerprint)?.let { historyDao.delete(it) }
    }

    override suspend fun clear(): Unit = withContext(Dispatchers.IO) {
        historyDao.deleteAll()
        imported = true
    }

    private suspend fun ensureImported() {
        if (imported) return
        importLock.withLock {
            if (imported) return
            withContext(Dispatchers.IO) {
                if (historyDao.count() == 0) {
                    keywordDao.all.forEach { keyword ->
                        val query = keyword.toQuery()
                        if (!query.isEmpty) {
                            historyDao.insert(query.toEntity(keyword.lastUseTime))
                        }
                    }
                }
            }
            imported = true
        }
    }
}

private data class StoredSearchTag(
    val src: String = "",
    val dst: String = "",
    val polarity: String = SearchTagPolarity.Include.name,
)

fun SearchCommittedQuery.toEntity(time: Long = System.currentTimeMillis()): NoveliaSearchHistory {
    return NoveliaSearchHistory(
        fingerprint = historyFingerprint,
        mode = mode.name,
        keyword = keyword,
        tagsJson = GSON.toJson(tags.map { StoredSearchTag(it.src, it.dst, it.polarity.name) }),
        advancedRaw = advancedRaw,
        tab = tab.name,
        lastUseTime = time,
    )
}

fun NoveliaSearchHistory.toQuery(): SearchCommittedQuery {
    val tags = GSON.fromJsonArray<StoredSearchTag>(tagsJson).getOrNull().orEmpty().map { stored ->
        SearchTag(
            src = stored.src,
            dst = stored.dst,
            polarity = runCatching { SearchTagPolarity.valueOf(stored.polarity) }
                .getOrDefault(SearchTagPolarity.Include),
        )
    }
    return SearchCommittedQuery(
        mode = runCatching { SearchEditMode.valueOf(mode) }.getOrDefault(SearchEditMode.Simple),
        keyword = keyword,
        tags = tags,
        advancedRaw = advancedRaw,
        tab = runCatching { DiscoverSection.valueOf(tab) }.getOrDefault(DiscoverSection.Web),
    )
}

private fun SearchKeyword.toQuery(): SearchCommittedQuery {
    return SearchCommittedQuery(
        keyword = word,
        tab = DiscoverSection.Web,
    )
}

class MemoryNoveliaSearchHistoryStore : NoveliaSearchHistoryStore {
    private val items = LinkedHashMap<String, SearchCommittedQuery>()
    private val flow = kotlinx.coroutines.flow.MutableStateFlow<List<SearchCommittedQuery>>(emptyList())

    override fun observe(): Flow<List<SearchCommittedQuery>> = flow

    override suspend fun save(query: SearchCommittedQuery) {
        if (query.isEmpty) return
        items.remove(query.historyFingerprint)
        items[query.historyFingerprint] = query
        publish()
    }

    override suspend fun delete(query: SearchCommittedQuery) {
        items.remove(query.historyFingerprint)
        publish()
    }

    override suspend fun clear() {
        items.clear()
        publish()
    }

    private fun publish() {
        flow.value = items.values.reversed()
    }
}
