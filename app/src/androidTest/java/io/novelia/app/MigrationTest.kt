package io.novelia.app

import android.content.ContentValues
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.data.AppDatabase
import io.novelia.app.data.DatabaseMigrations
import io.novelia.app.data.entities.HighlightRule
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fixtures are separate databases; never open or clear the user's legado.db. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val names = mutableSetOf<String>()

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, AppDatabase::class.java.canonicalName,
        FrameworkSQLiteOpenHelperFactory())

    @After
    fun cleanup() { names.forEach { context.deleteDatabase(it) } }

    @Test
    fun retireSourcesPreservesRowsWithForeignKeysEnabled() {
        val name = databaseName(102)
        helper.createDatabase(name, 102).use {
            it.execSQL("PRAGMA foreign_keys = ON")
            seed(it, 102)
        }
        helper.runMigrationsAndValidate(name, 103, true, *DatabaseMigrations.migrations).use {
            assertData(it, 102, expectedUserVersion = "103")
        }
        repeat(2) { open(name).use { assertData(it.openHelper.writableDatabase, 102) } }
    }

    @Test
    fun productionMigrationChainsPreserveReadingData() {
        for (version in listOf(50, 97, 99, 100, 101, 107, 108)) {
            val name = databaseName(version)
            helper.createDatabase(name, version).use { if (version >= 97) seed(it, version) }
            // The real Room builder registers generated automatic migrations too.
            open(name).use {
                assertRetired(it.openHelper.writableDatabase)
                if (version >= 97) assertData(it.openHelper.writableDatabase, version)
            }
            open(name).use { assertRetired(it.openHelper.writableDatabase) }
        }
    }

    @Test
    fun highlightRuleNightColorsMigrateFrom104WithNullFallbacks() {
        val name = databaseName(104)
        helper.createDatabase(name, 104).use { db ->
            insert(db, 104, "highlightRules", mapOf(
                "id" to "night-migration",
                "name" to "Night migration",
                "pattern" to ".",
                "sampleText" to "sample",
                "targetScope" to HighlightRule.TARGET_BODY,
                "enabled" to 1,
                "position" to 0,
                "underlineMode" to 1,
            ))
        }
        open(name).use { db ->
            val writable = db.openHelper.writableDatabase
            assertRetired(writable, expectedUserVersion = "109")
            assertEquals("night-migration", string(writable,
                "SELECT id FROM highlightRules WHERE id='night-migration'"))
            assertEquals("1", string(writable,
                "SELECT count(*) FROM highlightRules WHERE id='night-migration' " +
                    "AND textColorNight IS NULL AND bgColorNight IS NULL AND underlineColorNight IS NULL"))
        }
    }

    @Test
    fun bookSeriesMigrationAddsNullableAssociationAndTable() {
        val name = databaseName(107)
        helper.createDatabase(name, 107).use { db ->
            insert(db, 107, "books", mapOf(
                "bookUrl" to "series-book",
                "name" to "Volume 1",
                "author" to "Author",
                "origin" to "novelia.wenku",
            ))
        }
        open(name).use { db ->
            val writable = db.openHelper.writableDatabase
            assertRetired(writable)
            assertEquals("series-book", string(writable,
                "SELECT bookUrl FROM books WHERE bookUrl='series-book'"))
            assertEquals("1", string(writable,
                "SELECT count(*) FROM books WHERE bookUrl='series-book' " +
                    "AND seriesId IS NULL AND seriesOrder=0"))
            writable.execSQL("INSERT INTO book_series(name, cover) VALUES('Saga', NULL)")
            assertEquals("Saga", string(writable,
                "SELECT name FROM book_series WHERE name='Saga'"))
        }
    }

    @Test
    fun freshDatabaseCanReopenAndCacheNativeSearchResults() {
        val name = databaseName(103)
        open(name).use {
            assertRetired(it.openHelper.writableDatabase)
            insert(it.openHelper.writableDatabase, 103, "searchBooks", mapOf(
                "bookUrl" to "native-search", "origin" to "novelia.web", "name" to "Native"))
        }
        open(name).use {
            assertRetired(it.openHelper.writableDatabase)
            assertEquals("Native", string(it.openHelper.writableDatabase,
                "SELECT name FROM searchBooks WHERE bookUrl='native-search'"))
        }
    }

    @Test
    fun readingHistoryMigratesToStableNoveliaIdentityAndMergesDuplicates() {
        val name = databaseName(108)
        helper.createDatabase(name, 108).use { db ->
            insert(db, 108, "books", mapOf(
                "bookUrl" to "https://n.novelia.cc/api/novel/syosetu/n1",
                "name" to "Same Book",
                "author" to "Current Author",
                "origin" to "novelia.web",
            ))
            insert(db, 108, "readRecord", mapOf(
                "deviceId" to "device-a",
                "bookName" to "Same Book",
                "bookAuthor" to "Old Author A",
                "readTime" to 100L,
                "lastRead" to 200L,
            ))
            insert(db, 108, "readRecord", mapOf(
                "deviceId" to "device-b",
                "bookName" to "Same Book",
                "bookAuthor" to "Old Author B",
                "readTime" to 50L,
                "lastRead" to 300L,
            ))
            insert(db, 108, "readRecordDetail", mapOf(
                "deviceId" to "device-a",
                "bookName" to "Same Book",
                "bookAuthor" to "Old Author A",
                "date" to "2026-12-01",
                "readTime" to 10L,
                "readWords" to 100L,
                "firstReadTime" to 1_000L,
                "lastReadTime" to 4_000L,
            ))
            insert(db, 108, "readRecordDetail", mapOf(
                "deviceId" to "device-b",
                "bookName" to "Same Book",
                "bookAuthor" to "Old Author B",
                "date" to "2026-12-01",
                "readTime" to 20L,
                "readWords" to 200L,
                "firstReadTime" to 500L,
                "lastReadTime" to 6_000L,
            ))
            insert(db, 108, "readRecordSession", mapOf(
                "id" to 1L,
                "deviceId" to "device-a",
                "bookName" to "Same Book",
                "bookAuthor" to "Old Author A",
                "bookUrl" to "https://n.novelia.cc/api/novel/syosetu/n1",
                "startTime" to 1_000L,
                "endTime" to 4_000L,
                "words" to 10L,
            ))
            insert(db, 108, "readRecordSession", mapOf(
                "id" to 2L,
                "deviceId" to "device-b",
                "bookName" to "Same Book",
                "bookAuthor" to "Old Author B",
                "bookUrl" to "",
                "startTime" to 5_000L,
                "endTime" to 6_000L,
                "words" to 20L,
            ))
        }
        open(name).use { db ->
            val writable = db.openHelper.writableDatabase
            assertRetired(writable)
            assertEquals("1", string(writable, "SELECT count(*) FROM readRecord"))
            assertEquals("syosetu:n1", string(writable, "SELECT recordKey FROM readRecord"))
            assertEquals("150", string(writable, "SELECT readTime FROM readRecord"))
            assertEquals("300", string(writable, "SELECT lastRead FROM readRecord"))
            assertEquals("1", string(writable, "SELECT count(*) FROM readRecordDetail"))
            assertEquals("30", string(writable, "SELECT readTime FROM readRecordDetail"))
            assertEquals("300", string(writable, "SELECT readWords FROM readRecordDetail"))
            assertEquals("500", string(writable, "SELECT firstReadTime FROM readRecordDetail"))
            assertEquals("6000", string(writable, "SELECT lastReadTime FROM readRecordDetail"))
            assertEquals("2", string(writable,
                "SELECT count(*) FROM readRecordSession WHERE recordKey='syosetu:n1'"))
        }
    }

    @Test
    fun wenkuVolumeHistoryMigratesToParentStableIdentity() {
        val name = databaseName(108)
        val parentUrl = "https://n.novelia.cc/api/wenku/w1"
        val volumeUrl = "file:///cache/w1-volume.epub"
        helper.createDatabase(name, 108).use { db ->
            insert(db, 108, "books", mapOf(
                "bookUrl" to parentUrl,
                "name" to "Parent Book",
                "author" to "Author",
                "origin" to "novelia.wenku",
            ))
            insert(db, 108, "books", mapOf(
                "bookUrl" to volumeUrl,
                "name" to "Parent Book · Volume",
                "author" to "Author",
                "origin" to "novelia.wenku.volume",
                "variable" to "{\"noveliaParentBookUrl\":\"$parentUrl\"}",
            ))
            insert(db, 108, "readRecord", mapOf(
                "deviceId" to "device",
                "bookName" to "Parent Book · Volume",
                "bookAuthor" to "Author",
                "readTime" to 88L,
                "lastRead" to 100L,
            ))
            insert(db, 108, "readRecordSession", mapOf(
                "id" to 1L,
                "deviceId" to "device",
                "bookName" to "Parent Book · Volume",
                "bookAuthor" to "Author",
                "bookUrl" to volumeUrl,
                "startTime" to 10L,
                "endTime" to 20L,
                "words" to 1L,
            ))
        }
        open(name).use { db ->
            val writable = db.openHelper.writableDatabase
            assertRetired(writable)
            assertEquals("wenku:w1", string(writable, "SELECT recordKey FROM readRecord"))
            assertEquals("wenku:w1", string(writable, "SELECT recordKey FROM readRecordSession"))
        }
    }

    @Test
    fun unresolvedReadingHistoryIsRetainedUnderLegacyKey() {
        val name = databaseName(108)
        helper.createDatabase(name, 108).use { db ->
            insert(db, 108, "readRecord", mapOf(
                "deviceId" to "device",
                "bookName" to "Unknown Book",
                "bookAuthor" to "Unknown Author",
                "readTime" to 42L,
                "lastRead" to 99L,
            ))
        }
        open(name).use { db ->
            val writable = db.openHelper.writableDatabase
            assertRetired(writable)
            assertEquals("legacy:Unknown Book|Unknown Author",
                string(writable, "SELECT recordKey FROM readRecord"))
            assertEquals("42", string(writable, "SELECT readTime FROM readRecord"))
        }
    }

    private fun databaseName(version: Int) = "source-retirement-test-$version".also {
        names += it
        context.deleteDatabase(it)
    }

    private fun open(name: String) = Room.databaseBuilder(context, AppDatabase::class.java, name)
        .addMigrations(*DatabaseMigrations.migrations).addCallback(AppDatabase.dbCallback).build()

    private inline fun <T> AppDatabase.use(block: (AppDatabase) -> T): T =
        try { block(this) } finally { close() }

    private fun seed(db: SupportSQLiteDatabase, version: Int) {
        if (version < 103) {
            for (origin in listOf("legacy-source", "novelia.web")) {
                insert(db, version, "book_sources", mapOf("bookSourceUrl" to origin))
            }
        }
        for ((url, origin) in listOf("web" to "novelia.web", "wenku" to "novelia.wenku", "volume" to "novelia.wenku.volume")) {
            insert(db, version, "books", mapOf("bookUrl" to url, "name" to url, "author" to "Author",
                "origin" to origin, "durChapterIndex" to 7, "durChapterPos" to 321,
                "durChapterTime" to 123456L,
                "variable" to "{\"noveliaFavoredId\":\"folder-1\",\"noveliaParentBookUrl\":\"wenku\"}"))
        }
        insert(db, version, "chapters", mapOf("bookUrl" to "web", "url" to "chapter/7", "index" to 7, "title" to "Chapter 7"))
        for ((url, origin) in listOf("legacy-result" to "legacy-source", "native-result" to "novelia.web")) {
            insert(db, version, "searchBooks", mapOf("bookUrl" to url, "origin" to origin,
                "name" to url, "author" to "Author", "variable" to "tracks-marker",
                "respondTime" to 42, "chapterWordCount" to 876))
        }
        insert(db, version, "bookmarks", mapOf("bookUrl" to "web", "bookName" to "web", "bookAuthor" to "Author", "content" to "bookmark-marker"))
        insert(db, version, "readRecord", mapOf("deviceId" to "device", "bookName" to "web", "bookAuthor" to "Author", "readTime" to 999L))
        insert(db, version, "readRecordSession", mapOf("deviceId" to "device", "bookName" to "web", "bookAuthor" to "Author", "bookUrl" to "web", "startTime" to 10L, "endTime" to 100L, "words" to 500))
        insert(db, version, "httpTTS", mapOf("id" to 42L, "name" to "retained-tts", "url" to "https://tts.example", "loginUi" to "null"))
    }

    /** Populate required old fields using each version's exported schema. */
    private fun insert(db: SupportSQLiteDatabase, version: Int, table: String, values: Map<String, Any>) {
        val schema = instrumentation.context.assets
            .open("${AppDatabase::class.java.canonicalName}/$version.json").bufferedReader()
            .use { JSONObject(it.readText()).getJSONObject("database") }
        val entities = schema.getJSONArray("entities")
        val entity = (0 until entities.length()).map { entities.getJSONObject(it) }
            .first { it.getString("tableName") == table }
        val fields = entity.getJSONArray("fields")
        val row = ContentValues()
        for (i in 0 until fields.length()) {
            val field = fields.getJSONObject(i)
            val key = field.getString("columnName")
            when (val value = values[key]) {
                is String -> row.put(key, value)
                is Long -> row.put(key, value)
                is Int -> row.put(key, value)
                null -> if (field.optBoolean("notNull") && !field.has("defaultValue")) {
                    if (field.getString("affinity") == "TEXT") row.put(key, "") else row.put(key, 0)
                }
                else -> error("Unsupported fixture value $key")
            }
        }
        val keys = row.keySet().toList()
        db.execSQL("INSERT INTO `$table` (${keys.joinToString { "`$it`" }}) " +
            "VALUES (${keys.joinToString { "?" }})", keys.map { row[it] }.toTypedArray())
    }

    private fun assertData(db: SupportSQLiteDatabase, fromVersion: Int, expectedUserVersion: String = "109") {
        assertRetired(db, expectedUserVersion)
        assertEquals("3", string(db, "SELECT count(*) FROM books"))
        assertEquals("321", string(db, "SELECT durChapterPos FROM books WHERE bookUrl='web'"))
        assertEquals("7", string(db, "SELECT durChapterIndex FROM books WHERE bookUrl='volume'"))
        assertTrue(string(db, "SELECT variable FROM books WHERE bookUrl='wenku'").contains("folder-1"))
        assertEquals("Chapter 7", string(db, "SELECT title FROM chapters WHERE bookUrl='web'"))
        assertEquals("2", string(db, "SELECT count(*) FROM searchBooks"))
        assertEquals("tracks-marker", string(db, "SELECT variable FROM searchBooks WHERE bookUrl='native-result'"))
        assertEquals("42", string(db, "SELECT respondTime FROM searchBooks WHERE bookUrl='legacy-result'"))
        assertEquals("876", string(db, "SELECT chapterWordCount FROM searchBooks WHERE bookUrl='native-result'"))
        assertEquals("bookmark-marker", string(db, "SELECT content FROM bookmarks"))
        assertEquals("999", string(db, "SELECT readTime FROM readRecord"))
        assertEquals("Author", string(db, "SELECT bookAuthor FROM readRecordSession"))
        assertEquals(if (fromVersion >= 101) "web" else "", string(db, "SELECT bookUrl FROM readRecordSession"))
        assertEquals("retained-tts", string(db, "SELECT name FROM httpTTS WHERE id=42"))
        db.query("PRAGMA foreign_key_check").use { assertFalse("Foreign key violation", it.moveToFirst()) }
    }

    private fun assertRetired(db: SupportSQLiteDatabase, expectedUserVersion: String = "109") {
        assertEquals(expectedUserVersion, string(db, "PRAGMA user_version"))
        assertEquals("0", string(db, "SELECT count(*) FROM sqlite_master WHERE name IN ('book_sources', 'book_sources_part', 'homepage_modules', 'homepage_custom_sets')"))
        db.query("PRAGMA foreign_key_list(searchBooks)").use { assertEquals(0, it.count) }
    }

    private fun string(db: SupportSQLiteDatabase, sql: String) = db.query(sql).use {
        assertTrue(sql, it.moveToFirst())
        it.getString(0).orEmpty()
    }
}
