// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import android.app.Application
import io.novelia.app.R
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.ThemeConfigStore
import io.novelia.app.model.BookCover
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class RestoreSafetyTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Before
    fun setUp() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
    }

    @Test
    fun rejectsUnrecognizedAndEmptyFilesBeforeRestoring() = runBlocking {
        val backup = folder.newFolder("backup")
        File(backup, "unrelated.json").writeText("[]")
        File(backup, "bookshelf.json").createNewFile()

        val error = runCatching { Restore.restoreUnzipped(backup.absolutePath) }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertEquals(RuntimeEnvironment.getApplication().getString(R.string.invalid_format), error?.message)
    }

    @Test
    fun missingAppearanceFilesAreOptionalButDamagedItemsAreReportedTogether() = runBlocking {
        val backup = folder.newFolder("backup")
        assertTrue(Restore.restoreAppearance(backup).isEmpty())
        val original = File(ThemeConfigStore.configFilePath).apply { writeText("[]") }
        File(backup, ThemeConfigStore.configFileName).writeText("[{}]")
        File(backup, BookCover.configFileName).writeText("{}")
        File(backup, ReadBookConfig.configFileName).writeText("[]")
        File(backup, ReadBookConfig.shareConfigFileName).writeText("broken")

        val failed = Restore.restoreAppearance(backup)

        assertEquals(
            setOf(R.string.theme_config, R.string.cover_rule, R.string.read_config),
            failed
        )
        assertEquals("[]", original.readText())
    }

    @Test
    fun emptyThemeListDoesNotOverwriteLocalConfig() = runBlocking {
        val backup = folder.newFolder("backup")
        val original = File(ThemeConfigStore.configFilePath).apply { writeText("original") }
        File(backup, ThemeConfigStore.configFileName).writeText("[]")

        val failed = Restore.restoreAppearance(backup)

        assertEquals(setOf(R.string.theme_config), failed)
        assertEquals("original", original.readText())
    }

    @Test
    fun damagedConfigStopsBeforeBookshelfRestore() = runBlocking {
        val backup = folder.newFolder("backup")
        File(backup, "bookshelf.json").writeText("[]")
        File(backup, "config.xml").writeText("<map><int name=\"bad\" value=\"not-int\" /></map>")

        val error = runCatching { Restore.restoreUnzipped(backup.absolutePath) }.exceptionOrNull()

        assertTrue(error is NumberFormatException)
    }

    @Test
    fun damagedDataFileIsNotSilentlySkipped() = runBlocking {
        val backup = folder.newFolder("backup")
        File(backup, "bookshelf.json").writeText("broken")

        val error = runCatching { Restore.restoreUnzipped(backup.absolutePath) }.exceptionOrNull()

        assertTrue(error != null)
        assertTrue(error is Exception && error.message != RuntimeEnvironment.getApplication().getString(R.string.invalid_format))
    }
}