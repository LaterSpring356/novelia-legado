package io.novelia.app.ui.main

import androidx.navigation3.runtime.NavKey
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.ui.login.SourceLoginType
import io.novelia.app.ui.replace.ReplaceEditRoute
import kotlinx.serialization.Serializable

@Serializable
sealed interface MainRoute : NavKey

@Serializable
data object MainRouteHome : MainRoute

@Serializable
data object MainRouteAllBookmark : MainRoute

@Serializable
data class MainRouteBookInfoEdit(val bookUrl: String) : MainRoute

@Serializable
data class MainRouteSourceLogin(
    val sourceType: SourceLoginType = SourceLoginType.HttpTts,
    val sourceKey: String? = null,
    val bookUrl: String? = null,
    val bookType: Int = 0,
) : MainRoute

@Serializable
data class MainRouteToc(
    val bookUrl: String,
    val initialPage: Int = 0,
) : MainRoute

@Serializable
data class MainRouteTxtTocRule(
    val initialRule: String? = null,
    val pickForBookUrl: String? = null,
) : MainRoute

@Serializable
data class MainRouteTxtTocRulePreview(
    val bookUrl: String,
    val currentTocRegex: String? = null,
) : MainRoute

@Serializable
data object MainRouteTtsCache : MainRoute

@Serializable
data object MainRouteVoiceEffect : MainRoute

@Serializable
data object MainRouteCastHub : MainRoute

@Serializable
data object MainRouteDictRule : MainRoute

@Serializable
data class MainRouteReplaceRules(val bookUrl: String? = null) : MainRoute

@Serializable
data class MainRouteReplaceEdit(val editor: ReplaceEditRoute) : MainRoute

@Serializable
data object MainRouteSettings : MainRoute

@Serializable
data object MainRouteSettingsSearch : MainRoute

@Serializable
data object MainRouteSettingsOther : MainRoute

@Serializable
data object MainRouteSettingsPerformance : MainRoute

/** 私密功能设置页（上游 7b1e90e02a） */
@Serializable
data object MainRouteSettingsPrivate : MainRoute

@Serializable
data object MainRouteSettingsRead : MainRoute

@Serializable
data object MainRouteSettingsCover : MainRoute

@Serializable
data object MainRouteSettingsTheme : MainRoute

@Serializable
data object MainRouteSettingsBackup : MainRoute

@Serializable
data object MainRouteSettingsAi : MainRoute

@Serializable
data class MainRouteAiChat(
    val bookUrl: String? = null,
    val bookName: String? = null,
    val bookAuthor: String? = null,
    val chapterIndex: Int? = null,
    val chapterTitle: String? = null,
) : MainRoute

@Serializable
data class MainRouteSettingsAiProviderEdit(
    val providerId: String? = null
) : MainRoute

@Serializable
data class MainRouteSettingsAiModelEdit(
    val providerId: String? = null,
    val modelProfileId: String? = null
) : MainRoute

@Serializable
data object MainRouteSettingsCustomTheme : MainRoute

@Serializable
data object MainRouteSettingsThemeManage : MainRoute

@Serializable
data object MainRouteSettingsLabConfig : MainRoute

@Serializable
data class MainRouteSettingsTagDict(
    /** 0 = dictionary, 1 = search presets */
    val initialTab: Int = 0,
) : MainRoute

@Serializable
data class MainRouteSettingsSearchPresetEdit(
    val presetId: String? = null,
    val initialName: String = "",
    val initialQuery: String = "",
) : MainRoute

@Serializable
data object MainRouteSettingsDownloadCache : MainRoute

@Serializable
data object MainRouteSettingsTranslation : MainRoute

@Serializable
data object MainRouteReadRecord : MainRoute

@Serializable
data object MainRouteReadRecordOverview : MainRoute

@Serializable
data class MainRouteCache(val groupId: Long, val kind: NoveliaContentKind? = null) : MainRoute

@Serializable
data object MainRouteBookCacheManage : MainRoute

@Serializable
data object MainRouteCacheMaintenance : MainRoute

@Serializable
data class MainRouteReadBook(
    val bookUrl: String? = null,
    val readAloud: Boolean = false,
    val inBookshelf: Boolean = true,
    val chapterChanged: Boolean = false,
    val showReadAloudControls: Boolean = false,
) : MainRoute

