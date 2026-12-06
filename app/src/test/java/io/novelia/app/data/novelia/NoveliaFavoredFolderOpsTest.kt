package io.novelia.app.data.novelia

import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaFavoredFolder
import io.novelia.app.domain.novelia.NoveliaFavoredFolderLists
import io.novelia.app.domain.novelia.NoveliaShelfGateway
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoveliaFavoredFolderOpsTest {

    @Test
    fun `shared favored id is single or null`() {
        assertEquals("a", sharedFavoredId(listOf("a", "a")))
        assertEquals("a", favoredIdOfBooks(setOf("1", "2")) { "a" })
        assertNull(sharedFavoredId(listOf("a", "b")))
        assertNull(sharedFavoredId(listOf(null, null)))
        assertEquals("a", sharedFavoredId(listOf("a", null, "a", "")))
        assertNull(favoredIdOfBooks(setOf("1", "2")) { url -> if (url == "1") "a" else "b" })
    }

    @Test
    fun `create folder refuses when not logged in`() = runTest {
        var created = false
        val error = runCatching {
            createNoveliaFavoredFolder(
                isLoggedIn = false,
                folderCount = 0,
                title = "新夹",
            ) {
                created = true
                "id"
            }
        }.exceptionOrNull()
        assertTrue(error is NoveliaFavoredFolderLoginRequired)
        assertTrue(!created)
    }

    @Test
    fun `create folder refuses when at limit`() = runTest {
        var created = false
        val error = runCatching {
            createNoveliaFavoredFolder(
                isLoggedIn = true,
                folderCount = NOVELIA_FAVORED_FOLDER_LIMIT,
                title = "新夹",
            ) {
                created = true
                "id"
            }
        }.exceptionOrNull()
        assertTrue(error is NoveliaFavoredFolderLimitReached)
        assertTrue(!created)
    }

    @Test
    fun `create folder trims title and returns id`() = runTest {
        val id = createNoveliaFavoredFolder(
            isLoggedIn = true,
            folderCount = 1,
            title = "  追更  ",
        ) { name ->
            assertEquals("追更", name)
            "folder-1"
        }
        assertEquals("folder-1", id)
    }

    @Test
    fun `delete only does not touch books`() = runTest {
        var deleted = false
        var unfavorited = 0
        var migrated = 0
        val result = deleteNoveliaFavoredFolderWithMode(
            mode = DeleteFolderMode.ONLY,
            targetFolderId = null,
            books = listOf(NoveliaFolderBookRef("u1", NoveliaBookMirror.ORIGIN_WEB)),
            deleteFolder = { deleted = true },
            unfavorite = { unfavorited++ },
            migrate = { _, _ -> migrated++ },
        )
        assertTrue(deleted)
        assertEquals(0, unfavorited)
        assertEquals(0, migrated)
        assertEquals(0, result.total)
    }

    @Test
    fun `delete unfavorite removes books`() = runTest {
        val removed = mutableListOf<String>()
        val result = deleteNoveliaFavoredFolderWithMode(
            mode = DeleteFolderMode.UNFAVORITE,
            targetFolderId = null,
            books = listOf(
                NoveliaFolderBookRef("u1", NoveliaBookMirror.ORIGIN_WEB),
                NoveliaFolderBookRef("u2", NoveliaBookMirror.ORIGIN_WENKU),
            ),
            deleteFolder = {},
            unfavorite = { removed += it.bookUrl },
            migrate = { _, _ -> error("migrate should not run") },
        )
        assertEquals(listOf("u1", "u2"), removed)
        assertEquals(2, result.succeeded)
        assertEquals(0, result.failed)
    }

    @Test
    fun `delete migrate moves books`() = runTest {
        val moved = mutableListOf<Pair<String, String>>()
        val result = deleteNoveliaFavoredFolderWithMode(
            mode = DeleteFolderMode.MIGRATE,
            targetFolderId = "target",
            books = listOf(NoveliaFolderBookRef("u1", NoveliaBookMirror.ORIGIN_WEB)),
            deleteFolder = {},
            unfavorite = { error("unfavorite should not run") },
            migrate = { book, target -> moved += book.bookUrl to target },
        )
        assertEquals(listOf("u1" to "target"), moved)
        assertEquals(1, result.succeeded)
    }

    @Test
    fun `delete migrate without target counts all as failed`() = runTest {
        var migrated = 0
        val result = deleteNoveliaFavoredFolderWithMode(
            mode = DeleteFolderMode.MIGRATE,
            targetFolderId = null,
            books = listOf(
                NoveliaFolderBookRef("u1", NoveliaBookMirror.ORIGIN_WEB),
                NoveliaFolderBookRef("u2", NoveliaBookMirror.ORIGIN_WEB),
            ),
            deleteFolder = {},
            unfavorite = {},
            migrate = { _, _ -> migrated++ },
        )
        assertEquals(0, migrated)
        assertEquals(0, result.succeeded)
        assertEquals(2, result.failed)
    }

    @Test
    fun `MoveToFavored overlay holds one or many urls`() {
        val single = io.novelia.app.ui.main.bookshelf.BookshelfOverlay.MoveToFavored(setOf("a"))
        val multi = io.novelia.app.ui.main.bookshelf.BookshelfOverlay.MoveToFavored(setOf("a", "b"))
        assertEquals(setOf("a"), single.bookUrls)
        assertEquals(2, multi.bookUrls.size)
    }

    @Test
    fun `create folder via store and gateway trims title`() = runTest {
        val store = folderStoreWith(NoveliaFavoredFolder("default", "默认", NoveliaContentKind.Web))
        val gateway = RecordingShelfGateway()
        val id = createNoveliaFavoredFolder(
            isLoggedIn = true,
            folderStore = store,
            shelfGateway = gateway,
            kind = NoveliaContentKind.Web,
            title = "  追更  ",
        )
        assertEquals("new-追更", id)
        assertEquals(listOf(NoveliaContentKind.Web to "追更"), gateway.created)
    }

    @Test
    fun `create folder via store refuses login and limit`() = runTest {
        val store = folderStoreWith(
            *List(NOVELIA_FAVORED_FOLDER_LIMIT) { index ->
                NoveliaFavoredFolder("f$index", "夹$index", NoveliaContentKind.Web)
            }.toTypedArray(),
        )
        val gateway = RecordingShelfGateway()
        val loginError = runCatching {
            createNoveliaFavoredFolder(
                isLoggedIn = false,
                folderStore = store,
                shelfGateway = gateway,
                kind = NoveliaContentKind.Web,
                title = "新夹",
            )
        }.exceptionOrNull()
        assertTrue(loginError is NoveliaFavoredFolderLoginRequired)

        val limitError = runCatching {
            createNoveliaFavoredFolder(
                isLoggedIn = true,
                folderStore = store,
                shelfGateway = gateway,
                kind = NoveliaContentKind.Web,
                title = "新夹",
            )
        }.exceptionOrNull()
        assertTrue(limitError is NoveliaFavoredFolderLimitReached)
        assertTrue(gateway.created.isEmpty())
    }

    @Test
    fun `delete only via gateway does not touch books`() = runTest {
        val gateway = RecordingShelfGateway()
        val result = deleteNoveliaFavoredFolderWithMode(
            shelfGateway = gateway,
            kind = NoveliaContentKind.Web,
            folderId = "folder-1",
            mode = DeleteFolderMode.ONLY,
            targetFolderId = null,
            books = listOf(NoveliaFolderBookRef("u1", NoveliaBookMirror.ORIGIN_WEB)),
        )
        assertEquals(listOf(NoveliaContentKind.Web to "folder-1"), gateway.deleted)
        assertTrue(gateway.unfavorited.isEmpty())
        assertTrue(gateway.migrated.isEmpty())
        assertEquals(0, result.total)
    }

    @Test
    fun `remove favorites refuses when not logged in`() = runTest {
        var unfavorited = 0
        val error = runCatching {
            removeNoveliaFavorites(
                isLoggedIn = false,
                books = listOf(NoveliaFolderBookRef("u1", NoveliaBookMirror.ORIGIN_WEB)),
            ) { unfavorited++ }
        }.exceptionOrNull()
        assertTrue(error is NoveliaFavoredFolderLoginRequired)
        assertEquals(0, unfavorited)
    }

    @Test
    fun `remove favorites uses removeByBookUrl and skips local`() = runTest {
        val gateway = RecordingShelfGateway()
        val result = removeNoveliaFavorites(
            isLoggedIn = true,
            books = listOf(
                NoveliaFolderBookRef("u1", NoveliaBookMirror.ORIGIN_WEB),
                NoveliaFolderBookRef("local", "loc_book"),
                NoveliaFolderBookRef("u2", NoveliaBookMirror.ORIGIN_WENKU),
            ),
        ) { gateway.removeByBookUrl(it.bookUrl, it.origin) }
        assertEquals(listOf("u1", "u2"), gateway.unfavorited)
        assertEquals(2, result.succeeded)
        assertEquals(0, result.failed)
    }

    @Test
    fun `remove favorites counts individual failures`() = runTest {
        val result = removeNoveliaFavorites(
            isLoggedIn = true,
            books = listOf(
                NoveliaFolderBookRef("ok", NoveliaBookMirror.ORIGIN_WEB),
                NoveliaFolderBookRef("bad", NoveliaBookMirror.ORIGIN_WEB),
            ),
        ) { book ->
            if (book.bookUrl == "bad") error("boom")
        }
        assertEquals(1, result.succeeded)
        assertEquals(1, result.failed)
    }

    @Test
    fun `folderBooksOf keeps only matching folder`() {
        val inFolder = NoveliaShelfMerger.toMirrorBook(
            NoveliaBookSummary(stableId = "syosetu:n1", title = "One", favoredId = "a"),
            NoveliaContentKind.Web,
        )
        val other = NoveliaShelfMerger.toMirrorBook(
            NoveliaBookSummary(stableId = "syosetu:n2", title = "Two", favoredId = "b"),
            NoveliaContentKind.Web,
        )
        val refs = folderBooksOf(listOf(inFolder, other), "a")
        assertEquals(listOf(inFolder.bookUrl), refs.map { it.bookUrl })
        assertEquals(NoveliaBookMirror.ORIGIN_WEB, refs.single().origin)
    }

    private fun folderStoreWith(vararg folders: NoveliaFavoredFolder): NoveliaFavoredFolderStore {
        val web = folders.filter { it.kind == NoveliaContentKind.Web }
        val wenku = folders.filter { it.kind == NoveliaContentKind.Wenku }
        return NoveliaFavoredFolderStore(
            loadCached = { NoveliaFavoredFolderLists(web = web, wenku = wenku) },
        )
    }
}

