package io.novelia.app.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import io.novelia.app.data.dao.BookChapterDao
import io.novelia.app.data.dao.BookDao
import io.novelia.app.data.dao.BookGroupDao
import io.novelia.app.data.dao.BookSeriesDao
import io.novelia.app.data.dao.BookmarkDao
import io.novelia.app.data.dao.AiArtifactDao
import io.novelia.app.data.dao.AiChatDao
import io.novelia.app.data.dao.AiMemoryDao
import io.novelia.app.data.dao.AiProfileDao
import io.novelia.app.data.dao.CacheDao
import io.novelia.app.data.dao.CookieDao
import io.novelia.app.data.dao.DictRuleDao
import io.novelia.app.data.dao.HighlightRuleDao
import io.novelia.app.data.dao.HighlightTagRuleDao
import io.novelia.app.data.dao.TagGroupRuleDao
import io.novelia.app.data.dao.HttpTTSDao
import io.novelia.app.data.dao.KeyboardAssistsDao
import io.novelia.app.data.dao.ReadRecordDao
import io.novelia.app.data.dao.ReplaceRuleDao
import io.novelia.app.data.dao.RuleSubDao
import io.novelia.app.data.dao.SearchBookDao
import io.novelia.app.data.dao.SearchContentHistoryDao
import io.novelia.app.data.dao.NoveliaSearchHistoryDao
import io.novelia.app.data.dao.SearchKeywordDao
import io.novelia.app.data.dao.SearchQueryPresetDao
import io.novelia.app.data.dao.TxtTocRuleDao
import io.novelia.app.data.dao.ExactChapterPageCountDao
import io.novelia.app.data.dao.BgmPoolDao
import io.novelia.app.data.dao.CastCharacterDao
import io.novelia.app.data.dao.RegexCastRuleDao
import io.novelia.app.data.dao.VoiceEffectDao
import io.novelia.app.data.dao.VoicePoolDao
import io.novelia.app.data.entities.BgmPoolEntity
import io.novelia.app.data.entities.BgmPoolMember
import io.novelia.app.data.entities.BgmSceneMark
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookCastMemory
import io.novelia.app.data.entities.CastCharacter
import io.novelia.app.data.entities.ChapterRoleAssignment
import io.novelia.app.data.entities.RegexCastGroup
import io.novelia.app.data.entities.RegexCastRule
import io.novelia.app.data.entities.VoiceEffectPreset
import io.novelia.app.data.entities.VoicePoolEntity
import io.novelia.app.data.entities.VoicePoolMember
import io.novelia.app.data.entities.ExactChapterPageCountEntity
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.entities.BookGroup
import io.novelia.app.data.entities.BookSeries
import io.novelia.app.data.entities.Bookmark
import io.novelia.app.data.entities.AiArtifact
import io.novelia.app.data.entities.AiChatConversation
import io.novelia.app.data.entities.AiChatMessage
import io.novelia.app.data.entities.AiMemory
import io.novelia.app.data.entities.AiModelProfile
import io.novelia.app.data.entities.AiProviderProfile
import io.novelia.app.data.entities.AiTaskPreset
import io.novelia.app.data.entities.Cache
import io.novelia.app.data.entities.Cookie
import io.novelia.app.data.entities.DictRule
import io.novelia.app.data.entities.HighlightRule
import io.novelia.app.data.entities.HighlightTagRule
import io.novelia.app.data.entities.TagGroupRule
import io.novelia.app.data.entities.HttpTTS
import io.novelia.app.data.entities.KeyboardAssist
import io.novelia.app.data.entities.ReplaceRule
import io.novelia.app.data.entities.RuleSub
import io.novelia.app.data.entities.SearchBook
import io.novelia.app.data.entities.SearchContentHistory
import io.novelia.app.data.entities.NoveliaSearchHistory
import io.novelia.app.data.entities.SearchKeyword
import io.novelia.app.data.entities.SearchQueryPresetEntity
import io.novelia.app.data.entities.TxtTocRule
import io.novelia.app.data.entities.readRecord.ReadRecord
import io.novelia.app.data.entities.readRecord.ReadRecordDetail
import io.novelia.app.data.entities.readRecord.ReadRecordSession
import io.novelia.app.help.DefaultData
import org.intellij.lang.annotations.Language
import splitties.init.appCtx
import java.util.Locale

val appDb by lazy {
    Room.databaseBuilder(appCtx, AppDatabase::class.java, AppDatabase.DATABASE_NAME)
        .fallbackToDestructiveMigrationFrom(false, 1, 2, 3, 4, 5, 6, 7, 8, 9)
        .addMigrations(*DatabaseMigrations.migrations)
        .allowMainThreadQueries()
        .addCallback(AppDatabase.dbCallback)
        .build()
}

