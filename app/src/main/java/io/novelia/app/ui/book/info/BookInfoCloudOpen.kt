package io.novelia.app.ui.book.info

import io.novelia.app.data.novelia.NoveliaBookMirror

/**
 * 云书进详情：已加架先画 Room；未加架只有内存目录齐了才跳过转圈。
 * 网络书与文库同一套判断。
 */
internal object BookInfoCloudOpen {

    fun showTocLoading(
        origin: String,
        inBookshelf: Boolean,
        hasMemoryChapters: Boolean,
    ): Boolean {
        if (!NoveliaBookMirror.isCloudOrigin(origin)) return false
        if (inBookshelf) return false
        return !hasMemoryChapters
    }
}
