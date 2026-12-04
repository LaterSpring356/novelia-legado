package io.novelia.app.feature.reader.host

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.R
import io.novelia.app.constant.BookType
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.feature.reader.host.ComposeReaderEngine
import io.novelia.app.feature.reader.host.ComposeReaderSession
import io.novelia.app.feature.reader.host.NoveliaComposeReaderScreen
import io.novelia.app.ui.book.read.ReaderLayoutMode
import io.novelia.app.ui.book.read.ReaderRenderUiState
import io.novelia.app.feature.reader.core.model.ReaderPadding
import io.novelia.app.ui.theme.AppTheme
import io.novelia.performance.DevicePerformanceTier
import io.novelia.performance.PreloadEnvironment
import io.novelia.performance.PreloadMode
import io.novelia.performance.PreloadPolicyResolver
import io.novelia.app.help.book.BookHelp
import io.novelia.app.model.ReadBook
import io.novelia.app.ui.book.read.ReaderSettingsSnapshotFactory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * C2b 活接线端到端证明（设备侧）：播种一本在线文字书+章节，直接组合真实的
 * [NoveliaComposeReaderScreen]（ComposeReaderEngine 内容链 + NoveliaReaderWindow +
 * ReaderCanvasSurface 全栈），验证引擎 bootstrap 出页、画面渲染出文本像素。
 *
 * 这是门控开启后阅读页的完整渲染路径；关时该 composable 不被组合（ReadBookRouteScreen
 * 走 else 分支），现役 View 路径零影响。finally 清播种数据。
 */