@Database(
    version = 111,
    exportSchema = true,
    entities = [Book::class, BookGroup::class, BookSeries::class, BookChapter::class,
        ReplaceRule::class, SearchBook::class, SearchKeyword::class, Cookie::class,
        Bookmark::class,
        ReadRecordDetail::class, ReadRecordSession::class,
        TxtTocRule::class, ReadRecord::class, HttpTTS::class, Cache::class,
        RuleSub::class, DictRule::class, KeyboardAssist::class,
        SearchContentHistory::class,
        HighlightRule::class, AiProviderProfile::class, AiModelProfile::class,
        AiTaskPreset::class, AiArtifact::class, AiChatConversation::class,
        AiChatMessage::class, AiMemory::class, HighlightTagRule::class, TagGroupRule::class,
        NoveliaSearchHistory::class, SearchQueryPresetEntity::class,
        ExactChapterPageCountEntity::class, VoiceEffectPreset::class,
        VoicePoolEntity::class, VoicePoolMember::class,
        RegexCastGroup::class, RegexCastRule::class,
        CastCharacter::class, BookCastMemory::class, ChapterRoleAssignment::class,
        BgmPoolEntity::class, BgmPoolMember::class, BgmSceneMark::class],
    autoMigrations = [
        AutoMigration(from = 43, to = 44),
        AutoMigration(from = 44, to = 45),
        AutoMigration(from = 45, to = 46),
        AutoMigration(from = 46, to = 47),
        AutoMigration(from = 47, to = 48),
        AutoMigration(from = 48, to = 49),
        AutoMigration(from = 49, to = 50),
        AutoMigration(from = 50, to = 51),
        AutoMigration(from = 51, to = 52),
        AutoMigration(from = 52, to = 53),
        AutoMigration(from = 53, to = 54),
        AutoMigration(from = 54, to = 55, spec = DatabaseMigrations.Migration_54_55::class),
        AutoMigration(from = 55, to = 56),
        AutoMigration(from = 56, to = 57),
        AutoMigration(from = 57, to = 58),
        AutoMigration(from = 58, to = 59),
        AutoMigration(from = 59, to = 60),
        AutoMigration(from = 60, to = 61),
        AutoMigration(from = 61, to = 62),
        AutoMigration(from = 62, to = 63),
        AutoMigration(from = 63, to = 64),
        AutoMigration(from = 64, to = 65, spec = DatabaseMigrations.Migration_64_65::class),
        AutoMigration(from = 65, to = 66),
        AutoMigration(from = 66, to = 67),
        AutoMigration(from = 67, to = 68),
        AutoMigration(from = 68, to = 69),
        AutoMigration(from = 69, to = 70),
        AutoMigration(from = 70, to = 71),
        AutoMigration(from = 71, to = 72),
        AutoMigration(from = 72, to = 73),
        AutoMigration(from = 73, to = 74),
        AutoMigration(from = 74, to = 75),
        AutoMigration(from = 75, to = 76),
        AutoMigration(from = 76, to = 77),
        AutoMigration(from = 77, to = 78),
        AutoMigration(from = 78, to = 79),
        AutoMigration(from = 79, to = 80),
        AutoMigration(from = 80, to = 81),
        AutoMigration(from = 81, to = 82),
        AutoMigration(from = 82, to = 83),
        AutoMigration(from = 83, to = 84),
        AutoMigration(from = 84, to = 85),
        AutoMigration(from = 85, to = 86),
        AutoMigration(from = 86, to = 87),
        AutoMigration(from = 87, to = 88),
        AutoMigration(from = 88, to = 89),
        AutoMigration(from = 89, to = 90),
        AutoMigration(from = 90, to = 91),
        AutoMigration(from = 91, to = 92),
        AutoMigration(from = 92, to = 93),
        AutoMigration(from = 93, to = 94),
        AutoMigration(from = 94, to = 95),
        AutoMigration(from = 95, to = 96),
        AutoMigration(from = 96, to = 97),
        AutoMigration(from = 98, to = 99),
        // readRecordSession 新增 bookUrl 归属列（上游 be4c339caf）：同名作者作品共存时
        // 按书籍副本分别计时；空串表示未归属的历史会话，只按作品维度参与统计。
        AutoMigration(from = 100, to = 101),
        // books 新增 isPrivate 列（上游 7b1e90e02a）：单本私密标记，与所属私密分组共同决定书籍是否私密
        AutoMigration(from = 101, to = 102),
        // 全书页码：每章精确页数缓存（上游 pageestimate），按 bookId+chapterId+layoutSignature 去重
        AutoMigration(from = 103, to = 104),
        // highlightRules 新增三列夜间颜色；null = 跟随同名白天颜色。
        AutoMigration(from = 104, to = 105),
        // books 新增手动系列关联，新增 book_series 表。
        AutoMigration(from = 107, to = 108),
        // 新增听书变声器预设表 voice_effect_presets（Cast M1）。
        AutoMigration(from = 109, to = 110),
        // 新增音色池、正则分角色、多角色档案与记忆、BGM 场景池表（Cast M2-M4）。
        AutoMigration(from = 110, to = 111)
    ]
)

