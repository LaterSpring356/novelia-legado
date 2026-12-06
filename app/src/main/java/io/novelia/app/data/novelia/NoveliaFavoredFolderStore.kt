package io.novelia.app.data.novelia

import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaFavoredFolder
import io.novelia.app.domain.novelia.NoveliaFavoredFolderLists
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/**
 * 云收藏夹列表 + 每 kind 书列表 lastSyncAt（TTL 决策）。
 * 内存 StateFlow + 可选磁盘缓存；不写 book_groups。
 */
class NoveliaFavoredFolderStore(
    private val clock: () -> Long = { System.currentTimeMillis() },
    loadCached: () -> NoveliaFavoredFolderLists? = { null },
    private val saveCached: (NoveliaFavoredFolderLists) -> Unit = {},
    loadSyncAt: () -> Map<NoveliaContentKind, Long> = { emptyMap() },
    private val saveSyncAt: (Map<NoveliaContentKind, Long>) -> Unit = {},
    loadOrder: () -> Map<NoveliaContentKind, List<String>> = { emptyMap() },
    private val saveOrder: (NoveliaContentKind, List<String>) -> Unit = { _, _ -> },
) {

    private val _lists = MutableStateFlow(loadCached() ?: NoveliaFavoredFolderLists())
    val lists: StateFlow<NoveliaFavoredFolderLists> = _lists.asStateFlow()

    private val lastSyncAtMs = mutableMapOf(
        NoveliaContentKind.Web to (loadSyncAt()[NoveliaContentKind.Web] ?: 0L),
        NoveliaContentKind.Wenku to (loadSyncAt()[NoveliaContentKind.Wenku] ?: 0L),
    )

    private val orderIds = mutableMapOf(
        NoveliaContentKind.Web to (loadOrder()[NoveliaContentKind.Web] ?: emptyList()),
        NoveliaContentKind.Wenku to (loadOrder()[NoveliaContentKind.Wenku] ?: emptyList()),
    )

    fun folders(kind: NoveliaContentKind): List<NoveliaFavoredFolder> =
        applyOrder(_lists.value.of(kind), orderIds[kind].orEmpty())

    fun observeFolders(kind: NoveliaContentKind): Flow<List<NoveliaFavoredFolder>> =
        _lists.map { applyOrder(it.of(kind), orderIds[kind].orEmpty()) }

    fun replaceFolders(lists: NoveliaFavoredFolderLists) {
        _lists.value = lists
        saveCached(lists)
    }

    /** 本地调整夹顺序：立即反映在 StateFlow 并持久化；已消失的 id 自动剔除。 */
    fun reorderFolders(kind: NoveliaContentKind, orderedIds: List<String>) {
        val known = _lists.value.of(kind).mapTo(mutableSetOf()) { it.id }
        val next = orderedIds.filter(known::contains)
        val current = applyOrder(_lists.value.of(kind), orderIds[kind].orEmpty())
            .map { it.id }
        if (next != current) {
            orderIds[kind] = next
            saveOrder(kind, next)
            _lists.value = _lists.value
        }
    }

    /** 本地顺序优先；本地未记录的夹按云端顺序追加在后面。 */
    private fun applyOrder(
        folders: List<NoveliaFavoredFolder>,
        localOrder: List<String>,
    ): List<NoveliaFavoredFolder> {
        if (localOrder.isEmpty()) return folders
        val byId = folders.associateBy { it.id }
        val knownOrder = localOrder.mapNotNull { byId[it] }
        val knownIds = knownOrder.mapTo(hashSetOf()) { it.id }
        return knownOrder + folders.filterNot { it.id in knownIds }
    }

    fun lastSyncAt(kind: NoveliaContentKind): Long =
        lastSyncAtMs[kind] ?: 0L

    fun markSynced(kind: NoveliaContentKind, atMs: Long = clock()) {
        lastSyncAtMs[kind] = atMs
        saveSyncAt(lastSyncAtMs.toMap())
    }

    fun invalidate(kind: NoveliaContentKind) {
        lastSyncAtMs[kind] = 0L
        saveSyncAt(lastSyncAtMs.toMap())
    }

    fun invalidateAll() {
        NoveliaContentKind.entries.forEach { invalidate(it) }
    }

    /** force=false 时：从未同步或超过 TTL → 需要拉网 */
    fun isStale(
        kind: NoveliaContentKind,
        nowMs: Long = clock(),
        ttlMs: Long = TTL_MS,
    ): Boolean {
        val last = lastSyncAt(kind)
        if (last <= 0L) return true
        return nowMs - last >= ttlMs
    }

    fun shouldFetch(kind: NoveliaContentKind, force: Boolean, nowMs: Long = clock()): Boolean =
        force || isStale(kind, nowMs)

    companion object {
        const val TTL_MS: Long = 5 * 60 * 1000L
    }
}
