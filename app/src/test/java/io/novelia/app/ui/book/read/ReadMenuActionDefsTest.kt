// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.read

import android.app.Application
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ReadMenuActionDefsTest {
    private lateinit var context: Application

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication().also { it.injectAsAppCtx() }
    }

    @Test
    fun `空配置与全禁用配置回退更多操作`() {
        val empty = loadTitleBarActions(
            context = context,
            state = state(configuredItems = emptyList()),
            onIntent = {},
        )
        assertEquals(listOf("more_actions"), empty.map { it.id })

        val disabled = loadTitleBarActions(
            context = context,
            state = state(
                configuredItems = listOf(
                    ReadBookButtonConfigItem("download", false),
                    ReadBookButtonConfigItem("refresh", false),
                    ReadBookButtonConfigItem("more_actions", false),
                ),
                isLocalBook = false,
            ),
            onIntent = {},
        )
        assertEquals(listOf("more_actions"), disabled.map { it.id })
    }

    @Test
    fun `顶栏按配置顺序过滤禁用项并最多保留六项`() {
        val config = listOf(
            ReadBookButtonConfigItem("search", true),
            ReadBookButtonConfigItem("auto_page", false),
            ReadBookButtonConfigItem("catalog", true),
            ReadBookButtonConfigItem("read_aloud", true),
            ReadBookButtonConfigItem("setting", true),
            ReadBookButtonConfigItem("addBookmark", true),
            ReadBookButtonConfigItem("theme", true),
            ReadBookButtonConfigItem("prev_chapter", true),
            ReadBookButtonConfigItem("next_chapter", true),
        )
        val ids = loadTitleBarActions(
            context = context,
            state = state(config, isLocalBook = false),
            onIntent = {},
        ).map { it.id }

        assertEquals(
            listOf("search", "catalog", "read_aloud", "setting", "addBookmark", "theme"),
            ids,
        )
    }

    @Test
    fun `顶栏按书籍类型过滤不适用动作`() {
        val config = listOf(
            "download",
            "refresh",
            "toc_rule",
            "charset",
            "more_actions",
        ).map { ReadBookButtonConfigItem(it, true) }

        val online = loadTitleBarActions(
            context = context,
            state = state(config, isLocalBook = false),
            onIntent = {},
        ).map { it.id }
        assertEquals(listOf("download", "refresh", "more_actions"), online)

        val local = loadTitleBarActions(
            context = context,
            state = state(config, isLocalBook = true, isLocalTxt = false),
            onIntent = {},
        ).map { it.id }
        assertEquals(listOf("charset", "more_actions"), local)

        val localTxt = loadTitleBarActions(
            context = context,
            state = state(config, isLocalBook = true, isLocalTxt = true),
            onIntent = {},
        ).map { it.id }
        assertEquals(listOf("toc_rule", "charset", "more_actions"), localTxt)
    }

    @Test
    fun `全部不适用时回退更多操作`() {
        val ids = loadTitleBarActions(
            context = context,
            state = state(
                configuredItems = listOf(
                    ReadBookButtonConfigItem("download", true),
                    ReadBookButtonConfigItem("refresh", true),
                    ReadBookButtonConfigItem("toc_rule", true),
                ),
                isLocalBook = true,
                isLocalTxt = false,
            ),
            onIntent = {},
        ).map { it.id }

        assertEquals(listOf("more_actions"), ids)
    }

    @Test
    fun `动作池包含本地顶栏与共享入口且不含退役书源动作`() {
        assertTrue("more_actions" in ReadBookButtonIds)
        assertTrue("download" in ReadMenuActionIds)
        assertTrue("refresh" in ReadMenuActionIds)
        assertTrue("toc_rule" in ReadMenuActionIds)
        assertTrue("charset" in ReadMenuActionIds)
        assertTrue("search" in ReadMenuActionIds)

        val retired = setOf(
            "source_custom_button",
            "source_login",
            "source_pay",
            "edit_source",
            "disable_source",
            "change_source",
        )
        assertTrue((ReadMenuActionIds + MoreActionIds).none { it in retired })
        assertTrue(
            MoreActionIds.containsAll(
                listOf(
                    "refresh",
                    "download",
                    "ai_chat",
                    "add_bookmark",
                    "edit_content",
                    "update_toc",
                    "simulated_reading",
                    "reverse_content",
                    "replace_rule",
                    "same_title_removed",
                    "re_segment",
                    "del_ruby",
                    "del_h",
                    "image_style",
                    "page_anim",
                    "bottom_button_config",
                    "log",
                )
            )
        )
    }

    @Test
    fun `动作定义保留刷新长按与更多操作入口`() {
        val intents = mutableListOf<ReadBookIntent>()
        val defs = buildAllReadMenuActionDefs(
            context = context,
            state = ReadBookUiState(isLocalBook = false),
            onIntent = { intents += it },
        )

        val refresh = defs.getValue("refresh")
        assertEquals(ReadMenuLongPressMenu.Refresh, refresh.longPressMenu)
        assertEquals(true, refresh.applicable)
        refresh.onClick()
        assertEquals(ReadBookIntent.MenuRefreshAfter, intents.last())

        defs.getValue("more_actions").onClick()
        assertEquals(
            ReadBookIntent.ShowSheet(ReadBookSheet.MoreActions),
            intents.last(),
        )

        val localRefresh = buildAllReadMenuActionDefs(
            context = context,
            state = ReadBookUiState(isLocalBook = true),
            onIntent = {},
        ).getValue("refresh")
        assertFalse(localRefresh.applicable)
    }

    @Test
    fun `配置项重排保留其余顺序并忽略越界`() {
        val items = listOf("first", "second", "third")

        assertEquals(
            listOf("second", "third", "first"),
            moveReadConfigItem(items, fromIndex = 0, toIndex = 2),
        )
        assertEquals(items, moveReadConfigItem(items, fromIndex = -1, toIndex = 1))
        assertEquals(items, moveReadConfigItem(items, fromIndex = 0, toIndex = 9))
    }

    private fun state(
        configuredItems: List<ReadBookButtonConfigItem>,
        isLocalBook: Boolean = true,
        isLocalTxt: Boolean = false,
        isEpub: Boolean = false,
        isNoveliaWebBook: Boolean = false,
    ): ReadBookUiState = ReadBookUiState(
        isLocalBook = isLocalBook,
        isLocalTxt = isLocalTxt,
        isEpub = isEpub,
        isNoveliaWebBook = isNoveliaWebBook,
        menuConfig = ReadMenuConfig(
            titleBarActions = configuredItems.toImmutableList(),
        ),
    )
}