abstract class AppDatabase : RoomDatabase() {

    abstract val bookDao: BookDao
    abstract val bookGroupDao: BookGroupDao
    abstract val bookSeriesDao: BookSeriesDao
    abstract val bookChapterDao: BookChapterDao
    abstract val replaceRuleDao: ReplaceRuleDao
    abstract val searchBookDao: SearchBookDao
    abstract val searchKeywordDao: SearchKeywordDao
    abstract val noveliaSearchHistoryDao: NoveliaSearchHistoryDao
    abstract val searchQueryPresetDao: SearchQueryPresetDao
    abstract val bookmarkDao: BookmarkDao
    abstract val cookieDao: CookieDao
    abstract val txtTocRuleDao: TxtTocRuleDao
    abstract val readRecordDao: ReadRecordDao
    abstract val httpTTSDao: HttpTTSDao
    abstract val cacheDao: CacheDao
    abstract val ruleSubDao: RuleSubDao
    abstract val dictRuleDao: DictRuleDao
    abstract val keyboardAssistsDao: KeyboardAssistsDao
    abstract val searchContentHistoryDao: SearchContentHistoryDao
    abstract val highlightRuleDao: HighlightRuleDao
    abstract val highlightTagRuleDao: HighlightTagRuleDao
    abstract val tagGroupRuleDao: TagGroupRuleDao
    abstract val aiProfileDao: AiProfileDao
    abstract val aiArtifactDao: AiArtifactDao
    abstract val aiChatDao: AiChatDao
    abstract val aiMemoryDao: AiMemoryDao
    abstract val exactChapterPageCountDao: ExactChapterPageCountDao
    abstract val voiceEffectDao: VoiceEffectDao
    abstract val voicePoolDao: VoicePoolDao
    abstract val regexCastRuleDao: RegexCastRuleDao
    abstract val castCharacterDao: CastCharacterDao
    abstract val bgmPoolDao: BgmPoolDao

