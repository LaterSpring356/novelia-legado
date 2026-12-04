package io.novelia.app.data.novelia

import io.novelia.app.data.novelia.api.ExternalCommentDto
import io.novelia.app.data.novelia.api.ExternalCommentListDto
import io.novelia.app.data.novelia.api.ForumCategoryDto
import io.novelia.app.data.novelia.api.ForumBlacklistListDto
import io.novelia.app.data.novelia.api.ForumCommentDto
import io.novelia.app.data.novelia.api.ForumCommentListDto
import io.novelia.app.data.novelia.api.ForumPostDto
import io.novelia.app.data.novelia.api.ForumPostListDto
import io.novelia.app.data.novelia.api.NoveliaHttpClient
import io.novelia.app.data.novelia.api.toEpochMillis
import io.novelia.app.data.novelia.forum.NoveliaForumWriteGuard
import io.novelia.app.domain.novelia.ForumArticle
import io.novelia.app.domain.novelia.ForumArticleDetail
import io.novelia.app.domain.novelia.ForumComment
import io.novelia.app.domain.novelia.ForumListFilter
import io.novelia.app.domain.novelia.ForumTag
import io.novelia.app.domain.novelia.NoveliaForumRepository
import io.novelia.app.domain.novelia.NoveliaPage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

class NoveliaForumRepositoryImpl(
    /** forum 域客户端：帖子、评论、分类与书评外部评论桥（全部流量都在 forum 域）。 */
    private val forumClient: NoveliaHttpClient,
) : NoveliaForumRepository {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val categoryMutex = Mutex()

    @Volatile
    private var categoryCache: ForumCategories? = null

    override suspend fun listArticles(
        page: Int,
        category: String,
        filter: ForumListFilter,
        force: Boolean,
    ): NoveliaPage<ForumArticle> {
        val slugById = categories().slugById
        val params = buildMap {
            put("page", apiPage(page))
            put("page_size", POST_PAGE_SIZE.toString())
            // 列表筛选用 slug（写入 body 用数字 categoryId，两者不可混）。
            put("category", category)
            filter.keyword.trim().takeIf { it.isNotEmpty() }?.let { put("q", it) }
            filter.tagIds.takeIf { it.isNotEmpty() }?.let { put("tag", it.joinToString(",")) }
            put("sort", filter.sort.apiValue)
        }
        val response = forumClient.getText("post", params)
        val dto = json.decodeFromString(ForumPostListDto.serializer(), response)
        return NoveliaPage(
            items = dto.items.map { it.toDomain(slugById[it.categoryId]) },
            pageNumber = page,
            total = dto.total,
        )
    }

    override suspend fun categoryTags(category: String): List<ForumTag> =
        categories().tagsBySlug[category.trim().lowercase()].orEmpty()

    override suspend fun getArticle(
        id: String,
        page: Int,
        force: Boolean,
    ): ForumArticleDetail {
        val articleResponse = forumClient.getText("post/$id")
        val articleDto = json.decodeFromString(ForumPostDto.serializer(), articleResponse)
        val comments = listComments(id, page)
        return ForumArticleDetail(
            article = articleDto.toDomain(categories().slugById[articleDto.categoryId]),
            content = articleDto.content,
            comments = comments.items,
            commentPageNumber = comments.pageNumber,
        )
    }

    override suspend fun listComments(articleId: String, page: Int): NoveliaPage<ForumComment> {
        val response = forumClient.getText(
            "post/$articleId/comment",
            mapOf(
                "page" to apiPage(page),
                "page_size" to COMMENT_PAGE_SIZE.toString(),
            ),
        )
        val dto = json.decodeFromString(ForumCommentListDto.serializer(), response)
        return NoveliaPage(
            items = dto.items.map { it.toDomain() },
            pageNumber = page,
            total = dto.total,
        )
    }

    override suspend fun listReplies(
        articleId: String,
        rootId: String,
        page: Int,
    ): NoveliaPage<ForumComment> {
        val response = forumClient.getText(
            "post/$articleId/comment/$rootId/reply",
            mapOf(
                "page" to apiPage(page),
                "page_size" to REPLY_PAGE_SIZE.toString(),
            ),
        )
        val dto = json.decodeFromString(ForumCommentListDto.serializer(), response)
        return NoveliaPage(
            items = dto.items.map { it.toDomain() },
            pageNumber = page,
            total = dto.total,
        )
    }

    override suspend fun listCommentsBySite(site: String, page: Int): NoveliaPage<ForumComment> {
        val commentsResponse = forumClient.getText(
            "external/comment/novel/$site",
            mapOf(
                "page" to apiPage(page),
                // 新契约是下划线的 page_size（旧接口用 pageSize）。
                "page_size" to COMMENT_PAGE_SIZE.toString(),
            ),
        )
        val commentsDto =
            json.decodeFromString(ExternalCommentListDto.serializer(), commentsResponse)
        return NoveliaPage(
            items = commentsDto.items.map { it.toDomain() },
            pageNumber = page,
            total = commentsDto.total,
        )
    }

    override suspend fun createArticle(category: String, title: String, body: String): String {
        NoveliaForumWriteGuard.ensureWritable()
        val response = forumClient.postText(
            "post",
            body = articleBody(category, title, body),
        )
        return parseCreatedId(response, fallbackLabel = "post")
    }

    override suspend fun updateArticle(id: String, title: String, body: String, category: String) {
        NoveliaForumWriteGuard.ensureWritable()
        forumClient.patchText("post/$id", body = articleBody(category, title, body))
    }

    override suspend fun setFavorite(id: String, favorited: Boolean) {
        NoveliaForumWriteGuard.ensureWritable()
        if (favorited) forumClient.putText("post/$id/favorite", body = "")
        else forumClient.deleteText("post/$id/favorite")
    }

    override suspend fun deleteArticle(id: String) {
        NoveliaForumWriteGuard.ensureWritable()
        forumClient.deleteText("post/$id")
    }

    override suspend fun listMyArticles(page: Int): NoveliaPage<ForumArticle> =
        listMine("me/post", page)

    override suspend fun listFavoriteArticles(page: Int): NoveliaPage<ForumArticle> =
        listMine("me/favorite", page)

    override suspend fun listBlockedUserIds(): Set<String> {
        val raw = forumClient.getText("me/blacklist")
        return json.decodeFromString(ForumBlacklistListDto.serializer(), raw).items
            .map { it.userId }
            .toSet()
    }

    override suspend fun setBlockedUser(userId: String, blocked: Boolean) {
        NoveliaForumWriteGuard.ensureWritable()
        if (blocked) forumClient.putText("me/blacklist/${userId.trim()}", body = "")
        else forumClient.deleteText("me/blacklist/${userId.trim()}")
    }

    private suspend fun listMine(path: String, page: Int): NoveliaPage<ForumArticle> {
        val response = forumClient.getText(
            path,
            mapOf("page" to apiPage(page), "page_size" to POST_PAGE_SIZE.toString()),
        )
        val dto = json.decodeFromString(ForumPostListDto.serializer(), response)
        val categories = categories()
        return NoveliaPage(
            items = dto.items.map { it.toDomain(categories.slugById[it.categoryId]) },
            pageNumber = page,
            total = dto.total,
        )
    }

    /**
     * 新契约的 page 是**1 起算**：实测 page=0 → HTTP 400「page 必须为正整数」。
     * app 内部（VM / NoveliaPage.pageNumber）统一 0 起算，故在适配层 +1。
     */
    private fun apiPage(page: Int): String = (page.coerceAtLeast(0) + 1).toString()

    /** 写入 body：分类用数字 categoryId（与列表筛选的 slug 不同），标签本批次恒空数组。 */
    private suspend fun articleBody(category: String, title: String, body: String): String =
        buildJsonObject {
            put("categoryId", categoryIdOf(category))
            put("title", title)
            put("content", body)
            putJsonArray("tagIds") { }
        }.toString()

    private suspend fun categoryIdOf(slug: String): Int =
        categories().idBySlug[slug.trim().lowercase()]
            ?: error("未知的论坛分类：$slug")

    /**
     * 论坛帖内评论（POST post/{id}/comment）。
     * [parentId] 必须是顶层 rootId（调用方按「回复一律挂 rootId」归一）；顶层评论传 null 并省略该字段。
     */
    override suspend fun createComment(articleId: String, body: String, parentId: String?): String {
        NoveliaForumWriteGuard.ensureWritable()
        val parent = parentId?.takeIf { it.isNotBlank() }
        val request = buildJsonObject {
            put("content", body)
            // 顶层省略 rootId（不是空串）：旧契约空 parent 触发 500 的教训保留。
            if (parent != null) put("rootId", parent)
        }
        val response = forumClient.postText("post/$articleId/comment", body = request.toString())
        return parseCreatedId(response, fallbackLabel = "comment", allowEmpty = true)
    }

    override suspend fun createCommentBySite(site: String, body: String, parentId: String?): String {
        NoveliaForumWriteGuard.ensureWritable()
        val parent = parentId?.takeIf { it.isNotBlank() }
        val request = buildJsonObject {
            put("content", body)
            // 顶层评论省略 rootId（不是空串）：旧契约空 parent 触发 500 的教训保留。
            if (parent != null) put("rootId", parent)
        }
        val response = forumClient.postText(
            "external/comment/novel/$site",
            body = request.toString(),
        )
        // 上游 createComment 返回 Unit → HTTP 200 空 body。
        return parseCreatedId(response, fallbackLabel = "comment", allowEmpty = true)
    }

    override suspend fun updateComment(id: String, body: String) {
        NoveliaForumWriteGuard.ensureWritable()
        forumClient.patchText(
            "comment/$id",
            body = buildJsonObject { put("content", body) }.toString(),
        )
    }

    override suspend fun deleteComment(id: String) {
        NoveliaForumWriteGuard.ensureWritable()
        forumClient.deleteText("comment/$id")
    }

    override suspend fun updateCommentBySite(id: String, body: String) {
        NoveliaForumWriteGuard.ensureWritable()
        forumClient.patchText(
            "external/comment/novel/$id",
            body = buildJsonObject { put("content", body) }.toString(),
        )
    }

    override suspend fun deleteCommentBySite(id: String) {
        NoveliaForumWriteGuard.ensureWritable()
        forumClient.deleteText("external/comment/novel/$id")
    }

    /**
     * Article create returns an id string (or `{id,...}`).
     * Comment create is Unit on upstream and may be an empty 200.
     */
    private fun parseCreatedId(
        response: String,
        fallbackLabel: String,
        allowEmpty: Boolean = false,
    ): String {
        val trimmed = response.trim()
        if (trimmed.isEmpty()) {
            if (allowEmpty) return ""
            error("创建$fallbackLabel 响应为空")
        }
        if (trimmed.startsWith("{")) {
            val id = json.parseToJsonElement(trimmed)
                .jsonObject["id"]
                ?.jsonPrimitive
                ?.contentOrNull
                ?.takeIf { it.isNotBlank() }
            return id ?: error("创建$fallbackLabel 响应缺少 id")
        }
        // Bare id string (rare / mock).
        return trimmed.trim('"')
    }

    private fun ForumPostDto.toDomain(categorySlug: String?) = ForumArticle(
        id = id,
        title = title,
        category = categorySlug,
        authorName = authorUsername?.takeIf { it.isNotBlank() },
        authorId = authorId,
        createdAt = createdAt.toEpochMillis(),
        updatedAt = updatedAt.toEpochMillis(),
        activeAt = activeAt.toEpochMillis(),
        commentCount = commentsCount,
        viewCount = viewsCount,
        // 无 pinned 布尔：pinOrder > 0 即置顶（实测该字段可能为 null）。
        pinned = (pinOrder ?: 0) > 0,
        locked = commentsLocked,
        tags = tags.map { ForumTag(id = it.id, name = it.name, color = it.color) },
        favorited = favorited,
        authorBlocked = authorBlocked,
    )

    private fun ForumCommentDto.toDomain(): ForumComment = ForumComment(
        id = id,
        articleId = postId,
        authorName = authorUsername?.takeIf { it.isNotBlank() },
        authorId = authorId,
        content = content,
        createdAt = createdAt.toEpochMillis(),
        parentId = rootId,
        rootId = rootId,
        status = status,
        // replies 是 {total, items} 信封；replyCount > items.size 时走 /comment/{rootId}/reply 分页。
        replyCount = maxOf(replyCount, replies?.total ?: 0),
        replies = replies?.items.orEmpty().map { it.toDomain() },
        authorBlocked = authorBlocked,
    )

    private fun ExternalCommentDto.toDomain(): ForumComment = ForumComment(
        id = id,
        authorName = authorUsername?.takeIf { it.isNotBlank() },
        authorId = authorId,
        content = content,
        createdAt = createdAt.toEpochMillis(),
        parentId = rootId,
        rootId = rootId,
        status = status,
        replyCount = maxOf(replyCount, replies?.total ?: 0),
        replies = replies?.items.orEmpty().map { it.toDomain() },
        authorBlocked = authorBlocked,
    )

    /**
     * 分类 slug ↔ 数字 id（进程内缓存）：列表筛选用 slug、写入 body 用数字 id，两者不可混。
     * `GET category` 是唯一事实来源；请求失败时回落到内置默认（分类属服务端数据，枚举只作兜底）。
     */
    private suspend fun categories(): ForumCategories {
        categoryCache?.let { return it }
        return categoryMutex.withLock {
            val cached = categoryCache
            if (cached != null) {
                cached
            } else {
                val resolved = runCatching { fetchCategories() }
                    .getOrNull()
                    ?.takeIf { it.idBySlug.isNotEmpty() }
                    ?: FallbackCategories
                categoryCache = resolved
                resolved
            }
        }
    }

    private suspend fun fetchCategories(): ForumCategories {
        val raw = forumClient.getText("category")
        val dtos = json.decodeFromString(ListSerializer(ForumCategoryDto.serializer()), raw)
        return ForumCategories(
            idBySlug = dtos.associate { it.slug.lowercase() to it.id },
            slugById = dtos.associate { it.id to it.slug },
            tagsBySlug = dtos.associate { dto ->
                dto.slug.lowercase() to dto.tags.map { ForumTag(it.id, it.name, it.color) }
            },
        )
    }

    private class ForumCategories(
        val idBySlug: Map<String, Int>,
        val slugById: Map<Int, String>,
        val tagsBySlug: Map<String, List<ForumTag>> = emptyMap(),
    )

    private companion object {
        const val POST_PAGE_SIZE = 20

        /** 外部评论桥与论坛评论接口的每页条数。 */
        const val COMMENT_PAGE_SIZE = 10

        /** 帖内回复分页（上游固定 20/页）。 */
        const val REPLY_PAGE_SIZE = 20

        /** 规格 §2.1 实测默认：novel 100 / announcements 1 / feedback 2。 */
        val FallbackCategories = ForumCategories(
            idBySlug = mapOf("novel" to 100, "announcements" to 1, "feedback" to 2),
            slugById = mapOf(100 to "novel", 1 to "announcements", 2 to "feedback"),
        )
    }
}
