package io.novelia.app.domain.usecase

import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.model.webBook.NoveliaWebBook

class GetChapterContentUseCase {

    /**
     * Get TOC for a book. If tocUrl is empty, fetches book info first.
     */
    suspend fun getToc(book: Book): List<BookChapter> {
        if (book.tocUrl.isEmpty()) NoveliaWebBook.getBookInfo(book)
        return NoveliaWebBook.getChapterList(book)
    }

    suspend fun getContent(book: Book, chapter: BookChapter): String =
        NoveliaWebBook.getContent(book, chapter, needSave = false)

    /**
     * Find the chapter index in a new TOC matching the current chapter.
     */
    fun getDurChapterIndex(
        chapterIndex: Int,
        chapterTitle: String,
        toc: List<BookChapter>,
        totalChapterNum: Int = 0,
    ): Int {
        return io.novelia.app.help.book.BookHelp.getDurChapter(
            chapterIndex,
            chapterTitle,
            toc,
            totalChapterNum,
        )
    }
}

