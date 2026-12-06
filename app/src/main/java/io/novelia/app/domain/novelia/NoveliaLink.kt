package io.novelia.app.domain.novelia

import java.net.URI

sealed interface NoveliaLink {
    val canonicalUrl: String

    data class Forum(val articleId: String, override val canonicalUrl: String) : NoveliaLink
    data class ForumCategory(val slug: String, override val canonicalUrl: String) : NoveliaLink
    data class WebNovel(
        val providerId: String,
        val novelId: String,
        override val canonicalUrl: String,
    ) : NoveliaLink
    data class Wenku(val novelId: String, override val canonicalUrl: String) : NoveliaLink
}

object NoveliaLinkParser {
    const val SITE_HOST = "n.novelia.cc"
    private const val ROOT_HOST = "novelia.cc"
    private const val FORUM_HOST = "forum.$ROOT_HOST"
    private val objectId = Regex("^[a-fA-F0-9]{24}$")
    private val forumPostId = Regex("^\\d+$")
    private val forumCategorySlug = Regex("^[a-z0-9_-]+$", RegexOption.IGNORE_CASE)
    private val knownProviders = setOf(
        "alphapolis",
        "hameln",
        "kakuyomu",
        "novelup",
        "pixiv",
        "syosetu",
    )

    /**
     * 站点外迁后 forum 帖子 id 为数字（`/p/{id}`），旧 ObjectId 形态（`/forum/{id}`、`/article/{id}`）
     * 仅作兜底；非可信 host 上的身份校验需要区分两者，故解析时记录命中的形态。
     */
    private enum class PathForm { NewForum, LegacyForum }

    private fun isTrustedHost(host: String): Boolean {
        val normalized = host.lowercase().trimEnd('.')
        return normalized == ROOT_HOST || normalized == SITE_HOST ||
            normalized.endsWith(".$ROOT_HOST")
    }

    fun parse(raw: String, baseUrl: String = "https://$SITE_HOST"): NoveliaLink? {
        val value = raw.trim()
        if (value.isEmpty() || value.startsWith("#")) return null
        val uri = runCatching { URI(if (value.startsWith("/")) baseUrl.trimEnd('/') + value else value) }
            .getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme !in setOf("http", "https")) return null
        val host = uri.host ?: return null
        if (uri.userInfo != null || uri.port !in listOf(-1, 443)) return null
        val parts = uri.rawPath.split('/').filter { it.isNotEmpty() }
        val apiOffset = if (parts.firstOrNull() == "api") 1 else 0
        val path = parts.drop(apiOffset)
        var pathForm: PathForm? = null
        val link = when {
            path.size == 2 && path[0] == "p" && forumPostId.matches(path[1]) -> {
                pathForm = PathForm.NewForum
                NoveliaLink.Forum(path[1], forumPostUrl(path[1]))
            }
            path.size == 2 && path[0] == "c" && forumCategorySlug.matches(path[1]) ->
                NoveliaLink.ForumCategory(path[1], forumCategoryUrl(path[1]))
            path.size == 2 && path[0] == "forum" -> {
                pathForm = PathForm.LegacyForum
                NoveliaLink.Forum(path[1], forumPostUrl(path[1]))
            }
            path.size == 3 && path[0] == "forum" && path[1] == "article" -> {
                pathForm = PathForm.LegacyForum
                NoveliaLink.Forum(path[2], forumPostUrl(path[2]))
            }
            path.size == 2 && path[0] == "article" -> {
                pathForm = PathForm.LegacyForum
                NoveliaLink.Forum(path[1], forumPostUrl(path[1]))
            }
            path.size == 3 && path[0] == "novel" ->
                NoveliaLink.WebNovel(path[1], path[2], siteUrl(path))
            path.size == 2 && path[0] == "wenku" ->
                NoveliaLink.Wenku(path[1], siteUrl(path))
            else -> null
        }
        if (link == null) return null
        if (isTrustedHost(host)) return link
        if (scheme != "https" || !hasMirrorSafeIdentity(link, pathForm)) return null
        return link
    }

    private fun hasMirrorSafeIdentity(link: NoveliaLink, pathForm: PathForm?): Boolean = when (link) {
        // 新形态 /p/{数字} 身份明确；旧形态 /forum/* 与 /article/* 在镜像 host 上过于宽泛，仅认 ObjectId
        is NoveliaLink.Forum -> when (pathForm) {
            PathForm.NewForum -> forumPostId.matches(link.articleId)
            else -> objectId.matches(link.articleId)
        }
        is NoveliaLink.ForumCategory -> true
        is NoveliaLink.Wenku -> objectId.matches(link.novelId)
        is NoveliaLink.WebNovel ->
            link.providerId.lowercase() in knownProviders &&
                link.novelId.matches(Regex("^[A-Za-z0-9._~-]+$"))
    }

    private fun forumPostUrl(articleId: String) = "https://$FORUM_HOST/p/$articleId"

    private fun forumCategoryUrl(slug: String) = "https://$FORUM_HOST/c/$slug"

    private fun siteUrl(path: List<String>) = buildString {
        append("https://$SITE_HOST")
        path.forEach { append('/').append(it) }
    }
}
