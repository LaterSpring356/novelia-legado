package io.novelia.app.data.repository

import io.novelia.app.data.entities.BookGroup
import io.novelia.app.domain.model.LocalBookshelfSort
import io.novelia.app.help.book.pinnedFromVariable
import io.novelia.app.model.localBook.LocalBookFileSize
import io.novelia.app.ui.main.bookshelf.BookShelfItem
import io.novelia.app.utils.cnCompare

class BookshelfRepository {
    fun sortBooks(
        list: List<BookShelfItem>,
        group: BookGroup?,
        sort: Int,
        sortOrder: Int,
    ): List<BookShelfItem> {
        val bookSort = LocalBookshelfSort.resolveEffectiveSort(
            groupSort = group?.bookSort ?: -1,
            globalSort = sort,
        )
        val isDescending = sortOrder == 1
        val source = if (bookSort == LocalBookshelfSort.FILE_SIZE) {
            list.map { item ->
                if (item.localFileSize == null) {
                    item.copy(localFileSize = LocalBookFileSize.sizeOf(item))
                } else {
                    item
                }
            }
        } else {
            list
        }

        val sorted = when (bookSort) {
            1 -> source.sortedWith(stableOrder(isDescending) { it.latestChapterTime })

            2 -> {
                val byName = Comparator<BookShelfItem> { o1, o2 ->
                    val result = o1.name.cnCompare(o2.name)
                    if (isDescending) -result else result
                }
                source.sortedWith(byName.thenBy { it.bookUrl })
            }

            3 -> source.sortedWith(stableOrder(isDescending) { it.order })

            LocalBookshelfSort.FILE_SIZE -> source.sortedWith(
                Comparator { left, right ->
                    when {
                        left.localFileSize == null && right.localFileSize == null ->
                            left.bookUrl.compareTo(right.bookUrl)
                        left.localFileSize == null -> 1
                        right.localFileSize == null -> -1
                        left.localFileSize != right.localFileSize -> {
                            val result = left.localFileSize.compareTo(right.localFileSize)
                            if (isDescending) -result else result
                        }
                        else -> left.bookUrl.compareTo(right.bookUrl)
                    }
                }
            )

            else -> source.sortedWith(stableOrder(isDescending) { it.durChapterTime })
        }
        return sorted.sortedBy { !pinnedFromVariable(it.variable) }
    }

    /**
     * Cloud mirror rows can be replaced during refresh, so the DAO's row order is not stable.
     * Use the immutable book URL to keep equal sort keys deterministic across reinsertions.
     */
    private fun <T : Comparable<T>> stableOrder(
        descending: Boolean,
        selector: (BookShelfItem) -> T,
    ): Comparator<BookShelfItem> = Comparator { o1, o2 ->
        val result = selector(o1).compareTo(selector(o2))
        if (result != 0) {
            if (descending) -result else result
        } else {
            o1.bookUrl.compareTo(o2.bookUrl)
        }
    }
}