package io.novelia.app.model.cache

import io.novelia.app.domain.novelia.NoveliaWebReadHistoryItem

/** 进程级云阅读历史缓存。登出清空；打开页面时 stale-while-revalidate。 */
class ReadHistoryMemoryCache {

    @Volatile
    private var items: List<NoveliaWebReadHistoryItem>? = null

    @Synchronized
    fun get(): List<NoveliaWebReadHistoryItem>? = items

    @Synchronized
    fun put(value: List<NoveliaWebReadHistoryItem>) {
        items = value
    }

    @Synchronized
    fun clear() {
        items = null
    }
}