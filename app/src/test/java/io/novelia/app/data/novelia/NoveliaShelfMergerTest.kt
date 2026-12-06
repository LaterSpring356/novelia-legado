package io.novelia.app.data.novelia

import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.help.book.pinnedFromVariable
import io.novelia.app.help.book.withPinnedVariable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoveliaShelfMergerTest {

    @Test
    fun `merge inserts new and deletes missing local mirrors`() {
        val remote = listOf(
            NoveliaBookSummary(stableId = "syosetu:n1", title = "One", titleZh = "一"),
            NoveliaBookSummary(stableId = "syosetu:n2", title = "Two"),
        )
        val existingKeep = NoveliaShelfMerger.toMirrorBook(remote[0], NoveliaContentKind.Web).copy(
            durChapterIndex = 3,
            durChapterPos = 12,
        )
        val existingDelete = NoveliaShelfMerger.toMirrorBook(
            NoveliaBookSummary(stableId = "syosetu:gone", title = "Gone"),
            NoveliaContentKind.Web,
        )
        val plan = NoveliaShelfMerger.merge(
            remote = remote,
            kind = NoveliaContentKind.Web,
            existingMirrors = listOf(existingKeep, existingDelete),
        )
        assertEquals(1, plan.inserts.size)
        assertEquals(0, plan.updates.size)
        assertEquals("syosetu:n2".let {
            NoveliaBookMirror.webBookUrl("syosetu", "n2")
        }, plan.inserts.single().bookUrl)
        assertEquals(listOf(existingDelete.bookUrl), plan.deletes.map { it.bookUrl })
    }

    @Test
    fun `merge skips unchanged mirrors to avoid Room write storms`() {
        val remote = listOf(
            NoveliaBookSummary(
                stableId = "syosetu:n1",
                title = "One",
                titleZh = "一",
                total = 10,
                updatedAt = 1000L,
                favoredId = "default",
            ),
        )
        val existing = NoveliaShelfMerger.toMirrorBook(remote[0], NoveliaContentKind.Web).copy(
            durChapterIndex = 3,
            lastCheckTime = 42L,
        )
        val plan = NoveliaShelfMerger.merge(
            remote = remote,
            kind = NoveliaContentKind.Web,
            existingMirrors = listOf(existing),
        )
        assertTrue(plan.inserts.isEmpty())
        assertTrue(plan.updates.isEmpty())
        assertTrue(plan.deletes.isEmpty())
    }

    @Test
    fun `merge updates when shelf fields change and keeps progress`() {
        val remote = listOf(
            NoveliaBookSummary(
                stableId = "syosetu:n1",
                title = "One",
                titleZh = "新标题",
                total = 12,
                updatedAt = 2000L,
            ),
        )
        val existing = NoveliaShelfMerger.toMirrorBook(
            NoveliaBookSummary(
                stableId = "syosetu:n1",
                title = "One",
                titleZh = "旧标题",
                total = 10,
                updatedAt = 1000L,
            ),
            NoveliaContentKind.Web,
        ).copy(durChapterIndex = 5, durChapterPos = 9)
        val plan = NoveliaShelfMerger.merge(
            remote = remote,
            kind = NoveliaContentKind.Web,
            existingMirrors = listOf(existing),
        )
        assertEquals(1, plan.updates.size)
        val updated = plan.updates.single()
        assertEquals("新标题", updated.name)
        assertEquals(5, updated.durChapterIndex)
        assertEquals(9, updated.durChapterPos)
        assertEquals(12, updated.totalChapterNum)
    }

    @Test
    fun `withoutFavoredId removes only the folder key`() {
        val withFolder = NoveliaShelfMerger.withFavoredId(null, "folder-x")
        assertEquals(
            "folder-x",
            NoveliaShelfMerger.variableMapOf(withFolder)[NoveliaBookMirror.VAR_FAVORED_ID],
        )
        assertNull(NoveliaShelfMerger.withoutFavoredId(withFolder))
        val kept = NoveliaShelfMerger.withFavoredId(
            io.novelia.app.utils.GSON.toJson(mapOf("other" to "1")),
            "folder-x",
        )
        val cleared = NoveliaShelfMerger.withoutFavoredId(kept)
        assertEquals("1", NoveliaShelfMerger.variableMapOf(cleared)["other"])
        assertNull(NoveliaShelfMerger.variableMapOf(cleared)[NoveliaBookMirror.VAR_FAVORED_ID])
    }

    @Test
    fun `toMirrorBook writes favoredId`() {
        val book = NoveliaShelfMerger.toMirrorBook(
            NoveliaBookSummary(
                stableId = "syosetu:n1",
                title = "One",
                favoredId = "folder-x",
            ),
            NoveliaContentKind.Web,
        )
        assertEquals("folder-x", NoveliaShelfMerger.favoredIdOf(book))
    }

    @Test
    fun `merge dirty when favoredId changes`() {
        val existing = NoveliaShelfMerger.toMirrorBook(
            NoveliaBookSummary(stableId = "syosetu:n1", title = "One", favoredId = "a"),
            NoveliaContentKind.Web,
        )
        val remote = listOf(
            NoveliaBookSummary(stableId = "syosetu:n1", title = "One", favoredId = "b"),
        )
        val plan = NoveliaShelfMerger.merge(
            remote = remote,
            kind = NoveliaContentKind.Web,
            existingMirrors = listOf(existing),
        )
        assertEquals(1, plan.updates.size)
        assertEquals("b", plan.updates.single().getVariable(NoveliaBookMirror.VAR_FAVORED_ID))
    }

    @Test
    fun `merge keeps local favoredId when remote omits it`() {
        val existing = NoveliaShelfMerger.toMirrorBook(
            NoveliaBookSummary(stableId = "syosetu:n1", title = "One", favoredId = "folder-local"),
            NoveliaContentKind.Web,
        )
        val remote = listOf(
            NoveliaBookSummary(
                stableId = "syosetu:n1",
                title = "One",
                titleZh = "新标题",
                favoredId = null,
            ),
        )
        val plan = NoveliaShelfMerger.merge(
            remote = remote,
            kind = NoveliaContentKind.Web,
            existingMirrors = listOf(existing),
        )
        assertEquals(1, plan.updates.size)
        assertEquals(
            "folder-local",
            plan.updates.single().getVariable(NoveliaBookMirror.VAR_FAVORED_ID),
        )
        assertEquals("新标题", plan.updates.single().name)
    }

    @Test
    fun `merge does not dirty when only local favored missing on remote`() {
        val existing = NoveliaShelfMerger.toMirrorBook(
            NoveliaBookSummary(stableId = "syosetu:n1", title = "One", favoredId = "keep"),
            NoveliaContentKind.Web,
        )
        val remote = listOf(
            NoveliaBookSummary(stableId = "syosetu:n1", title = "One", favoredId = null),
        )
        val plan = NoveliaShelfMerger.merge(
            remote = remote,
            kind = NoveliaContentKind.Web,
            existingMirrors = listOf(existing),
        )
        assertTrue(plan.updates.isEmpty())
    }

    @Test
    fun `toMirrorBook builds stable novelia urls and origins`() {
        val web = NoveliaShelfMerger.toMirrorBook(
            NoveliaBookSummary(stableId = "pixiv:42", title = "Pixiv", authors = listOf("A")),
            NoveliaContentKind.Web,
        )
        assertEquals(NoveliaBookMirror.ORIGIN_WEB, web.origin)
        assertEquals("pixiv" to "42", NoveliaBookMirror.parseWebBookUrl(web.bookUrl))
        assertEquals("A", web.author)

        val wenku = NoveliaShelfMerger.toMirrorBook(
            NoveliaBookSummary(stableId = "wenku:abc", title = "W", titleZh = "文"),
            NoveliaContentKind.Wenku,
        )
        assertEquals(NoveliaBookMirror.ORIGIN_WENKU, wenku.origin)
        assertEquals("文", wenku.name)
        assertEquals("abc", NoveliaBookMirror.parseWenkuBookUrl(wenku.bookUrl))
        assertTrue(NoveliaBookMirror.isCloudOrigin(wenku.origin))
    }

    @Test
    fun `merge keeps detail intro wordCount and extra variables`() {
        val remote = listOf(
            NoveliaBookSummary(
                stableId = "syosetu:n1",
                title = "One",
                titleZh = "新标题",
                summary = "列表短简介",
                total = 12,
                updatedAt = 2000L,
                favoredId = "default",
            ),
        )
        val existing = NoveliaShelfMerger.toMirrorBook(
            NoveliaBookSummary(
                stableId = "syosetu:n1",
                title = "One",
                titleZh = "旧标题",
                summary = "列表短简介",
                total = 10,
                updatedAt = 1000L,
                favoredId = "default",
            ),
            NoveliaContentKind.Web,
        ).let { book ->
            val map = NoveliaShelfMerger.variableMapOf(book.variable).toMutableMap()
            map[NoveliaBookMirror.VAR_INTRO_ZH] = "完整简介"
            map[NoveliaBookMirror.VAR_POINTS] = "88"
            map[NoveliaBookMirror.VAR_WENKU_VOLUMES] = "[]"
            book.copy(
                intro = "完整简介",
                wordCount = "12万字",
                durChapterIndex = 5,
                variable = io.novelia.app.utils.GSON.toJson(map),
            )
        }
        val plan = NoveliaShelfMerger.merge(
            remote = remote,
            kind = NoveliaContentKind.Web,
            existingMirrors = listOf(existing),
        )
        assertEquals(1, plan.updates.size)
        val updated = plan.updates.single()
        assertEquals("新标题", updated.name)
        assertEquals("完整简介", updated.intro)
        assertEquals("12万字", updated.wordCount)
        assertEquals(5, updated.durChapterIndex)
        assertEquals("完整简介", updated.getVariable(NoveliaBookMirror.VAR_INTRO_ZH))
        assertEquals("88", updated.getVariable(NoveliaBookMirror.VAR_POINTS))
        assertEquals("[]", updated.getVariable(NoveliaBookMirror.VAR_WENKU_VOLUMES))
        assertEquals(12, updated.totalChapterNum)
    }

    @Test
    fun `merge does not dirty when remote summary would overwrite local intro`() {
        val summary = NoveliaBookSummary(
            stableId = "syosetu:n1",
            title = "One",
            titleZh = "一",
            summary = "列表短简介",
            total = 10,
            updatedAt = 1000L,
            favoredId = "default",
        )
        val existing = NoveliaShelfMerger.toMirrorBook(summary, NoveliaContentKind.Web).copy(
            intro = "完整简介",
        )
        val plan = NoveliaShelfMerger.merge(
            remote = listOf(summary),
            kind = NoveliaContentKind.Web,
            existingMirrors = listOf(existing),
        )
        assertTrue(plan.updates.isEmpty())
    }
}

