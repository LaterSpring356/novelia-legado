package io.novelia.app.ui.main.bookshelf

import io.novelia.app.data.entities.BookGroup
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaFavoredFolder
import io.novelia.app.utils.GSON
import io.novelia.app.utils.fromJsonObject

/**
 * 合成书架 Tab 的稳定 id（仅 UI / 订阅，不入 book_groups）。
 *
 * - [ALL]：当前 kind 全部云书
 * - folder：`-(3_000_000 + hash)`，与系统组 id 隔离
 */
object NoveliaShelfTabs {
    const val ALL = BookGroup.IdNoveliaAll

    /** 基础 hash（不变） */
    private fun baseFolderHash(favoredId: String): Long =
        favoredId.hashCode().toLong() and 0xFFFFFL

    /**
     * 带碰撞探测的 folder group id。
     *
     * - 基址：`-(3_000_000 + (hash & 0xFFFFF))`，与系统组 id 隔离
     * - 冲突：向更负方向线性探测（id--），直到不在 [used]
     */
    fun folderGroupId(favoredId: String, used: Set<Long> = emptySet()): Long {
        var id = -3_000_000L - baseFolderHash(favoredId)
        while (id in used) id--
        return id
    }

    /**
     * 分配 folder group id。
     *
     * - [previous]：持久化映射；仍在集合内且不冲突则复用（增夹不改旧夹 id）
     * - 其余按 favoredId 字典序 hash + 探测
     * - 返回的 map 仅含当前 [favoredIds]（删夹条目自然丢弃）
     */
    fun assignFolderGroupIds(
        favoredIds: Collection<String>,
        previous: Map<String, Long> = emptyMap(),
    ): Map<String, Long> {
        val ids = favoredIds.distinct()
        val used = HashSet<Long>(ids.size)
        val out = LinkedHashMap<String, Long>(ids.size)
        val sorted = ids.sorted()
        for (favoredId in sorted) {
            val prev = previous[favoredId] ?: continue
            if (isFolder(prev) && prev !in used) {
                out[favoredId] = prev
                used.add(prev)
            }
        }
        for (favoredId in sorted) {
            if (favoredId in out) continue
            val id = folderGroupId(favoredId, used)
            used.add(id)
            out[favoredId] = id
        }
        return out
    }

    fun isAll(groupId: Long): Boolean = groupId == ALL

    fun isFolder(groupId: Long): Boolean = groupId <= -3_000_000L

    fun isCloudTab(groupId: Long): Boolean = isAll(groupId) || isFolder(groupId)

    fun originGroupId(kind: NoveliaContentKind): Long = when (kind) {
        NoveliaContentKind.Web -> BookGroup.IdNoveliaWeb
        NoveliaContentKind.Wenku -> BookGroup.IdNoveliaWenku
    }

    fun buildSyntheticGroups(
        kind: NoveliaContentKind,
        folders: List<NoveliaFavoredFolder>,
        allLabel: String,
        previousIds: Map<String, Long> = emptyMap(),
    ): Triple<List<BookGroup>, Map<Long, String>, Map<String, Long>> {
        val idByFavored = assignFolderGroupIds(folders.map { it.id }, previousIds)
        val folderIds = LinkedHashMap<Long, String>(folders.size)
        val groups = ArrayList<BookGroup>(folders.size + 1)
        groups += BookGroup(
            groupId = ALL,
            groupName = allLabel,
            order = 0,
            enableRefresh = true,
            show = true,
            bookSort = -1,
        )
        folders.forEachIndexed { index, folder ->
            val id = idByFavored.getValue(folder.id)
            folderIds[id] = folder.id
            groups += BookGroup(
                groupId = id,
                groupName = folder.title.ifBlank { folder.id },
                order = index + 1,
                enableRefresh = true,
                show = true,
                bookSort = -1,
            )
        }
        return Triple(groups, folderIds, idByFavored)
    }

    fun favoredIdFromVariable(variable: String?): String? {
        if (variable.isNullOrBlank()) return null
        return GSON.fromJsonObject<HashMap<String, String>>(variable)
            .getOrNull()
            ?.get(NoveliaBookMirror.VAR_FAVORED_ID)
            ?.takeIf { it.isNotBlank() }
    }

    /** 夹 Tab → favoredId；全部 / 未知 id → null。 */
    fun resolveFavoredId(groupId: Long, folderIds: Map<Long, String>): String? {
        if (!isFolder(groupId)) return null
        return folderIds[groupId]
    }

    fun resolveTabName(groupId: Long, groups: List<BookGroup>): String? =
        groups.firstOrNull { it.groupId == groupId }?.groupName

    /**
     * 全部：不过滤。夹：只留对应 favoredId；夹 id 不在 [folderIds] 则空列表。
     * 不按 kind 过滤，调用方须先用 [originGroupId] 取对的书。
     */
    fun <T> filterByCloudTab(
        items: List<T>,
        groupId: Long,
        folderIds: Map<Long, String>,
        variableOf: (T) -> String?,
    ): List<T> {
        if (!isFolder(groupId)) return items
        val favoredId = folderIds[groupId] ?: return emptyList()
        return items.filter { favoredIdFromVariable(variableOf(it)) == favoredId }
    }

    /** 旧 saveTabPosition / 失效夹 id → 合法合成 id */
    fun migrateSavedTab(saved: Long): Long = when (saved) {
        BookGroup.IdNoveliaWeb,
        BookGroup.IdNoveliaWenku,
        BookGroup.IdAll,
        BookGroup.IdLocal,
        -> ALL
        else -> if (isFolder(saved) || isAll(saved)) saved else ALL
    }

    fun kindFromLegacyTab(saved: Long): NoveliaContentKind? = when (saved) {
        BookGroup.IdNoveliaWenku -> NoveliaContentKind.Wenku
        BookGroup.IdNoveliaWeb -> NoveliaContentKind.Web
        else -> null
    }
}
