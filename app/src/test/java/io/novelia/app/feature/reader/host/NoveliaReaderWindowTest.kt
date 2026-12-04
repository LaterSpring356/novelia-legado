package io.novelia.app.feature.reader.host

import io.novelia.app.feature.reader.core.model.ReaderPage
import io.novelia.app.feature.reader.core.model.ReaderPageId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * C2 窗口状态机语义（纯 JVM）：翻页移动指针、跨章取邻页、邻章未分页时窗口降级 +
 * pendingLoadChapter 指示补分页、全书首/末拒绝翻页。
 */
class NoveliaReaderWindowTest {

    private fun page(chapter: Int, index: Int) = ReaderPage(
        id = ReaderPageId(chapter, index),
        chapterTitle = "c$chapter",
        text = "t",
        widthPx = 1080,
        heightPx = 2280,
        contentTopPx = 0f,
        contentBottomPx = 2280f,
        elements = emptyList(),
        revision = 1,
    )

    private fun chapters(vararg pageCounts: Int): Map<Int, List<ReaderPage>> =
        pageCounts.indices.associateWith { chapter ->
            List(pageCounts[chapter]) { index -> page(chapter, index) }
        }

    @Test
    fun windowWithinChapterHasBothNeighbors() {
        val host = NoveliaReaderWindow(chapters(5, 5), chapterCount = 2, chapterIndex = 0, pageIndex = 2)
        val window = host.window()
        assertEquals(ReaderPageId(0, 1), window.previous?.id)
        assertEquals(ReaderPageId(0, 2), window.current?.id)
        assertEquals(ReaderPageId(0, 3), window.next?.id)
    }

    @Test
    fun turnNextCrossesIntoNextChapterFirstPage() {
        val host = NoveliaReaderWindow(chapters(3, 4), chapterCount = 2, chapterIndex = 0, pageIndex = 2)
        val window = host.turnNext()!!
        assertEquals(1, host.chapterIndex)
        assertEquals(0, host.pageIndex)
        assertEquals(ReaderPageId(1, 0), window.current?.id)
        // 跨章后邻页：previous=后一章首页时前一页取上一章末页
        assertEquals(ReaderPageId(0, 2), window.previous?.id)
        assertEquals(ReaderPageId(1, 1), window.next?.id)
    }

    @Test
    fun turnPreviousCrossesIntoPreviousChapterLastPage() {
        val host = NoveliaReaderWindow(chapters(3, 4), chapterCount = 2, chapterIndex = 1, pageIndex = 0)
        val window = host.turnPrevious()!!
        assertEquals(0, host.chapterIndex)
        assertEquals(2, host.pageIndex)
        assertEquals(ReaderPageId(0, 2), window.current?.id)
        assertEquals(ReaderPageId(0, 1), window.previous?.id)
        // 下一章首页作为 next（跨回前进方向）
        assertEquals(ReaderPageId(1, 0), window.next?.id)
    }

    @Test
    fun endOfBookRefusesNextTurn() {
        val host = NoveliaReaderWindow(chapters(2), chapterCount = 1, chapterIndex = 0, pageIndex = 1)
        assertFalse(host.canTurnNext())
        assertNull(host.turnNext())
        assertEquals(0, host.chapterIndex)
        assertEquals(1, host.pageIndex)
    }

    @Test
    fun startOfBookRefusesPreviousTurn() {
        val host = NoveliaReaderWindow(chapters(2), chapterCount = 1, chapterIndex = 0, pageIndex = 0)
        assertFalse(host.canTurnPrevious())
        assertNull(host.turnPrevious())
    }

    @Test
    fun unloadedAdjacentChapterDegradesWindowAndRequestsLoad() {
        // 只有第 0 章分页了，第 1 章还没加载
        val host = NoveliaReaderWindow(chapters(2), chapterCount = 3, chapterIndex = 0, pageIndex = 1)
        val window = host.window()
        assertEquals(ReaderPageId(0, 1), window.current?.id)
        assertNull("邻章未分页时 next 槽位应为空", window.next)
        // 翻进未加载章：指针移动、窗口暂空、pendingLoad 指向该章
        val turned = host.turnNext()!!
        assertEquals(1, host.chapterIndex)
        assertNull(turned.current)
        assertEquals(1, host.pendingLoadChapter)
        // 接线层补分页后重建宿主，窗口自然恢复
        val reloaded = NoveliaReaderWindow(chapters(2, 2), chapterCount = 3, chapterIndex = 1, pageIndex = 0)
        assertNull(reloaded.pendingLoadChapter)
        assertEquals(ReaderPageId(1, 0), reloaded.window().current?.id)
        assertEquals(ReaderPageId(1, 1), reloaded.window().next?.id)
    }

    @Test
    fun emptyChapterCountNeverTurns() {
        val host = NoveliaReaderWindow(emptyMap(), chapterCount = 0, chapterIndex = 0, pageIndex = 0)
        assertNull(host.window().current)
        assertFalse(host.canTurnNext())
        assertFalse(host.canTurnPrevious())
    }

    @Test
    fun turnNextWithinChapterAdvancesPointer() {
        val host = NoveliaReaderWindow(chapters(5), chapterCount = 1, chapterIndex = 0, pageIndex = 0)
        assertTrue(host.turnNext()!!.current?.id == ReaderPageId(0, 1))
        assertEquals(0, host.chapterIndex)
        assertEquals(1, host.pageIndex)
    }

    @Test
    fun windowWithinChapterProvidesTheFourthScrollSlot() {
        val host = NoveliaReaderWindow(chapters(5), chapterCount = 1, chapterIndex = 0, pageIndex = 1)

        assertEquals(ReaderPageId(0, 3), host.window().nextPlus?.id)
    }

    @Test
    fun shortNextChapterFallsThroughToFollowingChapterForScrollWindow() {
        val host = NoveliaReaderWindow(
            chapters(2, 1, 2),
            chapterCount = 3,
            chapterIndex = 0,
            pageIndex = 1,
        )

        val window = host.window()
        assertEquals(ReaderPageId(1, 0), window.next?.id)
        assertEquals(ReaderPageId(2, 0), window.nextPlus?.id)
    }

    @Test
    fun nextPlusStaysEmptyWhenNextChapterIsNotPaginated() {
        val host = NoveliaReaderWindow(chapters(2), chapterCount = 3, chapterIndex = 0, pageIndex = 1)

        assertNull(host.window().next)
        assertNull(host.window().nextPlus)
    }
}
