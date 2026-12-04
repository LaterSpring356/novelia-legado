package io.novelia.app.ui.main.novelia.discover

import io.novelia.app.constant.BookType
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.ui.main.bookshelf.BookShelfItem
import io.novelia.app.ui.main.bookshelf.BookUiItem

fun DiscoverSection.toContentKind(): NoveliaContentKind = when (this) {
    DiscoverSection.Web -> NoveliaContentKind.Web
    DiscoverSection.Wenku -> NoveliaContentKind.Wenku
}

/**
 * Map discover API summaries onto bookshelf card models so Discover reuses [BookItem].
 */
fun NoveliaBookSummary.toBookUiItem(section: DiscoverSection): BookUiItem {
    val nav = toBookInfoNav(section)
    return BookShelfItem(
        bookUrl = nav.bookUrl,
        name = nav.name,
        author = nav.author,
        origin = nav.origin,
        originName = NoveliaBookMirror.ORIGIN_NAME,
        coverUrl = nav.coverPath,
        customCoverUrl = null,
        durChapterTitle = status,
        durChapterTime = updatedAt ?: 0L,
        durChapterPos = 0,
        latestChapterTitle = status,
        latestChapterTime = updatedAt ?: 0L,
        lastCheckCount = 0,
        totalChapterNum = total ?: 0,
        durChapterIndex = 0,
        type = BookType.text,
        group = 0L,
        order = 0,
        canUpdate = false,
        intro = summary,
        kind = tags.joinToString(","),
        wordCount = null,
    ).toUiItem()
}

data class NoveliaBookInfoNav(
    val name: String,
    val author: String,
    val bookUrl: String,
    val origin: String,
    val coverPath: String?,
)

fun NoveliaBookSummary.toBookInfoNav(section: DiscoverSection): NoveliaBookInfoNav {
    val kind = section.toContentKind()
    val bookUrl = when (kind) {
        NoveliaContentKind.Web -> {
            val parts = stableId.split(':', limit = 2)
            NoveliaBookMirror.webBookUrl(
                providerId = parts.getOrElse(0) { "" },
                novelId = parts.getOrElse(1) { "" },
            )
        }
        NoveliaContentKind.Wenku -> {
            NoveliaBookMirror.wenkuBookUrl(stableId.removePrefix("wenku:"))
        }
    }
    return NoveliaBookInfoNav(
        name = displayTitle,
        author = authors.joinToString(", "),
        bookUrl = bookUrl,
        origin = NoveliaBookMirror.origin(kind),
        coverPath = cover,
    )
}

