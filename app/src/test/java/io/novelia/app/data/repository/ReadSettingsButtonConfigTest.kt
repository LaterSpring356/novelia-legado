// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository

import io.novelia.app.ui.book.read.DEFAULT_ENABLED_BUTTON_COUNT
import io.novelia.app.ui.book.read.DEFAULT_TITLE_BAR_ACTION_IDS
import io.novelia.app.ui.book.read.ReadBookButtonConfigItem
import io.novelia.app.ui.book.read.ReadBookButtonIds
import io.novelia.app.ui.book.read.ReadMenuActionIds
import io.novelia.app.ui.book.read.encodeReadButtonConfig
import io.novelia.app.ui.book.read.normalizeReadButtonConfig
import io.novelia.app.ui.book.read.normalizeTitleBarActionConfig
import io.novelia.app.ui.book.read.parseMoreActionsConfig
import io.novelia.app.ui.book.read.parseReadButtonConfig
import io.novelia.app.ui.book.read.parseTitleBarActionConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadSettingsButtonConfigTest {

    @Test
    fun `空按钮配置按固定顺序只启用默认数量`() {
        val parsed = parseReadButtonConfig(null)

        assertEquals(ReadBookButtonIds, parsed.map { it.id })
        assertEquals(DEFAULT_ENABLED_BUTTON_COUNT, parsed.count { it.enabled })
        assertTrue(parsed.take(DEFAULT_ENABLED_BUTTON_COUNT).all { it.enabled })
        assertTrue(parsed.drop(DEFAULT_ENABLED_BUTTON_COUNT).none { it.enabled })
    }

    @Test
    fun `非空按钮配置保留顺序并补齐缺省项`() {
        val parsed = parseReadButtonConfig(
            "translate,false;unknown,true;search,true;translate,true",
        )

        assertEquals("translate", parsed[0].id)
        assertFalse(parsed[0].enabled)
        assertEquals("search", parsed[1].id)
        assertTrue(parsed[1].enabled)
        assertEquals(ReadBookButtonIds.size, parsed.size)
        assertEquals(ReadBookButtonIds.size, parsed.map { it.id }.toSet().size)
        assertTrue(parsed.drop(2).all { it.enabled })
    }

    @Test
    fun `更多操作空配置默认全部启用`() {
        val ids = listOf("refresh", "download", "more")

        listOf(null, "", "   ").forEach { raw ->
            val parsed = parseMoreActionsConfig(raw, ids)
            assertEquals(ids, parsed.map { it.id })
            assertTrue(parsed.all { it.enabled })
        }
    }

    @Test
    fun `更多操作配置保留顺序并补齐缺省项`() {
        val ids = listOf("refresh", "download", "more")
        val parsed = parseMoreActionsConfig(
            "download,false;unknown,true;refresh,true",
            ids,
        )

        assertEquals(listOf("download", "refresh", "more"), parsed.map { it.id })
        assertFalse(parsed[0].enabled)
        assertTrue(parsed[1].enabled)
        assertTrue(parsed[2].enabled)
    }

    @Test
    fun `按钮配置规范化与编码可往返解析`() {
        val ids = listOf("first", "second", "third")
        val normalized = normalizeReadButtonConfig(
            listOf(
                ReadBookButtonConfigItem("third", false),
                ReadBookButtonConfigItem("first", true),
                ReadBookButtonConfigItem("first", false),
                ReadBookButtonConfigItem("unknown", false),
            ),
            ids,
        )
        val expected = listOf(
            ReadBookButtonConfigItem("third", false),
            ReadBookButtonConfigItem("first", true),
            ReadBookButtonConfigItem("second", true),
        )

        assertEquals(expected, normalized)
        val encoded = encodeReadButtonConfig(normalized)
        assertEquals("third,false;first,true;second,true", encoded)
        assertEquals(expected, parseReadButtonConfig(encoded, ids))
    }

    @Test
    fun `顶栏动作配置使用完整动作池并默认启用旧版动作`() {
        val parsed = parseTitleBarActionConfig(null)

        assertEquals(ReadMenuActionIds, parsed.map { it.id })
        assertEquals(
            DEFAULT_TITLE_BAR_ACTION_IDS,
            parsed.filter { it.enabled }.map { it.id }.toSet(),
        )
        assertTrue("more_actions" in parsed.filter { it.enabled }.map { it.id })
    }

    @Test
    fun `顶栏动作配置未列出的动作默认关闭且保存时补齐`() {
        val parsed = parseTitleBarActionConfig("more_actions,true;unknown,true")
        assertEquals(listOf("more_actions"), parsed.filter { it.enabled }.map { it.id })
        assertEquals(
            listOf("more_actions") + (ReadMenuActionIds - "more_actions"),
            parsed.map { it.id },
        )

        val normalized = normalizeTitleBarActionConfig(
            listOf(
                ReadBookButtonConfigItem("refresh", true),
                ReadBookButtonConfigItem("unknown", true),
                ReadBookButtonConfigItem("refresh", false),
            ),
        )
        assertEquals(listOf("refresh"), normalized.filter { it.enabled }.map { it.id })
        assertEquals(ReadMenuActionIds - "refresh", normalized.drop(1).map { it.id })
    }
}
