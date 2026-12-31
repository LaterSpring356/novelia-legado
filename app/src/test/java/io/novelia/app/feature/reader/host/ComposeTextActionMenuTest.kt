package io.novelia.app.feature.reader.host

import android.app.Application
import io.novelia.app.data.entities.Book
import io.novelia.app.feature.reader.core.selection.ReaderSelection
import io.novelia.app.feature.reader.core.selection.ReaderSelectionMenuAnchor
import io.novelia.app.ui.book.read.ReadBookIntent
import io.novelia.app.ui.dict.ColorDictGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * 批 2c 选区菜单动作表（JVM/Robolectric 确定性）：9 固定项构建、点击分发到
 * 既有 ReadBookIntent、书签项字段对照 View TextPage.createBookmark 语义
 * （bookText=选中文字、chapterPos=选区 anchor）、动作后必回调 onDismiss。
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ComposeTextActionMenuTest {

    private fun state() = ComposeSelectionMenuState(
        selection = ReaderSelection(chapterIndex = 3, anchor = 120, focus = 260),
        text = "被选中的文字",
        anchor = ReaderSelectionMenuAnchor(50f, 600f, 640f, 200f, 700f),
        chapterTitle = "第三章",
    )

    private fun build(
        onIntent: (ReadBookIntent) -> Unit = {},
        onDismiss: () -> Unit = {},
        externalDictAvailable: Boolean = false,
        externalDictGeometry: ColorDictGeometry? = null,
    ) = buildMenuActions(
        context = RuntimeEnvironment.getApplication(),
        state = state(),
        book = Book(name = "菜单书", author = "作者", bookUrl = "menu://book"),
        onIntent = onIntent,
        onDismiss = onDismiss,
        externalDictAvailable = externalDictAvailable,
        externalDictGeometry = externalDictGeometry,
    )

    /** 按资源 id 取标题（避免硬编码英文串随 locale/文案漂移）。 */
    private fun titleOf(id: Int): String = RuntimeEnvironment.getApplication().getString(id)

    private fun List<MenuAction>.byRes(id: Int) = first { it.title == titleOf(id) }

    @Test
    fun fixedActionsMatchViewMenuTitles() {
        val titles = build().map { it.title }
        // 对照 content_select_action.xml 顺序：replace/copy/bookmark/aloud/dict/edit/
        // search_content/browser/share
        assertTrue("至少 9 固定项，实际=$titles", titles.size >= 9)
        assertEquals(
            listOf(
                titleOf(io.novelia.app.R.string.replace),
                android.R.string.copy.let { RuntimeEnvironment.getApplication().getString(it) },
                titleOf(io.novelia.app.R.string.bookmark),
                titleOf(io.novelia.app.R.string.read_aloud),
                titleOf(io.novelia.app.R.string.dict),
                titleOf(io.novelia.app.R.string.edit),
                titleOf(io.novelia.app.R.string.search_content),
                titleOf(io.novelia.app.R.string.browser),
                titleOf(io.novelia.app.R.string.share),
            ),
            titles.take(9),
        )
    }

    @Test
    fun externalDictActionCarriesSelectionGeometryAndDismisses() {
        val intents = mutableListOf<ReadBookIntent>()
        var dismissed = false
        val geometry = ColorDictGeometry(gravity = 48, height = 500, width = 1080)
        val actions = build(
            onIntent = { intents += it },
            onDismiss = { dismissed = true },
            externalDictAvailable = true,
            externalDictGeometry = geometry,
        )
        actions.byRes(io.novelia.app.R.string.external_dict).run()

        assertTrue("动作后应收起菜单", dismissed)
        val request = intents.single() as ReadBookIntent.RequestExternalDict
        assertEquals("被选中的文字", request.text)
        assertEquals(48, request.gravity)
        assertEquals(500, request.height)
        assertEquals(1080, request.width)
    }

    @Test
    fun bookmarkActionBuildsSelectionBookmarkThenDismisses() {
        val intents = mutableListOf<ReadBookIntent>()
        var dismissed = false
        val actions = build(onIntent = { intents += it }, onDismiss = { dismissed = true })
        actions.byRes(io.novelia.app.R.string.bookmark).run()

        assertTrue("动作后应收起菜单", dismissed)
        val bookmark = (intents.single() as ReadBookIntent.TextActionBookmark).bookmark
        assertEquals(3, bookmark.chapterIndex)
        assertEquals(120, bookmark.chapterPos)
        assertEquals("第三章", bookmark.chapterName)
        assertEquals("被选中的文字", bookmark.bookText)
    }

    @Test
    fun aloudActionCarriesEngineSelectionAnchor() {
        val intents = mutableListOf<ReadBookIntent>()
        build(onIntent = { intents += it }).byRes(io.novelia.app.R.string.read_aloud).run()
        val aloud = intents.single() as ReadBookIntent.TextActionAloud
        assertEquals("被选中的文字", aloud.text)
        assertEquals(120, aloud.chapterPos)
    }

    @Test
    fun aloudLongPressDispatchesSpeakModeToggleIntent() {
        val intents = mutableListOf<ReadBookIntent>()
        val action = build(onIntent = { intents += it })
            .byRes(io.novelia.app.R.string.read_aloud)
        action.onLongClick?.invoke()
        assertEquals(listOf(ReadBookIntent.ToggleContentSelectSpeakMod), intents)
    }

    @Test
    fun textCarryingActionsForwardSelectedText() {
        val intents = mutableListOf<ReadBookIntent>()
        val actions = build(onIntent = { intents += it })
        actions.byRes(io.novelia.app.R.string.replace).run()
        actions.byRes(io.novelia.app.R.string.dict).run()
        actions.byRes(io.novelia.app.R.string.search_content).run()
        assertEquals(
            listOf(
                ReadBookIntent.TextActionReplace("被选中的文字"),
                ReadBookIntent.TextActionDict("被选中的文字"),
                ReadBookIntent.TextActionSearchContent("被选中的文字"),
            ),
            intents,
        )
    }

    @Test
    fun expandSettingControlsCollapsedMenuWithoutLosingActions() {
        val actions = build()

        val collapsed = visibleMenuActions(
            actions = actions,
            expandTextMenu = false,
            showAllActions = false,
            moreTitle = "more",
            backTitle = "back",
            onMore = {},
            onBack = {},
        )
        assertEquals(7, collapsed.size)
        assertEquals(actions.take(6), collapsed.dropLast(1))
        assertEquals("more", collapsed.last().title)

        val expanded = visibleMenuActions(
            actions = actions,
            expandTextMenu = true,
            showAllActions = false,
            moreTitle = "more",
            backTitle = "back",
            onMore = {},
            onBack = {},
        )
        assertEquals(actions, expanded)
    }

    @Test
    fun moreActionExpandsAllActionsAndBackRestoresCollapsedSet() {
        val actions = build()
        var showAll = false
        val more = visibleMenuActions(
            actions, expandTextMenu = false, showAllActions = showAll,
            moreTitle = "more", backTitle = "back",
            onMore = { showAll = true }, onBack = { showAll = false },
        ).last()
        more.run()
        assertTrue(showAll)

        val expanded = visibleMenuActions(
            actions, expandTextMenu = false, showAllActions = showAll,
            moreTitle = "more", backTitle = "back",
            onMore = { showAll = true }, onBack = { showAll = false },
        )
        assertEquals(actions.size + 1, expanded.size)
        expanded.last().run()
        assertEquals(false, showAll)
    }
}
