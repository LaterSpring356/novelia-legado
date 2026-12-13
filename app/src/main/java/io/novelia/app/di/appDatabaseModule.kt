package io.novelia.app.di

import io.novelia.app.data.AppDatabase
import io.novelia.app.data.appDb
import io.novelia.app.data.dao.*
import io.novelia.app.data.tagdict.TagDictDao
import io.novelia.app.data.tagdict.TagDictDatabase
import org.koin.dsl.module

/**
 * 应用程序的数据库和 DAO 模块
 */
val appDatabaseModule = module {

    // 注册 AppDatabase 实例
    // 使用 lazy 属性 appDb，该属性在 AppDatabase.kt 中定义并已初始化
    single<AppDatabase> { appDb }

    // 注册所有的 DAO 接口，通过 AppDatabase 实例获取
    factory<BookDao> { get<AppDatabase>().bookDao }
    factory<AiProfileDao> { get<AppDatabase>().aiProfileDao }
    factory<AiArtifactDao> { get<AppDatabase>().aiArtifactDao }
    factory<AiChatDao> { get<AppDatabase>().aiChatDao }
    factory<AiMemoryDao> { get<AppDatabase>().aiMemoryDao }
    factory<BookGroupDao> { get<AppDatabase>().bookGroupDao }
    factory<BookSeriesDao> { get<AppDatabase>().bookSeriesDao }
    factory<BookChapterDao> { get<AppDatabase>().bookChapterDao }
    factory<ExactChapterPageCountDao> { get<AppDatabase>().exactChapterPageCountDao }
    factory<ReplaceRuleDao> { get<AppDatabase>().replaceRuleDao }
    factory<SearchBookDao> { get<AppDatabase>().searchBookDao }
    factory<SearchKeywordDao> { get<AppDatabase>().searchKeywordDao }
    factory<NoveliaSearchHistoryDao> { get<AppDatabase>().noveliaSearchHistoryDao }
    factory<SearchQueryPresetDao> { get<AppDatabase>().searchQueryPresetDao }
    factory<BookmarkDao> { get<AppDatabase>().bookmarkDao }
    factory<CookieDao> { get<AppDatabase>().cookieDao }
    factory<TxtTocRuleDao> { get<AppDatabase>().txtTocRuleDao }
    factory<ReadRecordDao> { get<AppDatabase>().readRecordDao }
    factory<HttpTTSDao> { get<AppDatabase>().httpTTSDao }
    factory<CacheDao> { get<AppDatabase>().cacheDao }
    factory<RuleSubDao> { get<AppDatabase>().ruleSubDao }
    factory<DictRuleDao> { get<AppDatabase>().dictRuleDao }
    factory<KeyboardAssistsDao> { get<AppDatabase>().keyboardAssistsDao }
    factory<HighlightRuleDao> { get<AppDatabase>().highlightRuleDao }
    factory<HighlightTagRuleDao> { get<AppDatabase>().highlightTagRuleDao }
    factory<TagGroupRuleDao> { get<AppDatabase>().tagGroupRuleDao }
    factory<VoiceEffectDao> { get<AppDatabase>().voiceEffectDao }
    factory<VoicePoolDao> { get<AppDatabase>().voicePoolDao }
    factory<RegexCastRuleDao> { get<AppDatabase>().regexCastRuleDao }
    factory<CastCharacterDao> { get<AppDatabase>().castCharacterDao }
    factory<BgmPoolDao> { get<AppDatabase>().bgmPoolDao }

    // Novelia tag dictionary (independent database)
    single { TagDictDatabase.db }
    factory<TagDictDao> { get<TagDictDatabase>().tagDictDao }
}

