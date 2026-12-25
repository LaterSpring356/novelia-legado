// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository

import io.novelia.app.ui.book.read.MoreActionIds
import io.novelia.app.ui.book.read.ReadBookButtonConfigItem
import io.novelia.app.ui.book.read.normalizeMoreActionsConfig
import io.novelia.app.ui.book.read.parseMoreActionsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoreActionsConfigTest {

    @Test
    fun `更多操作空配置默认全部启用`() {
        listOf(null, "", "   ").forEach { raw ->
            val parsed = parseMoreActionsConfig(raw)
            assertEquals(MoreActionIds, parsed.map { it.id })
            assertTrue(parsed.all { it.enabled })
        }
    }

    @Test
    fun `更多操作解析保留顺序并过滤未知重复项`() {
        val parsed = parseMoreActionsConfig(
            "ai_chat,false;unknown,true;refresh,true;ai_chat,true;log,false;broken",
        )

        assertEquals(listOf("ai_chat", "refresh", "log"), parsed.take(3).map { it.id })
        assertEquals(listOf(false, true, false), parsed.take(3).map { it.enabled })
        assertEquals(MoreActionIds.size, parsed.size)
        assertEquals(MoreActionIds.size, parsed.map { it.id }.toSet().size)
        assertTrue(parsed.drop(3).all { it.enabled })
    }

    @Test
    fun `更多操作保存规范化补齐缺省项并保持默认开启`() {
        val normalized = normalizeMoreActionsConfig(
            listOf(
                ReadBookButtonConfigItem("log", false),
                ReadBookButtonConfigItem("unknown", true),
                ReadBookButtonConfigItem("download", true),
                ReadBookButtonConfigItem("log", true),
            ),
        )

        assertEquals(listOf("log", "download"), normalized.take(2).map { it.id })
        assertEquals(listOf(false, true), normalized.take(2).map { it.enabled })
        assertEquals(MoreActionIds.size, normalized.size)
        assertEquals(MoreActionIds.size, normalized.map { it.id }.toSet().size)
        assertTrue(normalized.drop(2).all { it.enabled })
        assertEquals(
            normalized,
            parseMoreActionsConfig(
                normalized.joinToString(";") { "${it.id},${it.enabled}" }
            ),
        )
    }

    @Test
    fun `退役书源动作不进入本地更多操作池`() {
        val retired = listOf(
            "source_custom_button",
            "source_login",
            "source_pay",
            "edit_source",
            "disable_source",
            "change_source",
        )
        retired.forEach { id ->
            assertFalse(id in MoreActionIds)
        }
        val parsed = parseMoreActionsConfig(
            retired.joinToString(";") { "$it,true" }
        )
        assertEquals(MoreActionIds, parsed.map { it.id })
        assertTrue(parsed.all { it.enabled })
    }
}
