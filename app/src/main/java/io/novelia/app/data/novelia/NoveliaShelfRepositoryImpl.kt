package io.novelia.app.data.novelia

import io.novelia.app.data.novelia.api.CreateFavoredFolderDto
import io.novelia.app.data.novelia.api.NoveliaApiConfig
import io.novelia.app.data.novelia.api.NoveliaHttpClient
import io.novelia.app.data.novelia.api.UserFavoredListDto
import io.novelia.app.data.novelia.api.WebNovelListResponseDto
import io.novelia.app.data.novelia.api.WenkuListResponseDto
import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaFavoredFolder
import io.novelia.app.domain.novelia.NoveliaFavoredFolderLists
import io.novelia.app.domain.novelia.NoveliaPage
import io.novelia.app.domain.novelia.NoveliaShelfRepository
import io.novelia.app.domain.novelia.NoveliaWebReadHistoryItem
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

class NoveliaShelfRepositoryImpl(
    private val httpClient: NoveliaHttpClient,
) : NoveliaShelfRepository {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override suspend fun listFolders(): NoveliaFavoredFolderLists {
        val response = httpClient.getText("user/favored")
        val dto = json.decodeFromString(UserFavoredListDto.serializer(), response)
        return NoveliaFavoredFolderLists(
            web = dto.favoredWeb.map {
                NoveliaFavoredFolder(
                    id = it.id,
                    title = it.title,
                    kind = NoveliaContentKind.Web,
                )
            },
            wenku = dto.favoredWenku.map {
                NoveliaFavoredFolder(
                    id = it.id,
                    title = it.title,
                    kind = NoveliaContentKind.Wenku,
                )
            },
        )
    }

    override suspend fun createFolder(kind: NoveliaContentKind, title: String): String {
        val body = json.encodeToString(CreateFavoredFolderDto.serializer(), CreateFavoredFolderDto(title))
        val response = httpClient.postText(folderCollectionPath(kind), body = body)
        return parseCreatedFolderId(response)
    }

    override suspend fun renameFolder(kind: NoveliaContentKind, id: String, title: String) {
        val body = json.encodeToString(CreateFavoredFolderDto.serializer(), CreateFavoredFolderDto(title))
        httpClient.putText("${folderCollectionPath(kind)}/$id", body = body)
    }

    override suspend fun deleteFolder(kind: NoveliaContentKind, id: String) {
        httpClient.deleteText("${folderCollectionPath(kind)}/$id")
    }

    override suspend fun listWeb(
        page: Int,
        pageSize: Int,
        query: String,
        favoredId: String,
    ): NoveliaPage<NoveliaBookSummary> {
        val response = httpClient.getText(
            "user/favored-web/$favoredId",
            mapOf(
                "page" to page.toString(),
                "pageSize" to pageSize.toString(),
                "query" to query,
                "provider" to NoveliaApiConfig.DefaultWebProviders,
                "type" to "0",
                "level" to "0",
                "translate" to "0",
                "sort" to "update",
            ),
        )
        val dto = json.decodeFromString(WebNovelListResponseDto.serializer(), response)
        return NoveliaPage(
            items = dto.items.map { item ->
                NoveliaBookSummary(
                    stableId = NoveliaBookMirror.stableId(
                        kind = NoveliaContentKind.Web,
                        providerOrId = item.providerId,
                        novelId = item.novelId,
                    ),
                    title = item.titleJp.orEmpty(),
                    titleZh = item.titleZh,
                    attentions = item.attentions,
                    tags = item.keywords,
                    status = item.type,
                    total = item.total,
                    updatedAt = item.updateAt,
                    favoredId = item.favored?.takeIf { it.isNotBlank() },
                )
            },
            pageNumber = dto.pageNumber,
        )
    }

    override suspend fun listWenku(
        page: Int,
        pageSize: Int,
        favoredId: String,
    ): NoveliaPage<NoveliaBookSummary> {
        val response = httpClient.getText(
            "user/favored-wenku/$favoredId",
            mapOf(
                "page" to page.toString(),
                "pageSize" to pageSize.toString(),
                "sort" to "update",
            ),
        )
        val dto = json.decodeFromString(WenkuListResponseDto.serializer(), response)
        return NoveliaPage(
            items = dto.items.map { item ->
                NoveliaBookSummary(
                    stableId = NoveliaBookMirror.stableId(
                        kind = NoveliaContentKind.Wenku,
                        providerOrId = item.id,
                    ),
                    title = item.title,
                    titleZh = item.titleZh,
                    cover = item.cover,
                    authors = item.authors,
                    attentions = item.attentions,
                    tags = item.keywords,
                    summary = item.introduction,
                    status = item.type,
                    total = item.total,
                    updatedAt = item.updateAt,
                    favoredId = item.favored?.takeIf { it.isNotBlank() },
                )
            },
            pageNumber = dto.pageNumber,
        )
    }

    override suspend fun addWeb(providerId: String, novelId: String, favoredId: String) {
        httpClient.putText("user/favored-web/$favoredId/$providerId/$novelId")
    }

    override suspend fun removeWeb(providerId: String, novelId: String, favoredId: String) {
        httpClient.deleteText("user/favored-web/$favoredId/$providerId/$novelId")
    }

    override suspend fun addWenku(novelId: String, favoredId: String) {
        httpClient.putText("user/favored-wenku/$favoredId/$novelId")
    }

    override suspend fun removeWenku(novelId: String, favoredId: String) {
        httpClient.deleteText("user/favored-wenku/$favoredId/$novelId")
    }

    override suspend fun updateWebReadHistory(
        providerId: String,
        novelId: String,
        chapterId: String,
    ) {
        val body = json.encodeToString(String.serializer(), chapterId)
        httpClient.putText("user/read-history/$providerId/$novelId", body = body)
    }

    override suspend fun listWebReadHistory(
        page: Int,
        pageSize: Int,
    ): NoveliaPage<NoveliaWebReadHistoryItem> {
        val response = httpClient.getText(
            "user/read-history",
            mapOf(
                "page" to page.toString(),
                "pageSize" to pageSize.toString(),
            ),
        )
        val dto = json.decodeFromString(WebNovelListResponseDto.serializer(), response)
        return NoveliaPage(
            items = dto.items.map { item ->
                NoveliaWebReadHistoryItem(
                    providerId = item.providerId,
                    novelId = item.novelId,
                    titleJp = item.titleJp.orEmpty(),
                    titleZh = item.titleZh,
                    lastReadAt = item.lastReadAt,
                )
            },
            pageNumber = dto.pageNumber,
        )
    }

    override suspend fun isWebReadHistoryPaused(): Boolean {
        val response = httpClient.getText("user/read-history/paused")
        return json.decodeFromString(Boolean.serializer(), response)
    }

    override suspend fun setWebReadHistoryPaused(paused: Boolean) {
        if (paused) {
            httpClient.putText("user/read-history/paused")
        } else {
            httpClient.deleteText("user/read-history/paused")
        }
    }

    override suspend fun clearWebReadHistory() {
        httpClient.deleteText("user/read-history")
    }

    override suspend fun deleteWebReadHistory(providerId: String, novelId: String) {
        httpClient.deleteText("user/read-history/$providerId/$novelId")
    }

    private fun folderCollectionPath(kind: NoveliaContentKind): String = when (kind) {
        NoveliaContentKind.Web -> "user/favored-web"
        NoveliaContentKind.Wenku -> "user/favored-wenku"
    }

    companion object {
        /** 上游 create 返回纯文本 id，偶发 JSON 字符串引号。 */
        fun parseCreatedFolderId(raw: String): String =
            raw.trim().removeSurrounding("\"").trim()
    }
}
