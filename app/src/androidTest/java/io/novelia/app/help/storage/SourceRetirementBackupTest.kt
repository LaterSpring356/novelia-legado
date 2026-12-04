package io.novelia.app.help.storage

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.HttpTTS
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.help.config.LocalConfig
import io.novelia.app.utils.GSON
import java.io.File
import java.util.zip.ZipFile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Executes only in the separate debug package; never restores into the release database. */
@RunWith(AndroidJUnit4::class)
class SourceRetirementBackupTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val book = Book(bookUrl = "https://n.novelia.cc/api/novel/test/retirement-fixture",
        origin = NoveliaBookMirror.ORIGIN_WEB, name = "Retirement fixture", author = "Test")
    private val tts = HttpTTS(id = 9876543210123L, name = "Retirement fixture", url = "https://tts.example")

    @Test
    fun newBackupsExcludeRetiredFilesEvenWhenStagingDirectoryWasReused() = runBlocking {
        assertTrue(context.packageName.endsWith(".debug"))
        val output = File(context.cacheDir, "source-retirement-backup-test").apply { mkdirs() }
        val previousBackupTime = LocalConfig.lastBackup
        try {
            appDb.bookDao.insert(book)
            appDb.httpTTSDao.insert(tts)
            File(Backup.backupPath, "bookSource.json").writeText("stale source rules")
            File(Backup.backupPath, "myBookSource.json").writeText("stale old source rules")
            Backup.backupLocked(context, output.absolutePath)
            val zip = output.listFiles()!!.single { it.extension == "zip" }
            ZipFile(zip).use { archive ->
                val names = archive.entries().asSequence().map { it.name.substringAfterLast('/') }.toSet()
                assertFalse(names.contains("bookSource.json"))
                assertFalse(names.contains("myBookSource.json"))
                assertTrue(names.contains("bookshelf.json"))
                assertTrue(names.contains("httpTTS.json"))
                assertTrue(archive.getInputStream(archive.entries().asSequence()
                    .first { it.name.endsWith("bookshelf.json") }).bufferedReader().readText().contains(book.bookUrl))
            }
        } finally {
            appDb.bookDao.delete(book)
            appDb.httpTTSDao.delete(tts)
            LocalConfig.lastBackup = previousBackupTime
            output.deleteRecursively()
        }
    }

    @Test
    fun oldBackupIgnoresInvalidSourceFilesAndRestoresSupportedRecords() = runBlocking {
        assertTrue(context.packageName.endsWith(".debug"))
        val fixture = File(context.cacheDir, "source-retirement-restore-test").apply { mkdirs() }
        val unsupported = book.copy(bookUrl = "legacy-retirement-test", origin = "https://legacy.example")
        try {
            File(fixture, "bookSource.json").writeText("deliberately invalid JSON")
            File(fixture, "myBookSource.json").writeText("deliberately invalid JSON")
            File(fixture, "bookshelf.json").writeText(GSON.toJson(listOf(book, unsupported)))
            File(fixture, "httpTTS.json").writeText(GSON.toJson(listOf(tts)))
            Restore.restoreUnzipped(fixture.absolutePath)
            assertEquals(book.bookUrl, appDb.bookDao.getBook(book.bookUrl)?.bookUrl)
            assertNull(appDb.bookDao.getBook(unsupported.bookUrl))
            assertEquals(tts.url, appDb.httpTTSDao.get(tts.id)?.url)
            appDb.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE name='book_sources'")
                .use { assertEquals(0, it.count) }
        } finally {
            appDb.bookDao.delete(book)
            appDb.httpTTSDao.delete(tts)
            fixture.deleteRecursively()
        }
    }
}
