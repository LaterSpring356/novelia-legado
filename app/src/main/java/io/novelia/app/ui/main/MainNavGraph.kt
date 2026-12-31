@file:Suppress("DEPRECATION")

package io.novelia.app.ui.main

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import io.novelia.app.data.appDb
import io.novelia.app.data.repository.pickPreferredRecentBook
import io.novelia.app.ui.about.AboutEffect
import io.novelia.app.ui.about.AboutScreen
import io.novelia.app.ui.about.AboutViewModel
import io.novelia.app.ui.about.ThirdPartyLicensesScreen
import io.novelia.app.ui.about.ThirdPartyLicensesViewModel
import io.novelia.app.ui.ai.chat.AiChatRouteScreen
import io.novelia.app.ui.book.bookmark.AllBookmarkScreen
import io.novelia.app.ui.book.cache.manage.BookCacheManageRouteScreen
import io.novelia.app.ui.book.cache.manage.CacheMaintenanceRouteScreen
import io.novelia.app.ui.book.info.BookInfoRouteScreen
import io.novelia.app.ui.book.info.edit.BookInfoEditEffect
import io.novelia.app.ui.book.info.edit.BookInfoEditIntent
import io.novelia.app.ui.book.info.edit.BookInfoEditScreen
import io.novelia.app.ui.book.info.edit.BookInfoEditViewModel
import io.novelia.app.ui.book.readaloud.cache.TtsCacheRouteScreen
import io.novelia.app.ui.book.readaloud.cast.CastHubRouteScreen
import io.novelia.app.ui.book.readaloud.cast.VoiceEffectRouteScreen
import io.novelia.app.ui.book.info.BookInfoViewModel
import io.novelia.app.ui.book.manage.BookshelfManageRouteScreen
import io.novelia.app.ui.book.read.ReadBookController
import io.novelia.app.ui.book.read.ReadBookIntent
import io.novelia.app.ui.book.read.ReadBookRouteScreen
import io.novelia.app.ui.book.read.ReadBookViewModel
import io.novelia.app.ui.book.read.ReaderSessionViewModel
import io.novelia.app.ui.book.readRecord.ReadRecordOverviewScreen
import io.novelia.app.ui.book.readRecord.ReadRecordScreen
import io.novelia.app.ui.book.search.SearchIntent
import io.novelia.app.ui.book.search.SearchScreen
import io.novelia.app.ui.book.search.SearchViewModel
import io.novelia.app.ui.book.toc.TocScreen
import io.novelia.app.ui.book.toc.rule.TxtRuleRouteScreen
import io.novelia.app.ui.book.toc.rule.preview.TxtTocRulePreviewRouteScreen
import io.novelia.app.ui.book.toc.TocViewModel
import io.novelia.app.ui.book.searchContent.SearchContentScreen
import io.novelia.app.ui.book.searchContent.SearchContentViewModel
import io.novelia.app.ui.config.ConfigNavScreen
import io.novelia.app.ui.config.SettingsSearchRouteScreen
import io.novelia.app.ui.dict.rule.DictRuleRouteScreen
import io.novelia.app.ui.config.ai.AiConfigRouteScreen
import io.novelia.app.ui.config.ai.AiModelEditRouteScreen
import io.novelia.app.ui.config.ai.AiProviderEditRouteScreen
import io.novelia.app.ui.config.backupConfig.BackupConfigScreen
import io.novelia.app.ui.config.coverConfig.CoverConfigScreen
import io.novelia.app.ui.config.customTheme.CustomThemeScreen
import io.novelia.app.ui.config.downloadCacheConfig.DownloadCacheConfigScreen
import io.novelia.app.ui.config.labConfig.LabConfigScreen
import io.novelia.app.ui.config.otherConfig.OtherConfigScreen
import io.novelia.app.ui.config.performanceConfig.PerformanceSettingsScreen
import io.novelia.app.ui.config.privateConfig.PrivateConfigRouteScreen
import io.novelia.app.ui.widget.components.privacy.PrivateReadGate
import io.novelia.app.ui.widget.components.privacy.PrivateVerifyGate
import io.novelia.app.ui.config.searchPreset.SearchPresetEditScreen
import io.novelia.app.ui.config.tagdict.TagDictConfigScreen
import io.novelia.app.ui.config.readConfig.ReadConfigScreen
import io.novelia.app.ui.config.themeConfig.ThemeConfigScreen
import io.novelia.app.ui.config.themeManage.ThemeManageScreen
import io.novelia.app.ui.config.translation.TranslationConfigScreen
import io.novelia.app.ui.highlightTagRule.HighlightTagRuleScreen
import io.novelia.app.ui.login.SourceLoginIntent
import io.novelia.app.ui.login.SourceLoginRoute
import io.novelia.app.ui.login.SourceLoginViewModel
import io.novelia.app.ui.replace.ReplaceEditRoute
import io.novelia.app.ui.replace.ReplaceRuleRouteScreen
import io.novelia.app.ui.replace.edit.ReplaceEditRouteScreen
import io.novelia.app.ui.replace.edit.ReplaceEditViewModel
import io.novelia.app.ui.rss.subscription.RuleSubScreen
import io.novelia.app.utils.SelectImageContract
import io.novelia.app.utils.launch
import io.novelia.app.utils.startActivityForBook
import io.novelia.app.utils.toastOnUi
import io.novelia.app.utils.openUrl
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import io.novelia.app.ui.main.novelia.auth.NoveliaAuthScreen
import io.novelia.app.ui.main.novelia.forum.NoveliaForumDetailScreen
import io.novelia.app.ui.main.novelia.forum.NoveliaForumEditorScreen
import io.novelia.app.ui.main.novelia.forum.NoveliaForumProfileScreen
import io.novelia.app.ui.main.novelia.forum.NoveliaForumSearchScreen
import io.novelia.app.ui.main.novelia.forum.ForumCategory
import io.novelia.app.ui.main.novelia.account.NoveliaBlacklistScreen
import io.novelia.app.ui.main.novelia.account.NoveliaStrikesScreen
import io.novelia.app.ui.main.novelia.discover.DiscoverSection
import io.novelia.app.ui.main.novelia.discover.toBookInfoNav
import io.novelia.app.ui.main.novelia.rank.NoveliaRankScreen
import io.novelia.app.ui.main.novelia.rank.NoveliaRankViewModel

