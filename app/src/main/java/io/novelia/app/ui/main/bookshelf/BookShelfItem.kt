package io.novelia.app.ui.main.bookshelf

import androidx.compose.runtime.Stable
import io.novelia.app.constant.BookType
import io.novelia.app.data.entities.Book
import io.novelia.app.domain.model.PrivateAccessState
import io.novelia.app.help.book.pinnedFromVariable
import io.novelia.app.utils.splitNotBlank
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.max

@Stable
data class BookShelfItem(
    val bookUrl: String,
    val name: String,
    val author: String,
    val origin: String,
    val originName: String,
    val coverUrl: String?,
    val customCoverUrl: String?,
    val durChapterTitle: String?,
    val durChapterTime: Long,
    val durChapterPos: Int,
    val latestChapterTitle: String?,
    val latestChapterTime: Long,
    val lastCheckCount: Int,
    val totalChapterNum: Int,
    val durChapterIndex: Int,
    val type: Int,
    val group: Long,
    val order: Int,
    val canUpdate: Boolean = true,
    val intro: String? = null,
    val kind: String? = null,
    val wordCount: String? = null,
    val variable: String? = null,
    val customTag: String? = null,
    val localFileSize: Long? = null,
) {
    fun getDisplayCover() = if (customCoverUrl.isNullOrEmpty()) coverUrl else customCoverUrl

    val isLocal: Boolean get() = (type and BookType.local) > 0

    val isAudio: Boolean get() = (type and BookType.audio) > 0

    val isImage: Boolean get() = (type and BookType.image) > 0

    val isNotShelf: Boolean get() = (type and BookType.notShelf) > 0

    val isNew: Boolean get() = lastCheckCount > 0

    val isPinned: Boolean get() = pinnedFromVariable(variable)

    fun getUnreadChapterNum() = max(totalChapterNum - durChapterIndex - 1, 0)

    /** 只筛选展示；搜索的 displayTags 始终包含所有分类和字数。 */
    fun getDisplayTags(
        showCustomTags: Boolean = true,
        showSourceTags: Boolean = true,
        showWordCount: Boolean = true,
    ): ImmutableList<String> {
        val tagList = mutableListOf<String>()
        if (showCustomTags) {
            tagList.addAll(customTag?.splitNotBlank(",", "\n").orEmpty())
        }
        if (showSourceTags) {
            tagList.addAll(kind?.splitNotBlank(",", "\n").orEmpty())
        }
        if (showWordCount && !wordCount.isNullOrBlank()) {
            tagList.add(wordCount)
        }
        return tagList.distinct().toImmutableList()
    }

    /** 私密标记由书架按单本与分组的并集计算，这里只携带结果。 */
    fun toUiItem(isPrivate: Boolean = false): BookUiItem {
        return BookUiItem(
            book = this,
            displayTags = getDisplayTags(),
            isPrivate = isPrivate
        )
    }
}

/**
 * 这本书此刻是否处于锁定态（需要脱敏）。（上游 7b1e90e02a）
 *
 * 唯一实现：凡是判断"某本书要不要遮"的地方都走这里，
 * 避免 UiState 与 ViewModel 各自复制一份谓词后漂移。
 */
fun BookUiItem.isLocked(access: PrivateAccessState, verifyOnOpenBook: Boolean): Boolean =
    isPrivate && verifyOnOpenBook && !access.isTargetGranted(book.bookUrl, book.group)

/**
 * 理想实现：专为 UI 设计的状态类
 */
@Stable
data class BookUiItem(
    val book: BookShelfItem,
    val displayTags: ImmutableList<String>,
    val isPrivate: Boolean = false
) {
    fun matches(key: String): Boolean {
        return book.name.contains(key, true) ||
                book.author.contains(key, true) ||
                book.originName.contains(key, true) ||
                displayTags.any { it.contains(key, true) }
    }
}

fun Book.toShelfItem() = BookShelfItem(
    bookUrl = bookUrl,
    name = name,
    author = author,
    origin = origin,
    originName = originName,
    coverUrl = coverUrl,
    customCoverUrl = customCoverUrl,
    durChapterTitle = durChapterTitle,
    durChapterTime = durChapterTime,
    durChapterPos = durChapterPos,
    latestChapterTitle = latestChapterTitle,
    latestChapterTime = latestChapterTime,
    lastCheckCount = lastCheckCount,
    totalChapterNum = totalChapterNum,
    durChapterIndex = durChapterIndex,
    type = type,
    group = group,
    order = order,
    canUpdate = canUpdate,
    intro = customIntro ?: intro,
    kind = kind,
    wordCount = wordCount,
    variable = variable,
    customTag = customTag,
)

fun BookShelfItem.toLightBook() = Book(
    bookUrl = bookUrl,
    origin = origin,
    originName = originName,
    name = name,
    author = author,
    coverUrl = coverUrl,
    customCoverUrl = customCoverUrl,
    latestChapterTitle = latestChapterTitle,
    latestChapterTime = latestChapterTime,
    lastCheckCount = lastCheckCount,
    totalChapterNum = totalChapterNum,
    durChapterTitle = durChapterTitle,
    durChapterIndex = durChapterIndex,
    durChapterPos = durChapterPos,
    durChapterTime = durChapterTime,
    type = type,
    group = group,
    order = order,
    canUpdate = canUpdate,
    wordCount = wordCount,
    kind = kind,
    variable = variable,
    customTag = customTag,
)