private class RecordingShelfGateway : NoveliaShelfGateway {
    val created = mutableListOf<Pair<NoveliaContentKind, String>>()
    val deleted = mutableListOf<Pair<NoveliaContentKind, String>>()
    val unfavorited = mutableListOf<String>()
    val migrated = mutableListOf<Pair<String, String>>()

    override suspend fun syncFolders() = Unit
    override suspend fun syncKind(
        kind: NoveliaContentKind,
        force: Boolean,
        pageSize: Int,
    ) = Unit
    override fun invalidate(kind: NoveliaContentKind) = Unit
    override suspend fun syncAll(pageSize: Int) = Unit
    override suspend fun addWeb(
        providerId: String,
        novelId: String,
        summary: NoveliaBookSummary,
        favoredId: String,
    ) = Unit
    override suspend fun addWenku(
        novelId: String,
        summary: NoveliaBookSummary,
        favoredId: String,
    ) = Unit
    override suspend fun putFavorite(bookUrl: String, origin: String, favoredId: String) {
        migrated += bookUrl to favoredId
    }
    override suspend fun deleteFavorite(bookUrl: String, origin: String) = Unit
    override suspend fun removeByBookUrl(bookUrl: String, origin: String) {
        unfavorited += bookUrl
    }
    override suspend fun createFolder(kind: NoveliaContentKind, title: String): String {
        created += kind to title
        return "new-$title"
    }
    override suspend fun renameFolder(kind: NoveliaContentKind, id: String, title: String) = Unit
    override suspend fun deleteFolder(kind: NoveliaContentKind, id: String) {
        deleted += kind to id
    }
}