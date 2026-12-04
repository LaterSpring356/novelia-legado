package io.novelia.app.feature.reader.platform

import io.novelia.app.ui.book.read.ReaderSettingsSnapshotFactory

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.feature.reader.ReaderCanvasSurface
import io.novelia.app.feature.reader.core.gesture.ReaderTapActionGrid
import io.novelia.app.feature.reader.core.model.ReaderPage
import io.novelia.app.feature.reader.core.model.ReaderPageWindow
import io.novelia.app.feature.reader.core.source.ReaderChapterSourceParser
import io.novelia.app.feature.reader.core.transition.ReaderPageTurnSpeed
import io.novelia.app.feature.reader.core.transition.ReaderTransitionMode
import io.novelia.app.feature.reader.core.transition.ReaderTurnDirection
import io.novelia.app.feature.reader.host.NoveliaReaderWindow
import io.novelia.app.help.book.BookContent
import io.novelia.app.ui.config.readConfig.ReadConfig
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * C2 翻页闭环设备侧证明：`NoveliaReaderWindow`（C2a 状态机）驱动真实
 * `ReaderCanvasSurface`——章内翻页与跨章翻页经 `externalPageTurns` 触发后，
 * 窗口 current.id 前进、抓帧像素变化。这是 C2b 活接线唯一未验证的技术未知项；
 * 现役 View 路径零改动，真机三路径回归仍属 C2b 门控后的验收。
 */
@RunWith(AndroidJUnit4::class)
class ReaderTurnLoopTest {

    @get:Rule
    val composeRule = createComposeRule()

    private suspend fun paginate(chapter: Int, paragraphs: List<String>): List<ReaderPage> {
        val book = Book(name = "翻页冒烟", author = "作者", bookUrl = "turn://book")
        val entity = BookChapter(
            url = "turn://ch$chapter", title = "第${chapter + 1}章", index = chapter, bookUrl = "turn://book",
        )
        val source = ReaderChapterSourceParser.parse(chapter, entity.title, paragraphs, true, false)
        val result = ReaderChapterPaginator.paginate(
            book = book, chapter = entity, displayTitle = entity.title,
            content = BookContent(true, paragraphs, null), source = source, revision = 1,
            viewportWidthPx = 1080, viewportHeightPx = 2280,
            paginationStyle = ReaderPaginationStyleResolver.create(ReaderSettingsSnapshotFactory.create(book)),
            settings = ReaderSettingsSnapshotFactory.create(book),
            highlightRules = emptyList(),
        )
        return (result as ReaderChapterPaginationResult.Success).pages
    }

    @Test
    fun windowDrivenCanvasTurnsAcrossChapters() {
        fun para(chapter: Int) = (0..40).map { i ->
            "第${chapter + 1}章第${i + 1}段：跨章翻页验证正文样本，风过了树还在摇云走了天还是那么高。"
        }
        val chapters: Map<Int, List<ReaderPage>> = runBlocking {
            mapOf(0 to paginate(0, para(0)), 1 to paginate(1, para(1)))
        }
        assertTrue("每章应多页", chapters.getValue(0).size >= 2 && chapters.getValue(1).size >= 2)
        val host = NoveliaReaderWindow(chapters, chapterCount = 2, chapterIndex = 0, pageIndex = 0)

        val turns = MutableSharedFlow<ReaderTurnDirection>(extraBufferCapacity = 8)
        var window by mutableStateOf(host.window())
        composeRule.setContent {
            ReaderCanvasSurface(
                hostPages = window,
                transitionMode = ReaderTransitionMode.COVER,
                pageTurnSpeed = ReaderPageTurnSpeed.Default,
                backgroundColor = Color(0xFFEEEEEE),
                backgroundImage = null,
                backgroundRevision = 0,
                backgroundImageAlpha = 1f,
                selectionColor = Color(0x403388FF),
                textAccentColor = Color(0xFF3E6D9E),
                autoPageIndicatorColor = Color(0xFF3388FF),
                onPreviousPage = { host.turnPrevious()?.also { window = it } },
                onNextPage = { host.turnNext()?.also { window = it } },
                onPageBoundaryReached = {},
                hasNextChapter = { host.canTurnNext() },
                hasPreviousChapter = { host.canTurnPrevious() },
                onToggleMenu = {},
                onToggleBookmark = {},
                swipeToBookmarkEnabled = false,
                hasBookmarkOnCurrentPage = { false },
                cachedImage = { null },
                loadImage = { null },
                autoPageActive = false,
                autoPagePaused = false,
                autoReadSpeedSeconds = 10,
                isEInkMode = false,
                onAutoPageStop = {},
                onShowSelectionMenu = { _, _, _ -> },
                onDismissSelectionMenu = {},
                onElementClick = { false },
                onElementLongPress = { _, _, _ -> false },
                selectionEnabled = true,
                selectionHapticsEnabled = false,
                tapActionGrid = ReaderTapActionGrid.fromLegacyValues(
                    ReadConfig.clickActionTL, ReadConfig.clickActionTC, ReadConfig.clickActionTR,
                    ReadConfig.clickActionML, ReadConfig.clickActionMC, ReadConfig.clickActionMR,
                    ReadConfig.clickActionBL, ReadConfig.clickActionBC, ReadConfig.clickActionBR,
                ),
                onTapAction = {},
                onReaderInteraction = {},
                configuredTouchSlopPx = 0,
                noAnimationScrollPage = false,
                externalPageTurns = turns,
                externalSelectionCancels = kotlinx.coroutines.flow.emptyFlow(),
                externalSelections = kotlinx.coroutines.flow.emptyFlow(),
                onVisibleBodyTextPositionProvider = {},
            )
        }
        composeRule.waitForIdle()
        assertEquals(0, host.chapterIndex)
        assertEquals(0, host.pageIndex)
        val firstFrame = composeRule.onRoot().captureToImage().asAndroidBitmap()

        // 章内翻页
        turns.tryEmit(ReaderTurnDirection.NEXT)
        composeRule.waitForIdle()
        assertEquals("章内翻页应前进 pageIndex", 1, host.pageIndex)
        assertEquals(0, host.chapterIndex)

        // 一路翻到跨入第二章
        var guard = 0
        while (host.chapterIndex == 0 && guard++ < 400) {
            turns.tryEmit(ReaderTurnDirection.NEXT)
            composeRule.waitForIdle()
        }
        assertEquals("应跨入第二章", 1, host.chapterIndex)
        val crossFrame = composeRule.onRoot().captureToImage().asAndroidBitmap()
        // 两章正文仅章号数字不同（墨量相同），因此比较「采样像素差异数」而非墨量/中心点
        var diff = 0
        for (y in 0 until minOf(firstFrame.height, crossFrame.height) step 4) {
            for (x in 0 until minOf(firstFrame.width, crossFrame.width) step 4) {
                if (firstFrame.getPixel(x, y) != crossFrame.getPixel(x, y)) diff++
            }
        }
        assertTrue("跨章后画面应有差异像素（实得 $diff）", diff > 5)

        // 回翻：第二章首页 → 第一章末页（动画期内的拒绝需重试）
        var backGuard = 0
        while (host.chapterIndex == 1 && backGuard++ < 20) {
            turns.tryEmit(ReaderTurnDirection.PREVIOUS)
            composeRule.waitForIdle()
        }
        assertEquals("回翻应跨回第一章", 0, host.chapterIndex)
        assertEquals("回翻应落在第一章末页", chapters.getValue(0).size - 1, host.pageIndex)
    }
}
