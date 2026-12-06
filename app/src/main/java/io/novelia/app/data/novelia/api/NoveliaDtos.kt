package io.novelia.app.data.novelia.api

import kotlinx.serialization.Serializable

@Serializable
data class WebNovelListResponseDto(
    val items: List<WebNovelListItemDto> = emptyList(),
    val pageNumber: Int = 0,
)

@Serializable
data class UserFavoredListDto(
    val favoredWeb: List<UserFavoredDto> = emptyList(),
    val favoredWenku: List<UserFavoredDto> = emptyList(),
)

@Serializable
data class UserFavoredDto(
    val id: String,
    val title: String = "",
)

@Serializable
data class CreateFavoredFolderDto(
    val title: String,
)

@Serializable
data class WebNovelListItemDto(
    val providerId: String,
    val novelId: String,
    val titleJp: String? = null,
    val titleZh: String? = null,
    val type: String? = null,
    val attentions: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val total: Int = 0,
    val jp: Int? = null,
    val sakura: Int? = null,
    val gpt: Int? = null,
    val youdao: Int? = null,
    val baidu: Int? = null,
    val updateAt: Long? = null,
    /** 阅读历史列表填充：unix 秒；收藏列表通常为空 */
    val lastReadAt: Long? = null,
    /** 仅 favoredId=all 列表时上游填充：该书所属夹 */
    val favored: String? = null,
)

@Serializable
data class WenkuListResponseDto(
    val items: List<WenkuListItemDto> = emptyList(),
    val pageNumber: Int = 0,
)

@Serializable
data class BannerDto(
    @Serializable(with = NoveliaIdSerializer::class)
    val id: String,
    val type: Int = 0,
    val key: String? = null,
    val imageUrl: String = "",
    val linkUrl: String? = null,
    val sortOrder: Int = 0,
    val focalX: Float = 0.5f,
    val focalY: Float = 0.5f,
    val isActive: Boolean = true,
    val createdAt: String? = null,
    val updatedAt: String? = null,
)

@Serializable
data class WenkuListItemDto(
    val id: String,
    val title: String,
    val titleZh: String? = null,
    val cover: String? = null,
    val authors: List<String> = emptyList(),
    val attentions: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val introduction: String? = null,
    val type: String? = null,
    val total: Int = 0,
    val updateAt: Long? = null,
    /** 仅 favoredId=all 列表时上游填充：该书所属夹 */
    val favored: String? = null,
)

@Serializable
data class LoginRequestDto(
    val username: String,
    val password: String,
    val app: String,
)

@Serializable
data class RegisterRequestDto(
    val username: String,
    val password: String,
    val email: String,
    val otp: String,
    val app: String,
)

@Serializable
data class OtpRequestDto(
    val email: String,
    val type: String,
    val turnstileToken: String? = null,
)

@Serializable
data class AttentionStatusDto(
    val strikes: AttentionStrikeStatusDto? = null,
)

@Serializable
data class AttentionStrikeStatusDto(
    val hasUnread: Boolean = false,
)

@Serializable
data class ResetPasswordRequestDto(
    val email: String,
    val password: String,
    val otp: String,
)

@Serializable
data class LoginResponseDto(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val token: String? = null,
    val user: AuthUserDto? = null,
)

@Serializable
data class AuthUserDto(
    val id: String? = null,
    val username: String? = null,
    val displayName: String? = null,
    val avatar: String? = null,
)

@Serializable
data class StrikePageDto(
    val total: Int = 0,
    val items: List<StrikeDto> = emptyList(),
    val latestStrikeId: Long = 0,
)

@Serializable
data class StrikeDto(
    val id: Long,
    val reason: String = "",
    val evidence: String = "",
    val point: Int = 0,
    val createdAt: String? = null,
    val revokedAt: String? = null,
)

/**
 * 论坛契约（forum.novelia.cc /api/v1）：帖子列表与详情。
 * id 全为数字、时间为 ISO-8601 字符串；pinOrder 实测可能为 null。
 */
@Serializable
data class ForumPostListDto(
    val total: Int = 0,
    val items: List<ForumPostDto> = emptyList(),
)

@Serializable
data class ForumBlacklistListDto(
    val total: Int = 0,
    val items: List<ForumBlacklistEntryDto> = emptyList(),
)

@Serializable
data class ForumBlacklistEntryDto(
    @Serializable(with = NoveliaIdSerializer::class)
    val userId: String,
    val createdAt: String? = null,
)

@Serializable
data class ForumPostDto(
    @Serializable(with = NoveliaIdSerializer::class)
    val id: String,
    val categoryId: Int = 0,
    val title: String = "",
    @Serializable(with = NoveliaNullableIdSerializer::class)
    val authorId: String? = null,
    val authorUsername: String? = null,
    val authorBlocked: Boolean = false,
    val status: Int = 0,
    val viewsCount: Int = 0,
    val commentsCount: Int = 0,
    val commentsLocked: Boolean = false,
    /** 0 = 未置顶；实测列表里会出现 null（Go 侧指针零值）。 */
    val pinOrder: Int? = null,
    val favorited: Boolean = false,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val activeAt: String? = null,
    val tags: List<ForumTagDto> = emptyList(),
    /** 仅详情接口 post/{id} 返回。 */
    val content: String = "",
)

