package io.novelia.app.domain.novelia

/**
 * Cloud-first shelf write operations used by Discover / Bookshelf / BookInfo.
 */
interface NoveliaShelfGateway {
    /** 刷新两套夹列表缓存（GET user/favored）。 */
    suspend fun syncFolders()

    /**
     * 同步单个种类的云书镜像。
     * [force]=false 时尊重 TTL（默认 5 min）；未过期则不打网。
     */
    suspend fun syncKind(
        kind: NoveliaContentKind,
        force: Boolean = false,
        pageSize: Int = 50,
    )

    /** 使某 kind 的 TTL 失效，下次 [syncKind] 必拉。 */
    fun invalidate(kind: NoveliaContentKind)

    /** 兼容旧路径：folders + 双 kind 强制同步（非默认进入路径）。 */
    suspend fun syncAll(pageSize: Int = 50)

    suspend fun addWeb(
        providerId: String,
        novelId: String,
        summary: NoveliaBookSummary,
        favoredId: String = NoveliaShelfIds.DEFAULT_FOLDER,
    )

    suspend fun addWenku(
        novelId: String,
        summary: NoveliaBookSummary,
        favoredId: String = NoveliaShelfIds.DEFAULT_FOLDER,
    )

    /**
     * PUT cloud favorite / 换夹. Caller owns local [io.novelia.app.data.entities.Book] persistence
     * (e.g. BookInfo already holds a fully loaded book + TOC).
     */
    suspend fun putFavorite(
        bookUrl: String,
        origin: String,
        favoredId: String = NoveliaShelfIds.DEFAULT_FOLDER,
    )

    /**
     * DELETE cloud favorite only. Caller owns local persistence.
     */
    suspend fun deleteFavorite(bookUrl: String, origin: String)

    /** DELETE cloud favorite, then remove the local mirror. */
    suspend fun removeByBookUrl(bookUrl: String, origin: String)

    suspend fun createFolder(kind: NoveliaContentKind, title: String): String

    suspend fun renameFolder(kind: NoveliaContentKind, id: String, title: String)

    suspend fun deleteFolder(kind: NoveliaContentKind, id: String)
}

