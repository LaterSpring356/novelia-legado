package io.novelia.app.model.cache

import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.coroutine.Coroutine
import io.novelia.app.model.webBook.NoveliaWebBook
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.sync.Semaphore
import kotlin.coroutines.CoroutineContext

class CacheDownloadRepository {

    fun getChapter(bookUrl: String, index: Int): BookChapter? {
        return appDb.bookChapterDao.getChapter(bookUrl, index)
    }

    fun hasImageContent(book: Book, chapter: BookChapter): Boolean {
        return BookHelp.hasImageContent(book, chapter)
    }

    fun hasContent(book: Book, chapter: BookChapter): Boolean {
        return BookHelp.hasContent(book, chapter)
    }

    fun saveCachedImagesTask(
        scope: CoroutineScope,
        context: CoroutineContext,
        book: Book,
        chapter: BookChapter,
        start: CoroutineStart = CoroutineStart.LAZY,
    ): Coroutine<Unit> {
        return Coroutine.async(scope, context, start = start, executeContext = context) {
            val content = BookHelp.getContent(book, chapter)
            // 与上游 80d6c830e 对齐：有插图下载失败时判为任务失败，
            // 走重试路径，避免章节被标为已缓存但图片缺失
            if (content != null && BookHelp.saveImages(book, chapter, content, 1) > 0) {
                throw CacheImageException(chapter.title)
            }
        }
    }

    class CacheImageException(chapterTitle: String?) :
        Exception("章节 ${chapterTitle ?: ""} 插图缓存失败")

    fun downloadContentTask(
        scope: CoroutineScope,
        book: Book,
        chapter: BookChapter,
        context: CoroutineContext,
        start: CoroutineStart = CoroutineStart.LAZY,
        executeContext: CoroutineContext = context,
        semaphore: Semaphore? = null,
    ): Coroutine<String> {
        return Coroutine.async(
            scope = scope,
            context = context,
            start = start,
            executeContext = executeContext,
            semaphore = semaphore,
        ) { NoveliaWebBook.getContent(book, chapter) }
    }

    fun cacheContentTask(
        scope: CoroutineScope,
        book: Book,
        chapter: BookChapter,
        context: CoroutineContext,
        start: CoroutineStart = CoroutineStart.LAZY,
        executeContext: CoroutineContext = context,
    ): Coroutine<String> {
        return Coroutine.async(
            scope = scope,
            context = context,
            start = start,
            executeContext = executeContext,
        ) {
            NoveliaWebBook.getContent(book, chapter)
        }
    }

    suspend fun downloadContentAwait(
        book: Book,
        chapter: BookChapter,
    ): String {
        return NoveliaWebBook.getContent(book, chapter)
    }
}

