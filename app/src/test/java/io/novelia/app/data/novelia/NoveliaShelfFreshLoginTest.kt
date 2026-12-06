package io.novelia.app.data.novelia

import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.ui.main.bookshelf.NoveliaShelfTabs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 全新登录（空库）场景的归夹链路：
 * syncKind 在夹列表未就绪时 fallback 到 "all" 一次拉网，服务端 all 列表可能缺
 * favored 字段；fresh insert 无本地 favoredId 可 retain，镜像全部未归夹，
 * 客户端夹 tab 严格匹配 favoredId → 夹全部空白、只有「全部」有书。
 */
class NoveliaShelfFreshLoginTest {

    private fun summary(stableId: String, favoredId: String?) = NoveliaBookSummary(
        stableId = stableId,
        title = stableId,
        favoredId = favoredId,
    )

    @Test
    fun `fresh insert from favored-less listing matches no folder tab`() {
        val remote = listOf(
            summary("syosetu:n1", favoredId = null),
            summary("syosetu:n2", favoredId = null),
        )
        val plan = NoveliaShelfMerger.merge(remote, NoveliaContentKind.Web, existingMirrors = emptyList())
        val inserted = plan.inserts

        val folderIds = mapOf(-3_000_001L to "seedling")
        val allTab = NoveliaShelfTabs.filterByCloudTab(
            inserted, NoveliaShelfTabs.ALL, folderIds, variableOf = { it.variable },
        )
        val seedlingTab = NoveliaShelfTabs.filterByCloudTab(
            inserted, -3_000_001L, folderIds, variableOf = { it.variable },
        )

        assertEquals(2, allTab.size)
        assertTrue(seedlingTab.isEmpty())
        inserted.forEach { assertNull(NoveliaShelfTabs.favoredIdFromVariable(it.variable)) }
    }

    @Test
    fun `per-folder listing with favored buckets correctly`() {
        val remote = listOf(
            summary("syosetu:n1", favoredId = "seedling"),
            summary("syosetu:n2", favoredId = "default"),
        )
        val plan = NoveliaShelfMerger.merge(remote, NoveliaContentKind.Web, emptyList())
        val folderIds = mapOf(-3_000_001L to "seedling", -3_000_002L to "default")

        val seedling = NoveliaShelfTabs.filterByCloudTab(
            plan.inserts, -3_000_001L, folderIds, variableOf = { it.variable },
        )
        val default = NoveliaShelfTabs.filterByCloudTab(
            plan.inserts, -3_000_002L, folderIds, variableOf = { it.variable },
        )

        assertEquals(1, seedling.size)
        assertEquals(1, default.size)
    }

    @Test
    fun `relogin within ttl skips fetch because logout does not invalidate`() {
        // 登出仅清 session（NoveliaAuthRepositoryImpl.logout），folderStore 的 TTL
        // 跨进程持久化；重登录时 force=false 的 syncKind 会直接跳过拉网。
        val now = 1_000_000L
        var clock = now
        val store = NoveliaFavoredFolderStore(clock = { clock })
        store.markSynced(NoveliaContentKind.Web, atMs = now)

        clock = now + 60_000L
        assertFalse(store.shouldFetch(NoveliaContentKind.Web, force = false))
        assertTrue(store.shouldFetch(NoveliaContentKind.Web, force = true))
    }

    @Test
    fun `expired ttl or invalidated store refetches on login`() {
        var clock = 1_000_000L
        val store = NoveliaFavoredFolderStore(clock = { clock })
        // 全新安装：从未同步
        assertTrue(store.shouldFetch(NoveliaContentKind.Web, force = false))

        // 登出后 invalidate：重登录必须重拉
        store.markSynced(NoveliaContentKind.Web, atMs = clock)
        store.invalidate(NoveliaContentKind.Web)
        assertTrue(store.shouldFetch(NoveliaContentKind.Web, force = false))
    }
}