@Serializable
data class MainRouteSearch(
    val key: String? = null,
    val scopeRaw: String? = null,
    val section: io.novelia.app.ui.main.novelia.discover.DiscoverSection? = null,
    val webProviders: String? = null,
    val webType: Int? = null,
    val webLevel: Int? = null,
    val webTranslate: Int? = null,
    val webSort: Int? = null,
    val webWordCount: io.novelia.app.domain.novelia.NoveliaWordCountFilter? = null,
    val wenkuLevel: Int? = null,
    val fromDiscover: Boolean = false,
    val fromBookshelf: Boolean = false,
) : MainRoute

@Deprecated("Rankings are now a main destination.")
@Serializable
data class MainRouteNoveliaRank(
    val providerId: String,
    val typeId: String,
) : MainRoute

@Serializable
data class MainRouteBookInfo(
    val name: String?,
    val author: String?,
    val bookUrl: String,
    val origin: String? = null,
    val coverPath: String? = null,
    val sharedCoverKey: String? = null,
) : MainRoute

@Serializable
data object MainRouteRuleSub : MainRoute

@Serializable
data class MainRouteSearchContent(
    val bookUrl: String,
    val searchWord: String? = null,
    val searchResultIndex: Int = 0,
) : MainRoute

@Serializable
data object MainRouteHighlightTagRule : MainRoute

@Serializable
data object MainRouteAbout : MainRoute

@Serializable
data object MainRouteThirdPartyLicenses : MainRoute

@Serializable
data class MainRouteNoveliaForumArticle(val articleId: String) : MainRoute

@Serializable
data object MainRouteNoveliaForumProfile : MainRoute

/** 论坛搜索页：搜索范围跟随进入时的分类（与网页版 `/c/{slug}?q=` 一致）。 */
@Serializable
data class MainRouteNoveliaForumSearch(
    val category: String,
    val keyword: String? = null,
) : MainRoute

@Serializable
data object MainRouteNoveliaStrikes : MainRoute

@Serializable
data object MainRouteNoveliaBlacklist : MainRoute

@Serializable
data class MainRouteNoveliaForumEditor(
    val articleId: String? = null,
    val commentId: String? = null,
) : MainRoute

@Serializable
data class MainRouteNoveliaAuth(val returnTarget: String? = null) : MainRoute

object MainRouteConst {
    const val ROUTE_MAIN = "main"
    const val ROUTE_SETTINGS = "settings"
    const val ROUTE_SETTINGS_OTHER = "settings/other"
    const val ROUTE_SETTINGS_READ = "settings/read"
    const val ROUTE_SETTINGS_COVER = "settings/cover"
    const val ROUTE_SETTINGS_THEME = "settings/theme"
    const val ROUTE_SETTINGS_BACKUP = "settings/backup"
    const val ROUTE_SETTINGS_AI = "settings/ai"
    const val ROUTE_AI_CHAT = "ai/chat"
    const val ROUTE_SETTINGS_CUSTOM_THEME = "settings/custom_theme"
    const val ROUTE_SETTINGS_LAB_CONFIG = "settings/lab_config"
    const val ROUTE_SETTINGS_DOWNLOAD_CACHE = "settings/download_cache"
    const val ROUTE_SETTINGS_TRANSLATION = "settings/translation"
    const val ROUTE_CACHE = "cache"
    const val ROUTE_BOOK_CACHE_MANAGE = "book/cache/manage"
    const val ROUTE_READ_BOOK = "book/read"
    const val ROUTE_SOURCE_LOGIN = "source/login"
    const val ROUTE_SEARCH = "search"
    const val ROUTE_SEARCH_CONTENT = "book/searchContent"
    const val ROUTE_BOOK_INFO = "book/info"
    const val ROUTE_FORUM_ARTICLE = "forum/article"
    const val ROUTE_NOVELIA_AUTH = "auth/novelia"
    const val ROUTE_RULE_SUB = "rss/rule_sub"
    const val ROUTE_READ_RECORD = "read_record"
    const val ROUTE_READ_RECORD_OVERVIEW = "read_record_overview"
    const val ROUTE_ABOUT = "about"
}
