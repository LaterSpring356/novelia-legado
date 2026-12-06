package io.novelia.app.feature.reader.platform

import io.novelia.app.ui.book.read.ReaderSettingsSnapshotFactory

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.feature.reader.core.model.ReaderElement
import io.novelia.app.feature.reader.core.source.ReaderChapterSourceParser
import io.novelia.app.help.book.BookContent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 专项 C1 桥接冒烟（设备侧）：旧数据模型（Book/BookChapter/BookContent + 分支配置单例）
 * 端到端喂通 Compose 渲染核心的分页管线——ReaderPaginationStyleResolver（读真实
 * ReadBookConfig/ReadConfig/AppConfig + Paint 造字）+ ReaderChapterPaginator。
 *
 * 与 JVM 批量测试（纯状态机）的分工：本测试证明的是"真实 Android 字体度量下能出页"，
 * 这是 C2 内容层切换的前置。故意用纯文本段落绕开 Html 块（paginate 明确报
 * Unsupported("html")，Html 解析属后续里程碑）。
 */
@RunWith(AndroidJUnit4::class)
class ReaderPaginationBridgeSmokeTest {

    @Test
    fun realConfigsAndPaintsPaginatePlainChapterIntoPages() = runBlocking {
        InstrumentationRegistry.getInstrumentation().targetContext // 确保 appCtx 已就绪

        val book = Book(name = "冒烟书", author = "作者", bookUrl = "test://book")
        val chapter = BookChapter(url = "test://ch0", title = "第一章", index = 0, bookUrl = "test://book")
        val paragraphs = List(40) { i -> "第$i 段：这里是可读的正文内容，用于填满多页以验证真实分页。" }
        val content = BookContent(sameTitleRemoved = true, textList = paragraphs, effectiveReplaceRules = null)
        val source = ReaderChapterSourceParser.parse(
            chapterIndex = 0,
            title = chapter.title,
            paragraphs = paragraphs,
            includeTitle = true,
            adaptSpecialStyle = false,
        )
        val style = ReaderPaginationStyleResolver.create(ReaderSettingsSnapshotFactory.create(book))

        val result = paginateReaderChapterSafely {
            ReaderChapterPaginator.paginate(
                book = book,
                chapter = chapter,
                displayTitle = chapter.title,
                content = content,
                source = source,
                revision = 1,
                viewportWidthPx = 1080,
                viewportHeightPx = 1920,
                paginationStyle = style,
                settings = ReaderSettingsSnapshotFactory.create(book),
                highlightRules = emptyList(),
            )
        }

        assertTrue(
            "桥接分页应成功，实际=$result",
            result is ReaderChapterPaginationResult.Success,
        )
        val pages = (result as ReaderChapterPaginationResult.Success).pages
        assertTrue("40 段正文应至少填出 2 页", pages.size >= 2)
        pages.forEach { page ->
            assertEquals(1080, page.widthPx)
            assertEquals(1920, page.heightPx)
            assertTrue("页内容区必须为正高度", page.contentBottomPx > page.contentTopPx)
        }
        assertTrue(
            "首页应含文本元素",
            pages.first().elements.any { it is ReaderElement.Text },
        )

        val batch = collectReaderPaginationBatch(0, listOf(0 to result))
        assertTrue(batch.hasCurrentChapter)
        assertEquals(null, batch.failureReasonFor(0))
    }

    @Test
    fun pageDecorationFactoryBuildsWithBranchConfigs() {
        val pagesResult = runBlocking {
            val book = Book(name = "冒烟书", author = "作者", bookUrl = "test://book")
            val chapter = BookChapter(url = "test://ch0", title = "第一章", index = 0, bookUrl = "test://book")
            val paragraphs = List(10) { "短段落内容 $it" }
            val style = ReaderPaginationStyleResolver.create(ReaderSettingsSnapshotFactory.create(book))
            ReaderChapterPaginator.paginate(
                book = book,
                chapter = chapter,
                displayTitle = chapter.title,
                content = BookContent(true, paragraphs, null),
                source = ReaderChapterSourceParser.parse(0, chapter.title, paragraphs, true, false),
                revision = 1,
                viewportWidthPx = 1080,
                viewportHeightPx = 1920,
                paginationStyle = style,
                settings = ReaderSettingsSnapshotFactory.create(book),
                highlightRules = emptyList(),
            )
        }
        val page = (pagesResult as ReaderChapterPaginationResult.Success).pages.first()

        val settings = ReaderSettingsSnapshotFactory.create()
        val headerExtent = ReaderPageDecorationResolver.headerExtentPx(settings)
        val footerExtent = ReaderPageDecorationResolver.footerExtentPx(settings)
        assertTrue("页眉高度有限", headerExtent.isFinite() && headerExtent >= 0f)
        assertTrue("页脚高度有限", footerExtent.isFinite() && footerExtent >= 0f)

        val decoration = ReaderPageDecorationResolver.create(
            settings = settings,
            bookName = "冒烟书",
            chapterCount = 1,
            page = page,
            chapterPageCount = 2,
            time = "12:34",
            batteryPercent = 66,
            hasBookmark = false,
        )
        assertNotNull(decoration.header)
        assertNotNull(decoration.footer)
    }
}
