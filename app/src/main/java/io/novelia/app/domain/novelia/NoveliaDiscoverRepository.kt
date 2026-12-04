package io.novelia.app.domain.novelia

interface NoveliaDiscoverRepository {
    suspend fun listBanners(): List<NoveliaBanner> = emptyList()

    suspend fun list(
        kind: NoveliaContentKind,
        page: Int,
        pageSize: Int,
        query: String,
        filters: NoveliaSearchFilters = NoveliaSearchFilters.DEFAULT,
    ): NoveliaPage<NoveliaBookSummary>

    suspend fun listRank(
        providerId: String,
        typeId: String,
        page: Int,
        pageSize: Int,
        genre: String?,
        range: String?,
        status: String?,
    ): NoveliaPage<NoveliaBookSummary> = error("Ranking is not supported by this repository")

    fun invalidateListCache(kind: NoveliaContentKind) = Unit

    fun invalidateRankCache() = Unit

    fun invalidateBannerCache() = Unit
}

/**
 * Novelia API 搜索过滤参数。
 * 仅 Web 小说端点使用全部字段；Wenku 端点使用 wenkuLevel（level）。
 */
data class NoveliaSearchFilters(
    val providers: String = DEFAULT_PROVIDERS,
    val type: String = "0",
    val level: String = "1",
    val wenkuLevel: String = "0",
    val sort: String = "0",
    val translate: String = "0",
    val wordCount: NoveliaWordCountFilter = NoveliaWordCountFilter.Any,
) {
    companion object {
        // 与 NoveliaApiConfig.DefaultWebProviders 保持同步
        private const val DEFAULT_PROVIDERS = "kakuyomu,syosetu,novelup,hameln,pixiv,alphapolis"
        val DEFAULT = NoveliaSearchFilters()
    }
}
