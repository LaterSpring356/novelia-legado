package io.novelia.app.feature.reader.platform

import io.novelia.app.ui.book.read.ReaderSettingsSnapshotFactory

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.feature.reader.ReaderCanvasSurface
import io.novelia.app.feature.reader.core.gesture.ReaderTapActionGrid
import io.novelia.app.feature.reader.core.model.ReaderElement
import io.novelia.app.feature.reader.core.model.ReaderPage
import io.novelia.app.feature.reader.core.model.ReaderPageWindow
import io.novelia.app.feature.reader.core.source.ReaderChapterSourceParser
import io.novelia.app.feature.reader.core.transition.ReaderPageTurnSpeed
import io.novelia.app.feature.reader.core.transition.ReaderTransitionMode
import io.novelia.app.feature.reader.core.transition.ReaderTurnDirection
import io.novelia.app.help.book.BookContent
import io.novelia.app.ui.config.readConfig.ReadConfig
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 专项 C1d 可视化渲染证明：真实桥接管线（配置单例+Android Paint+分页器）产出的页，
 * 喂进真实 `ReaderCanvasSurface` 渲染，抓帧存 PNG 供人工目检——验收计划里
 * 「调试页正确分页、字体/行距正确」的像素证据，不依赖 MainRoute 接线（避开 nav WIP）。
 */
@RunWith(AndroidJUnit4::class)
class ReaderCanvasRenderCaptureTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var window: ReaderPageWindow

    @Test
    fun bridgePagesRenderOnCanvasAndPngIsCaptured() {
        runBlocking { buildWindow() }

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
                onPreviousPage = { null },
                onNextPage = { null },
                onPageBoundaryReached = { _: ReaderTurnDirection -> },
                hasNextChapter = { true },
                hasPreviousChapter = { false },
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
                externalPageTurns = emptyFlow(),
                externalSelectionCancels = emptyFlow(),
                externalSelections = emptyFlow(),
                onVisibleBodyTextPositionProvider = {},
            )
        }
        composeRule.waitForIdle()

        val captured: Bitmap = composeRule
            .onRoot()
            .captureToImage()
            .asAndroidBitmap()
        assertTrue("抓帧尺寸应为正", captured.width > 0 && captured.height > 0)

        // 非背景色像素占比>1%：证明文本真的画出来了，而不是纯色画布
        var nonBg = 0
        val total = captured.width * captured.height
        val bg = 0xFFEEEEEE.toInt()
        val step = 4
        outer@ for (y in 0 until captured.height step step) {
            for (x in 0 until captured.width step step) {
                if (captured.getPixel(x, y) != bg) {
                    nonBg++
                    if (nonBg * step * step * 100 / total >= 1) break@outer
                }
            }
        }
        assertTrue(
            "文本像素占比过低(${nonBg * step * step * 100f / total}%)，疑似未渲染",
            nonBg * step * step * 100 / total >= 1,
        )

        val out = File(
            InstrumentationRegistry.getInstrumentation().targetContext
                .getExternalFilesDir(null), "reader_canvas_page0.png",
        )
        FileOutputStream(out).use { captured.compress(Bitmap.CompressFormat.PNG, 100, it) }
        android.util.Log.i("ReaderCanvasCapture", "saved=${out.absolutePath} ${captured.width}x${captured.height}")
    }

    private suspend fun buildWindow() {
        val book = Book(name = "渲染冒烟", author = "作者", bookUrl = "render://book")
        val chapter = BookChapter(
            url = "render://ch0", title = "第一章 起风了", index = 0, bookUrl = "render://book",
        )
        val paragraphs = List(60) { i ->
            "第${i + 1}段：" + "风过了，树还在摇；云走了，天还是那么高。这是用于验证排版、行距与字体的中文正文样本。"
        }
        val source = ReaderChapterSourceParser.parse(0, chapter.title, paragraphs, true, false)
        val style = ReaderPaginationStyleResolver.create(ReaderSettingsSnapshotFactory.create(book))
        val result = ReaderChapterPaginator.paginate(
            book = book,
            chapter = chapter,
            displayTitle = chapter.title,
            content = BookContent(true, paragraphs, null),
            source = source,
            revision = 1,
            viewportWidthPx = 1080,
            viewportHeightPx = 2280,
            paginationStyle = style,
            settings = ReaderSettingsSnapshotFactory.create(book),
            highlightRules = emptyList(),
        )
        val pages: List<ReaderPage> =
            (result as ReaderChapterPaginationResult.Success).pages
        assertTrue("至少两页用于窗口渲染", pages.size >= 2)
        assertTrue("当前页应含文本元素", pages[0].elements.any { it is ReaderElement.Text })
        window = ReaderPageWindow(current = pages[0], next = pages[1])
    }
}