    companion object {

        const val DATABASE_NAME = "legado.db"

        const val BOOK_TABLE_NAME = "books"

        val dbCallback = object : Callback() {

            override fun onCreate(db: SupportSQLiteDatabase) {
                db.setLocale(Locale.CHINESE)
            }

            override fun onOpen(db: SupportSQLiteDatabase) {
                @Language("sql")
                val insertBookGroupAllSql = """
                    insert into book_groups(groupId, groupName, 'order', show) 
                    select ${BookGroup.IdAll}, '全部', -10, 1
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdAll})
                """.trimIndent()
                db.execSQL(insertBookGroupAllSql)
                @Language("sql")
                val insertBookGroupLocalSql = """
                    insert into book_groups(groupId, groupName, 'order', enableRefresh, show) 
                    select ${BookGroup.IdLocal}, '本地', -9, 0, 1
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdLocal})
                """.trimIndent()
                db.execSQL(insertBookGroupLocalSql)
                @Language("sql")
                val insertNoveliaWeb = """
                    insert into book_groups(groupId, groupName, 'order', show) 
                    select ${BookGroup.IdNoveliaWeb}, 'Web', -40, 1
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdNoveliaWeb})
                """.trimIndent()
                db.execSQL(insertNoveliaWeb)
                @Language("sql")
                val insertNoveliaWenku = """
                    insert into book_groups(groupId, groupName, 'order', show) 
                    select ${BookGroup.IdNoveliaWenku}, '文库', -39, 1
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdNoveliaWenku})
                """.trimIndent()
                db.execSQL(insertNoveliaWenku)
                @Language("sql")
                val insertBookGroupTextSql = """
                    insert into book_groups(groupId, groupName, 'order', show) 
                    select ${BookGroup.IdText}, '小说', -26, 0
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdText})
                """.trimIndent()
                db.execSQL(insertBookGroupTextSql)
                @Language("sql")
                val insertBookGroupMangaSql = """
                    insert into book_groups(groupId, groupName, 'order', show) 
                    select ${BookGroup.IdManga}, '漫画', -25, 1
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdManga})
                """.trimIndent()
                db.execSQL(insertBookGroupMangaSql)
                @Language("sql")
                val insertBookGroupMusicSql = """
                    insert into book_groups(groupId, groupName, 'order', show) 
                    select ${BookGroup.IdAudio}, '音频', -8, 1
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdAudio})
                """.trimIndent()
                db.execSQL(insertBookGroupMusicSql)
                Language("sql")
                val insertGroupReading = """
                    insert into book_groups(groupId, groupName, 'order', show) 
                    select ${BookGroup.IdReading}, '在读', -30, 1
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdReading})
                """.trimIndent()
                db.execSQL(insertGroupReading)
                @Language("sql")
                val insertGroupUnread = """
                    insert into book_groups(groupId, groupName, 'order', show) 
                    select ${BookGroup.IdUnread}, '未读', -29, 1
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdUnread})
                """.trimIndent()
                db.execSQL(insertGroupUnread)
                @Language("sql")
                val insertGroupReadFinished = """
                    insert into book_groups(groupId, groupName, 'order', show) 
                    select ${BookGroup.IdReadFinished}, '已读', -28, 1
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdReadFinished})
                """.trimIndent()
                db.execSQL(insertGroupReadFinished)
                @Language("sql")
                val insertGroupReadFinishedUpdate = """
                    insert into book_groups(groupId, groupName, 'order', show) 
                    select ${BookGroup.IdReadFinishedUpdate}, '连载已读', -27, 1
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdReadFinishedUpdate})
                """.trimIndent()
                db.execSQL(insertGroupReadFinishedUpdate)
                @Language("sql")
                val insertGroupReadFinishedComplete = """
                    insert into book_groups(groupId, groupName, 'order', show) 
                    select ${BookGroup.IdReadFinishedComplete}, '完本已读', -26, 1
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdReadFinishedComplete})
                """.trimIndent()
                db.execSQL(insertGroupReadFinishedComplete)
                @Language("sql")
                val insertBookGroupNetNoneGroupSql = """
                    insert into book_groups(groupId, groupName, 'order', show) 
                    select ${BookGroup.IdNetNone}, '网络未分组', -7, 1
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdNetNone})
                """.trimIndent()
                db.execSQL(insertBookGroupNetNoneGroupSql)
                @Language("sql")
                val insertBookGroupLocalNoneGroupSql = """
                    insert into book_groups(groupId, groupName, 'order', show) 
                    select ${BookGroup.IdLocalNone}, '本地未分组', -6, 0
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdLocalNone})
                """.trimIndent()
                db.execSQL(insertBookGroupLocalNoneGroupSql)
                @Language("sql")
                val insertBookGroupErrorSql = """
                    insert into book_groups(groupId, groupName, 'order', show) 
                    select ${BookGroup.IdError}, '更新失败', -1, 1
                    where not exists (select * from book_groups where groupId = ${BookGroup.IdError})
                """.trimIndent()
                db.execSQL(insertBookGroupErrorSql)
                // Novelia bookshelf tabs: keep Web / 文库 / 本地; hide legacy system tabs.
                db.execSQL(
                    "update book_groups set show = 1 where groupId in (${BookGroup.IdNoveliaWeb}, ${BookGroup.IdNoveliaWenku}, ${BookGroup.IdLocal})"
                )
                db.execSQL(
                    """
                    update book_groups set show = 0 where groupId in (
                        ${BookGroup.IdAll}, ${BookGroup.IdText}, ${BookGroup.IdManga}, ${BookGroup.IdAudio},
                        ${BookGroup.IdReading}, ${BookGroup.IdUnread}, ${BookGroup.IdReadFinished},
                        ${BookGroup.IdReadFinishedUpdate}, ${BookGroup.IdReadFinishedComplete},
                        ${BookGroup.IdNetNone}, ${BookGroup.IdLocalNone}, ${BookGroup.IdError}
                    )
                    """.trimIndent()
                )
                @Language("sql")
                val upHttpTtsLoginUiSql =
                    "update httpTTS set loginUi = null where loginUi = 'null'"
                db.execSQL(upHttpTtsLoginUiSql)
                @Language("sql")
                val upHttpTtsConcurrentRateSql =
                    "update httpTTS set concurrentRate = '0' where concurrentRate is null"
                db.execSQL(upHttpTtsConcurrentRateSql)
                db.query("select * from keyboardAssists order by serialNo").use {
                    if (it.count == 0) {
                        DefaultData.keyboardAssists.forEach { keyboardAssist ->
                            val contentValues = ContentValues().apply {
                                put("type", keyboardAssist.type)
                                put("key", keyboardAssist.key)
                                put("value", keyboardAssist.value)
                                put("serialNo", keyboardAssist.serialNo)
                            }
                            db.insert(
                                "keyboardAssists",
                                SQLiteDatabase.CONFLICT_REPLACE,
                                contentValues
                            )
                        }
                    }
                }
            }
        }

    }

}