class NoveliaFavoredFolderStoreTest {

    @Test
    fun `fresh after markSynced until TTL elapses`() {
        var now = 1_000_000L
        val store = NoveliaFavoredFolderStore(clock = { now })
        assertTrue(store.isStale(NoveliaContentKind.Web))
        assertTrue(store.shouldFetch(NoveliaContentKind.Web, force = false))

        store.markSynced(NoveliaContentKind.Web)
        assertFalse(store.isStale(NoveliaContentKind.Web))
        assertFalse(store.shouldFetch(NoveliaContentKind.Web, force = false))
        assertTrue(store.shouldFetch(NoveliaContentKind.Web, force = true))

        now += NoveliaFavoredFolderStore.TTL_MS - 1
        assertFalse(store.isStale(NoveliaContentKind.Web))

        now += 2
        assertTrue(store.isStale(NoveliaContentKind.Web))
    }

    @Test
    fun `invalidate forces next fetch`() {
        val store = NoveliaFavoredFolderStore(clock = { 10_000L })
        store.markSynced(NoveliaContentKind.Wenku)
        assertFalse(store.shouldFetch(NoveliaContentKind.Wenku, force = false))
        store.invalidate(NoveliaContentKind.Wenku)
        assertTrue(store.shouldFetch(NoveliaContentKind.Wenku, force = false))
    }