@Serializable
data class ForumCommentListDto(
    val total: Int = 0,
    val items: List<ForumCommentDto> = emptyList(),
)

@Serializable
data class ForumCommentDto(
    @Serializable(with = NoveliaIdSerializer::class)
    val id: String,
    @Serializable(with = NoveliaNullableIdSerializer::class)
    val postId: String? = null,
    /** 顶层评论为 null；回复一律挂顶层 id（扁平两层）。 */
    @Serializable(with = NoveliaNullableIdSerializer::class)
    val rootId: String? = null,
    val content: String = "",
    @Serializable(with = NoveliaNullableIdSerializer::class)
    val authorId: String? = null,
    val authorUsername: String? = null,
    val authorBlocked: Boolean = false,
    val status: Int = 0,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val replyCount: Int = 0,
    val replies: ForumCommentListDto? = null,
)

@Serializable
data class ForumCategoryDto(
    val id: Int,
    val slug: String,
    val tags: List<ForumTagDto> = emptyList(),
)

@Serializable
data class ForumTagDto(
    val id: Int,
    val name: String = "",
    val color: Int = 0,
    /** 仅分类接口返回；帖子内嵌 tags 没有该字段。 */
    val sortOrder: Int = 0,
)

/**
 * 书评（网络书/文库）评论桥：GET/POST/… /external/comment/novel/{siteKey}。
 * 时间字段一律按 ISO-8601 字符串收，由 [toEpochMillis] 转毫秒。
 */
@Serializable
data class ExternalCommentListDto(
    val total: Int = 0,
    val items: List<ExternalCommentDto> = emptyList(),
)

@Serializable
data class ExternalCommentDto(
    @Serializable(with = NoveliaIdSerializer::class)
    val id: String,
    val subjectKey: String? = null,
    @Serializable(with = NoveliaNullableIdSerializer::class)
    val rootId: String? = null,
    val content: String = "",
    @Serializable(with = NoveliaNullableIdSerializer::class)
    val authorId: String? = null,
    val authorUsername: String? = null,
    val authorBlocked: Boolean = false,
    val status: Int = 0,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val replyCount: Int = 0,
    val replies: ExternalCommentListDto? = null,
)

@Serializable
data class WebNovelDetailDto(
    val titleJp: String? = null,
    val titleZh: String? = null,
    val authors: List<WebNovelAuthorDto> = emptyList(),
    val introductionJp: String? = null,
    val introductionZh: String? = null,
    val attentions: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val type: String? = null,
    val points: Int? = null,
    val totalCharacters: Int? = null,
    val visited: Int? = null,
    val syncAt: Long? = null,
    val jp: Int = 0,
    val baidu: Int = 0,
    val youdao: Int = 0,
    val gpt: Int = 0,
    val sakura: Int = 0,
    val toc: List<WebNovelTocItemDto> = emptyList(),
)

@Serializable
data class WebNovelAuthorDto(
    val name: String? = null,
    val link: String? = null,
)

@Serializable
data class WebNovelTocItemDto(
    val titleJp: String? = null,
    val titleZh: String? = null,
    val chapterId: String? = null,
    val createAt: Long? = null,
)

@Serializable
data class WebNovelChapterDto(
    val titleJp: String? = null,
    val titleZh: String? = null,
    val paragraphs: List<String> = emptyList(),
    val gptParagraphs: List<String>? = null,
    val sakuraParagraphs: List<String>? = null,
    val youdaoParagraphs: List<String>? = null,
    val baiduParagraphs: List<String>? = null,
    val nextId: String? = null,
)

@Serializable
data class WenkuDetailDto(
    val title: String? = null,
    val titleZh: String? = null,
    val cover: String? = null,
    val authors: List<String> = emptyList(),
    val artists: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val publisher: String? = null,
    val imprint: String? = null,
    val latestPublishAt: Long? = null,
    val level: String? = null,
    val introduction: String? = null,
    val webIds: List<String> = emptyList(),
    val volumes: List<WenkuVolumeDto> = emptyList(),
    val visited: Int? = null,
    /** 上传的中文卷文件名列表（非 progress） */
    val volumeZh: List<String> = emptyList(),
    val volumeJp: List<WenkuVolumeProgressDto> = emptyList(),
)

@Serializable
data class WenkuVolumeDto(
    val asin: String? = null,
    val title: String? = null,
    val cover: String? = null,
    val coverHires: String? = null,
    val publisher: String? = null,
    val imprint: String? = null,
    val publishAt: Long? = null,
)

@Serializable
data class WenkuVolumeProgressDto(
    val volumeId: String? = null,
    val total: Int = 0,
    val baidu: Int = 0,
    val youdao: Int = 0,
    val gpt: Int = 0,
    val sakura: Int = 0,
)

