package io.novelia.app.data.novelia

import io.novelia.app.data.novelia.api.NoveliaApiConfig
import io.novelia.app.data.novelia.api.NoveliaHttpClient
import io.novelia.app.data.novelia.api.BannerDto
import io.novelia.app.data.novelia.api.WebNovelListResponseDto
import io.novelia.app.data.novelia.api.WenkuListResponseDto
import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaBanner
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaDiscoverRepository
import io.novelia.app.domain.novelia.NoveliaPage
import io.novelia.app.domain.novelia.NoveliaSearchFilters
import io.novelia.app.domain.novelia.NoveliaWordCountFilter
import io.novelia.app.domain.novelia.NoveliaTranslationProgress
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import io.novelia.performance.PreloadEventSink
import java.util.concurrent.atomic.AtomicLong

class NoveliaDiscoverRepositoryImpl(
    private val httpClient: NoveliaHttpClient,
) : NoveliaDiscoverRepository {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val metadataRequests = Semaphore(4)
    private val cacheLock = Any()
    private val cacheEntries = LinkedHashMap<String, CacheEntry>()
    private val cacheClock = AtomicLong(System.currentTimeMillis())
    private val inFlightRequests = java.util.concurrent.ConcurrentHashMap<String, CompletableDeferred<Any>>()

    override suspend fun listBanners(): List<NoveliaBanner> {
        getCached<List<NoveliaBanner>>(CACHE_KEY_BANNERS)?.let {
            PreloadEventSink.emit("network.cache hit banners")
            return it
        }
        val banners = coalesceRequest(CACHE_KEY_BANNERS) {
            val response = httpClient.getText("v1/banner/", mapOf("type" to "0"))
            json.decodeFromString<List<BannerDto>>(response)
                .asSequence()
                .filter { it.isActive && it.imageUrl.isNotBlank() }
                .sortedBy { it.sortOrder }
                .map {
                    NoveliaBanner(
                        id = it.id,
                        imageUrl = it.imageUrl,
                        linkUrl = it.linkUrl,
                        key = it.key,
                        focalX = it.focalX.coerceIn(0f, 1f),
                        focalY = it.focalY.coerceIn(0f, 1f),
                    )
                }
                .toList()
        }
        putCached(CACHE_KEY_BANNERS, banners, BANNER_CACHE_TTL_MS)
        PreloadEventSink.emit("network.cache store banners")
        return banners
    }

    override suspend fun list(
        kind: NoveliaContentKind,
        page: Int,
        pageSize: Int,
        query: String,
        filters: NoveliaSearchFilters,
    ): NoveliaPage<NoveliaBookSummary> {
        val cacheKey = "list:${kind.name}:$page:$pageSize:$query:${filters.hashCode()}"
        getCached<NoveliaPage<NoveliaBookSummary>>(cacheKey)?.let {
            PreloadEventSink.emit("network.cache hit list kind=${kind.name} page=$page")
            return it
        }
        val result = coalesceRequest(cacheKey) {
            when (kind) {
                NoveliaContentKind.Web -> listWeb(page, pageSize, query, filters)
                NoveliaContentKind.Wenku -> listWenku(page, pageSize, query, filters)
            }
        }
        putCached(cacheKey, result, LIST_CACHE_TTL_MS)
        PreloadEventSink.emit("network.cache store list kind=${kind.name} page=$page")
        return result
    }

    override fun invalidateListCache(kind: NoveliaContentKind) {
        val prefix = "list:${kind.name}:"
        synchronized(cacheLock) {
            cacheEntries.keys.removeAll { it.startsWith(prefix) }
        }
    }

    override fun invalidateRankCache() {
        synchronized(cacheLock) {
            cacheEntries.keys.removeAll { it.startsWith("rank:") }
        }
    }

    override fun invalidateBannerCache() {
        synchronized(cacheLock) { cacheEntries.remove(CACHE_KEY_BANNERS) }
    }

    override suspend fun listRank(
        providerId: String,
        typeId: String,
        page: Int,
        pageSize: Int,
        genre: String?,
        range: String?,
        status: String?,
    ): NoveliaPage<NoveliaBookSummary> {
        val cacheKey = "rank:$providerId:$typeId:$page:$pageSize:$genre:$range:$status"
        getCached<NoveliaPage<NoveliaBookSummary>>(cacheKey)?.let {
            PreloadEventSink.emit("network.cache hit rank provider=$providerId page=$page")
            return it
        }
        val params = buildMap {
            if (providerId == "syosetu") {
                put("type", when (typeId) {
                    "1" -> "流派"
                    "2" -> "综合"
                    "3" -> "异世界转生/转移"
                    else -> typeId
                })
                put("page", page.toString())
            }
            genre?.takeIf { it.isNotBlank() }?.let { put("genre", it) }
            range?.takeIf { it.isNotBlank() }?.let { put("range", it) }
            status?.takeIf { it.isNotBlank() }?.let { put("status", it) }
        }
        val result = coalesceRequest(cacheKey) {
            val response = httpClient.getText("novel/rank/$providerId", params)
            val dto = json.decodeFromString(WebNovelListResponseDto.serializer(), response)
            val items = dto.items.map { item ->
                NoveliaBookSummary(
                    stableId = "${item.providerId}:${item.novelId}",
                    title = item.titleJp.orEmpty(),
                    titleZh = item.titleZh,
                    attentions = item.attentions,
                    tags = item.keywords,
                    status = item.type,
                    total = item.total,
                    updatedAt = item.updateAt,
                    translation = NoveliaTranslationProgress(
                        total = item.total,
                        jp = item.jp,
                        sakura = item.sakura,
                        gpt = item.gpt,
                        youdao = item.youdao,
                        baidu = item.baidu,
                    ),
                )
            }
            NoveliaPage(
                items = items,
                pageNumber = dto.pageNumber,
                unfilteredItemCount = items.size,
            )
        }
        putCached(cacheKey, result, LIST_CACHE_TTL_MS)
        PreloadEventSink.emit("network.cache store rank provider=$providerId page=$page")
        return result
    }

    private suspend fun listWeb(
        page: Int,
        pageSize: Int,
        query: String,
        filters: NoveliaSearchFilters,
    ): NoveliaPage<NoveliaBookSummary> {
        // provider 不得为空，否则上游返回空页。ifBlank 仅兜底；正常路径 ViewModel 保证非空。
        val response = httpClient.getText(
            "novel",
            mapOf(
                "page" to page.toString(),
                "pageSize" to pageSize.toString(),
                "query" to query,
                "provider" to filters.providers.ifBlank { NoveliaApiConfig.DefaultWebProviders },
                "type" to filters.type,
                "level" to filters.level,
                "translate" to filters.translate,
                "sort" to filters.sort,
            ),
        )
        val dto = json.decodeFromString(WebNovelListResponseDto.serializer(), response)
        val items = dto.items.map { item ->
            NoveliaBookSummary(
                stableId = "${item.providerId}:${item.novelId}",
                title = item.titleJp.orEmpty(),
                titleZh = item.titleZh,
                attentions = item.attentions,
                tags = item.keywords,
                status = item.type,
                total = item.total,
                updatedAt = item.updateAt,
                translation = NoveliaTranslationProgress(
                    total = item.total,
                    jp = item.jp,
                    sakura = item.sakura,
                    gpt = item.gpt,
                    youdao = item.youdao,
                    baidu = item.baidu,
                ),
            )
        }
        val filtered = if (filters.wordCount == NoveliaWordCountFilter.Any) items else coroutineScope {
            items.map { item ->
                async(Dispatchers.IO) {
                    metadataRequests.withPermit {
                        val (providerId, novelId) = item.stableId.split(':', limit = 2)
                        val metadata = json.decodeFromString<WebCardMetadata>(
                            httpClient.getText("novel/$providerId/$novelId"),
                        )
                        item.copy(totalCharacters = metadata.totalCharacters)
                    }
                }
            }.awaitAll().filter { filters.wordCount.matches(it.totalCharacters) }
        }
        return NoveliaPage(
            items = filtered,
            pageNumber = dto.pageNumber,
            unfilteredItemCount = items.size,
        )
    }

    private suspend fun listWenku(
        page: Int,
        pageSize: Int,
        query: String,
        filters: NoveliaSearchFilters,
    ): NoveliaPage<NoveliaBookSummary> {
        val response = httpClient.getText(
            "wenku",
            mapOf(
                "page" to page.toString(),
                "pageSize" to pageSize.toString(),
                "query" to query,
                "level" to filters.wenkuLevel,
            ),
        )
        val dto = json.decodeFromString(WenkuListResponseDto.serializer(), response)
        val items = dto.items.map { item ->
            NoveliaBookSummary(
                stableId = "wenku:${item.id}",
                title = item.title,
                titleZh = item.titleZh,
                cover = item.cover,
                authors = item.authors,
                attentions = item.attentions,
                tags = item.keywords,
                // List cards do not render intro; drop long strings from page state.
                summary = null,
                status = item.type,
                total = item.total,
                updatedAt = item.updateAt,
            )
        }
        // 文库列表不返回 keywords；搜索结果从详情补齐，不依赖用户先打开详情页。
        val enriched = if (query.isBlank()) items else coroutineScope {
            items.map { item ->
                async(Dispatchers.IO) {
                    metadataRequests.withPermit {
                        try {
                            val metadata = json.decodeFromString<WenkuCardMetadata>(
                                httpClient.getText("wenku/${item.stableId.removePrefix("wenku:")}"),
                            )
                            item.copy(
                                tags = metadata.keywords.ifEmpty { item.tags },
                                translation = metadata.translationProgress(),
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: java.io.IOException) {
                            // 补充信息失败不丢弃已取得的搜索结果。
                            item
                        }
                    }
                }
            }.awaitAll()
        }
        return NoveliaPage(
            items = enriched,
            pageNumber = dto.pageNumber,
        )
    }

    @Serializable
    private data class WebCardMetadata(val totalCharacters: Int? = null)

    @Serializable
    private data class WenkuCardMetadata(
        val keywords: List<String> = emptyList(),
        val volumeJp: List<WenkuCardVolumeProgress>? = null,
        val volumeZh: List<String>? = null,
    ) {
        fun translationProgress(): NoveliaTranslationProgress {
            fun sumKnown(select: (WenkuCardVolumeProgress) -> Int?): Int? {
                val counts = volumeJp?.map { select(it) ?: return null } ?: return null
                return counts.sum()
            }
            return NoveliaTranslationProgress(
                total = sumKnown { it.total },
                sakura = sumKnown { it.sakura },
                gpt = sumKnown { it.gpt },
                youdao = sumKnown { it.youdao },
                baidu = sumKnown { it.baidu },
                uploadedVolumes = volumeZh?.size,
            )
        }
    }

    @Serializable
    private data class WenkuCardVolumeProgress(
        val total: Int? = null,
        val sakura: Int? = null,
        val gpt: Int? = null,
        val youdao: Int? = null,
        val baidu: Int? = null,
    )

    @Suppress("UNCHECKED_CAST")
    private fun <T> getCached(key: String): T? {
        val now = cacheClock.updateAndGet { maxOf(it + 1, System.currentTimeMillis()) }
        return synchronized(cacheLock) {
            val entry = cacheEntries[key] ?: return@synchronized null
            if (entry.expiresAtMillis <= now) {
                cacheEntries.remove(key)
                null
            } else {
                entry.value as T
            }
        }
    }

    private fun putCached(key: String, value: Any, ttlMillis: Long) {
        val now = cacheClock.updateAndGet { maxOf(it + 1, System.currentTimeMillis()) }
        synchronized(cacheLock) {
            cacheEntries[key] = CacheEntry(value, now, now + ttlMillis)
            while (cacheEntries.size > MAX_CACHE_ENTRIES) {
                val oldest = cacheEntries.minByOrNull { it.value.insertedAtMillis }?.key ?: break
                cacheEntries.remove(oldest)
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T> coalesceRequest(key: String, load: suspend () -> T): T {
        val pending = CompletableDeferred<Any>()
        val existing = inFlightRequests.putIfAbsent(key, pending)
        if (existing != null) {
            return existing.await() as T
        }
        return try {
            val value = load()
            pending.complete(value as Any)
            value
        } catch (throwable: Throwable) {
            pending.completeExceptionally(throwable)
            throw throwable
        } finally {
            inFlightRequests.remove(key, pending)
        }
    }

    private data class CacheEntry(
        val value: Any,
        val insertedAtMillis: Long,
        val expiresAtMillis: Long,
    )

    private companion object {
        const val CACHE_KEY_BANNERS = "banners"
        const val MAX_CACHE_ENTRIES = 64
        const val LIST_CACHE_TTL_MS = 60_000L
        const val BANNER_CACHE_TTL_MS = 300_000L
    }
}
