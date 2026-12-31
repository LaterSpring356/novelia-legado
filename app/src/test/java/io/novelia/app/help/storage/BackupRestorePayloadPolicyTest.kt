// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import android.app.Application
import org.junit.Before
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
class BackupRestorePayloadPolicyTest {

    @Before
    fun setUp() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
    }

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `valid complete payload group can be cleared`() {
        val root = folder.newFolder("valid")
        File(root, "bookshelf.json").writeText("""[{"bookUrl":"a"}]""")
        File(root, BackupConfigPayloadCodec.settingsPayloadFileName).writeText(
            BackupConfigPayloadCodec.encode(mapOf("onlyLatestBackup" to true)).json!!,
        )
        File(root, "config.xml").writeText("<map/>")

        assertTrue(BackupRestorePayloadPolicy.hasCompleteRestorablePayloadGroup("bookshelf", root))
        assertTrue(BackupRestorePayloadPolicy.hasCompleteRestorablePayloadGroup("settings", root))
    }

    @Test
    fun `missing or corrupt payload group is rejected`() {
        val root = folder.newFolder("invalid")
        File(root, "bookshelf.json").writeText("{bad")
        File(root, BackupConfigPayloadCodec.themeConfigPayloadFileName).writeText("{bad")
        File(root, "config.xml").writeText("""<!DOCTYPE x [<!ENTITY y SYSTEM "file:///etc/passwd">]><map/>""")

        assertFalse(BackupRestorePayloadPolicy.hasCompleteRestorablePayloadGroup("bookshelf", root))
        assertFalse(BackupRestorePayloadPolicy.hasCompleteRestorablePayloadGroup("themeConfig", root))
        assertFalse(BackupRestorePayloadPolicy.hasCompleteRestorablePayloadGroup("settings", root))
        assertFalse(BackupRestorePayloadPolicy.hasCompleteRestorablePayloadGroup("bookmark", root))
    }
}