    @Test
    fun `replaceFolders splits by kind`() {
        val store = NoveliaFavoredFolderStore()
        store.replaceFolders(
            io.novelia.app.domain.novelia.NoveliaFavoredFolderLists(
                web = listOf(
                    io.novelia.app.domain.novelia.NoveliaFavoredFolder(
                        id = "default",
                        title = "默认",
                        kind = NoveliaContentKind.Web,
                    ),
                ),
                wenku = emptyList(),
            ),
        )
        assertEquals(1, store.folders(NoveliaContentKind.Web).size)
        assertTrue(store.folders(NoveliaContentKind.Wenku).isEmpty())
    }

    @Test
    fun `reorderFolders applies local order and persists`() {
        val saved = mutableListOf<Pair<NoveliaContentKind, List<String>>>()
        val store = NoveliaFavoredFolderStore(
            saveOrder = { kind, ids -> saved += kind to ids },
        )
        store.replaceFolders(
            io.novelia.app.domain.novelia.NoveliaFavoredFolderLists(
                web = listOf(
                    folder("a"),
                    folder("b"),
                    folder("c"),
                ),
            ),
        )
        store.reorderFolders(NoveliaContentKind.Web, listOf("c", "a", "b"))
        assertEquals(listOf("c", "a", "b"), store.folders(NoveliaContentKind.Web).map { it.id })
        assertEquals(listOf(NoveliaContentKind.Web to listOf("c", "a", "b")), saved)
    }

