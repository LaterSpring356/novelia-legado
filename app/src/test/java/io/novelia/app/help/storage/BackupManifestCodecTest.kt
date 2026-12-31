// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManifestCodecTest {

    @Test
    fun `writes readable Chinese manifest and round trips category ids`() {
        val document = BackupManifestDocument(
            formatVersion = BACKUP_MANIFEST_FORMAT_VERSION,
            appVersion = "1.2.3",
            createdAt = 1_764_950_400_000L,
            categories = listOf(
                BackupManifestCategory("bookshelf", BACKUP_MANIFEST_STATUS_DATA, 12),
                BackupManifestCategory("themeConfig", BACKUP_MANIFEST_STATUS_CONFIGURED, 4),
                BackupManifestCategory("bookmark", BACKUP_MANIFEST_STATUS_EMPTY, 0),
            ),
        )

        val jsonText = BackupManifestCodec.toJson(document)
        val root = JsonParser.parseString(jsonText).asJsonObject
        val info = root.getAsJsonObject("备份信息")
        assertEquals(1, info.get("备份格式版本").asInt)
        assertEquals("1.2.3", info.get("应用版本").asString)
        assertTrue(info.get("创建时间").asString.matches(Regex("""\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}""")))

        val dataList = root.getAsJsonArray("数据内容")
        assertEquals("书架", dataList[0].asJsonObject.get("名称").asString)
        assertEquals("已备份", dataList[0].asJsonObject.get("状态").asString)
        assertEquals(12, dataList[0].asJsonObject.get("数量").asInt)
        assertEquals("空", dataList[1].asJsonObject.get("状态").asString)
        assertFalse(dataList[1].asJsonObject.has("数量"))

        val configList = root.getAsJsonArray("配置与设置")
        assertEquals("主题配置", configList[0].asJsonObject.get("名称").asString)
        assertEquals(4, configList[0].asJsonObject.get("数量").asInt)

        val parsed = BackupManifestCodec.fromJson(jsonText)
        assertNotNull(parsed)
        assertEquals(
            listOf(
                BackupManifestCategory("bookshelf", BACKUP_MANIFEST_STATUS_DATA, 12),
                BackupManifestCategory("bookmark", BACKUP_MANIFEST_STATUS_EMPTY, 0),
                BackupManifestCategory("themeConfig", BACKUP_MANIFEST_STATUS_CONFIGURED, 4),
            ),
            parsed!!.categories,
        )
    }

    @Test
    fun `malformed or unrelated manifest is rejected`() {
        assertNull(BackupManifestCodec.fromJson("{bad json"))
        assertNull(BackupManifestCodec.fromJson("""{"unrelated":true}"""))
    }
}