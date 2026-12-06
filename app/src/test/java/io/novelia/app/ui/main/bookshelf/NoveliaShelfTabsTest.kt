package io.novelia.app.ui.main.bookshelf

import io.novelia.app.data.entities.BookGroup
import io.novelia.app.data.novelia.NoveliaShelfMerger
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaFavoredFolder
import io.novelia.app.help.book.pinnedFromVariable
import io.novelia.app.help.book.withPinnedVariable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoveliaShelfTabsTest {

    @Test
    fun assignFolderGroupIds_isOrderIndependent() {
        val ids = listOf("folder-b", "folder-a", "folder-c")
        val forward = NoveliaShelfTabs.assignFolderGroupIds(ids)
        val reverse = NoveliaShelfTabs.assignFolderGroupIds(ids.reversed())
        assertEquals(forward, reverse)
    }

    @Test
    fun folderGroupId_probesWhenSlotTaken() {
        val baseId = NoveliaShelfTabs.folderGroupId("any-folder")
        val probed = NoveliaShelfTabs.folderGroupId("any-folder", setOf(baseId))
        assertEquals(baseId - 1, probed)
        assertTrue(NoveliaShelfTabs.isFolder(probed))
    }

    @Test
    fun assignFolderGroupIds_resolvesHashCollision() {
        // 生日悖论：在 20-bit 空间里找任意一对同 base hash 的 id
        val seen = HashMap<Long, String>(4096)
        var pair: Pair<String, String>? = null
        for (n in 0 until 50_000) {
            val s = "folder-$n"
            val h = s.hashCode().toLong() and 0xFFFFFL
            val prev = seen.put(h, s)
            if (prev != null) {
                pair = prev to s
                break
            }
        }
        val (a, b) = requireNotNull(pair) { "failed to synthesize 20-bit hash collision" }
        val base = a.hashCode().toLong() and 0xFFFFFL
        assertEquals(base, b.hashCode().toLong() and 0xFFFFFL)

        val map = NoveliaShelfTabs.assignFolderGroupIds(listOf(a, b))
        assertEquals(2, map.values.toSet().size)
        assertTrue(map.values.all { NoveliaShelfTabs.isFolder(it) })
        val first = listOf(a, b).minOrNull()!!
        val second = listOf(a, b).maxOrNull()!!
        assertEquals(-3_000_000L - base, map.getValue(first))
        assertEquals(-3_000_000L - base - 1, map.getValue(second))
    }

    @Test
    fun assignFolderGroupIds_reusesPreviousWhenAddingFolder() {
        val first = NoveliaShelfTabs.assignFolderGroupIds(listOf("a", "b"))
        val withNew = NoveliaShelfTabs.assignFolderGroupIds(
            listOf("a", "b", "c"),
            previous = first,
        )
        assertEquals(first.getValue("a"), withNew.getValue("a"))
        assertEquals(first.getValue("b"), withNew.getValue("b"))
        assertTrue(withNew.containsKey("c"))
        assertEquals(3, withNew.values.toSet().size)
        assertTrue(withNew.values.all { NoveliaShelfTabs.isFolder(it) })
    }

    @Test
    fun assignFolderGroupIds_dropsRemovedFolderEntries() {
        val first = NoveliaShelfTabs.assignFolderGroupIds(listOf("a", "b", "c"))
        val after = NoveliaShelfTabs.assignFolderGroupIds(
            listOf("a", "c"),
            previous = first,
        )
        assertEquals(setOf("a", "c"), after.keys)
        assertEquals(first.getValue("a"), after.getValue("a"))
        assertEquals(first.getValue("c"), after.getValue("c"))
        assertFalse(after.containsKey("b"))
    }

    @Test
    fun buildSyntheticGroups_preservesDisplayOrderButStableIds() {
        val folders = listOf(
            NoveliaFavoredFolder(id = "z", title = "Z", kind = NoveliaContentKind.Web),
            NoveliaFavoredFolder(id = "a", title = "A", kind = NoveliaContentKind.Web),
        )
        val (groups1, map1, idByFavored1) = NoveliaShelfTabs.buildSyntheticGroups(
            kind = NoveliaContentKind.Web,
            folders = folders,
            allLabel = "全部",
        )
        val (groups2, map2, idByFavored2) = NoveliaShelfTabs.buildSyntheticGroups(
            kind = NoveliaContentKind.Web,
            folders = folders.reversed(),
            allLabel = "全部",
            previousIds = idByFavored1,
        )
        assertEquals(map1, map2)
        assertEquals(idByFavored1, idByFavored2)
        // 展示顺序跟随传入 folders
        assertEquals("Z", groups1[1].groupName)
        assertEquals("A", groups1[2].groupName)
        assertEquals("A", groups2[1].groupName)
        assertEquals("Z", groups2[2].groupName)
        // 但同一 favoredId 的 groupId 不变
        assertEquals(map1.getValue(groups1[1].groupId), "z")
        assertEquals(map2.getValue(groups2[2].groupId), "z")
        assertNotEquals(groups1[1].groupId, NoveliaShelfTabs.ALL)
        assertTrue(NoveliaShelfTabs.isFolder(groups1[1].groupId))
    }

    @Test
    fun buildSyntheticGroups_addingFolderKeepsOldIds() {
        val baseFolders = listOf(
            NoveliaFavoredFolder(id = "old", title = "Old", kind = NoveliaContentKind.Wenku),
        )
        val (_, _, prev) = NoveliaShelfTabs.buildSyntheticGroups(
            kind = NoveliaContentKind.Wenku,
            folders = baseFolders,
            allLabel = "全部",
        )
        val expanded = baseFolders + NoveliaFavoredFolder(
            id = "new",
            title = "New",
            kind = NoveliaContentKind.Wenku,
        )
        val (groups, folderIds, next) = NoveliaShelfTabs.buildSyntheticGroups(
            kind = NoveliaContentKind.Wenku,
            folders = expanded,
            allLabel = "全部",
            previousIds = prev,
        )
        assertEquals(prev.getValue("old"), next.getValue("old"))
        assertEquals(prev.getValue("old"), groups[1].groupId)
        assertEquals("old", folderIds.getValue(groups[1].groupId))
        assertEquals("new", folderIds.getValue(groups[2].groupId))
        assertNotEquals(next.getValue("old"), next.getValue("new"))
    }

    @Test
    fun filterByCloudTab_allKeepsEveryBook() {
        val items = listOf(variable("a"), variable("b"), null)
        val kept = NoveliaShelfTabs.filterByCloudTab(
            items = items,
            groupId = NoveliaShelfTabs.ALL,
            folderIds = emptyMap(),
            variableOf = { it },
        )
        assertEquals(items, kept)
        assertNull(NoveliaShelfTabs.resolveFavoredId(NoveliaShelfTabs.ALL, emptyMap()))
    }

    @Test
    fun filterByCloudTab_folderKeepsOnlyMatchingFavoredId() {
        val folders = listOf(
            NoveliaFavoredFolder(id = "keep", title = "Keep", kind = NoveliaContentKind.Web),
            NoveliaFavoredFolder(id = "other", title = "Other", kind = NoveliaContentKind.Web),
        )
        val (groups, folderIds, _) = NoveliaShelfTabs.buildSyntheticGroups(
            kind = NoveliaContentKind.Web,
            folders = folders,
            allLabel = "全部",
        )
        val keepGroupId = folderIds.entries.single { it.value == "keep" }.key
        val items = listOf(variable("keep"), variable("other"), variable("keep"), null)
        val kept = NoveliaShelfTabs.filterByCloudTab(
            items = items,
            groupId = keepGroupId,
            folderIds = folderIds,
            variableOf = { it },
        )
        assertEquals(listOf(variable("keep"), variable("keep")), kept)
        assertEquals("keep", NoveliaShelfTabs.resolveFavoredId(keepGroupId, folderIds))
        assertEquals("全部", NoveliaShelfTabs.resolveTabName(NoveliaShelfTabs.ALL, groups))
        assertEquals("Keep", NoveliaShelfTabs.resolveTabName(keepGroupId, groups))
    }

    @Test
    fun sameFavoredId_needsKindToPickOriginQuery() {
        assertEquals(BookGroup.IdNoveliaWeb, NoveliaShelfTabs.originGroupId(NoveliaContentKind.Web))
        assertEquals(BookGroup.IdNoveliaWenku, NoveliaShelfTabs.originGroupId(NoveliaContentKind.Wenku))
        assertNotEquals(
            NoveliaShelfTabs.originGroupId(NoveliaContentKind.Web),
            NoveliaShelfTabs.originGroupId(NoveliaContentKind.Wenku),
        )
        val webIds = NoveliaShelfTabs.assignFolderGroupIds(listOf("default"))
        val wenkuIds = NoveliaShelfTabs.assignFolderGroupIds(listOf("default"))
        assertEquals(webIds.getValue("default"), wenkuIds.getValue("default"))
        val folderId = webIds.getValue("default")
        val folderIds = mapOf(folderId to "default")
        val mixed = listOf(variable("default"), variable("other"))
        assertEquals(
            listOf(variable("default")),
            NoveliaShelfTabs.filterByCloudTab(mixed, folderId, folderIds) { it },
        )
    }

    @Test
    fun pinnedFromVariable_roundtrip() {
        val withPin = withPinnedVariable(null, true)
        assertTrue(pinnedFromVariable(withPin))
        val withoutPin = withPinnedVariable(withPin, false)
        assertNull(withoutPin)
        assertFalse(pinnedFromVariable(withoutPin))
    }

    @Test
    fun pinnedFromVariable_preservesOtherKeys() {
        val withFavored = NoveliaShelfMerger.withFavoredId(null, "folder-1")
        val withBoth = withPinnedVariable(withFavored, true)
        assertTrue(pinnedFromVariable(withBoth))
        assertEquals("folder-1", NoveliaShelfMerger.favoredIdOf(
            io.novelia.app.data.entities.Book(bookUrl = "u", origin = "o", name = "n", author = "a",
                variable = withBoth)
        ))
    }

    @Test
    fun pinnedFromVariable_invalidJson() {
        assertFalse(pinnedFromVariable(null))
        assertFalse(pinnedFromVariable(""))
        assertFalse(pinnedFromVariable("not json"))
        assertFalse(pinnedFromVariable("{\"pinned\":\"yes\"}"))
    }

    @Test
    fun withPinnedVariable_false_removesKey() {
        val withPin = withPinnedVariable(null, true)
        assertTrue(pinnedFromVariable(withPin))
        val removed = withPinnedVariable(withPin, false)
        assertNull(removed)
    }

    private fun variable(favoredId: String): String =
        NoveliaShelfMerger.withFavoredId(null, favoredId)
}