    @Test
    fun `reorderFolders drops vanished ids and keeps unknown appended`() {
        val store = NoveliaFavoredFolderStore(
            loadOrder = { mapOf(NoveliaContentKind.Web to listOf("b", "ghost", "a")) },
        )
        store.replaceFolders(
            io.novelia.app.domain.novelia.NoveliaFavoredFolderLists(
                web = listOf(folder("a"), folder("b"), folder("new")),
            ),
        )
        // 本地顺序 b,a 生效；ghost 已消失剔除；new 未记录追加尾部
        assertEquals(
            listOf("b", "a", "new"),
            store.folders(NoveliaContentKind.Web).map { it.id },
        )
    }

    @Test
    fun `reorderFolders no-op when order unchanged`() {
        val saved = mutableListOf<Pair<NoveliaContentKind, List<String>>>()
        val store = NoveliaFavoredFolderStore(
            saveOrder = { kind, ids -> saved += kind to ids },
        )
        store.replaceFolders(
            io.novelia.app.domain.novelia.NoveliaFavoredFolderLists(
                web = listOf(folder("a"), folder("b")),
            ),
        )
        store.reorderFolders(NoveliaContentKind.Web, listOf("a", "b"))
        assertTrue(saved.isEmpty())
    }

    @Test
    fun `reorderFolders does not touch other kind`() {
        val store = NoveliaFavoredFolderStore()
        store.replaceFolders(
            io.novelia.app.domain.novelia.NoveliaFavoredFolderLists(
                web = listOf(folder("a"), folder("b")),
                wenku = listOf(
                    io.novelia.app.domain.novelia.NoveliaFavoredFolder(
                        id = "w1",
                        title = "W1",
                        kind = NoveliaContentKind.Wenku,
                    ),
                ),
            ),
        )
        store.reorderFolders(NoveliaContentKind.Web, listOf("b", "a"))
        assertEquals(listOf("w1"), store.folders(NoveliaContentKind.Wenku).map { it.id })
    }

    @Test
    fun `mergeShelfVariables preserves local pinned key`() {
        val local = withPinnedVariable(
            NoveliaShelfMerger.withFavoredId(null, "folder-1"),
            true,
        )
        val remote = NoveliaShelfMerger.withFavoredId(null, "folder-1")
        val merged = NoveliaShelfMerger.mergeShelfVariables(local, remote)
        assertTrue(pinnedFromVariable(merged))
    }

    @Test
    fun `mergeShelfVariables remote does not override local pinned`() {
        val local = withPinnedVariable(null, true)
        val remote = NoveliaShelfMerger.withFavoredId(null, "folder-1")
        val merged = NoveliaShelfMerger.mergeShelfVariables(local, remote)
        assertTrue(pinnedFromVariable(merged))
    }

    private fun folder(id: String) = io.novelia.app.domain.novelia.NoveliaFavoredFolder(
        id = id,
        title = id.uppercase(),
        kind = NoveliaContentKind.Web,
    )
}