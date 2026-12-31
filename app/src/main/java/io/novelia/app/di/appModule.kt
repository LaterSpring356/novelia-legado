package io.novelia.app.di

import android.os.Build
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.decode.SvgDecoder
import io.novelia.app.data.AppDatabase
import io.novelia.app.data.local.preferences.LocalPreferencesRepository
import io.novelia.app.data.novelia.NoveliaAuthRepositoryImpl
import io.novelia.app.data.novelia.NoveliaContentRepositoryImpl
import io.novelia.app.data.novelia.NoveliaDiscoverRepositoryImpl
import io.novelia.app.data.novelia.NoveliaForumRepositoryImpl
import io.novelia.app.data.novelia.NoveliaLinkMetadataResolver
import io.novelia.app.data.novelia.NoveliaFavoredFolderCache
import io.novelia.app.data.novelia.NoveliaFavoredFolderStore
import io.novelia.app.data.novelia.NoveliaShelfRepositoryImpl
import io.novelia.app.data.novelia.NoveliaShelfSync
import io.novelia.app.data.novelia.api.AuthTokenProvider
import io.novelia.app.data.novelia.api.NoveliaApiConfig
import io.novelia.app.data.novelia.api.NoveliaHttpClient
import io.novelia.app.data.novelia.auth.NoveliaSessionStore
import io.novelia.app.data.novelia.auth.NoveliaTokenRefresher
import io.novelia.app.data.novelia.forum.ForumDraftGateway
import io.novelia.app.data.novelia.forum.ForumDraftStore
import io.novelia.app.data.novelia.forum.ForumBlacklistGateway
import io.novelia.app.data.novelia.forum.ForumBlacklistStore
import io.novelia.app.data.repository.AiArtifactRepository
import io.novelia.app.data.repository.AiChatRepository
import io.novelia.app.data.repository.AiMemoryRepository
import io.novelia.app.data.repository.AiProfileRepository
import io.novelia.app.data.repository.AiTextRepositoryImpl
import io.novelia.app.data.repository.AiToolRepository
import io.novelia.app.data.repository.PrivateAccessRepository
import io.novelia.app.data.repository.PrivateContentRepository
import io.novelia.app.data.repository.AppStartupRepository
import io.novelia.app.data.repository.BackupRestoreRepository
import io.novelia.app.data.repository.BookCacheCleanupRepository
import io.novelia.app.data.repository.BookCacheMaintenanceRepository
import io.novelia.app.data.repository.BookDomainRepositoryImpl
import io.novelia.app.data.repository.BookGroupRepository
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.data.repository.BookshelfRepository
import io.novelia.app.data.repository.CacheBookDownloadRepository
import io.novelia.app.data.repository.DatabaseMaintenanceRepository
import io.novelia.app.data.repository.DictRuleRepository
import io.novelia.app.data.repository.DictionaryRepositoryImpl
import io.novelia.app.data.repository.DirectLinkUploadRepository
import io.novelia.app.data.repository.HighlightRuleRepository
import io.novelia.app.data.repository.HomeDashboardRepository
import io.novelia.app.data.repository.AppUiConfigurationRepository
import io.novelia.app.data.repository.LocalBookRepository
import io.novelia.app.data.repository.ReadAloudSettingsRepository
import io.novelia.app.data.repository.ReadAloudEngineRepository
import io.novelia.app.ui.book.readaloud.player.ReadAloudPlayerCoordinator
import io.novelia.app.ui.book.readaloud.player.ReadAloudPlayerViewModel
import io.novelia.app.data.repository.ReadBookStyleConfigRepository
import io.novelia.app.data.repository.ReadRecordRepository
import io.novelia.app.data.repository.ReadSettingsRepository
import io.novelia.app.data.repository.ReadStyleRepository
import io.novelia.app.data.repository.SearchContentRepository
import io.novelia.app.data.repository.NoveliaSearchHistoryStore
import io.novelia.app.data.repository.NoveliaSearchHistoryStoreImpl
import io.novelia.app.data.repository.SearchConfigStore
import io.novelia.app.data.repository.SearchConfigStoreImpl
import io.novelia.app.data.repository.SearchQueryPresetStore
import io.novelia.app.data.repository.SearchQueryPresetStoreImpl
import io.novelia.app.data.repository.SearchRepository
import io.novelia.app.data.repository.SearchRepositoryImpl
import io.novelia.app.data.repository.SettingsRepository
import io.novelia.app.data.repository.WelcomeSettingsRepository
import io.novelia.app.data.repository.TranslationCacheRepositoryImpl
import io.novelia.app.data.repository.UploadRepository
import io.novelia.app.data.repository.WenkuCleanupRepository
import io.novelia.app.core.performance.AndroidPerformanceEnvironment
import io.novelia.app.core.performance.PreloadRuntimeProvider
import io.novelia.app.core.performance.NoveliaNetworkWarmup
import io.novelia.app.domain.gateway.AiArtifactGateway
import io.novelia.app.domain.gateway.AiChatGateway
import io.novelia.app.domain.gateway.AiMemoryGateway
import io.novelia.app.domain.gateway.AiProfileGateway
import io.novelia.app.domain.gateway.AiTextGateway
import io.novelia.app.domain.gateway.AiToolGateway
import io.novelia.app.domain.gateway.AppStartupGateway
import io.novelia.app.domain.gateway.WelcomeSettingsGateway
import io.novelia.app.ui.welcome.WelcomeViewModel
import io.novelia.app.domain.gateway.BackupRestoreGateway
import io.novelia.app.domain.gateway.BookCacheCleanupGateway
import io.novelia.app.domain.gateway.BookCacheMaintenanceGateway
import io.novelia.app.domain.gateway.WenkuCleanupGateway
import io.novelia.app.domain.gateway.PrivateAccessGateway
import io.novelia.app.domain.gateway.PrivateContentGateway
import io.novelia.app.domain.gateway.PlaybackCapsuleGateway
import io.novelia.app.domain.gateway.ReadAloudCapsuleSettingsGateway
import io.novelia.app.data.repository.ReadAloudCapsuleSettingsRepository
import io.novelia.app.service.playback.PlaybackCapsuleGatewayAdapter
import io.novelia.app.domain.gateway.BookCacheDownloadGateway
import io.novelia.app.domain.gateway.DatabaseMaintenanceGateway
import io.novelia.app.domain.gateway.DictionaryGateway
import io.novelia.app.domain.gateway.HomeDashboardGateway
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.domain.gateway.LocalBookGateway
import io.novelia.app.domain.gateway.TranslationCacheGateway
import io.novelia.app.domain.repository.BookDomainRepository
import io.novelia.app.domain.usecase.AddToBookshelfUseCase
import io.novelia.app.domain.usecase.AiChatGenerationUseCase
import io.novelia.app.domain.usecase.AiChatRunManager
import io.novelia.app.domain.usecase.AppStartupMaintenanceUseCase
import io.novelia.app.domain.usecase.BackupRestoreUseCase
import io.novelia.app.domain.usecase.BatchCacheDownloadUseCase
import io.novelia.app.domain.usecase.CacheBookChaptersUseCase
import io.novelia.app.domain.usecase.ClearBookCacheUseCase
import io.novelia.app.domain.usecase.ClearUnfavoritedWenkuUseCase
import io.novelia.app.domain.usecase.BookshelfSeriesUseCase
import io.novelia.app.domain.usecase.DeleteBooksUseCase
import io.novelia.app.domain.usecase.FindBookshelfConflictUseCase
import io.novelia.app.domain.usecase.ExportBookshelfUseCase
import io.novelia.app.domain.usecase.GenerateChapterSummaryUseCase
import io.novelia.app.domain.usecase.GetChapterContentUseCase
import io.novelia.app.domain.usecase.HomeDashboardUseCase
import io.novelia.app.domain.usecase.RefreshTocUseCase
import io.novelia.app.domain.usecase.RemoveBookGroupAssignmentUseCase
import io.novelia.app.domain.usecase.ResolveBookShelfStateUseCase
import io.novelia.app.domain.usecase.ResolveBookshelfConflictUseCase
import io.novelia.app.domain.usecase.ReplaceShelfBookUseCase
import io.novelia.app.domain.usecase.ShrinkDatabaseUseCase
import io.novelia.app.domain.usecase.TranslateChapterUseCase
import io.novelia.app.domain.usecase.UpdateBooksGroupUseCase
import io.novelia.app.domain.usecase.readRecord.GetReadRecordOverviewUseCase
import io.novelia.app.domain.novelia.NoveliaAuthRepository
import io.novelia.app.domain.novelia.NoveliaContentRepository
import io.novelia.app.domain.novelia.NoveliaDiscoverRepository
import io.novelia.app.domain.novelia.NoveliaForumRepository
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaShelfGateway
import io.novelia.app.domain.novelia.NoveliaShelfRepository
import io.novelia.app.data.tagdict.TagDictImportService
import io.novelia.app.domain.tagdict.TagDictRepository
import io.novelia.app.ui.config.searchPreset.SearchPresetConfigViewModel
import io.novelia.app.ui.config.searchPreset.SearchPresetEditViewModel
import io.novelia.app.ui.config.tagdict.TagDictConfigViewModel
import io.novelia.app.help.coil.CoverFetcher
import io.novelia.app.help.coil.CoverInterceptor
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.http.noveliaOkHttpClient
import io.novelia.app.help.http.okHttpClient
import io.novelia.app.model.cache.BookInfoMemoryCache
import io.novelia.app.model.cache.ReadHistoryMemoryCache
import io.novelia.app.ui.about.AboutViewModel
import io.novelia.app.ui.about.ThirdPartyLicensesViewModel
import io.novelia.app.ui.ai.chat.AiChatViewModel
import io.novelia.app.ui.book.bookmark.AllBookmarkViewModel
import io.novelia.app.ui.book.cache.manage.BookCacheManageViewModel
import io.novelia.app.ui.book.cache.manage.CacheMaintenanceViewModel
import io.novelia.app.ui.book.changecover.ChangeCoverViewModel
import io.novelia.app.ui.book.group.GroupViewModel
import io.novelia.app.ui.book.info.BookInfoViewModel
import io.novelia.app.ui.book.manage.BookshelfManageScreenViewModel
import io.novelia.app.ui.book.read.ReadBookViewModel
import io.novelia.app.ui.book.read.ReaderSessionViewModel
import io.novelia.app.ui.book.readRecord.ReadRecordOverviewViewModel
import io.novelia.app.ui.book.readRecord.ReadRecordViewModel
import io.novelia.app.ui.book.search.SearchViewModel
import io.novelia.app.ui.book.searchContent.SearchContentViewModel
import io.novelia.app.ui.book.toc.TocViewModel
import io.novelia.app.ui.book.toc.rule.TxtTocRuleViewModel
import io.novelia.app.ui.book.audio.AudioPlayCoordinator
import io.novelia.app.ui.book.audio.AudioPlayViewModel
import io.novelia.app.help.readaloud.cast.AiCastAssignUseCase
import io.novelia.app.ui.book.readaloud.cache.TtsCacheViewModel
import io.novelia.app.ui.book.readaloud.cast.CastHubViewModel
import io.novelia.app.ui.book.readaloud.cast.VoiceEffectViewModel
import io.novelia.app.ui.book.toc.rule.preview.TxtTocRulePreviewViewModel
import io.novelia.app.ui.config.ai.AiConfigViewModel
import io.novelia.app.ui.config.ai.AiModelEditViewModel
import io.novelia.app.ui.config.ai.AiProviderEditViewModel
import io.novelia.app.ui.config.backupConfig.BackupConfigViewModel
import io.novelia.app.ui.config.bookshelfConfig.BookshelfManageScreenConfig
import io.novelia.app.ui.config.bookshelfConfig.BookshelfConfig
import io.novelia.app.ui.config.coverConfig.CoverConfigViewModel
import io.novelia.app.ui.config.downloadCacheConfig.DownloadCacheConfigViewModel
import io.novelia.app.ui.config.otherConfig.OtherConfigViewModel
import io.novelia.app.ui.config.performanceConfig.PerformanceConfig
import io.novelia.app.ui.config.performanceConfig.PerformanceSettingsViewModel
import io.novelia.app.ui.config.privateConfig.PrivateConfigViewModel
import io.novelia.app.ui.config.SettingsSearchViewModel
import io.novelia.app.ui.widget.components.privacy.PrivateReadGateViewModel
import io.novelia.app.ui.config.readConfig.ReadConfigViewModel
import io.novelia.app.ui.config.themeConfig.ThemeConfigViewModel
import io.novelia.app.ui.dict.DictViewModel
import io.novelia.app.ui.dict.rule.DictRuleViewModel
import io.novelia.app.ui.highlightTagRule.HighlightTagRuleViewModel
import io.novelia.app.ui.main.MainRouteSearchContent
import io.novelia.app.ui.main.MainViewModel
import io.novelia.app.ui.main.bookshelf.BookshelfViewModel
import io.novelia.app.ui.main.home.HomeViewModel
import io.novelia.app.ui.main.my.MyViewModel
import io.novelia.app.ui.main.novelia.auth.NoveliaAuthViewModel
import io.novelia.app.ui.main.novelia.home.NoveliaHomeViewModel
import io.novelia.app.ui.main.novelia.discover.NoveliaDiscoverViewModel
import io.novelia.app.ui.main.novelia.rank.NoveliaRankViewModel
import io.novelia.app.ui.main.novelia.forum.NoveliaForumListViewModel
import io.novelia.app.ui.main.novelia.forum.NoveliaForumDetailViewModel
import io.novelia.app.ui.main.novelia.forum.NoveliaForumProfileViewModel
import io.novelia.app.ui.main.novelia.forum.NoveliaForumSearchViewModel
import io.novelia.app.ui.main.novelia.account.NoveliaBlacklistViewModel
import io.novelia.app.ui.main.novelia.account.NoveliaStrikesViewModel
import io.novelia.app.ui.main.novelia.forum.NoveliaForumEditorViewModel
import io.novelia.app.ui.book.info.comment.WebNovelCommentViewModel
import io.novelia.app.ui.book.info.edit.BookInfoEditViewModel
import io.novelia.app.ui.login.SourceLoginViewModel
import io.novelia.app.ui.replace.ReplaceEditRoute
import io.novelia.app.ui.replace.ReplaceRuleViewModel
import io.novelia.app.ui.replace.edit.ReplaceEditViewModel
import io.novelia.app.ui.rss.subscription.RuleSubViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.singleOf
import splitties.init.appCtx
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module
import java.time.Clock

