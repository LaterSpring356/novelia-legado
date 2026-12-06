package io.novelia.app.ui.main.bookshelf

import androidx.compose.runtime.Stable
import io.novelia.app.data.entities.BookGroup

@Stable
data class BookGroupUi(
    val groupId: Long,
    val groupName: String,
    val cover: String?,
    val order: Int,
    val enableRefresh: Boolean,
    val show: Boolean,
    val bookSort: Int,
    val isPrivate: Boolean,
    /** 云夹 id；仅 folder tab 非 null */
    val noveliaFavoredId: String? = null,
)

fun BookGroup.toBookGroupUi(noveliaFavoredId: String? = null) = BookGroupUi(
    groupId = groupId,
    groupName = groupName,
    cover = cover,
    order = order,
    enableRefresh = enableRefresh,
    show = show,
    bookSort = bookSort,
    isPrivate = isPrivate,
    noveliaFavoredId = noveliaFavoredId,
)

