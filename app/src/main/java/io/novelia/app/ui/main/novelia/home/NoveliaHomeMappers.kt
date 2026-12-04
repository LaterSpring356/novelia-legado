package io.novelia.app.ui.main.novelia.home

import io.novelia.app.domain.model.HomeReadingBook
import io.novelia.app.ui.main.bookshelf.BookShelfItem
import io.novelia.app.ui.main.home.HomeRecentBookUi

fun HomeReadingBook.toShelfItem(): BookShelfItem = BookShelfItem(
    bookUrl = bookUrl.orEmpty(),
    name = name,
    author = author,
    origin = origin.orEmpty(),
    originName = originName,
    coverUrl = coverPath,
    customCoverUrl = null,
    durChapterTitle = chapterTitle,
    durChapterTime = 0L,
    durChapterPos = durChapterPos,
    latestChapterTitle = latestChapterTitle,
    latestChapterTime = latestChapterTime,
    lastCheckCount = 0,
    totalChapterNum = totalChapterNum,
    durChapterIndex = durChapterIndex,
    type = type,
    group = 0L,
    order = 0,
    kind = kind,
    variable = variable,
)

fun HomeReadingBook.toRecentUi(): HomeRecentBookUi = HomeRecentBookUi(
    bookUrl = bookUrl,
    name = name,
    author = author,
    origin = origin,
    coverPath = coverPath,
    chapterTitle = chapterTitle,
    chapterProgress = chapterProgress,
)