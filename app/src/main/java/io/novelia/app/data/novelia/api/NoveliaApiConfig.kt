package io.novelia.app.data.novelia.api

object NoveliaApiConfig {
    const val BusinessBaseUrl = "https://n.novelia.cc/api/"
    const val FilesBaseUrl = "https://n.novelia.cc/"
    const val AuthBaseUrl = "https://auth.novelia.cc/api/v1/"
    /** Official unified auth portal (same page embedded by n.novelia.cc/auth). */
    const val AuthPortalUrl = "https://auth.novelia.cc/"
    const val AppId = "n"

    /** Forum site (站内论坛 + 评论已外迁至此独立域，2026-10-05 上游 PR #464)。 */
    const val ForumBaseUrl = "https://forum.novelia.cc/api/v1/"
    const val ForumOrigin = "https://forum.novelia.cc"

    /** Upstream returns an empty page when provider filter is blank. */
    const val DefaultWebProviders =
        "kakuyomu,syosetu,novelup,hameln,pixiv,alphapolis"

    /** Phase-1 flatten: merge every favorite folder. */
    const val FavoredIdAll = "all"

    /** Default folder used when adding a favorite. */
    const val FavoredIdDefault = "default"

    fun authPortalUrl(theme: String? = null): String {
        val params = buildList {
            add("app=$AppId")
            if (!theme.isNullOrBlank()) add("theme=$theme")
        }
        return AuthPortalUrl.trimEnd('/') + "/?" + params.joinToString("&")
    }
}

