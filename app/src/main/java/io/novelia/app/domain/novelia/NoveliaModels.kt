package io.novelia.app.domain.novelia

enum class NoveliaContentKind { Web, Wenku }

data class NoveliaPage<T>(
    val items: List<T>,
    val pageNumber: Int,
    /** 服务端返回的总条数；旧接口没有该字段时为 null，分页回落到「本页是否满页」。 */
    val total: Int? = null,
    /** 本地筛选前的条目数，分页不能使用筛选后的数量判断结束。 */
    val unfilteredItemCount: Int? = null,
) {
    /**
     * 新契约只回 total（没有 pageNumber）：本页有数据且已取条数 < total 时还有下一页；
     * total 缺失时回落到「本页是否满页」。
     */
    fun hasMore(pageSize: Int): Boolean {
        val count = unfilteredItemCount ?: items.size
        if (count == 0) return false
        val knownTotal = total ?: return count >= pageSize
        return (pageNumber + 1) * pageSize < knownTotal
    }
}

data class NoveliaWebReadHistoryItem(
    val providerId: String,
    val novelId: String,
    val titleJp: String,
    val titleZh: String? = null,
    val lastReadAt: Long? = null,
)

data class NoveliaBookSummary(
    val stableId: String,
    val title: String,
    val titleZh: String? = null,
    val cover: String? = null,
    val authors: List<String> = emptyList(),
    val attentions: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val summary: String? = null,
    val status: String? = null,
    val total: Int? = null,
    val updatedAt: Long? = null,
    /** 所属云收藏夹 id；list `all` 时上游返回；孤儿/旧镜像可为 null */
    val favoredId: String? = null,
    val totalCharacters: Int? = null,
    val translation: NoveliaTranslationProgress? = null,
) {
    val displayTitle: String get() = titleZh?.takeIf { it.isNotBlank() } ?: title
}

data class NoveliaBanner(
    val id: String,
    val imageUrl: String,
    val linkUrl: String? = null,
    val key: String? = null,
    val focalX: Float = 0.5f,
    val focalY: Float = 0.5f,
)

/** 网络小说以章计数，文库以分卷段落合计；缺字段保留未知，不推断为零。 */
data class NoveliaTranslationProgress(
    val total: Int? = null,
    val jp: Int? = null,
    val sakura: Int? = null,
    val gpt: Int? = null,
    val youdao: Int? = null,
    val baidu: Int? = null,
    val uploadedVolumes: Int? = null,
)

/** 云端收藏夹（网络 / 文库各一套，id 可跨 kind 碰撞） */
data class NoveliaFavoredFolder(
    val id: String,
    val title: String,
    val kind: NoveliaContentKind,
) {
    val isDefault: Boolean get() = id == NoveliaShelfIds.DEFAULT_FOLDER
}

data class NoveliaFavoredFolderLists(
    val web: List<NoveliaFavoredFolder> = emptyList(),
    val wenku: List<NoveliaFavoredFolder> = emptyList(),
) {
    fun of(kind: NoveliaContentKind): List<NoveliaFavoredFolder> = when (kind) {
        NoveliaContentKind.Web -> web
        NoveliaContentKind.Wenku -> wenku
    }
}

data class NoveliaSession(
    val accessToken: String,
    val refreshToken: String? = null,
    val user: NoveliaUser? = null,
    val expiresAtMillis: Long? = null,
)

data class NoveliaUser(
    val id: String? = null,
    val username: String? = null,
    val displayName: String? = null,
    val avatar: String? = null,
    val role: NoveliaUserRole? = null,
    val createdAtMillis: Long? = null,
)

enum class NoveliaUserRole(val level: Int) {
    Banned(0),
    Restricted(1),
    Member(2),
    Trusted(3),
    Admin(4),
    Unknown(-1);

    companion object {
        fun fromClaim(value: String?): NoveliaUserRole = when (value?.lowercase()) {
            "banned" -> Banned
            "restricted" -> Restricted
            "member" -> Member
            "trusted" -> Trusted
            "admin" -> Admin
            else -> Unknown
        }
    }
}

