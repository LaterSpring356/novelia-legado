package io.novelia.app.feature.reader.host

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.novelia.app.constant.BookType
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.help.book.BookHelp
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 实机调试播种（仅手动通过 am instrument 执行，不进回归套件）：
 * 向 debug 包播种一本书（正文落缓存，第 2 章超长供流式观察，第 1 章含链接+图片
 * 供链接点击/图片点击/长按验证）。
 * **不清**理数据——播种后留给人工 UI 调试。重复执行幂等（先删后播）。
 */
@RunWith(AndroidJUnit4::class)
class SeedDebugDeviceTest {

    private val bookUrl = "debug://manual-book"

    @Test
    fun seed() {
        runBlocking { doSeed() }
    }

    private suspend fun doSeed() {
        // 旧数据清理（幂等）
        runCatching { appDb.bookChapterDao.delByBook(bookUrl) }
        runCatching { appDb.bookDao.getBook(bookUrl)?.let { appDb.bookDao.delete(it) } }

        val book = Book(
            name = "实机调试书", author = "作者", bookUrl = bookUrl,
            origin = "loc_book", type = 0,
        )
        val chapters = (0..2).map { index ->
            BookChapter(
                url = "debug://ch$index", title = "第${index + 1}章 实机验证", baseUrl = bookUrl,
                bookUrl = bookUrl, index = index,
            )
        }
        appDb.bookDao.insert(book)
        appDb.bookChapterDao.insert(*chapters.toTypedArray())

        fun body(chapter: Int, count: Int) = buildString {
            for (i in 1..count) {
                append("<p>第").append(chapter + 1).append("章第").append(i).append("段：")
                append("实机调试正文样本，风过了树还在摇，云走了天还是那么高。")
                if (i == 3) {
                    // 链接（链接点击验证）
                    append("<a href=\"https://www.example.com/\">示例链接</a>")
                }
                if (i == 5) {
                    // 图片（图片点击/长按验证）
                    append("<img src=\"https://httpbin.org/image/png\">")
                }
                append("</p>")
            }
        }
        // 第 1 章常规长度；第 2 章超长（流式观察）；第 3 章短章（跨章连读）
        BookHelp.saveText(book, chapters[0], body(0, 40))
        BookHelp.saveText(book, chapters[1], body(1, 400))
        BookHelp.saveText(book, chapters[2], body(2, 12))
        android.util.Log.i("SeedDebugDevice", "seeded book=$bookUrl chapters=${chapters.size}")
    }
}