@RunWith(AndroidJUnit4::class)
class ComposeReaderScreenE2eTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val bookUrl = "e2e://c2b-book"

    @Test
    fun entryWithoutReaderSessionShowsLoadingLabel() {
        val book = Book(
            name = "入口加载提示",
            author = "作者",
            bookUrl = "e2e://entry-loading",
            origin = "e2e://origin",
            type = BookType.text,
        )
        val loadingText = InstrumentationRegistry.getInstrumentation()
            .targetContext.getString(R.string.data_loading)
        composeRule.setContent {
            AppTheme {
                NoveliaComposeReaderScreen(
                    composeReaderSession = null,
                    readerRenderState = ReaderRenderUiState(),
                    book = book,
                    onIntent = {},
                )
            }
        }
        composeRule.onNodeWithText(loadingText).assertIsDisplayed()
    }

    @Test
    fun seededBookRendersThroughLiveScreenStack() {
        val book = Book(
            name = "端到端书", author = "作者", bookUrl = bookUrl,
            origin = "e2e://origin", type = BookType.text,
        )
        val html = buildString {
            append("<h1>第一章</h1>")
            for (i in 1..50) {
                append("<p>第").append(i).append("段：端到端渲染验证，风过了树还在摇，云走了天还是那么高。</p>")
            }
        }
        val chapters = (0..1).map { index ->
            BookChapter(
                url = "e2e://ch$index", title = "第${index + 1}章", baseUrl = bookUrl,
                bookUrl = bookUrl, index = index,
            )
        }
        try {
            appDb.bookDao.insert(book)
            appDb.bookChapterDao.insert(*chapters.toTypedArray())
            runBlocking {
                chapters.forEach { BookHelp.saveText(book, it, html) }
            }
            ReadBook.book = book
            ReadBook.durChapterIndex = 0
            ReadBook.durChapterPos = 0

            val settings = ReaderSettingsSnapshotFactory.create(book)
            val preloadPolicy = PreloadPolicyResolver.resolve(
                mode = PreloadMode.BALANCED,
                environment = PreloadEnvironment(
                    tier = DevicePerformanceTier.STANDARD,
                    meteredNetwork = false,
                    powerSaveMode = false,
                ),
                allowMeteredNetworkPrefetch = false,
            )
            val engine = ComposeReaderEngine(
                book = book,
                viewportWidthPx = 1080,
                viewportHeightPx = 2280,
                contentPadding = ReaderPadding(),
                layoutMode = ReaderLayoutMode.PAGED,
                settings = settings,
                preloadPolicy = preloadPolicy,
            )
            val firstWindow = runBlocking { engine.bootstrap() } ?: error("bootstrap returned null")
            val session = ComposeReaderSession(
                engine = engine,
                bookUrl = book.bookUrl,
                widthPx = 1080,
                heightPx = 2280,
                contentPadding = ReaderPadding(),
                layoutMode = ReaderLayoutMode.PAGED,
                preloadPolicy = preloadPolicy,
            )
            val readerRenderState = ReaderRenderUiState(pageWindow = firstWindow)
            val ready = java.util.concurrent.CountDownLatch(1)
            composeRule.setContent {
                // 真实路由在 MainActivity 的 AppTheme 下组合（提供 LegadoTheme 的 ColorScheme）
                AppTheme {
                    NoveliaComposeReaderScreen(
                        composeReaderSession = session,
                        readerRenderState = readerRenderState,
                        book = book,
                        onIntent = {},
                        onWindow = { if (it.current != null) ready.countDown() },
                    )
                }
            }
            // 引擎 bootstrap 走 IO 协程，waitForIdle 不覆盖——显式等待首帧窗口
            assertTrue("引擎应在 15s 内 bootstrap 出页", ready.await(15, java.util.concurrent.TimeUnit.SECONDS))
            composeRule.waitForIdle()

            val captured: Bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
            assertTrue("抓帧尺寸应为正", captured.width > 0 && captured.height > 0)
            // 暗色像素（正文墨色）占比>0.5% 证明引擎出页且文本已绘制
            var dark = 0
            val total = captured.width * captured.height
            val step = 4
            outer@ for (y in 0 until captured.height step step) {
                for (x in 0 until captured.width step step) {
                    val pixel = captured.getPixel(x, y)
                    val luminance = (
                        android.graphics.Color.red(pixel) * 3 +
                            android.graphics.Color.green(pixel) * 6 +
                            android.graphics.Color.blue(pixel)
                        ) / 10
                    if (luminance < 128) {
                        dark++
                        if (dark * step * step * 100 / total >= 1) break@outer
                    }
                }
            }
            assertTrue(
                "文本像素占比过低(${dark * step * step * 100f / total}%)，疑似引擎未出页",
                dark * step * step * 100 / total >= 1,
            )
        } finally {
            runCatching { chapters.forEach { BookHelp.delContent(book, it) } }
            runCatching { appDb.bookChapterDao.delByBook(bookUrl) }
            runCatching { appDb.bookDao.delete(book) }
            runCatching { ReadBook.book = null }
            runCatching { ReadBook.composeDurPageIndex = null }
        }
    }

    /**
     * 引擎翻页同步契约（canvas onNextPage 消费返回值驱动动画）：turnSync 当帧返回
     * 推进后的窗口并持久化位置；跨入未分页章时 settle 补分页后窗口收口。
     */
    @Test
    fun engineTurnSyncReturnsAdvancedWindowAndPersistsPosition() {
        val book = Book(
            name = "契约书", author = "作者", bookUrl = bookUrl,
            origin = "e2e://origin", type = BookType.text,
        )
        val html = buildString {
            for (i in 1..80) {
                append("<p>第").append(i).append("段：同步契约验证正文样本，风过了树还在摇云走了天还是那么高。</p>")
            }
        }
        val chapters = (0..1).map { index ->
            BookChapter(
                url = "e2e://ch$index", title = "第${index + 1}章", baseUrl = bookUrl,
                bookUrl = bookUrl, index = index,
            )
        }
        try {
            appDb.bookDao.insert(book)
            appDb.bookChapterDao.insert(*chapters.toTypedArray())
            runBlocking { chapters.forEach { BookHelp.saveText(book, it, html) } }
            ReadBook.book = book
            ReadBook.durChapterIndex = 0
            ReadBook.durChapterPos = 0

            runBlocking {
                val engine = io.novelia.app.feature.reader.host.ComposeReaderEngine(
                    book, 1080, 2280,
                    settings = ReaderSettingsSnapshotFactory.create(book),
                )
                val first = engine.bootstrap()
                assertTrue("bootstrap 应出页", first?.current != null)
                val startPos = ReadBook.durChapterPos

                val turned = requireNotNull(engine.turnSync(next = true)) { "turnSync 应返回窗口" }
                assertTrue("turnSync 必须同步返回推进后的窗口", turned.current != null)
                assertTrue(
                    "翻页后位置应持久化推进（$startPos→${ReadBook.durChapterPos}）",
                    ReadBook.durChapterPos > startPos,
                )
                // C5-P1 页序号兜底：门控开时 durPageIndex 不再恒 0，章节数同步
                val turnedPage = turned.current!!
                assertEquals(turnedPage.id.pageIndex, ReadBook.composeDurPageIndex)
                assertEquals(turnedPage.id.pageIndex, ReadBook.durPageIndex)
                assertEquals(2, ReadBook.chapterSize)
                engine.settle()?.let { assertTrue("settle 窗口仍有效", it.current != null) }
            }
        } finally {
            runCatching { chapters.forEach { BookHelp.delContent(book, it) } }
            runCatching { appDb.bookChapterDao.delByBook(bookUrl) }
            runCatching { appDb.bookDao.delete(book) }
            runCatching { ReadBook.book = null }
            runCatching { ReadBook.composeDurPageIndex = null }
        }
    }
}