data class NoveliaCapabilities(
    val isSignedIn: Boolean,
    val isAdmin: Boolean,
    val hasNovelAccess: Boolean,
    val hasNsfwAccess: Boolean,
) {
    companion object {
        const val ACCOUNT_AGE_MILLIS = 30L * 24 * 60 * 60 * 1000

        fun from(
            user: NoveliaUser?,
            expiresAtMillis: Long?,
            nowMillis: Long,
        ): NoveliaCapabilities {
            val validSession = user != null && (expiresAtMillis == null || expiresAtMillis > nowMillis)
            val role = user?.role ?: NoveliaUserRole.Unknown
            val oldEnough = user?.createdAtMillis?.let {
                it <= nowMillis && nowMillis - it >= ACCOUNT_AGE_MILLIS
            } == true
            return NoveliaCapabilities(
                isSignedIn = validSession,
                isAdmin = validSession && role == NoveliaUserRole.Admin,
                hasNovelAccess = validSession && role.level >= NoveliaUserRole.Member.level && oldEnough,
                hasNsfwAccess = validSession && role.level >= NoveliaUserRole.Restricted.level && oldEnough,
            )
        }

        fun mayAttemptWrite(
            user: NoveliaUser?,
            expiresAtMillis: Long?,
            nowMillis: Long,
        ): Boolean {
            if (user == null || user.role == null || user.createdAtMillis == null) return true
            return from(user, expiresAtMillis, nowMillis).hasNovelAccess
        }
    }
}

data class NoveliaStrike(
    val id: Long,
    val reason: String,
    val evidence: String,
    val point: Int,
    val createdAt: Long?,
    val revokedAt: Long?,
)

data class NoveliaStrikePage(
    val total: Int = 0,
    val items: List<NoveliaStrike> = emptyList(),
    val latestStrikeId: Long = 0,
)

/** 论坛标签：`GET category` 的分类 tags 与帖子内嵌 tags 共用（帖子内嵌没有 sortOrder）。 */
data class ForumTag(
    val id: Int,
    val name: String,
    /** 服务端配色；0 表示未设色，UI 回落到主题色。 */
    val color: Int = 0,
)

data class ForumArticle(
    val id: String,
    val title: String,
    val category: String? = null,
    val authorName: String? = null,
    val authorId: String? = null,
    val createdAt: Long? = null,
    val updatedAt: Long? = null,
    /** 最后活跃时间（排序 `active` 的依据），列表卡片用它显示「最近活跃」。 */
    val activeAt: Long? = null,
    val commentCount: Int = 0,
    val viewCount: Int = 0,
    val pinned: Boolean = false,
    val locked: Boolean = false,
    val tags: List<ForumTag> = emptyList(),
    /** 当前登录用户是否已收藏；匿名请求恒 false。 */
    val favorited: Boolean = false,
    /** 作者是否在当前登录用户的黑名单（服务端打标；匿名恒 false）。 */
    val authorBlocked: Boolean = false,
)

data class ForumComment(
    val id: String,
    val articleId: String? = null,
    val authorName: String? = null,
    val authorId: String? = null,
    val content: String = "",
    val createdAt: Long? = null,
    val parentId: String? = null,
    val rootId: String? = null,
    /** 0 = 正常，1 = 已隐藏，2 = 已删除（服务端软删，内容被清空）。 */
    val status: Int = 0,
    /** 服务端记录的全部回复数；可能大于 [replies]（嵌入被截断时走 /reply 分页）。 */
    val replyCount: Int = 0,
    val replies: List<ForumComment> = emptyList(),
    /** 作者是否在当前登录用户的黑名单（服务端打标；匿名恒 false）。 */
    val authorBlocked: Boolean = false,
)

data class ForumArticleDetail(
    val article: ForumArticle,
    val content: String,
    val comments: List<ForumComment> = emptyList(),
    val commentPageNumber: Int = 0,
)

