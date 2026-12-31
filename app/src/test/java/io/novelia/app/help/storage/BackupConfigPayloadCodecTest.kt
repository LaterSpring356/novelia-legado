// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import io.novelia.app.constant.PreferKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BackupConfigPayloadCodecTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `round trips supported preference types with explicit type tags`() {
        val values = mapOf<String, Any?>(
            "string" to "值",
            "int" to 12,
            "long" to 9_000_000_000L,
            "float" to 1.5f,
            "boolean" to true,
            "set" to setOf("b", "a"),
        )

        val encoded = BackupConfigPayloadCodec.encode(values)
        val decoded = BackupConfigPayloadCodec.decode(encoded.json!!)

        assertEquals("值", decoded["string"])
        assertEquals(12, decoded["int"])
        assertEquals(9_000_000_000L, decoded["long"])
        assertEquals(1.5f, decoded["float"])
        assertEquals(true, decoded["boolean"])
        assertEquals(setOf("a", "b"), decoded["set"])
        assertTrue(encoded.unsupportedKeys.isEmpty())
    }

    @Test
    fun `unsupported value is reported without breaking valid keys`() {
        val encoded = BackupConfigPayloadCodec.encode(
            mapOf("valid" to 1, "unsupported" to listOf("x")),
        )

        assertEquals(setOf("unsupported"), encoded.unsupportedKeys)
        assertEquals(mapOf("valid" to 1), BackupConfigPayloadCodec.decode(encoded.json!!))
    }

    @Test
    fun `split and read category values prefer independent payload over legacy xml`() {
        val root = folder.newFolder("backup")
        val split = BackupConfigPayloadCodec.split(
            values = mapOf(
                PreferKey.hideStatusBar to true,
                PreferKey.cPrimary to "#112233",
                "other" to "x",
            ),
            categoryForKey = BackupConfigCategories::configCategoryForKey,
        )
        assertEquals(setOf(PreferKey.hideStatusBar), split.getValue("readConfig").keys)
        assertEquals(setOf(PreferKey.cPrimary), split.getValue("themeConfig").keys)
        assertEquals(setOf("other"), split.getValue("settings").keys)

        File(root, BackupConfigPayloadCodec.themeConfigPayloadFileName).writeText(
            BackupConfigPayloadCodec.encode(split.getValue("themeConfig")).json!!,
        )
        val legacy = mapOf(PreferKey.cPrimary to "#legacy", PreferKey.hideStatusBar to false)
        val themeValues = BackupConfigPayloadCodec.readCategoryValues(
            root = root,
            category = "themeConfig",
            legacyValues = legacy,
            categoryForKey = BackupConfigCategories::configCategoryForKey,
        )
        assertEquals(mapOf(PreferKey.cPrimary to "#112233"), themeValues)
        assertFalse(themeValues.containsKey(PreferKey.hideStatusBar))
    }

    @Test
    fun `malformed payload and unsupported version are rejected`() {
        assertThrows(RuntimeException::class.java) {
            BackupConfigPayloadCodec.decode("""{"formatVersion":2,"values":{}}""")
        }
        assertThrows(RuntimeException::class.java) {
            BackupConfigPayloadCodec.decode("{bad")
        }
    }
}