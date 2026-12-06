package io.novelia.app.domain.novelia

/** 列表排序：`sort` 的五个合法值（默认 [Active]）。 */
enum class ForumSort(val apiValue: String) {
    Active("active"),
    Newest("newest"),
    Updated("updated"),
    Views("views"),
    Comments("comments"),
}

/**
 * 帖子列表筛选：`q` 搜索标题/正文、`tag` 逗号分隔的标签 id、`sort` 排序。
 * 空值一律不发对应 query（服务端对空 `q` 与空 `tag` 的处理未冻结）。
 */
data class ForumListFilter(
    val keyword: String = "",
    val tagIds: List<Int> = emptyList(),
    val sort: ForumSort = ForumSort.Active,
)

interface NoveliaForumRepository {
    suspend fun listArticles(
        page: Int,
        category: String,
        filter: ForumListFilter = ForumListFilter(),
        force: Boolean,
    ): NoveliaPage<ForumArticle>
    /** 分类可用的标签（`GET category` 的 tags；未配置标签的分类返回空表）。 */
    suspend fun categoryTags(category: String): List<ForumTag>
    suspend fun getArticle(id: String, page: Int, force: Boolean): ForumArticleDetail
    suspend fun listComments(articleId: String, page: Int): NoveliaPage<ForumComment>
    /** 帖内某条顶层评论的回复分页（GET post/{id}/comment/{rootId}/reply，20/页）。 */
    suspend fun listReplies(articleId: String, rootId: String, page: Int): NoveliaPage<ForumComment>
    suspend fun listCommentsBySite(site: String, page: Int): NoveliaPage<ForumComment>
    suspend fun createArticle(category: String, title: String, body: String): String
    suspend fun updateArticle(id: String, title: String, body: String, category: String)
    suspend fun deleteArticle(id: String)
    suspend fun setFavorite(id: String, favorited: Boolean)
    suspend fun listMyArticles(page: Int): NoveliaPage<ForumArticle>
    suspend fun listFavoriteArticles(page: Int): NoveliaPage<ForumArticle>
    suspend fun listBlockedUserIds(): Set<String>
    suspend fun setBlockedUser(userId: String, blocked: Boolean)
    suspend fun createComment(articleId: String, body: String, parentId: String?): String
    suspend fun createCommentBySite(site: String, body: String, parentId: String?): String
    suspend fun updateComment(id: String, body: String)
    suspend fun deleteComment(id: String)

    /** 书评（外部评论桥）：改/删只带 commentId，不带 siteKey。 */
    suspend fun updateCommentBySite(id: String, body: String)
    suspend fun deleteCommentBySite(id: String)
}
