package io.novelia.app.domain.novelia

interface NoveliaShelfRepository {
    /** GET user/favored — 两套夹列表 */
    suspend fun listFolders(): NoveliaFavoredFolderLists

    suspend fun createFolder(kind: NoveliaContentKind, title: String): String

    suspend fun renameFolder(kind: NoveliaContentKind, id: String, title: String)

    suspend fun deleteFolder(kind: NoveliaContentKind, id: String)

    suspend fun listWeb(
        page: Int,
        pageSize: Int,
        query: String = "",
        favoredId: String = NoveliaShelfIds.ALL_FOLDERS,
    ): NoveliaPage<NoveliaBookSummary>

    suspend fun listWenku(
        page: Int,
        pageSize: Int,
        favoredId: String = NoveliaShelfIds.ALL_FOLDERS,
    ): NoveliaPage<NoveliaBookSummary>

    suspend fun addWeb(
        providerId: String,
        novelId: String,
        favoredId: String = NoveliaShelfIds.DEFAULT_FOLDER,
    )

    suspend fun removeWeb(
        providerId: String,
        novelId: String,
        favoredId: String = NoveliaShelfIds.DEFAULT_FOLDER,
    )

    suspend fun addWenku(
        novelId: String,
        favoredId: String = NoveliaShelfIds.DEFAULT_FOLDER,
    )

    suspend fun removeWenku(
        novelId: String,
        favoredId: String = NoveliaShelfIds.DEFAULT_FOLDER,
    )

    suspend fun updateWebReadHistory(
        providerId: String,
        novelId: String,
        chapterId: String,
    )

    suspend fun listWebReadHistory(
        page: Int,
        pageSize: Int,
    ): NoveliaPage<NoveliaWebReadHistoryItem>

    suspend fun isWebReadHistoryPaused(): Boolean

    suspend fun setWebReadHistoryPaused(paused: Boolean)

    suspend fun clearWebReadHistory()

    suspend fun deleteWebReadHistory(providerId: String, novelId: String)
}

object NoveliaShelfIds {
    const val ALL_FOLDERS = "all"
    const val DEFAULT_FOLDER = "default"
}

