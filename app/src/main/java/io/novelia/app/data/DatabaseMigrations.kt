package io.novelia.app.data

import android.database.Cursor
import androidx.room.DeleteColumn
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.novelia.app.constant.AppConst
import io.novelia.app.constant.BookType
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.domain.novelia.NoveliaContentKind
import org.json.JSONObject

object DatabaseMigrations {

    val migrations: Array<Migration> by lazy {
        arrayOf(
            migration_10_11, migration_11_12, migration_12_13, migration_13_14,
            migration_14_15, migration_15_17, migration_17_18, migration_18_19,
            migration_19_20, migration_20_21, migration_21_22, migration_22_23,
            migration_23_24, migration_24_25, migration_25_26, migration_26_27,
            migration_27_28, migration_28_29, migration_29_30, migration_30_31,
            migration_31_32, migration_32_33, migration_33_34, migration_34_35,
            migration_35_36, migration_36_37, migration_37_38, migration_38_39,
            migration_39_40, migration_40_41, migration_41_42, migration_42_43,
            migration_82_83, migration_97_98, migration_99_100, migration_102_103,
            migration_105_106, migration_106_107, migration_108_109,
        )
    }

    /**
     * Reading history is now keyed by Novelia stable id instead of mutable display fields.
     * Old rows without a resolvable Novelia identity remain under a `legacy:` key so no
     * reading time is silently discarded.
     */
    private val migration_108_109 = object : Migration(108, 109) {
        override fun migrate(db: SupportSQLiteDatabase) {
            val resolver = ReadRecordKeyResolver(loadReadRecordBookIdentities(db))

            db.execSQL("ALTER TABLE readRecord RENAME TO readRecord_old")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `readRecord` (
                    `recordKey` TEXT NOT NULL,
                    `bookName` TEXT NOT NULL,
                    `bookAuthor` TEXT NOT NULL DEFAULT '',
                    `readTime` INTEGER NOT NULL DEFAULT 0,
                    `lastRead` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`recordKey`)
                )
                """
            )
            val records = linkedMapOf<String, ReadRecordAggregate>()
            db.query("SELECT bookName, bookAuthor, readTime, lastRead FROM readRecord_old").use { cursor ->
                while (cursor.moveToNext()) {
                    val bookName = cursor.stringOrEmpty(0)
                    val bookAuthor = cursor.stringOrEmpty(1)
                    val recordKey = resolver.resolve(null, bookName, bookAuthor)
                    val current = records[recordKey]
                    if (current == null) {
                        records[recordKey] = ReadRecordAggregate(
                            bookName = bookName,
                            bookAuthor = bookAuthor,
                            readTime = cursor.getLong(2),
                            lastRead = cursor.getLong(3),
                        )
                    } else {
                        current.readTime += cursor.getLong(2)
                        if (cursor.getLong(3) >= current.lastRead) {
                            current.bookName = bookName
                            current.bookAuthor = bookAuthor
                            current.lastRead = cursor.getLong(3)
                        }
                    }
                }
            }
            records.forEach { (recordKey, row) ->
                db.execSQL(
                    "INSERT INTO readRecord(recordKey, bookName, bookAuthor, readTime, lastRead) VALUES (?, ?, ?, ?, ?)",
                    arrayOf<Any?>(recordKey, row.bookName, row.bookAuthor, row.readTime, row.lastRead),
                )
            }
            db.execSQL("DROP TABLE readRecord_old")

            db.execSQL("ALTER TABLE readRecordDetail RENAME TO readRecordDetail_old")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `readRecordDetail` (
                    `recordKey` TEXT NOT NULL,
                    `bookName` TEXT NOT NULL,
                    `bookAuthor` TEXT NOT NULL DEFAULT '',
                    `date` TEXT NOT NULL,
                    `readTime` INTEGER NOT NULL DEFAULT 0,
                    `readWords` INTEGER NOT NULL DEFAULT 0,
                    `firstReadTime` INTEGER NOT NULL DEFAULT 0,
                    `lastReadTime` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`recordKey`, `date`)
                )
                """
            )
            val details = linkedMapOf<ReadRecordDetailKey, ReadRecordDetailAggregate>()
            db.query(
                "SELECT bookName, bookAuthor, date, readTime, readWords, firstReadTime, lastReadTime FROM readRecordDetail_old"
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val bookName = cursor.stringOrEmpty(0)
                    val bookAuthor = cursor.stringOrEmpty(1)
                    val date = cursor.stringOrEmpty(2)
                    val recordKey = resolver.resolve(null, bookName, bookAuthor)
                    val key = ReadRecordDetailKey(recordKey, date)
                    val current = details[key]
                    if (current == null) {
                        details[key] = ReadRecordDetailAggregate(
                            bookName = bookName,
                            bookAuthor = bookAuthor,
                            readTime = cursor.getLong(3),
                            readWords = cursor.getLong(4),
                            firstReadTime = cursor.getLong(5),
                            lastReadTime = cursor.getLong(6),
                        )
                    } else {
                        current.readTime += cursor.getLong(3)
                        current.readWords += cursor.getLong(4)
                        current.firstReadTime = minPositive(current.firstReadTime, cursor.getLong(5))
                        current.lastReadTime = maxOf(current.lastReadTime, cursor.getLong(6))
                        if (cursor.getLong(6) >= current.lastReadTime) {
                            current.bookName = bookName
                            current.bookAuthor = bookAuthor
                        }
                    }
                }
            }
            details.forEach { (key, row) ->
                db.execSQL(
                    "INSERT INTO readRecordDetail(recordKey, bookName, bookAuthor, date, readTime, readWords, firstReadTime, lastReadTime) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    arrayOf<Any?>(
                        key.recordKey,
                        row.bookName,
                        row.bookAuthor,
                        key.date,
                        row.readTime,
                        row.readWords,
                        row.firstReadTime,
                        row.lastReadTime,
                    ),
                )
            }
            db.execSQL("DROP TABLE readRecordDetail_old")

            db.execSQL("ALTER TABLE readRecordSession RENAME TO readRecordSession_old")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `readRecordSession` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `recordKey` TEXT NOT NULL,
                    `bookName` TEXT NOT NULL,
                    `bookAuthor` TEXT NOT NULL DEFAULT '',
                    `bookUrl` TEXT NOT NULL DEFAULT '',
                    `startTime` INTEGER NOT NULL,
                    `endTime` INTEGER NOT NULL,
                    `words` INTEGER NOT NULL
                )
                """
            )
            db.query(
                "SELECT id, bookName, bookAuthor, bookUrl, startTime, endTime, words FROM readRecordSession_old"
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val bookName = cursor.stringOrEmpty(1)
                    val bookAuthor = cursor.stringOrEmpty(2)
                    val bookUrl = cursor.stringOrEmpty(3)
                    val recordKey = resolver.resolve(bookUrl, bookName, bookAuthor)
                    db.execSQL(
                        "INSERT INTO readRecordSession(id, recordKey, bookName, bookAuthor, bookUrl, startTime, endTime, words) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                        arrayOf<Any?>(
                            cursor.getLong(0),
                            recordKey,
                            bookName,
                            bookAuthor,
                            bookUrl,
                            cursor.getLong(4),
                            cursor.getLong(5),
                            cursor.getLong(6),
                        ),
                    )
                }
            }
            db.execSQL("DROP TABLE readRecordSession_old")
        }
    }

    private data class ReadRecordBookIdentity(
        val bookUrl: String,
        val origin: String,
        val name: String,
        val author: String,
        val parentBookUrl: String?,
        val durChapterTime: Long,
    )

    private data class KeyedReadRecordBook(
        val key: String,
        val origin: String,
        val name: String,
        val author: String,
        val bookUrl: String,
        val durChapterTime: Long,
    )

    private class ReadRecordKeyResolver(
        books: List<ReadRecordBookIdentity>,
    ) {
        private val keysByUrl = mutableMapOf<String, String>()

        init {
            books.forEach { book ->
                NoveliaBookMirror.readRecordKey(book.origin, book.bookUrl)?.let { key ->
                    keysByUrl[book.bookUrl] = key
                }
            }
            books.forEach { book ->
                val parentUrl = book.parentBookUrl ?: return@forEach
                keysByUrl[parentUrl]?.let { key -> keysByUrl[book.bookUrl] = key }
            }
        }

        private val keyedBooks = books.mapNotNull { book ->
            keysByUrl[book.bookUrl]?.let { key ->
                KeyedReadRecordBook(
                    key = key,
                    origin = book.origin,
                    name = book.name,
                    author = book.author,
                    bookUrl = book.bookUrl,
                    durChapterTime = book.durChapterTime,
                )
            }
        }

        fun resolve(bookUrl: String?, bookName: String, bookAuthor: String): String {
            val normalizedUrl = bookUrl.orEmpty().trim()
            if (normalizedUrl.isNotEmpty()) {
                keysByUrl[normalizedUrl]?.let { return it }
                NoveliaBookMirror.parseWebBookUrl(normalizedUrl)?.let { (providerId, novelId) ->
                    return NoveliaBookMirror.stableId(NoveliaContentKind.Web, providerId, novelId)
                }
                NoveliaBookMirror.parseWenkuBookUrl(normalizedUrl)?.let { novelId ->
                    return NoveliaBookMirror.stableId(NoveliaContentKind.Wenku, novelId)
                }
            }

            val name = bookName.trim()
            val author = bookAuthor.trim()
            val named = keyedBooks.filter { it.name.trim() == name }
            val candidates = named.filter { it.author.trim() == author }.ifEmpty { named }
            candidates.minWithOrNull(
                compareBy<KeyedReadRecordBook> { originRank(it.origin) }
                    .thenByDescending { it.durChapterTime }
                    .thenBy { it.bookUrl }
            )?.let { return it.key }

            return NoveliaBookMirror.legacyReadRecordKey(bookName, bookAuthor)
        }
    }

    private data class ReadRecordAggregate(
        var bookName: String,
        var bookAuthor: String,
        var readTime: Long,
        var lastRead: Long,
    )

    private data class ReadRecordDetailKey(
        val recordKey: String,
        val date: String,
    )

    private data class ReadRecordDetailAggregate(
        var bookName: String,
        var bookAuthor: String,
        var readTime: Long,
        var readWords: Long,
        var firstReadTime: Long,
        var lastReadTime: Long,
    )

    private fun loadReadRecordBookIdentities(db: SupportSQLiteDatabase): List<ReadRecordBookIdentity> {
        val result = mutableListOf<ReadRecordBookIdentity>()
        db.query("SELECT bookUrl, origin, name, author, variable, durChapterTime FROM books").use { cursor ->
            while (cursor.moveToNext()) {
                result += ReadRecordBookIdentity(
                    bookUrl = cursor.stringOrEmpty(0),
                    origin = cursor.stringOrEmpty(1),
                    name = cursor.stringOrEmpty(2),
                    author = cursor.stringOrEmpty(3),
                    parentBookUrl = runCatching {
                        JSONObject(cursor.stringOrEmpty(4))
                            .optString(NoveliaBookMirror.VAR_PARENT_BOOK_URL)
                            .takeIf { it.isNotBlank() }
                    }.getOrNull(),
                    durChapterTime = cursor.getLong(5),
                )
            }
        }
        return result
    }

    private fun Cursor.stringOrEmpty(index: Int): String = if (isNull(index)) "" else getString(index)

    private fun originRank(origin: String): Int = when (origin) {
        NoveliaBookMirror.ORIGIN_WEB, NoveliaBookMirror.ORIGIN_WENKU -> 0
        NoveliaBookMirror.ORIGIN_WENKU_VOLUME -> 2
        else -> 1
    }

    private fun minPositive(first: Long, second: Long): Long = when {
        first <= 0L -> second
        second <= 0L -> first
        else -> minOf(first, second)
    }

    /** 按书关闭阅读记录；已有书默认继续记录。 */
    private val migration_106_107 = object : Migration(106, 107) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE books ADD COLUMN disableReadRecord INTEGER NOT NULL DEFAULT 0")
        }
    }

    /** 阅读高亮描边；已有规则默认不描边。 */
    private val migration_105_106 = object : Migration(105, 106) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE highlightRules ADD COLUMN borderColor INTEGER")
            db.execSQL("ALTER TABLE highlightRules ADD COLUMN borderWidth REAL NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE highlightRules ADD COLUMN borderRadius REAL NOT NULL DEFAULT 4")
        }
    }

    /** WebDAV 书籍功能移除：丢弃 servers 表 */
    private val migration_97_98 = object : Migration(97, 98) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("DROP TABLE IF EXISTS servers")
        }
    }

    /** RSS 生态移除（L2）：丢弃订阅源相关表 */
    private val migration_99_100 = object : Migration(99, 100) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("DROP TABLE IF EXISTS rssSources")
            database.execSQL("DROP TABLE IF EXISTS rssArticles")
            database.execSQL("DROP TABLE IF EXISTS rssStars")
            database.execSQL("DROP TABLE IF EXISTS rssReadRecords")
        }
    }

    /** Retire rule sources after preserving search rows independently of their old parent. */
    private val migration_102_103 = object : Migration(102, 103) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `searchBooks_new` (`bookUrl` TEXT NOT NULL, `origin` TEXT NOT NULL, `originName` TEXT NOT NULL, `type` INTEGER NOT NULL, `name` TEXT NOT NULL, `author` TEXT NOT NULL, `kind` TEXT, `coverUrl` TEXT, `intro` TEXT, `wordCount` TEXT, `latestChapterTitle` TEXT, `tocUrl` TEXT NOT NULL, `time` INTEGER NOT NULL, `variable` TEXT, `originOrder` INTEGER NOT NULL, `chapterWordCountText` TEXT, `chapterWordCount` INTEGER NOT NULL DEFAULT -1, `respondTime` INTEGER NOT NULL DEFAULT -1, PRIMARY KEY(`bookUrl`))
                """.trimIndent()
            )
            database.execSQL(
                """INSERT INTO searchBooks_new (`bookUrl`, `origin`, `originName`, `type`, `name`, `author`, `kind`, `coverUrl`, `intro`, `wordCount`, `latestChapterTitle`, `tocUrl`, `time`, `variable`, `originOrder`, `chapterWordCountText`, `chapterWordCount`, `respondTime`)
                   SELECT `bookUrl`, `origin`, `originName`, `type`, `name`, `author`, `kind`, `coverUrl`, `intro`, `wordCount`, `latestChapterTitle`, `tocUrl`, `time`, `variable`, `originOrder`, `chapterWordCountText`, `chapterWordCount`, `respondTime` FROM searchBooks"""
            )
            database.execSQL("DROP TABLE searchBooks")
            database.execSQL("ALTER TABLE searchBooks_new RENAME TO searchBooks")
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_searchBooks_bookUrl` ON `searchBooks` (`bookUrl`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_searchBooks_origin` ON `searchBooks` (`origin`)")
            database.execSQL("DROP VIEW IF EXISTS book_sources_part")
            database.execSQL("DROP TABLE IF EXISTS book_sources")
            database.execSQL("DROP TABLE IF EXISTS homepage_modules")
            database.execSQL("DROP TABLE IF EXISTS homepage_custom_sets")
        }
    }

    private val migration_10_11 = object : Migration(10, 11) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("DROP TABLE txtTocRules")
            database.execSQL(
                """CREATE TABLE txtTocRules(id INTEGER NOT NULL, 
                    name TEXT NOT NULL, rule TEXT NOT NULL, serialNumber INTEGER NOT NULL, 
                    enable INTEGER NOT NULL, PRIMARY KEY (id))"""
            )
        }
    }

    private val migration_11_12 = object : Migration(11, 12) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE rssSources ADD style TEXT ")
        }
    }

    private val migration_12_13 = object : Migration(12, 13) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE rssSources ADD articleStyle INTEGER NOT NULL DEFAULT 0 ")
        }
    }

    private val migration_13_14 = object : Migration(13, 14) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """CREATE TABLE IF NOT EXISTS `books_new` (`bookUrl` TEXT NOT NULL, `tocUrl` TEXT NOT NULL, `origin` TEXT NOT NULL,
                    `originName` TEXT NOT NULL, `name` TEXT NOT NULL, `author` TEXT NOT NULL, `kind` TEXT, `customTag` TEXT, `coverUrl` TEXT, 
                    `customCoverUrl` TEXT, `intro` TEXT, `customIntro` TEXT, `charset` TEXT, `type` INTEGER NOT NULL, `group` INTEGER NOT NULL, 
                    `latestChapterTitle` TEXT, `latestChapterTime` INTEGER NOT NULL, `lastCheckTime` INTEGER NOT NULL, `lastCheckCount` INTEGER NOT NULL, 
                    `totalChapterNum` INTEGER NOT NULL, `durChapterTitle` TEXT, `durChapterIndex` INTEGER NOT NULL, `durChapterPos` INTEGER NOT NULL, 
                    `durChapterTime` INTEGER NOT NULL, `wordCount` TEXT, `canUpdate` INTEGER NOT NULL, `order` INTEGER NOT NULL, 
                    `originOrder` INTEGER NOT NULL, `useReplaceRule` INTEGER NOT NULL, `variable` TEXT, PRIMARY KEY(`bookUrl`))"""
            )
            database.execSQL("INSERT INTO books_new select * from books ")
            database.execSQL("DROP TABLE books")
            database.execSQL("ALTER TABLE books_new RENAME TO books")
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_books_name_author` ON `books` (`name`, `author`) ")
        }
    }

    private val migration_14_15 = object : Migration(14, 15) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE bookmarks ADD bookAuthor TEXT NOT NULL DEFAULT ''")
        }
    }

    private val migration_15_17 = object : Migration(15, 17) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `readRecord` (`bookName` TEXT NOT NULL, `readTime` INTEGER NOT NULL, PRIMARY KEY(`bookName`))")
        }
    }

    private val migration_17_18 = object : Migration(17, 18) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `httpTTS` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, `url` TEXT NOT NULL, PRIMARY KEY(`id`))")
        }
    }

    private val migration_18_19 = object : Migration(18, 19) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """CREATE TABLE IF NOT EXISTS `readRecordNew` (`androidId` TEXT NOT NULL, `bookName` TEXT NOT NULL, `readTime` INTEGER NOT NULL, 
                    PRIMARY KEY(`androidId`, `bookName`))"""
            )
            database.execSQL("INSERT INTO readRecordNew(androidId, bookName, readTime) select '${AppConst.androidId}' as androidId, bookName, readTime from readRecord")
            database.execSQL("DROP TABLE readRecord")
            database.execSQL("ALTER TABLE readRecordNew RENAME TO readRecord")
        }
    }
    private val migration_19_20 = object : Migration(19, 20) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE book_sources ADD bookSourceComment TEXT")
        }
    }

    private val migration_20_21 = object : Migration(20, 21) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE book_groups ADD show INTEGER NOT NULL DEFAULT 1")
        }
    }

    private val migration_21_22 = object : Migration(21, 22) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """CREATE TABLE IF NOT EXISTS `books_new` (`bookUrl` TEXT NOT NULL, `tocUrl` TEXT NOT NULL, `origin` TEXT NOT NULL, 
                    `originName` TEXT NOT NULL, `name` TEXT NOT NULL, `author` TEXT NOT NULL, `kind` TEXT, `customTag` TEXT, 
                    `coverUrl` TEXT, `customCoverUrl` TEXT, `intro` TEXT, `customIntro` TEXT, `charset` TEXT, `type` INTEGER NOT NULL, 
                    `group` INTEGER NOT NULL, `latestChapterTitle` TEXT, `latestChapterTime` INTEGER NOT NULL, `lastCheckTime` INTEGER NOT NULL, 
                    `lastCheckCount` INTEGER NOT NULL, `totalChapterNum` INTEGER NOT NULL, `durChapterTitle` TEXT, `durChapterIndex` INTEGER NOT NULL, 
                    `durChapterPos` INTEGER NOT NULL, `durChapterTime` INTEGER NOT NULL, `wordCount` TEXT, `canUpdate` INTEGER NOT NULL, 
                    `order` INTEGER NOT NULL, `originOrder` INTEGER NOT NULL, `variable` TEXT, `readConfig` TEXT, PRIMARY KEY(`bookUrl`))"""
            )
            database.execSQL(
                """INSERT INTO books_new select `bookUrl`, `tocUrl`, `origin`, `originName`, `name`, `author`, `kind`, `customTag`, `coverUrl`, 
                    `customCoverUrl`, `intro`, `customIntro`, `charset`, `type`, `group`, `latestChapterTitle`, `latestChapterTime`, `lastCheckTime`, 
                    `lastCheckCount`, `totalChapterNum`, `durChapterTitle`, `durChapterIndex`, `durChapterPos`, `durChapterTime`, `wordCount`, `canUpdate`, 
                    `order`, `originOrder`, `variable`, null
                    from books"""
            )
            database.execSQL("DROP TABLE books")
            database.execSQL("ALTER TABLE books_new RENAME TO books")
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_books_name_author` ON `books` (`name`, `author`) ")
        }
    }

    private val migration_22_23 = object : Migration(22, 23) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE chapters ADD baseUrl TEXT NOT NULL DEFAULT ''")
        }
    }

    private val migration_23_24 = object : Migration(23, 24) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `caches` (`key` TEXT NOT NULL, `value` TEXT, `deadline` INTEGER NOT NULL, PRIMARY KEY(`key`))")
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_caches_key` ON `caches` (`key`)")
        }
    }

    private val migration_24_25 = object : Migration(24, 25) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """CREATE TABLE IF NOT EXISTS `sourceSubs` 
                    (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, `url` TEXT NOT NULL, `type` INTEGER NOT NULL, `customOrder` INTEGER NOT NULL, 
                    PRIMARY KEY(`id`))"""
            )
        }
    }

    private val migration_25_26 = object : Migration(25, 26) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                """CREATE TABLE IF NOT EXISTS `ruleSubs` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, `url` TEXT NOT NULL, `type` INTEGER NOT NULL, 
                    `customOrder` INTEGER NOT NULL, `autoUpdate` INTEGER NOT NULL, `update` INTEGER NOT NULL, PRIMARY KEY(`id`))"""
            )
            database.execSQL(" insert into `ruleSubs` select *, 0, 0 from `sourceSubs` ")
            database.execSQL("DROP TABLE `sourceSubs`")
        }
    }

    private val migration_26_27 = object : Migration(26, 27) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(" ALTER TABLE rssSources ADD singleUrl INTEGER NOT NULL DEFAULT 0 ")
            database.execSQL(
                """CREATE TABLE IF NOT EXISTS `bookmarks1` (`time` INTEGER NOT NULL, `bookUrl` TEXT NOT NULL, `bookName` TEXT NOT NULL, 
                        `bookAuthor` TEXT NOT NULL, `chapterIndex` INTEGER NOT NULL, `chapterPos` INTEGER NOT NULL, `chapterName` TEXT NOT NULL, 
                        `bookText` TEXT NOT NULL, `content` TEXT NOT NULL, PRIMARY KEY(`time`))"""
            )
            database.execSQL(
                """insert into `bookmarks1` 
                        select `time`, `bookUrl`, `bookName`, `bookAuthor`, `chapterIndex`, `pageIndex`, `chapterName`, '', `content` 
                        from bookmarks"""
            )
            database.execSQL(" DROP TABLE `bookmarks` ")
            database.execSQL(" ALTER TABLE bookmarks1 RENAME TO bookmarks ")
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_bookmarks_time` ON `bookmarks` (`time`)")
        }
    }

    private val migration_27_28 = object : Migration(27, 28) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE rssArticles ADD variable TEXT")
            database.execSQL("ALTER TABLE rssStars ADD variable TEXT")
        }
    }

    private val migration_28_29 = object : Migration(28, 29) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE rssSources ADD sourceComment TEXT")
        }
    }

    private val migration_29_30 = object : Migration(29, 30) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE chapters ADD `startFragmentId` TEXT")
            database.execSQL("ALTER TABLE chapters ADD `endFragmentId` TEXT")
            database.execSQL(
                """
                    CREATE TABLE IF NOT EXISTS `epubChapters` 
                    (`bookUrl` TEXT NOT NULL, `href` TEXT NOT NULL, `parentHref` TEXT, 
                    PRIMARY KEY(`bookUrl`, `href`), FOREIGN KEY(`bookUrl`) REFERENCES `books`(`bookUrl`) ON UPDATE NO ACTION ON DELETE CASCADE )
                """
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_epubChapters_bookUrl` ON `epubChapters` (`bookUrl`)")
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_epubChapters_bookUrl_href` ON `epubChapters` (`bookUrl`, `href`)")
        }
    }

    private val migration_30_31 = object : Migration(30, 31) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE readRecord RENAME TO readRecord1")
            database.execSQL(
                """
                    CREATE TABLE IF NOT EXISTS `readRecord` (`deviceId` TEXT NOT NULL, `bookName` TEXT NOT NULL, `readTime` INTEGER NOT NULL, PRIMARY KEY(`deviceId`, `bookName`))
                """
            )
            database.execSQL("insert into readRecord (deviceId, bookName, readTime) select androidId, bookName, readTime from readRecord1")
        }
    }

    private val migration_31_32 = object : Migration(31, 32) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("DROP TABLE `epubChapters`")
        }
    }

    private val migration_32_33 = object : Migration(32, 33) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE bookmarks RENAME TO bookmarks_old")
            database.execSQL(
                """
                    CREATE TABLE IF NOT EXISTS `bookmarks` (`time` INTEGER NOT NULL,
                    `bookName` TEXT NOT NULL, `bookAuthor` TEXT NOT NULL, `chapterIndex` INTEGER NOT NULL, 
                    `chapterPos` INTEGER NOT NULL, `chapterName` TEXT NOT NULL, `bookText` TEXT NOT NULL, 
                    `content` TEXT NOT NULL, PRIMARY KEY(`time`))
                """
            )
            database.execSQL(
                """
                    CREATE INDEX IF NOT EXISTS `index_bookmarks_bookName_bookAuthor` ON `bookmarks` (`bookName`, `bookAuthor`)
                """
            )
            database.execSQL(
                """
                    insert into bookmarks (time, bookName, bookAuthor, chapterIndex, chapterPos, chapterName, bookText, content)
                    select time, ifNull(b.name, bookName) bookName, ifNull(b.author, bookAuthor) bookAuthor, 
                    chapterIndex, chapterPos, chapterName, bookText, content from bookmarks_old o
                    left join books b on o.bookUrl = b.bookUrl
                """
            )
        }
    }

    private val migration_33_34 = object : Migration(33, 34) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE `book_groups` ADD `cover` TEXT")
        }
    }

    private val migration_34_35 = object : Migration(34, 35) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE `book_sources` ADD `concurrentRate` TEXT")
        }
    }

    private val migration_35_36 = object : Migration(35, 36) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE `book_sources` ADD `loginUi` TEXT")
            database.execSQL("ALTER TABLE `book_sources` ADD`loginCheckJs` TEXT")
        }
    }

    private val migration_36_37 = object : Migration(36, 37) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE `rssSources` ADD `loginUrl` TEXT")
            database.execSQL("ALTER TABLE `rssSources` ADD `loginUi` TEXT")
            database.execSQL("ALTER TABLE `rssSources` ADD `loginCheckJs` TEXT")
        }
    }

    private val migration_37_38 = object : Migration(37, 38) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE `book_sources` ADD `respondTime` INTEGER NOT NULL DEFAULT 180000")
        }
    }

    private val migration_38_39 = object : Migration(38, 39) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE `rssSources` ADD `concurrentRate` TEXT")
        }
    }

    private val migration_39_40 = object : Migration(39, 40) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE `chapters` ADD `isVip` INTEGER NOT NULL DEFAULT 0")
            database.execSQL("ALTER TABLE `chapters` ADD `isPay` INTEGER NOT NULL DEFAULT 0")
        }
    }

    private val migration_40_41 = object : Migration(40, 41) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE `httpTTS` ADD `loginUrl` TEXT")
            database.execSQL("ALTER TABLE `httpTTS` ADD `loginUi` TEXT")
            database.execSQL("ALTER TABLE `httpTTS` ADD `loginCheckJs` TEXT")
            database.execSQL("ALTER TABLE `httpTTS` ADD `header` TEXT")
            database.execSQL("ALTER TABLE `httpTTS` ADD `concurrentRate` TEXT")
        }
    }

    private val migration_41_42 = object : Migration(41, 42) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE 'httpTTS' ADD `contentType` TEXT")
        }
    }

    private val migration_42_43 = object : Migration(42, 43) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE `chapters` ADD `isVolume` INTEGER NOT NULL DEFAULT 0")
        }
    }

    private val migration_82_83 = object : Migration(82, 83) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE readRecord RENAME TO readRecord_old")
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `readRecord` (
                    `deviceId` TEXT NOT NULL,
                    `bookName` TEXT NOT NULL,
                    `bookAuthor` TEXT NOT NULL DEFAULT '',
                    `readTime` INTEGER NOT NULL DEFAULT 0,
                    `lastRead` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`deviceId`, `bookName`, `bookAuthor`)
                )
                """
            )
            database.execSQL(
                """
                INSERT INTO readRecord(deviceId, bookName, bookAuthor, readTime, lastRead)
                SELECT
                    rr.deviceId,
                    rr.bookName,
                    IFNULL(
                        (
                            SELECT CASE
                                WHEN COUNT(DISTINCT b.author) = 1 THEN MAX(b.author)
                                ELSE ''
                            END
                            FROM books b
                            WHERE b.name = rr.bookName
                        ),
                        ''
                    ) AS bookAuthor,
                    rr.readTime,
                    rr.lastRead
                FROM readRecord_old rr
                """
            )
            database.execSQL("DROP TABLE readRecord_old")

            database.execSQL("ALTER TABLE readRecordDetail RENAME TO readRecordDetail_old")
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `readRecordDetail` (
                    `deviceId` TEXT NOT NULL,
                    `bookName` TEXT NOT NULL,
                    `bookAuthor` TEXT NOT NULL DEFAULT '',
                    `date` TEXT NOT NULL,
                    `readTime` INTEGER NOT NULL DEFAULT 0,
                    `readWords` INTEGER NOT NULL DEFAULT 0,
                    `firstReadTime` INTEGER NOT NULL DEFAULT 0,
                    `lastReadTime` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`deviceId`, `bookName`, `bookAuthor`, `date`)
                )
                """
            )
            database.execSQL(
                """
                INSERT INTO readRecordDetail(
                    deviceId, bookName, bookAuthor, date, readTime, readWords, firstReadTime, lastReadTime
                )
                SELECT
                    rd.deviceId,
                    rd.bookName,
                    IFNULL(
                        (
                            SELECT CASE
                                WHEN COUNT(DISTINCT b.author) = 1 THEN MAX(b.author)
                                ELSE ''
                            END
                            FROM books b
                            WHERE b.name = rd.bookName
                        ),
                        ''
                    ) AS bookAuthor,
                    rd.date,
                    rd.readTime,
                    rd.readWords,
                    rd.firstReadTime,
                    rd.lastReadTime
                FROM readRecordDetail_old rd
                """
            )
            database.execSQL("DROP TABLE readRecordDetail_old")

            database.execSQL("ALTER TABLE readRecordSession RENAME TO readRecordSession_old")
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `readRecordSession` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `deviceId` TEXT NOT NULL,
                    `bookName` TEXT NOT NULL,
                    `bookAuthor` TEXT NOT NULL DEFAULT '',
                    `startTime` INTEGER NOT NULL,
                    `endTime` INTEGER NOT NULL,
                    `words` INTEGER NOT NULL
                )
                """
            )
            database.execSQL(
                """
                INSERT INTO readRecordSession(id, deviceId, bookName, bookAuthor, startTime, endTime, words)
                SELECT
                    rs.id,
                    rs.deviceId,
                    rs.bookName,
                    IFNULL(
                        (
                            SELECT CASE
                                WHEN COUNT(DISTINCT b.author) = 1 THEN MAX(b.author)
                                ELSE ''
                            END
                            FROM books b
                            WHERE b.name = rs.bookName
                        ),
                        ''
                    ) AS bookAuthor,
                    rs.startTime,
                    rs.endTime,
                    rs.words
                FROM readRecordSession_old rs
                """
            )
            database.execSQL("DROP TABLE readRecordSession_old")
        }
    }

    @Suppress("ClassName")
    // Persisted pre-55 type values: text=0, audio=1, image=2, file=3.
    class Migration_54_55 : AutoMigrationSpec {

        override fun onPostMigrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                update books set type = ${BookType.audio}
                where type = 1
            """.trimIndent()
            )
            db.execSQL(
                """
                update books set type = ${BookType.image}
                where type = 2
            """.trimIndent()
            )
            db.execSQL(
                """
                update books set type = ${BookType.webFile}
                where type = 3
            """.trimIndent()
            )
            db.execSQL(
                """
                update books set type = ${BookType.text}
                where type = 0
            """.trimIndent()
            )
            db.execSQL(
                """
                update books set type = type | ${BookType.local}
                where origin like '${BookType.localTag}%' or origin like '${BookType.webDavTag}%'
            """.trimIndent()
            )
        }

    }

    @Suppress("ClassName")
    @DeleteColumn(
        tableName = "book_sources",
        columnName = "enabledReview"
    )
    class Migration_64_65 : AutoMigrationSpec
}

