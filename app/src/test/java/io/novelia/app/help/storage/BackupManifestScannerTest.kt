// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import android.app.Application
import io.novelia.app.constant.PreferKey
import org.junit.Before
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx
import org.junit.rules.TemporaryFolder
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class BackupManifestScannerTest {

    @Before
    fun setUp() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
    }

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `buildManifest counts data and config payloads`() {
        val root = folder.newFolder("backup")
        File(root, "bookshelf.json").writeText("""[{"bookUrl":"a"},{"bookUrl":"b"}]""")
        File(root, "bookmark.json").writeText("[]")
        File(root, BackupConfigPayloadCodec.settingsPayloadFileName).writeText(
            BackupConfigPayloadCodec.encode(mapOf("onlyLatestBackup" to true)).json!!,
        )
        File(root, BackupConfigPayloadCodec.themeConfigPayloadFileName).writeText(
            BackupConfigPayloadCodec.encode(mapOf(PreferKey.cPrimary to "dark")).json!!,
        )
        File(root, "config.xml").writeText(
            """<map><string name="hideStatusBar">true</string></map>""",
        )

        val manifest = BackupManifestScanner.buildManifest(root, "1.0.0")
        val byId = manifest.categories.associateBy { it.id }

        assertEquals(BACKUP_MANIFEST_STATUS_DATA, byId.getValue("bookshelf").status)
        assertEquals(2, byId.getValue("bookshelf").itemCount)
        assertEquals(BACKUP_MANIFEST_STATUS_EMPTY, byId.getValue("bookmark").status)
        assertEquals(BACKUP_MANIFEST_STATUS_CONFIGURED, byId.getValue("settings").status)
        assertEquals(1, byId.getValue("settings").itemCount)
        assertEquals(BACKUP_MANIFEST_STATUS_CONFIGURED, byId.getValue("themeConfig").status)
        assertEquals(1, byId.getValue("themeConfig").itemCount)
        assertEquals(BACKUP_MANIFEST_STATUS_CONFIGURED, byId.getValue("readConfig").status)
        assertEquals(1, byId.getValue("readConfig").itemCount)
    }

    @Test
    fun `scan reports empty missing and invalid categories from actual payloads`() {
        val root = folder.newFolder("scan")
        File(root, "bookshelf.json").writeText("""[{"bookUrl":"a"}]""")
        File(root, BACKUP_MANIFEST_FILE_NAME).writeText(
            BackupManifestCodec.toJson(
                BackupManifestDocument(
                    appVersion = "1.0.0",
                    createdAt = 1_700_000_000_000L,
                    categories = listOf(
                        BackupManifestCategory("bookshelf", BACKUP_MANIFEST_STATUS_DATA, 1),
                        BackupManifestCategory("bookmark", BACKUP_MANIFEST_STATUS_EMPTY, 0),
                        BackupManifestCategory("readConfig", BACKUP_MANIFEST_STATUS_DATA, 1),
                    ),
                ),
            ),
        )

        val scan = BackupManifestScanner.scan(root)
        val byId = scan.categories.associateBy { it.id }

        assertTrue(scan.hasManifest)
        assertEquals(BACKUP_MANIFEST_STATUS_DATA, byId.getValue("bookshelf").status)
        assertEquals(1, byId.getValue("bookshelf").itemCount)
        assertEquals(BACKUP_MANIFEST_STATUS_EMPTY, byId.getValue("bookmark").status)
        assertEquals(BACKUP_MANIFEST_STATUS_MISSING, byId.getValue("readConfig").status)
    }

    @Test
    fun `malformed independent config payload is invalid`() {
        val root = folder.newFolder("invalid")
        File(root, BackupConfigPayloadCodec.themeConfigPayloadFileName).writeText("{")

        val scan = BackupManifestScanner.scan(root)
        val category = scan.categories.first { it.id == "themeConfig" }

        assertEquals(BACKUP_MANIFEST_STATUS_INVALID, category.status)
        assertTrue(category.files.contains(BackupConfigPayloadCodec.themeConfigPayloadFileName))
    }

    @Test
    fun `legacy backup is detected without manifest and preview carries app counts`() {
        val root = folder.newFolder("legacy")
        File(root, "bookshelf.json").writeText("""[{"bookUrl":"a"}]""")
        File(root, "config.xml").writeText("""<map><string name="hideStatusBar">true</string></map>""")

        val scan = BackupManifestScanner.scan(root)
        val preview = BackupManifestScanner.buildPreview(
            scan = scan,
            applicationCounts = mapOf("bookshelf" to 7),
            ignoredCategories = setOf("readConfig"),
        )

        assertFalse(scan.hasManifest)
        assertTrue(preview.legacyFormat)
        assertEquals(1, preview.categories["bookshelf"])
        assertEquals(7, preview.applicationCounts["bookshelf"])
        assertTrue("readConfig" in preview.ignoredCategories)
    }
}