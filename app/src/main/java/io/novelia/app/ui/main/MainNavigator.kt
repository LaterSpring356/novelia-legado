package io.novelia.app.ui.main

import android.app.Activity
import android.content.Intent
import androidx.navigation3.runtime.NavKey
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.ui.main.novelia.discover.DiscoverSection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object MainNavigator {

    private var backNavigationInProgress = false
    private val navigationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var backNavigationResetJob: Job? = null

    fun navigateToRoute(backStack: MutableList<NavKey>, route: NavKey) {
        val currentRoute = backStack.lastOrNull()
        if (currentRoute == route) return

        when (route) {
            MainRouteHome -> {
                backStack.clear()
                backStack.add(MainRouteHome)
            }

            MainRouteAllBookmark,
            is MainRouteBookInfoEdit,
            is MainRouteSourceLogin,
            is MainRouteToc,
            is MainRouteTxtTocRule,
            is MainRouteTxtTocRulePreview,
            MainRouteTtsCache,
            MainRouteVoiceEffect,
            MainRouteCastHub,
            MainRouteDictRule,
            is MainRouteReplaceRules,
            is MainRouteReplaceEdit -> {
                backStack.add(route)
            }

            MainRouteSettings -> {
                if (currentRoute == MainRouteHome) {
                    backStack.add(MainRouteSettings)
                } else {
                    backStack.clear()
                    backStack.add(MainRouteHome)
                    backStack.add(MainRouteSettings)
                }
            }

            MainRouteSettingsSearch -> {
                if (currentRoute == MainRouteSettings) {
                    backStack.add(MainRouteSettingsSearch)
                } else {
                    backStack.clear()
                    backStack.add(MainRouteHome)
                    backStack.add(MainRouteSettings)
                    backStack.add(MainRouteSettingsSearch)
                }
            }

            is MainRouteAiChat -> {
                if (
                    currentRoute == MainRouteSettingsAi ||
                    currentRoute == MainRouteHome ||
                    currentRoute is MainRouteReadBook
                ) {
                    backStack.add(route)
                } else {
                    backStack.clear()
                    backStack.add(MainRouteHome)
                    backStack.add(MainRouteSettings)
                    backStack.add(MainRouteSettingsAi)
                    backStack.add(route)
                }
            }

            MainRouteSettingsOther,
            MainRouteSettingsRead,
            MainRouteSettingsCover,
            MainRouteSettingsTheme,
            MainRouteSettingsBackup,
            MainRouteSettingsAi,
            is MainRouteSettingsAiProviderEdit,
            is MainRouteSettingsAiModelEdit,
            MainRouteSettingsCustomTheme,
            MainRouteSettingsThemeManage,
            MainRouteSettingsDownloadCache,
            MainRouteSettingsTranslation -> {
                backStack.clear()
                backStack.add(MainRouteHome)
                backStack.add(MainRouteSettings)
                backStack.add(route)
            }

            /**
             * 私密设置可从 Home / 阅读器 / 书籍详情进入，返回要回到来处：
             * 只压栈，不套用上面那组设置子页的 clear + Home→Settings 重建。
             */
            MainRouteSettingsPrivate -> {
                backStack.add(route)
            }

            MainRouteCacheMaintenance -> {
                backStack.add(route)
            }

            is MainRouteCache,
            MainRouteBookCacheManage,
            is MainRouteReadBook -> {
                if (
                    currentRoute == MainRouteHome ||
                    currentRoute is MainRouteBookInfo ||
                    currentRoute is MainRouteReadBook
                ) {
                    backStack.add(route)
                } else {
                    backStack.clear()
                    backStack.add(MainRouteHome)
                    backStack.add(route)
                }
            }

            is MainRouteSearchContent -> {
                backStack.add(route)
            }

            is MainRouteSearch -> {
                if (
                    currentRoute == MainRouteHome ||
                    currentRoute is MainRouteBookInfo ||
                    currentRoute is MainRouteSearch
                ) {
                    backStack.add(route)
                } else {
                    backStack.clear()
                    backStack.add(MainRouteHome)
                    backStack.add(route)
                }
            }

            is MainRouteBookInfo -> {
                if (
                    currentRoute == MainRouteHome ||
                    currentRoute is MainRouteSearch ||
                    currentRoute is MainRouteBookInfo ||
                    currentRoute is MainRouteNoveliaForumArticle
                ) {
                    backStack.add(route)
                } else {
                    backStack.clear()
                    backStack.add(MainRouteHome)
                    backStack.add(route)
                }
            }

            is MainRouteRuleSub -> {
                if (currentRoute == MainRouteHome) {
                    backStack.add(route)
                } else {
                    backStack.clear()
                    backStack.add(MainRouteHome)
                    backStack.add(route)
                }
            }

            MainRouteNoveliaForumProfile,
            is MainRouteNoveliaForumSearch,
            MainRouteNoveliaStrikes,
            MainRouteNoveliaBlacklist,
            is MainRouteNoveliaForumArticle,
            is MainRouteNoveliaForumEditor,
            is MainRouteNoveliaAuth -> {
                if (
                    currentRoute == MainRouteHome ||
                    currentRoute is MainRouteBookInfo ||
                    currentRoute is MainRouteNoveliaForumArticle ||
                    currentRoute is MainRouteNoveliaForumProfile ||
                    currentRoute is MainRouteNoveliaForumSearch
                ) {
                    backStack.add(route)
                } else {
                    backStack.clear()
                    backStack.add(MainRouteHome)
                    backStack.add(route)
                }
            }

            MainRouteHighlightTagRule,
            is MainRouteSettingsTagDict,
            is MainRouteSettingsSearchPresetEdit,
            MainRouteReadRecord -> {
                if (currentRoute == MainRouteHome) {
                    backStack.add(route)
                } else {
                    backStack.clear()
                    backStack.add(MainRouteHome)
                    backStack.add(route)
                }
            }

            MainRouteThirdPartyLicenses -> {
                backStack.add(route)
            }

            MainRouteAbout -> {
                if (currentRoute == MainRouteHome) {
                    backStack.add(route)
                } else {
                    backStack.clear()
                    backStack.add(MainRouteHome)
                    backStack.add(route)
                }
            }

            MainRouteReadRecordOverview -> {
                if (currentRoute == MainRouteHome || currentRoute == MainRouteReadRecord) {
                    backStack.add(route)
                } else {
                    backStack.clear()
                    backStack.add(MainRouteHome)
                    backStack.add(route)
                }
            }
        }
    }

    fun navigateBack(
        activity: Activity,
        backStack: MutableList<NavKey>,
        navRouteTracker: MainNavRouteTracker,
    ) {
        if (backNavigationInProgress) {
            return
        }
        if (backStack.size > 1) {
            val currentRoute = backStack.lastOrNull()
            val parentRoute = backStack.getOrNull(backStack.lastIndex - 1)
            if (parentRoute != null) {
                when (currentRoute) {
                    is MainRouteToc -> navRouteTracker.reportBookPageResult(
                        parent = parentRoute,
                        result = BookPageResult.TocCancelled,
                    )
                    is MainRouteReplaceRules -> navRouteTracker.reportBookPageResult(
                        parent = parentRoute,
                        result = BookPageResult.RulesChanged,
                    )
                    else -> Unit
                }
            }
            backNavigationInProgress = true
            backStack.removeLastOrNull()
        } else {
            activity.finish()
        }
    }

    fun onBackStackChanged() {
        backNavigationResetJob?.cancel()
        backNavigationResetJob = navigationScope.launch {
            delay(500)
            backNavigationInProgress = false
        }
    }

    fun resolveStartRoute(intent: Intent?): NavKey {
        val route = intent?.getStringExtra(MainIntent.EXTRA_START_ROUTE)
        return resolveStartRoute(route, intent)
    }

    private fun resolveStartRoute(route: String?, intent: Intent?): MainRoute {
        return when (route) {
            MainRouteConst.ROUTE_MAIN -> MainRouteHome
            MainRouteConst.ROUTE_SETTINGS -> MainRouteSettings
            MainRouteConst.ROUTE_SETTINGS_OTHER -> MainRouteSettingsOther
            MainRouteConst.ROUTE_SETTINGS_READ -> MainRouteSettingsRead
            MainRouteConst.ROUTE_SETTINGS_COVER -> MainRouteSettingsCover
            MainRouteConst.ROUTE_SETTINGS_THEME -> MainRouteSettingsTheme
            MainRouteConst.ROUTE_SETTINGS_BACKUP -> MainRouteSettingsBackup
            MainRouteConst.ROUTE_SETTINGS_AI -> MainRouteSettingsAi
            MainRouteConst.ROUTE_AI_CHAT -> MainRouteAiChat()
            MainRouteConst.ROUTE_SETTINGS_CUSTOM_THEME -> MainRouteSettingsCustomTheme
            MainRouteConst.ROUTE_SETTINGS_DOWNLOAD_CACHE -> MainRouteSettingsDownloadCache
            MainRouteConst.ROUTE_SETTINGS_TRANSLATION -> MainRouteSettingsTranslation
            MainRouteConst.ROUTE_CACHE -> MainRouteCache(
                groupId = intent?.getLongExtra(
                    MainIntent.EXTRA_CACHE_GROUP_ID,
                    -1L
                ) ?: -1L,
                // Intent extra 保持 Int ordinal（bundle 兼容），在此单点映射回枚举
                kind = intent
                    ?.getIntExtra(MainIntent.EXTRA_CACHE_KIND, -1)
                    ?.let { NoveliaContentKind.entries.getOrNull(it) },
            )

            MainRouteConst.ROUTE_BOOK_CACHE_MANAGE -> MainRouteBookCacheManage
            MainRouteConst.ROUTE_READ_BOOK -> MainRouteReadBook(
                bookUrl = intent?.getStringExtra(MainIntent.EXTRA_BOOK_URL),
                readAloud = intent?.getBooleanExtra(MainIntent.EXTRA_READ_ALOUD, false) == true,
                showReadAloudControls = intent?.getBooleanExtra(MainIntent.EXTRA_SHOW_READ_ALOUD_CONTROLS, false) == true,
                inBookshelf = intent?.getBooleanExtra(MainIntent.EXTRA_IN_BOOKSHELF, true) != false,
                chapterChanged = intent?.getBooleanExtra(
                    MainIntent.EXTRA_CHAPTER_CHANGED,
                    false
                ) == true,
            )
            MainRouteConst.ROUTE_SOURCE_LOGIN -> MainRouteSourceLogin(
                sourceKey = intent?.getStringExtra("key"),
                bookUrl = intent?.getStringExtra(MainIntent.EXTRA_BOOK_URL),
                bookType = intent?.getIntExtra("bookType", 0) ?: 0,
            )

            MainRouteConst.ROUTE_SEARCH -> MainRouteSearch(
                key = intent?.getStringExtra(MainIntent.EXTRA_SEARCH_KEY),
                scopeRaw = intent?.getStringExtra(MainIntent.EXTRA_SEARCH_SCOPE),
                section = DiscoverSection.entries.firstOrNull {
                    it.name == intent?.getStringExtra(MainIntent.EXTRA_SEARCH_SECTION)
                },
            )

            MainRouteConst.ROUTE_BOOK_INFO -> intent?.getStringExtra(MainIntent.EXTRA_BOOK_URL)
                ?.takeIf { it.isNotBlank() }
                ?.let { bookUrl ->
                    MainRouteBookInfo(
                        name = intent.getStringExtra(MainIntent.EXTRA_BOOK_NAME),
                        author = intent.getStringExtra(MainIntent.EXTRA_BOOK_AUTHOR),
                        bookUrl = bookUrl,
                        origin = intent.getStringExtra(MainIntent.EXTRA_BOOK_ORIGIN),
                        coverPath = intent.getStringExtra(MainIntent.EXTRA_BOOK_COVER)
                    )
                } ?: MainRouteHome

            MainRouteConst.ROUTE_FORUM_ARTICLE -> intent?.getStringExtra(MainIntent.EXTRA_FORUM_ARTICLE_ID)
                ?.takeIf { it.isNotBlank() }
                ?.let(::MainRouteNoveliaForumArticle)
                ?: MainRouteHome

            MainRouteConst.ROUTE_NOVELIA_AUTH -> MainRouteNoveliaAuth(
                returnTarget = intent?.getStringExtra(MainIntent.EXTRA_RETURN_TARGET),
            )

            MainRouteConst.ROUTE_ABOUT -> MainRouteAbout

            else -> MainRouteHome
        }
    }
}