@OptIn(ExperimentalSharedTransitionApi::class)
fun MainActivity.mainEntryProvider(
    backStack: MutableList<NavKey>,
    useRail: Boolean,
    panesEnabled: Boolean,
    onNavigationRailWidthChanged: (androidx.compose.ui.unit.Dp) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    mainViewModel: MainViewModel,
    tabBarState: MainTabBarState,
    readerObscuredByPlayer: Boolean,
    navRouteTracker: MainNavRouteTracker,
    onNavigateToRoute: (NavKey) -> Unit,
    onNavigateBack: () -> Unit,
    onRegisterVariableSetter: (((String, String?) -> Unit)?) -> Unit
) = entryProvider<NavKey> {
    val containerPaneMetadata = ListDetailSceneStrategy.containerPane()
    val settingsRootPaneMetadata = ListDetailSceneStrategy.promotePane()
    val settingsChildPaneMetadata = ListDetailSceneStrategy.containerChildPane()
    val promotePaneMetadata = ListDetailSceneStrategy.promotePane()
    val listDetailPaneMetadata = ListDetailSceneStrategy.listAndDetailPane()
    val detailPaneMetadata = ListDetailSceneStrategy.detailPane()
    val openSettingsChild: (NavKey) -> Unit = { route ->
        selectSettingsChild(backStack, route)
    }
    entry<MainRouteHome>(metadata = containerPaneMetadata) {
        MainScreen(
            viewModel = mainViewModel,
            useRail = useRail,
            onNavigationRailWidthChanged = onNavigationRailWidthChanged,
            tabBarState = tabBarState,
            onOpenSettings = {
                onNavigateToRoute(MainRouteSettings)
            },
            onNavigateToChat = {
                onNavigateToRoute(MainRouteAiChat())
            },
            onNavigateToSearch = { key ->
                onNavigateToRoute(
                    MainRouteSearch(
                        key = key?.trim()?.takeIf { it.isNotEmpty() },
                    )
                )
            },
            onNavigateToDiscoverSearch = { route ->
                onNavigateToRoute(route)
            },
            onNavigateToPrivateSettings = {
                onNavigateToRoute(MainRouteSettingsPrivate)
            },
            onNavigateToCache = { groupId, kind ->
                onNavigateToRoute(MainRouteCache(groupId, kind))
            },
            onNavigateToBookCacheManage = {
                onNavigateToRoute(MainRouteBookCacheManage)
            },
            onNavigateToBackupSettings = {
                onNavigateToRoute(MainRouteSettingsBackup)
            },
            onNavigateToBookInfo = { name, author, bookUrl, origin, coverPath, sharedCoverKey ->
                onNavigateToRoute(
                    MainRouteBookInfo(
                        name = name,
                        author = author,
                        bookUrl = bookUrl,
                        origin = origin,
                        coverPath = coverPath,
                        sharedCoverKey = sharedCoverKey
                    )
                )
            },

            onNavigateToRuleSub = {
                onNavigateToRoute(MainRouteRuleSub)
            },
            onNavigateToReadRecord = {
                onNavigateToRoute(MainRouteReadRecord)
            },
            onNavigateToReadRecordOverview = {
                onNavigateToRoute(MainRouteReadRecordOverview)
            },
            onNavigateToHighlightTagRule = {
                onNavigateToRoute(MainRouteHighlightTagRule)
            },
            onNavigateToTagDict = {
                onNavigateToRoute(MainRouteSettingsTagDict())
            },
            onNavigateToAbout = {
                onNavigateToRoute(MainRouteAbout)
            },
            onNavigateToAllBookmarks = {
                onNavigateToRoute(MainRouteAllBookmark)
            },
            onNavigateToDictRules = {
                onNavigateToRoute(MainRouteDictRule)
            },
            onNavigateToReplaceRules = {
                onNavigateToRoute(MainRouteReplaceRules())
            },
            onNavigateToTxtTocRules = {
                onNavigateToRoute(MainRouteTxtTocRule())
            },
            onNavigateToNoveliaAuth = { returnTarget ->
                onNavigateToRoute(MainRouteNoveliaAuth(returnTarget))
            },
            onNavigateToForumArticle = { articleId ->
                onNavigateToRoute(MainRouteNoveliaForumArticle(articleId))
            },
            onNavigateToForumProfile = {
                 onNavigateToRoute(MainRouteNoveliaForumProfile)
             },
             onNavigateToForumSearch = { category, keyword ->
                 onNavigateToRoute(MainRouteNoveliaForumSearch(category = category, keyword = keyword))
             },
             onNavigateToStrikes = {
                 onNavigateToRoute(MainRouteNoveliaStrikes)
             },
             onNavigateToBlacklist = {
                 onNavigateToRoute(MainRouteNoveliaBlacklist)
             },
             onNavigateToForumEditor = { articleId ->
                onNavigateToRoute(MainRouteNoveliaForumEditor(articleId = articleId))
            },
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = LocalNavAnimatedContentScope.current,
        )
    }

    entry<MainRouteSettings>(metadata = settingsRootPaneMetadata) {
        ConfigNavScreen(
            onBackClick = { onNavigateBack() },
            onNavigateToOther = { openSettingsChild(MainRouteSettingsOther) },
            onNavigateToPerformance = { openSettingsChild(MainRouteSettingsPerformance) },
            onNavigateToPrivate = { openSettingsChild(MainRouteSettingsPrivate) },
            onNavigateToRead = { openSettingsChild(MainRouteSettingsRead) },
            onNavigateToCover = { openSettingsChild(MainRouteSettingsCover) },
            onNavigateToTheme = { openSettingsChild(MainRouteSettingsTheme) },
            onNavigateToBackup = { openSettingsChild(MainRouteSettingsBackup) },
            onNavigateToAi = { openSettingsChild(MainRouteSettingsAi) },
            onNavigateToDownloadCache = { openSettingsChild(MainRouteSettingsDownloadCache) },
            onNavigateToTranslation = { openSettingsChild(MainRouteSettingsTranslation) },
            onNavigateToTagDict = { openSettingsChild(MainRouteSettingsTagDict()) },
            onNavigateToLab = { openSettingsChild(MainRouteSettingsLabConfig) },
            onSearchSettings = { onNavigateToRoute(MainRouteSettingsSearch) },
        )
    }

    entry<MainRouteSettingsSearch>(metadata = settingsChildPaneMetadata) {
        SettingsSearchRouteScreen(
            onBackClick = { onNavigateBack() },
            onOpenSetting = { route -> selectSettingsSearchResult(backStack, route) },
        )
    }

    entry<MainRouteSettingsOther>(metadata = settingsChildPaneMetadata) {
        OtherConfigScreen(onBackClick = { onNavigateBack() })
    }

    entry<MainRouteSettingsPerformance>(metadata = settingsChildPaneMetadata) {
        PerformanceSettingsScreen(onBackClick = { onNavigateBack() })
    }

    entry<MainRouteSettingsPrivate>(metadata = settingsChildPaneMetadata) {
        // 隐私设置页可以关掉三种验证时机，所以进入前要求确认身份（生物或密码）。
        // 只校验、不授予：进来一次不该顺带解锁私密内容。
        PrivateVerifyGate(onCancel = { onNavigateBack() }) {
            PrivateConfigRouteScreen(onBackClick = { onNavigateBack() })
        }
    }

    entry<MainRouteSettingsRead>(metadata = settingsChildPaneMetadata) {
        ReadConfigScreen(onBackClick = { onNavigateBack() })
    }

    entry<MainRouteSettingsCover>(metadata = settingsChildPaneMetadata) {
        CoverConfigScreen(onBackClick = { onNavigateBack() })
    }

    entry<MainRouteSettingsTheme>(metadata = settingsChildPaneMetadata) {
        ThemeConfigScreen(
            onBackClick = { onNavigateBack() },
            onNavigateToCustomTheme = { backStack.add(MainRouteSettingsCustomTheme) },
            onNavigateToThemeManage = { backStack.add(MainRouteSettingsThemeManage) }
        )
    }

    entry<MainRouteSettingsBackup>(metadata = settingsChildPaneMetadata) {
        BackupConfigScreen(onBackClick = { onNavigateBack() })
    }

    entry<MainRouteSettingsAi>(metadata = settingsChildPaneMetadata) {
        AiConfigRouteScreen(
            onBackClick = { onNavigateBack() },
            onNavigateToProviderEdit = { providerId ->
                backStack.add(MainRouteSettingsAiProviderEdit(providerId = providerId))
            },
            onNavigateToModelEdit = { providerId, modelProfileId ->
                backStack.add(
                    MainRouteSettingsAiModelEdit(
                        providerId = providerId,
                        modelProfileId = modelProfileId
                    )
                )
            },
            onNavigateToTranslation = { backStack.add(MainRouteSettingsTranslation) }
        )
    }

    entry<MainRouteSettingsAiProviderEdit>(metadata = settingsChildPaneMetadata) { route ->
        AiProviderEditRouteScreen(
            providerId = route.providerId,
            onBackClick = { onNavigateBack() }
        )
    }

    entry<MainRouteAiChat> { route ->
        AiChatRouteScreen(
            readingContext = route.bookUrl?.takeIf { it.isNotBlank() }?.let {
                io.novelia.app.domain.model.AiReadingContext(
                    bookUrl = it, bookName = route.bookName.orEmpty(), bookAuthor = route.bookAuthor.orEmpty(),
                    chapterIndex = route.chapterIndex, chapterTitle = route.chapterTitle.orEmpty(),
                )
            },
            onBackClick = { onNavigateBack() },
            onOpenBookInfo = { book ->
                onNavigateToRoute(
                    MainRouteBookInfo(
                        name = book.name,
                        author = book.author,
                        bookUrl = book.bookUrl,
                        origin = book.origin,
                        coverPath = book.coverPath
                    )
                )
            }
        )
    }

    entry<MainRouteSettingsAiModelEdit>(metadata = settingsChildPaneMetadata) { route ->
        AiModelEditRouteScreen(
            providerId = route.providerId,
            modelProfileId = route.modelProfileId,
            onBackClick = { onNavigateBack() }
        )
    }

    entry<MainRouteSettingsDownloadCache>(metadata = settingsChildPaneMetadata) {
        DownloadCacheConfigScreen(
            onBackClick = { onNavigateBack() },
            onNavigateToCacheMaintenance = {
                onNavigateToRoute(MainRouteCacheMaintenance)
            },
        )
    }

    entry<MainRouteSettingsTranslation>(metadata = settingsChildPaneMetadata) {
        TranslationConfigScreen(
            onBackClick = { onNavigateBack() },
            onNavigateToAi = { backStack.add(MainRouteSettingsAi) }
        )
    }

    entry<MainRouteSettingsLabConfig>(metadata = settingsChildPaneMetadata) {
        LabConfigScreen(onBackClick = { onNavigateBack() })
    }

    entry<MainRouteSettingsTagDict>(metadata = settingsChildPaneMetadata) { route ->
        TagDictConfigScreen(
            initialTab = route.initialTab,
            onBackClick = { onNavigateBack() },
            onNavigateToPresetEdit = { presetId ->
                backStack.add(MainRouteSettingsSearchPresetEdit(presetId = presetId))
            },
        )
    }

    entry<MainRouteSettingsSearchPresetEdit>(metadata = settingsChildPaneMetadata) { route ->
        SearchPresetEditScreen(
            presetId = route.presetId,
            initialName = route.initialName,
            initialQuery = route.initialQuery,
            onBackClick = { onNavigateBack() },
            onNavigateToTagDict = {
                backStack.add(MainRouteSettingsTagDict(initialTab = 0))
            },
        )
    }

    entry<MainRouteSettingsCustomTheme>(metadata = settingsChildPaneMetadata) {
        CustomThemeScreen(
            onBackClick = { onNavigateBack() }
        )
    }

    entry<MainRouteSettingsThemeManage>(metadata = settingsChildPaneMetadata) {
        ThemeManageScreen(onBackClick = { onNavigateBack() })
    }

    entry<MainRouteCache>(metadata = promotePaneMetadata) { route ->
        BookshelfManageRouteScreen(
            groupId = route.groupId,
            kind = route.kind,
            onBackClick = { onNavigateBack() },
            onOpenBookInfo = { name, author, bookUrl ->
                onNavigateToRoute(
                    MainRouteBookInfo(
                        name = name,
                        author = author,
                        bookUrl = bookUrl
                    )
                )
            }
        )
    }

    entry<MainRouteBookCacheManage>(metadata = detailPaneMetadata) {
        BookCacheManageRouteScreen(
            onBackClick = { onNavigateBack() }
        )
    }

    entry<MainRouteAllBookmark> {
        AllBookmarkScreen(onBack = { onNavigateBack() })
    }

    entry<MainRouteTtsCache> {
        TtsCacheRouteScreen(onBackClick = { onNavigateBack() })
    }
    entry<MainRouteVoiceEffect> {
        VoiceEffectRouteScreen(onBackClick = { onNavigateBack() })
    }
    entry<MainRouteCastHub> {
        CastHubRouteScreen(onBackClick = { onNavigateBack() })
    }

    entry<MainRouteDictRule> {
        DictRuleRouteScreen(onBackClick = { onNavigateBack() })
    }

    entry<MainRouteReplaceRules> {
        ReplaceRuleRouteScreen(
            onBackClick = { onNavigateBack() },
            onNavigateToEdit = { editor ->
                onNavigateToRoute(MainRouteReplaceEdit(editor))
            },
        )
    }

    entry<MainRouteReplaceEdit> { route ->
        val viewModel: ReplaceEditViewModel = koinViewModel(
            key = "replace_edit_${System.identityHashCode(route.editor)}"
        ) { parametersOf(route.editor) }
        ReplaceEditRouteScreen(
            viewModel = viewModel,
            onBack = { onNavigateBack() },
            onSaveSuccess = { onNavigateBack() },
        )
    }

    entry<MainRouteCacheMaintenance> {
        CacheMaintenanceRouteScreen(onBackClick = { onNavigateBack() })
    }

    entry<MainRouteReadBook> { route ->
        // 私密闸门（上游 7b1e90e02a）：阅读记录 / 通知栏 / 深链等直开阅读器的路径
        // 全都在这里被拦一次，未授权时阅读器根本不会被组合（也就没有加载正文的机会）
        PrivateReadGate(
            bookUrl = route.bookUrl,
            onExit = {
                if (backStack.size > 1) {
                    onNavigateBack()
                } else {
                    // 通知 / 深链可能让阅读器成为栈里唯一一项：没有"当前页"可退，
                    // 按约定落到书架，而不是把应用关掉
                    backStack.clear()
                    backStack.add(MainRouteHome)
                }
            },
            onOpenLocalPasswordSettings = {
                onNavigateToRoute(MainRouteSettingsPrivate)
            },
        ) {
        val readBookViewModel = koinViewModel<ReadBookViewModel>(
            key = "ReadBook:${route.bookUrl ?: "last-read"}"
        )
        val readerSessionViewModel = koinViewModel<ReaderSessionViewModel>(
            key = "ReaderSession:${route.bookUrl ?: "last-read"}"
        )
        lateinit var controllerRef: ReadBookController
        val controller = remember(readBookViewModel, readerSessionViewModel) {
            ReadBookController(
                this@mainEntryProvider,
                readBookViewModel,
                readerSessionViewModel,
                canControlSystemBars = {
                    activeReadBookInputHandler === controllerRef
                },
            ).also { controllerRef = it }
        }
        val navBackStack by navRouteTracker.backStack.collectAsStateWithLifecycle()
        val currentRoute = navBackStack.lastOrNull()
        LaunchedEffect(route, currentRoute) {
            if (currentRoute == route) {
                when (val result = navRouteTracker.takeBookPageResult(route)) {
                    is BookPageResult.ChapterSelected -> readBookViewModel.onIntent(
                        ReadBookIntent.OpenChapterResult(result.index, result.position)
                    )
                    BookPageResult.RulesChanged -> readBookViewModel.onIntent(
                        ReadBookIntent.ReplaceRuleResult
                    )
                    is BookPageResult.BookInfoClosed -> readBookViewModel.onIntent(
                        ReadBookIntent.BookInfoResult(
                            result.resultCode == android.app.Activity.RESULT_OK
                        )
                    )
                    is BookPageResult.TxtTocRuleChosen -> readBookViewModel.onIntent(
                        ReadBookIntent.TocRegexResult(result.rule)
                    )
                    else -> Unit
                }
            }
        }
        val lifecycleOwner = LocalLifecycleOwner.current
        val readIntent = remember(route) {
            MainActivity.createReadBookIntent(
                context = this@mainEntryProvider,
                bookUrl = route.bookUrl,
                readAloud = route.readAloud,
                inBookshelf = route.inBookshelf,
                chapterChanged = route.chapterChanged,
            )
        }
        val effectsReady = remember(readBookViewModel) { CompletableDeferred<Unit>() }
        val readerResumeState = remember(controller, lifecycleOwner) { booleanArrayOf(false) }
        val collectorReady = remember(readBookViewModel) { booleanArrayOf(false) }
        val obscured = rememberUpdatedState(readerObscuredByPlayer)
        val readAloudEntryHandled = rememberSaveable(route) { mutableStateOf(false) }
        var readerTocBookUrl by rememberSaveable(route) { mutableStateOf<String?>(null) }
        fun resumeReader() {
            if (readerResumeState[0] || obscured.value || !collectorReady[0] ||
                !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
            readerResumeState[0] = true
            controller.onResume()
            readBookViewModel.onIntent(ReadBookIntent.OnResume)
        }

        fun pauseReader() {
            if (!readerResumeState[0]) return
            readerResumeState[0] = false
            controller.onPause()
            readBookViewModel.onIntent(ReadBookIntent.OnPause)
        }

        LaunchedEffect(readerObscuredByPlayer, controller, lifecycleOwner) {
            if (readerObscuredByPlayer) pauseReader() else resumeReader()
        }

        ReadBookRouteScreen(
            viewModel = readBookViewModel,
            readerSessionViewModel = readerSessionViewModel,
            host = controller,
            controller = controller,
            isTopRoute = currentRoute == route,
            onEffectsReady = { effectsReady.complete(Unit) },
            onOpenAiChat = { context ->
                onNavigateToRoute(MainRouteAiChat(context.bookUrl, context.bookName, context.bookAuthor,
                    context.chapterIndex, context.chapterTitle))
            },
            onOpenTtsCache = {
                onNavigateToRoute(MainRouteTtsCache)
            },
            onOpenReplaceRules = {
                onNavigateToRoute(MainRouteReplaceRules(bookUrl = route.bookUrl))
            },
            onOpenReplaceEditor = { editor ->
                onNavigateToRoute(MainRouteReplaceEdit(editor))
            },
            onOpenBookInfo = { name, author, bookUrl ->
                onNavigateToRoute(
                    MainRouteBookInfo(
                        name = name,
                        author = author,
                        bookUrl = bookUrl,
                    )
                )
            },
            onOpenNoveliaAuth = { returnTarget ->
                onNavigateToRoute(MainRouteNoveliaAuth(returnTarget))
            },
            onOpenChapterList = { bookUrl -> readerTocBookUrl = bookUrl },
            onOpenTocRulePreview = { bookUrl, currentTocRegex ->
                onNavigateToRoute(MainRouteTxtTocRulePreview(bookUrl, currentTocRegex))
            },
            onOpenHttpTtsLogin = { engineId ->
                onNavigateToRoute(
                    MainRouteSourceLogin(sourceKey = engineId.toString())
                )
            },
            onOpenSearch = { word, bookUrl ->
                onNavigateToRoute(
                    MainRouteSearchContent(
                        bookUrl = bookUrl,
                        searchWord = word,
                        searchResultIndex = readBookViewModel.uiState.value.searchResultIndex
                    )
                )
            },
        )

        ReaderTocOverlay(
            visible = readerTocBookUrl != null,
            bookUrl = readerTocBookUrl.orEmpty(),
            onDismiss = { readerTocBookUrl = null },
            onChapterClick = { index, chapterPos ->
                readerTocBookUrl = null
                readBookViewModel.onIntent(ReadBookIntent.OpenChapterResult(index, chapterPos))
            },
            onOpenReplaceRule = { editor ->
                if (editor == null) {
                    onNavigateToRoute(MainRouteReplaceRules(bookUrl = route.bookUrl))
                } else {
                    onNavigateToRoute(MainRouteReplaceEdit(editor))
                }
            },
            onOpenTxtTocRule = { initialRule ->
                onNavigateToRoute(
                    MainRouteTxtTocRule(
                        initialRule = initialRule,
                        pickForBookUrl = route.bookUrl,
                    )
                )
            },
        )

        DisposableEffect(controller, lifecycleOwner, route) {
            registerReadBookHost(route, controller)
            onOpenActiveReadAloudControls = {
                readBookViewModel.onIntent(ReadBookIntent.ReadAloudAction)
            }
            controller.onClose = { onNavigateBack() }
            controller.onStartContentLoadFinish = {
                if (!readAloudEntryHandled.value && (route.readAloud || route.showReadAloudControls)) {
                    readAloudEntryHandled.value = true
                    if (route.readAloud && !io.novelia.app.model.ReadBook.isCurrentBookReadAloud) {
                        io.novelia.app.model.ReadBook.readAloud()
                    }
                    readBookViewModel.onIntent(ReadBookIntent.ReadAloudAction)
                }
            }

            val lifecycleObserver = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> {
                        if (collectorReady[0]) resumeReader()
                    }
                    Lifecycle.Event.ON_PAUSE -> pauseReader()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
            onDispose {
                controller.onStartContentLoadFinish = null
                pauseReader()
                readBookViewModel.onIntent(ReadBookIntent.OnDispose)
                lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                unregisterReadBookHost(route, controller)
                if (activeReadBookInputHandler == null) {
                    onOpenActiveReadAloudControls = null
                }
                controller.clearTts()
                setupSystemBar()
            }
        }

        LaunchedEffect(route, readBookViewModel, lifecycleOwner) {
            effectsReady.await()
            collectorReady[0] = true
            readBookViewModel.initReadBookConfig(readIntent)
            readBookViewModel.initData(readIntent) {
                readBookViewModel.markJustInitData()
                controller.onRouteInitialized()
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    resumeReader()
                }
            }
        }
        }
    }

    entry<MainRouteSearchContent>(metadata = ModalOverlaySceneStrategy.modalOverlay()) { route ->
        val viewModel = koinViewModel<SearchContentViewModel>(
            key = "SearchContent:${route.bookUrl}",
            parameters = { parametersOf(route) }
        )
        SearchContentScreen(
            viewModel = viewModel,
            onBack = { onNavigateBack() },
            asBottomSheet = true,
        )
    }

    // Retained for restoring back stacks created before Rankings became a main destination.
    entry<MainRouteNoveliaRank>(metadata = listDetailPaneMetadata) { route ->
        val viewModel = koinViewModel<NoveliaRankViewModel>(
            key = "LegacyNoveliaRank:${route.providerId}:${route.typeId}",
            parameters = { parametersOf(route.providerId, route.typeId) },
        )
        NoveliaRankScreen(
            viewModel = viewModel,
            onBack = { onNavigateBack() },
            onOpenBookInfo = { summary ->
                val nav = summary.toBookInfoNav(DiscoverSection.Web)
                onNavigateToRoute(
                    MainRouteBookInfo(
                        name = nav.name,
                        author = nav.author,
                        bookUrl = nav.bookUrl,
                        origin = nav.origin,
                        coverPath = nav.coverPath,
                        sharedCoverKey = null,
                    )
                )
            },
        )
        LaunchedEffect(viewModel) {
            if (viewModel.uiState.value.page < 0) {
                viewModel.onIntent(io.novelia.app.ui.main.novelia.rank.NoveliaRankIntent.LoadInitial)
            }
        }
    }

    entry<MainRouteSearch>(
        metadata = ListDetailSceneStrategy.listAndDetailPane() +
            ListDetailSceneStrategy.containerPane() +
            ListDetailSceneStrategy.dynamicPairKey()
    ) { route ->
        val searchViewModel = koinViewModel<SearchViewModel>()

        LaunchedEffect(route, searchViewModel) {
            searchViewModel.onIntent(SearchIntent.Initialize(route))
        }

        val searchIsTop = backStack.lastOrNull() == route
        val searchOpenedInSplitPane =
            panesEnabled && backStack.size >= 2 && searchIsTop
        SearchScreen(
            viewModel = searchViewModel,
            autoFocusEnabled = searchIsTop,
            autoFocusDelayMillis = if (searchOpenedInSplitPane) {
                PANE_EXPAND_DURATION_MILLIS + 40L
            } else {
                0L
            },
            onBack = {
                if (route in backStack) onNavigateBack()
            },
            onNavigateToTagDict = { initialTab ->
                onNavigateToRoute(MainRouteSettingsTagDict(initialTab = initialTab))
            },
            onRequireLogin = { returnTarget ->
                onNavigateToRoute(MainRouteNoveliaAuth(returnTarget))
            },
            onOpenBookInfo = { name, author, bookUrl, origin, coverPath, sharedCoverKey ->
                onNavigateToRoute(
                    MainRouteBookInfo(
                        name = name,
                        author = author,
                        bookUrl = bookUrl,
                        origin = origin,
                        coverPath = coverPath,
                        sharedCoverKey = sharedCoverKey
                    )
                )
            },
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = LocalNavAnimatedContentScope.current,
        )
    }

    entry<MainRouteRuleSub>(metadata = detailPaneMetadata) {
        RuleSubScreen(
            onBackClick = { onNavigateBack() }
        )
    }

    entry<MainRouteReadRecord>(metadata = promotePaneMetadata) {
        ReadRecordScreen(
            onBackClick = { onNavigateBack() },
            onBookClick = { recordKey, name, author ->
                lifecycleScope.launch {
                    val book = withContext(IO) {
                        io.novelia.app.data.novelia.NoveliaBookMirror
                            .bookUrlForReadRecordKey(recordKey)
                            ?.let(io.novelia.app.data.appDb.bookDao::getBook)
                            ?: io.novelia.app.data.appDb.bookDao.findByName(name)
                                .let { pickPreferredRecentBook(it, author) }
                    }
                    if (book != null) this@mainEntryProvider.startActivityForBook(book)
                    else {
                        onNavigateToRoute(MainRouteSearch(key = name))
                    }
                }
            },
            onCloudBookClick = { ui ->
                onNavigateToRoute(
                    MainRouteBookInfo(
                        name = ui.titlePrimary,
                        author = ui.author.ifBlank { null },
                        bookUrl = ui.bookUrl.orEmpty(),
                        origin = ui.origin,
                        coverPath = ui.coverPath,
                    )
                )
            },
            onSummaryClick = {
                onNavigateToRoute(MainRouteReadRecordOverview)
            }
        )
    }

    entry<MainRouteReadRecordOverview>(metadata = detailPaneMetadata) {
        ReadRecordOverviewScreen(
            onBackClick = { onNavigateBack() },
            onBookClick = { recordKey, name, author ->
                lifecycleScope.launch {
                    val book = withContext(IO) {
                        io.novelia.app.data.novelia.NoveliaBookMirror
                            .bookUrlForReadRecordKey(recordKey)
                            ?.let(io.novelia.app.data.appDb.bookDao::getBook)
                            ?: io.novelia.app.data.appDb.bookDao.findByName(name)
                                .let { pickPreferredRecentBook(it, author) }
                    }
                    if (book != null) this@mainEntryProvider.startActivityForBook(book)
                    else {
                        onNavigateToRoute(MainRouteSearch(key = name))
                    }
                }
            }
        )
    }

    entry<MainRouteToc> { route ->
        val tocViewModel = koinViewModel<TocViewModel>()
        val parentRoute = remember(route) {
            backStack.getOrNull(backStack.lastIndexOf(route) - 1)
        }
        val navBackStack by navRouteTracker.backStack.collectAsStateWithLifecycle()
        val currentRoute = navBackStack.lastOrNull()
        LaunchedEffect(route.bookUrl, tocViewModel) {
            tocViewModel.initialize(route.bookUrl)
        }
        LaunchedEffect(route, currentRoute, tocViewModel) {
            if (currentRoute == route) {
                val result = navRouteTracker.takeBookPageResult(route)
                if (result is BookPageResult.TxtTocRuleChosen) {
                    tocViewModel.saveTocRegex(result.rule)
                }
            }
        }
        fun closeWithChapter(index: Int, chapterPos: Int = 0) {
            parentRoute?.let {
                navRouteTracker.reportBookPageResult(
                    parent = it,
                    result = BookPageResult.ChapterSelected(index, chapterPos),
                )
            }
            onNavigateBack()
        }
        TocScreen(
            viewModel = tocViewModel,
            onBackClick = { onNavigateBack() },
            onChapterClick = { index -> closeWithChapter(index) },
            onOpenReplaceRule = { editor ->
                if (editor == null) {
                    onNavigateToRoute(MainRouteReplaceRules(route.bookUrl))
                } else {
                    onNavigateToRoute(MainRouteReplaceEdit(editor))
                }
            },
            onOpenTxtTocRule = { initialRule ->
                onNavigateToRoute(
                    MainRouteTxtTocRule(
                        initialRule = initialRule,
                        pickForBookUrl = route.bookUrl,
                    )
                )
            },
            onBookmarkClick = { index, chapterPos -> closeWithChapter(index, chapterPos) },
        )
    }

    entry<MainRouteTxtTocRule> { route ->
        val parentRoute = remember(route) {
            backStack.getOrNull(backStack.lastIndexOf(route) - 1)
        }
        fun closeWithRule(rule: String) {
            parentRoute?.let {
                navRouteTracker.reportBookPageResult(
                    parent = it,
                    result = BookPageResult.TxtTocRuleChosen(rule),
                )
            }
            onNavigateBack()
        }
        TxtRuleRouteScreen(
            initialRule = route.initialRule,
            onPickRule = route.pickForBookUrl?.let { { rule -> closeWithRule(rule) } },
            onBackClick = { onNavigateBack() },
        )
    }

    entry<MainRouteTxtTocRulePreview> { route ->
        val parentRoute = remember(route) {
            backStack.getOrNull(backStack.lastIndexOf(route) - 1)
        }
        TxtTocRulePreviewRouteScreen(
            bookUrl = route.bookUrl,
            currentTocRegex = route.currentTocRegex,
            onBack = { onNavigateBack() },
            onApplyRule = { rule ->
                parentRoute?.let {
                    navRouteTracker.reportBookPageResult(
                        parent = it,
                        result = BookPageResult.TxtTocRuleChosen(rule),
                    )
                }
                onNavigateBack()
            },
        )
    }

    entry<MainRouteSourceLogin> { route ->
        val viewModel = koinViewModel<SourceLoginViewModel>(
            key = "SourceLogin:${route.sourceType}:${route.sourceKey}:${route.bookUrl}"
        )
        SourceLoginRoute(
            request = SourceLoginIntent.Initialize(
                sourceType = route.sourceType,
                sourceKey = route.sourceKey,
                bookUrl = route.bookUrl,
                bookType = route.bookType,
            ),
            viewModel = viewModel,
            host = this@mainEntryProvider,
            onBack = { onNavigateBack() },
        )
    }

    entry<MainRouteBookInfoEdit> { route ->
        val viewModel = koinViewModel<BookInfoEditViewModel>(key = "BookInfoEdit:${route.bookUrl}")
        val parentRoute = remember(route) {
            backStack.getOrNull(backStack.lastIndexOf(route) - 1)
        }
        val selectCover = rememberLauncherForActivityResult(SelectImageContract()) { result ->
            result.uri?.let { uri ->
                viewModel.onIntent(BookInfoEditIntent.CoverImageSelected(uri))
            }
        }
        LaunchedEffect(route.bookUrl, viewModel) {
            viewModel.onIntent(BookInfoEditIntent.LoadBook(route.bookUrl))
        }
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        BookInfoEditScreen(
            state = state,
            onIntent = viewModel::onIntent,
            effects = viewModel.effects,
            onEffect = { effect ->
                when (effect) {
                    BookInfoEditEffect.NavigateBack -> onNavigateBack()
                    BookInfoEditEffect.SaveSucceeded -> {
                        parentRoute?.let {
                            navRouteTracker.reportBookPageResult(
                                parent = it,
                                result = BookPageResult.InfoEdited,
                            )
                        }
                        onNavigateBack()
                    }
                    BookInfoEditEffect.SaveFailed -> Unit
                    is BookInfoEditEffect.OpenChangeCoverSources -> {
                        this@mainEntryProvider.showChangeCoverDialog(
                            name = effect.name,
                            author = effect.author,
                            onSelected = { coverUrl ->
                                viewModel.onIntent(BookInfoEditIntent.UpdateCoverUrl(coverUrl))
                            },
                        )
                    }
                    BookInfoEditEffect.SelectCoverImage -> selectCover.launch()
                }
            },
        )
    }

    entry<MainRouteBookInfo>(
        // 上游对齐：详情路由整页 300ms crossfade。Transition/Pop/PredictivePop 三个 key 都要覆写，
        // 否则开启预测性返回的设备走系统返回手势会落回 NavDisplay 默认横向转场。
        // 共享封面仍由 SharedTransitionLayout 的 sharedElement 飞行承担视觉连续性。
        metadata = detailPaneMetadata + NavDisplay.transitionSpec {
            fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
        } + NavDisplay.popTransitionSpec {
            fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
        } + NavDisplay.predictivePopTransitionSpec { _ ->
            fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
        }
    ) { route ->
        val bookInfoViewModel = koinViewModel<BookInfoViewModel>(key = "BookInfo:${route.bookUrl}")
        val parentRoute = remember(route) {
            backStack.getOrNull(backStack.lastIndexOf(route) - 1)
        }
        val navBackStack by navRouteTracker.backStack.collectAsStateWithLifecycle()
        val currentRoute = navBackStack.lastOrNull()
        LaunchedEffect(route, currentRoute) {
            if (currentRoute == route) {
                when (val result = navRouteTracker.takeBookPageResult(route)) {
                    is BookPageResult.ChapterSelected -> bookInfoViewModel.onTocResult(
                        Triple(result.index, result.position, false)
                    )
                    BookPageResult.InfoEdited -> bookInfoViewModel.onInfoEdited()
                    else -> Unit
                }
            }
        }
        BookInfoRouteScreen(
            bookUrl = route.bookUrl,
            name = route.name,
            author = route.author,
            origin = route.origin,
            coverPath = route.coverPath,
            viewModel = bookInfoViewModel,
            isTabletLayout = useRail,
            onBack = { onNavigateBack() },
            onFinish = { resultCode, _ ->
                parentRoute?.let {
                    navRouteTracker.reportBookPageResult(
                        parent = it,
                        result = BookPageResult.BookInfoClosed(resultCode),
                    )
                }
                onNavigateBack()
            },
            onOpenSearch = { key, section ->
                onNavigateToRoute(MainRouteSearch(key = key, section = section))
            },
            onOpenToc = { bookUrl -> onNavigateToRoute(MainRouteToc(bookUrl)) },
            onOpenBookInfoEdit = { bookUrl ->
                onNavigateToRoute(MainRouteBookInfoEdit(bookUrl))
            },
            onOpenReader = { bookUrl, inBookshelf, chapterChanged ->
                onNavigateToRoute(
                    MainRouteReadBook(
                        bookUrl = bookUrl,
                        inBookshelf = inBookshelf,
                        chapterChanged = chapterChanged,
                    )
                )
            },
            onNavigateToBookInfo = { name, author, bookUrl, origin, coverPath ->
                onNavigateToRoute(MainRouteBookInfo(name, author, bookUrl, origin, coverPath))
            },

            onRequireLogin = { returnTarget ->
                onNavigateToRoute(MainRouteNoveliaAuth(returnTarget))
            },
            onNavigateToPrivateSettings = {
                onNavigateToRoute(MainRouteSettingsPrivate)
            },
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = LocalNavAnimatedContentScope.current,
            sharedCoverKey = route.sharedCoverKey ?: bookCoverSharedElementKey(route.bookUrl),

        )
    }

    entry<MainRouteHighlightTagRule>(metadata = promotePaneMetadata) {
        HighlightTagRuleScreen(
            onBackClick = { onNavigateBack() }
        )
    }

    entry<MainRouteAbout>(metadata = promotePaneMetadata) {
        val viewModel = koinViewModel<AboutViewModel>()
        val context = LocalContext.current
        LaunchedEffect(viewModel) {
            viewModel.effects.collectLatest { effect ->
                when (effect) {
                    is AboutEffect.ShowToast -> context.toastOnUi(effect.message)
                    is AboutEffect.OpenUrl -> context.openUrl(effect.url)
                }
            }
        }
        AboutScreen(
            state = viewModel.uiState.collectAsStateWithLifecycle().value,
            onIntent = viewModel::onIntent,
            onOpenLicenses = { onNavigateToRoute(MainRouteThirdPartyLicenses) },
            onBack = { onNavigateBack() },
        )
    }

    entry<MainRouteThirdPartyLicenses>(metadata = promotePaneMetadata) {
        val viewModel = koinViewModel<ThirdPartyLicensesViewModel>()
        ThirdPartyLicensesScreen(
            state = viewModel.uiState.collectAsStateWithLifecycle().value,
            onIntent = viewModel::onIntent,
            onBack = { onNavigateBack() },
        )
    }

    entry<MainRouteNoveliaForumSearch>(metadata = listDetailPaneMetadata) { route ->
        NoveliaForumSearchScreen(
            category = ForumCategory.entries
                .firstOrNull { it.apiValue == route.category }
                ?: ForumCategory.Novel,
            initialKeyword = route.keyword.orEmpty(),
            onBack = { onNavigateBack() },
            onOpenArticle = { onNavigateToRoute(MainRouteNoveliaForumArticle(it)) },
        )
    }

    entry<MainRouteNoveliaStrikes>(metadata = detailPaneMetadata) {
        NoveliaStrikesScreen(onBack = { onNavigateBack() })
    }

    entry<MainRouteNoveliaBlacklist>(metadata = detailPaneMetadata) {
        NoveliaBlacklistScreen(
            onBack = { onNavigateBack() },
            onRequireLogin = { onNavigateToRoute(MainRouteNoveliaAuth(it)) },
        )
    }

    entry<MainRouteNoveliaForumProfile>(metadata = listDetailPaneMetadata) {
        NoveliaForumProfileScreen(
            onBack = { onNavigateBack() },
            onOpenArticle = { onNavigateToRoute(MainRouteNoveliaForumArticle(it)) },
            onRequireLogin = { onNavigateToRoute(MainRouteNoveliaAuth(it)) },
        )
    }

    entry<MainRouteNoveliaForumArticle>(metadata = detailPaneMetadata) { route ->
        NoveliaForumDetailScreen(
            articleId = route.articleId,
            isTabletLayout = useRail,
            onBack = { onNavigateBack() },
            onNavigateToEditor = { articleId ->
                onNavigateToRoute(MainRouteNoveliaForumEditor(articleId = articleId))
            },
            onRequireLogin = { returnTarget ->
                onNavigateToRoute(MainRouteNoveliaAuth(returnTarget))
            },
        )
    }

    entry<MainRouteNoveliaForumEditor>(metadata = detailPaneMetadata) { route ->
        NoveliaForumEditorScreen(
            articleId = route.articleId,
            onSaved = { onNavigateBack() },
            onBack = { onNavigateBack() },
        )
    }

    entry<MainRouteNoveliaAuth> {
        NoveliaAuthScreen(
            onAuthSuccess = { onNavigateBack() },
            onBack = { onNavigateBack() },
        )
    }
}
