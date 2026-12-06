package io.novelia.app.feature.reader.platform

import io.novelia.app.ui.book.read.ReaderSettingsSnapshotFactory

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.novelia.app.constant.BookType
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.feature.reader.core.model.ReaderElement
import io.novelia.app.feature.reader.core.model.ReaderPageWindow
import io.novelia.app.feature.reader.core.source.ReaderChapterSourceParser
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.ContentProcessor
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.ui.config.readConfig.ReadConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * C2b 内容链集成证明（设备侧）：用真实 `BookHelp.getContent → ContentProcessor.getContent
 * → getDisplayTitle → ReaderChapterSourceParser → ReaderChapterPaginator` 全链路
 * 喂桥分页——证明宿主接线要走的**真实内容链**（非合成段落）能喂通渲染核心。
 *
 * 播种一本在线文字书（正文落 .nb 缓存）+ 若干章节，跑完后清理，不污染用户数据。
 */
@RunWith(AndroidJUnit4::class)
class ReaderContentChainTest {

    private val bookUrl = "chain://c2b-book"

    @Test
    fun realContentChainPaginatesSeededChapter() = runBlocking {
        val html = buildString {
            append("<h1>第一章</h1>")
            for (i in 1..40) {
                append("<p>第").append(i).append("段：真实内容链验证，风过了树还在摇，云走了天还是那么高。</p>")
            }
        }
        val book = Book(
            name = "内容链书", author = "作者", bookUrl = bookUrl,
            origin = "chain://origin", type = BookType.text,
        )
        val chapter = BookChapter(
            url = "chain://ch0", title = "第一章", baseUrl = bookUrl,
            bookUrl = bookUrl, index = 0,
        )
        try {
            appDb.bookDao.insert(book)
            appDb.bookChapterDao.insert(chapter)
            // 走真实缓存落盘路径（在线文字书），getContent 才读得到
            BookHelp.saveText(book, chapter, html)

            val raw = BookHelp.getContent(book, chapter)
            assertTrue("getContent 应命中刚落的 .nb 缓存", !raw.isNullOrBlank())

            val processor = ContentProcessor.get(book.name, book.origin)
            val displayTitle = chapter.getDisplayTitle(
                processor.getTitleReplaceRules(), book.getUseReplaceRule(),
            )
            val processed = processor.getContent(book, chapter, raw!!, includeTitle = false)
            val source = ReaderChapterSourceParser.parse(
                chapterIndex = 0,
                title = displayTitle,
                paragraphs = processed.textList,
                includeTitle = ReadBookConfig.titleMode != 2 || chapter.isVolume || processed.textList.isEmpty(),
                adaptSpecialStyle = ReadConfig.adaptSpecialStyle,
            )
            val result = ReaderChapterPaginator.paginate(
                book = book,
                chapter = chapter,
                displayTitle = displayTitle,
                content = processed,
                source = source,
                revision = 1,
                viewportWidthPx = 1080,
                viewportHeightPx = 2280,
                paginationStyle = ReaderPaginationStyleResolver.create(ReaderSettingsSnapshotFactory.create(book)),
                settings = ReaderSettingsSnapshotFactory.create(book),
                highlightRules = appDb.highlightRuleDao.getEnabled(),
            )
            assertTrue(
                "真实内容链应分页成功，实际=$result",
                result is ReaderChapterPaginationResult.Success,
            )
            val pages = (result as ReaderChapterPaginationResult.Success).pages
            assertTrue("40 段正文应出多页", pages.size >= 2)
            assertTrue(
                "页内应含文本元素（HTML 已解析为正文）",
                pages.first().elements.any { it is ReaderElement.Text },
            )
            // 窗口装配可用（宿主接线直接复用）
            val window = ReaderPageWindow(current = pages.first(), next = pages.getOrNull(1))
            assertTrue(window.current != null)
        } finally {
            runCatching { BookHelp.delContent(book, chapter) }
            runCatching { appDb.bookChapterDao.delByBook(bookUrl) }
            runCatching { appDb.bookDao.delete(book) }
        }
    }
}
