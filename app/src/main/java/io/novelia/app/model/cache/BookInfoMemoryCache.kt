package io.novelia.app.model.cache

import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.help.book.isWebFile
import java.util.LinkedHashMap

/**
 * 未加架书详情页的进程级内存缓存。
 *
 * - 书架书走 DB 持久化缓存，不进这里。
 * - 缓存未加架书的 Book 快照 + 目录快照（含 Novelia 云书），
 *   避免短时间反复进入同一详情页时重复发起网络请求。
 * - 进程生命周期内不按时间过期，仅手动 [invalidate] 或 [clear]。
 */
class BookInfoMemoryCache(
    private val maxSize: Int = 16,
) {

    /** 缓存条目：Book 快照 + 目录快照（目录可能为空表示尚未拉取过） */
    private data class Entry(
        val book: Book,
        val chapters: List<BookChapter>?,
    )

    private val cache = object : LinkedHashMap<String, Entry>(maxSize, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, Entry>): Boolean {
            return size > maxSize
        }
    }

    @Synchronized
    fun get(bookUrl: String): CachedBookInfo? {
        val entry = cache[bookUrl] ?: return null
        return CachedBookInfo(
            book = entry.book.copy().also { snapshot ->
                snapshot.infoHtml = entry.book.infoHtml
                snapshot.tocHtml = entry.book.tocHtml
                snapshot.downloadUrls = entry.book.downloadUrls
            },
            chapters = entry.chapters?.map { it.copy() },
        )
    }

    @Synchronized
    fun putBook(book: Book) {
        if (!shouldCache(book)) return
        val existing = cache[book.bookUrl]
        val snapshot = book.copy().also { snapshot ->
            snapshot.infoHtml = book.infoHtml
            snapshot.tocHtml = book.tocHtml
            snapshot.downloadUrls = book.downloadUrls
        }
        cache[book.bookUrl] = Entry(
            book = snapshot,
            chapters = existing?.chapters,
        )
    }

    @Synchronized
    fun putChapters(bookUrl: String, chapters: List<BookChapter>) {
        val existing = cache[bookUrl] ?: return
        cache[bookUrl] = existing.copy(chapters = chapters.map { it.copy() })
    }

    @Synchronized
    fun invalidate(bookUrl: String) {
        cache.remove(bookUrl)
    }

    @Synchronized
    fun clear() {
        cache.clear()
    }

    private fun shouldCache(book: Book): Boolean {
        if (book.bookUrl.isEmpty()) return false
        if (book.isWebFile) return false
        return true
    }
}

/** 缓存命中后返回的快照，chapters 为 null 表示缓存里没有目录数据 */
data class CachedBookInfo(
    val book: Book,
    val chapters: List<BookChapter>?,
)