val appModule = module {

    single { AndroidPerformanceEnvironment(androidContext()) }
    single {
        NoveliaNetworkWarmup(
            repository = get(),
            bannerEnabled = { !PerformanceConfig.hideDiscoverBanner },
        )
    }
    single { PreloadRuntimeProvider(get(), get()) }

    single { get<AppDatabase>().readRecordDao }
    single { get<AppDatabase>().bookDao }
    single { get<AppDatabase>().bookChapterDao }
    single { get<AppDatabase>().bookGroupDao }

    // maxSize 有默认值；singleOf 会把 Int 当依赖注入导致 NoDefinitionFoundException
    single { BookInfoMemoryCache() }
    single { ReadHistoryMemoryCache() }

    singleOf(::ReadRecordRepository)
    single<HomeDashboardGateway> { HomeDashboardRepository(get(), get(), get()) }
    single<AppUiConfigurationGateway> {
        AppUiConfigurationRepository(
            initialSystemDarkTheme = appCtx.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES,
        )
    }
    single { BookRepository(get(), get(), get()) }
    singleOf(::BookGroupRepository)
    singleOf(::BookshelfRepository)
    singleOf(::DictRuleRepository)
    single { SearchContentRepository(titleModeProvider = { ReadBookConfig.titleMode }) }
    singleOf(::SettingsRepository)
    singleOf(::ReadSettingsRepository)
    singleOf(::ReadAloudSettingsRepository)
    singleOf(::ReadAloudEngineRepository)
    factory { ReadAloudPlayerCoordinator(get(), get(), get(), get()) }
    viewModelOf(::ReadAloudPlayerViewModel)
    singleOf(::HighlightRuleRepository)
    singleOf(::ReadStyleRepository)
    single<WelcomeSettingsGateway> { WelcomeSettingsRepository(get()) }
    viewModelOf(::WelcomeViewModel)
    singleOf(::ReadBookStyleConfigRepository)
    singleOf(::LocalPreferencesRepository)
    singleOf(::AppStartupMaintenanceUseCase)
    singleOf(::BackupRestoreUseCase)
    singleOf(::BatchCacheDownloadUseCase)
    singleOf(::CacheBookChaptersUseCase)
    singleOf(::FindBookshelfConflictUseCase)
    singleOf(::ResolveBookshelfConflictUseCase)
    singleOf(::ReplaceShelfBookUseCase)
    singleOf(::ClearBookCacheUseCase)
    singleOf(::ClearUnfavoritedWenkuUseCase)
    singleOf(::DeleteBooksUseCase)
    singleOf(::BookshelfSeriesUseCase)
    single { HomeDashboardUseCase(get(), Clock.systemDefaultZone()) }
    singleOf(::RemoveBookGroupAssignmentUseCase)
    singleOf(::UpdateBooksGroupUseCase)
    singleOf(::ResolveBookShelfStateUseCase)
    singleOf(::RefreshTocUseCase)
    singleOf(::AddToBookshelfUseCase)
    singleOf(::ExportBookshelfUseCase)
    factory { GetReadRecordOverviewUseCase() }
    singleOf(::ShrinkDatabaseUseCase)
    singleOf(::BookshelfManageScreenConfig)

    single<UploadRepository> { DirectLinkUploadRepository() }
    single<TranslationCacheGateway> { TranslationCacheRepositoryImpl() }
    single<AiProfileGateway> { AiProfileRepository(get()) }
    single<AiArtifactGateway> { AiArtifactRepository(get()) }
    single<AiChatGateway> { AiChatRepository(get()) }
    single<AiMemoryGateway> { AiMemoryRepository(get()) }
    single<AiTextGateway> { AiTextRepositoryImpl() }
    single<AiToolGateway> { AiToolRepository(get(), get(), get(), get(), get(), get(), get()) }
    // 私密内容：解锁凭据与书籍标记分开绑定，接口归属保持显式（上游 7b1e90e02a）
    single<PrivateAccessGateway> { PrivateAccessRepository(get(), get()) }
    single<PrivateContentGateway> { PrivateContentRepository(get()) }
    // 听书/有声书胶囊状态投影（上游 db8e715d8a）：UI 不读服务，只读此网关
    single<PlaybackCapsuleGateway> { PlaybackCapsuleGatewayAdapter(get()) }
    // 胶囊设置面（上游 ReadAloudSettingsGateway 的胶囊切面，本仓最小化）
    single<ReadAloudCapsuleSettingsGateway> { ReadAloudCapsuleSettingsRepository(get(), get()) }
    single<AppStartupGateway> { AppStartupRepository(get()) }
    single<BackupRestoreGateway> { BackupRestoreRepository() }
    single<BookCacheDownloadGateway> { CacheBookDownloadRepository(get()) }
    single<BookCacheCleanupGateway> { BookCacheCleanupRepository(get()) }
    single<WenkuCleanupGateway> { WenkuCleanupRepository(get()) }
    single<BookCacheMaintenanceGateway> { BookCacheMaintenanceRepository(get(), get(), get()) }
    single<LocalBookGateway> { LocalBookRepository(get()) }
    single<DatabaseMaintenanceGateway> { DatabaseMaintenanceRepository(get()) }
    single<BookDomainRepository> { BookDomainRepositoryImpl(get(), get()) }
    single {
        SearchRepositoryImpl(get())
    }
    single<SearchRepository> { get<SearchRepositoryImpl>() }
    singleOf(::GetChapterContentUseCase)
    singleOf(::GenerateChapterSummaryUseCase)
    single<DictionaryGateway> { DictionaryRepositoryImpl() }
    singleOf(::TranslateChapterUseCase)
    singleOf(::AiChatGenerationUseCase)
    singleOf(::AiChatRunManager)

    // Novelia
    singleOf(::NoveliaSessionStore)
    single<AuthTokenProvider> { get<NoveliaSessionStore>() }
    single<NoveliaSessionGateway> { get<NoveliaSessionStore>() }
    singleOf(::NoveliaTokenRefresher)
    single<NoveliaAuthRepository> { NoveliaAuthRepositoryImpl(get()) }
    single {
        NoveliaHttpClient(
            baseUrl = NoveliaApiConfig.BusinessBaseUrl,
            okHttpClient = noveliaOkHttpClient,
            tokenProvider = get<NoveliaSessionStore>(),
            unauthorizedHandler = get<NoveliaTokenRefresher>(),
        )
    }
    /**
     * 论坛/评论已外迁到独立域（2026-10-05 上游 PR #464）：
     * 独立 baseUrl + Origin/Referer，但复用同一会话与 401 刷新链（服务端 JWT 无 app 受众校验）。
     */
    single(named("noveliaForum")) {
        NoveliaHttpClient(
            baseUrl = NoveliaApiConfig.ForumBaseUrl,
            siteOrigin = NoveliaApiConfig.ForumOrigin,
            okHttpClient = noveliaOkHttpClient,
            tokenProvider = get<NoveliaSessionStore>(),
            unauthorizedHandler = get<NoveliaTokenRefresher>(),
        )
    }
    single<NoveliaDiscoverRepository> { NoveliaDiscoverRepositoryImpl(get()) }
    single<NoveliaShelfRepository> { NoveliaShelfRepositoryImpl(get()) }
    single<NoveliaSearchHistoryStore> { NoveliaSearchHistoryStoreImpl(get(), get()) }
    single<SearchConfigStore> { SearchConfigStoreImpl(get()) }
    single<SearchQueryPresetStore> { SearchQueryPresetStoreImpl(get()) }
    singleOf(::TagDictRepository)
    singleOf(::TagDictImportService)
    viewModelOf(::TagDictConfigViewModel)
    viewModelOf(::SearchPresetConfigViewModel)
    viewModelOf(::SearchPresetEditViewModel)
    single<NoveliaContentRepository> { NoveliaContentRepositoryImpl(get()) }
    // clock 有默认值；singleOf 会把 Function0 当依赖注入导致 NoDefinitionFoundException
    single {
        val cache = NoveliaFavoredFolderCache(androidContext())
        NoveliaFavoredFolderStore(
            loadCached = { cache.load() },
            saveCached = { cache.save(it) },
            loadSyncAt = { cache.loadSyncAt() },
            saveSyncAt = { cache.saveSyncAt(it) },
            loadOrder = { cache.loadOrder() },
            saveOrder = { kind, ids -> cache.saveOrder(kind, ids) },
        )
    }
    singleOf(::NoveliaShelfSync)
    single<NoveliaShelfGateway> { get<NoveliaShelfSync>() }
    single<NoveliaForumRepository> {
        NoveliaForumRepositoryImpl(forumClient = get(named("noveliaForum")))
    }
    singleOf(::NoveliaLinkMetadataResolver)
    viewModelOf(::NoveliaAuthViewModel)
    viewModel {
        val books = get<BookRepository>()
        NoveliaHomeViewModel(get(), books::getBook)
    }
    viewModel {
        NoveliaDiscoverViewModel(
            repository = get(),
            shelfGateway = get(),
            authTokenProvider = get(),
            folderStore = get(),
            bookRepository = get(),
            offlineFavoritesEnabled = { BookshelfConfig.allowOfflineNoveliaFavorites },
            bannerEnabled = { !PerformanceConfig.hideDiscoverBanner },
        )
    }
    viewModel { (providerId: String, typeId: String) ->
        NoveliaRankViewModel(
            providerId = providerId,
            typeId = typeId,
            repository = get(),
        )
    }
    viewModelOf(::NoveliaForumListViewModel)
    viewModelOf(::NoveliaForumDetailViewModel)
    viewModelOf(::NoveliaForumProfileViewModel)
    viewModelOf(::NoveliaForumSearchViewModel)
    viewModelOf(::NoveliaStrikesViewModel)
    viewModelOf(::NoveliaBlacklistViewModel)
    viewModelOf(::NoveliaForumEditorViewModel)
    viewModelOf(::WebNovelCommentViewModel)
    single<ForumDraftGateway> { ForumDraftStore(get()) }
    single<ForumBlacklistGateway> { ForumBlacklistStore(get()) }

    single<ImageLoader> {
        ImageLoader.Builder(get())
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
                add(SvgDecoder.Factory())
                add(CoverInterceptor())
                add(CoverFetcher.Factory(okHttpClient))
            }
            .crossfade(true)
            .build()
    }

    viewModelOf(::DictRuleViewModel)
    viewModelOf(::HighlightTagRuleViewModel)
    viewModelOf(::DictViewModel)
    viewModelOf(::RuleSubViewModel)
    viewModelOf(::ReadRecordViewModel)
    viewModelOf(::ReadRecordOverviewViewModel)
    viewModelOf(::MyViewModel)
    viewModelOf(::BookshelfViewModel)
    viewModelOf(::MainViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::AboutViewModel)
    viewModelOf(::ThirdPartyLicensesViewModel)
    viewModelOf(::GroupViewModel)
    viewModelOf(::ReplaceRuleViewModel)
    viewModelOf(::AllBookmarkViewModel)
    viewModelOf(::TxtTocRuleViewModel)
    viewModel { TxtTocRulePreviewViewModel(app = get()) }
    singleOf(::AiCastAssignUseCase)
    viewModelOf(::TtsCacheViewModel)
    viewModelOf(::VoiceEffectViewModel)
    viewModelOf(::CastHubViewModel)
    factory { AudioPlayCoordinator(application = get()) }
    viewModelOf(::AudioPlayViewModel)
    viewModelOf(::OtherConfigViewModel)
    viewModelOf(::PerformanceSettingsViewModel)
    viewModelOf(::PrivateConfigViewModel)
    // 阅读器入口的私密闸门：阅读记录 / 通知栏 / 深链等直开阅读器的路径都收在这里
    // （上游 db8e715d8a 接线；缺此注册会在开阅读器/详情页时 NoDefinitionFound 崩溃）
    viewModelOf(::PrivateReadGateViewModel)
    viewModelOf(::ReadConfigViewModel)
    viewModelOf(::CoverConfigViewModel)
    viewModelOf(::DownloadCacheConfigViewModel)
    viewModelOf(::SettingsSearchViewModel)
    viewModelOf(::ThemeConfigViewModel)
    viewModelOf(::BackupConfigViewModel)
    viewModelOf(::AiConfigViewModel)
    viewModel { params -> AiChatViewModel(get(), get(), get(), params.getOrNull<io.novelia.app.domain.model.AiReadingContext>()) }
    viewModel { (providerId: String?) ->
        AiProviderEditViewModel(
            initialProviderId = providerId,
            aiProfileGateway = get(),
            aiTextGateway = get()
        )
    }
    viewModel { (providerId: String?, modelProfileId: String?) ->
        AiModelEditViewModel(
            initialProviderId = providerId,
            initialModelProfileId = modelProfileId,
            aiProfileGateway = get(),
            aiTextGateway = get()
        )
    }
    viewModelOf(::TocViewModel)
    viewModelOf(::ReaderSessionViewModel)
    viewModelOf(::BookInfoViewModel)
    viewModel { BookInfoEditViewModel(application = get()) }
    viewModelOf(::SourceLoginViewModel)
    viewModel {
        ReadBookViewModel(
            application = get(),
            translateChapterUseCase = get(),
            readSettingsRepository = get(),
            readBookStyleConfigRepository = get(),
            readAloudSettingsRepository = get(),
            localPreferencesRepository = get(),
            highlightRuleRepository = get(),
            uploadRepository = get(),
            noveliaShelfGateway = get(),
            noveliaFavoredFolderStore = get(),
            authTokenProvider = get(),
        )
    }
    viewModelOf(::ChangeCoverViewModel)
    viewModelOf(::SearchViewModel)
    viewModelOf(::BookCacheManageViewModel)
    viewModelOf(::CacheMaintenanceViewModel)
    viewModel {
        BookshelfManageScreenViewModel(
            application = get(),
            bookRepository = get(),
            bookGroupRepository = get(),
            searchRepository = get(),
            bookshelfManageScreenConfig = get(),
            batchCacheDownloadUseCase = get(),
            cacheBookChaptersUseCase = get(),
            clearBookCacheUseCase = get(),
            deleteBooksUseCase = get(),
            updateBooksGroupUseCase = get(),
            noveliaFavoredFolderStore = get(),
            noveliaShelfGateway = get(),
            authTokenProvider = get(),
        )
    }

    viewModel { (route: ReplaceEditRoute) ->
        ReplaceEditViewModel(
            app = get(),
            replaceRuleDao = get(),
            route = route
        )
    }

    viewModel { (route: MainRouteSearchContent) ->
        SearchContentViewModel(
            bookUrl = route.bookUrl,
            initialSearchWord = route.searchWord,
            searchResultIndex = route.searchResultIndex,
            bookRepository = get(),
            searchContentRepository = get()
        )
    }
}
