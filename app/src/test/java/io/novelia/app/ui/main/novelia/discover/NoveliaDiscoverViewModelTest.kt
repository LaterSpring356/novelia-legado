package io.novelia.app.ui.main.novelia.discover

import io.novelia.app.data.novelia.DeleteFolderMode
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.dao.BookDao
import io.novelia.app.data.dao.BookChapterDao
import io.novelia.app.data.entities.Book
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.data.novelia.api.AuthTokenProvider
import io.novelia.app.domain.novelia.NoveliaBanner
import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaDiscoverRepository
import io.novelia.app.domain.novelia.NoveliaPage
import io.novelia.app.domain.novelia.NoveliaSearchFilters
import io.novelia.app.domain.novelia.NoveliaShelfGateway
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaWordCountFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class NoveliaDiscoverViewModelTest {

    @Test
    fun `favorite markers react to shelf changes login and logout without catalog reload`() = runTest(testDispatcher) {
        val url = NoveliaBookMirror.webBookUrl("syosetu", "1")
        val wenkuUrl = NoveliaBookMirror.wenkuBookUrl("1")
        val favorites = MutableStateFlow(listOf(url))
        val sessions = MutableStateFlow<NoveliaSession?>(NoveliaSession("token"))
        val bookDao = Proxy.newProxyInstance(BookDao::class.java.classLoader, arrayOf(BookDao::class.java)) { _, method, args ->
            check(method.name == "flowShelfBookUrls")
            assertEquals(listOf(NoveliaBookMirror.ORIGIN_WEB, NoveliaBookMirror.ORIGIN_WENKU), args!![0])
            favorites
        } as BookDao
        val chapters = Proxy.newProxyInstance(BookChapterDao::class.java.classLoader, arrayOf(BookChapterDao::class.java)) { _, _, _ ->
            error("chapter queries are not needed for favorite markers")
        } as BookChapterDao
        val vm = NoveliaDiscoverViewModel(
            repository = FakeDiscoverRepository({ webPage() }, { wenkuPage() }),
            shelfGateway = NoOpShelfGateway,
            authTokenProvider = object : AuthTokenProvider, NoveliaSessionGateway {
                override suspend fun accessToken() = sessions.value?.accessToken
                override suspend fun getSession() = sessions.value
                override fun observeSession() = sessions
            },
            bookRepository = BookRepository(bookDao, chapters),
        )
        advanceUntilIdle()
        assertEquals(setOf(url), vm.uiState.value.favoriteBookUrls)
        favorites.value = listOf(wenkuUrl)
        advanceUntilIdle()
        assertEquals(setOf(wenkuUrl), vm.uiState.value.favoriteBookUrls)
        sessions.value = null
        advanceUntilIdle()
        assertTrue(vm.uiState.value.favoriteBookUrls.isEmpty())
        sessions.value = NoveliaSession("new-token")
        advanceUntilIdle()
        assertEquals(setOf(wenkuUrl), vm.uiState.value.favoriteBookUrls)
        assertTrue(vm.uiState.value.active.items.isEmpty())
    }

    @Test
    fun `disabled discover banners skip requests and resume when enabled`() = runTest(testDispatcher) {
        var enabled = false
        var bannerRequests = 0
        val repository = object : NoveliaDiscoverRepository {
            override suspend fun listBanners(): List<NoveliaBanner> {
                bannerRequests += 1
                return emptyList()
            }

            override suspend fun list(
                kind: NoveliaContentKind,
                page: Int,
                pageSize: Int,
                query: String,
                filters: NoveliaSearchFilters,
            ): NoveliaPage<NoveliaBookSummary> = webPage()
        }
        val vm = NoveliaDiscoverViewModel(
            repository = repository,
            shelfGateway = NoOpShelfGateway,
            authTokenProvider = { "token" },
            bannerEnabled = { enabled },
        )

        vm.onIntent(NoveliaDiscoverIntent.LoadInitial)
        advanceUntilIdle()
        assertEquals(0, bannerRequests)
        assertTrue(vm.uiState.value.active.items.isNotEmpty())

        enabled = true
        vm.onIntent(NoveliaDiscoverIntent.LoadInitial)
        advanceUntilIdle()
        assertEquals(1, bannerRequests)
    }

    @Test
    fun `word filter reloads discover and retains pagination after empty filtered page`() = runTest(testDispatcher) {
        val requested = mutableListOf<Pair<Int, NoveliaSearchFilters>>()
        val vm = NoveliaDiscoverViewModel(
            repository = object : NoveliaDiscoverRepository {
                override suspend fun list(kind: NoveliaContentKind, page: Int, pageSize: Int, query: String, filters: NoveliaSearchFilters): NoveliaPage<NoveliaBookSummary> {
                    requested += page to filters
                    return if (page == 0) NoveliaPage(emptyList(), 5000, unfilteredItemCount = pageSize)
                    else NoveliaPage(listOf(NoveliaBookSummary("syosetu:1", "Found")), 5000, unfilteredItemCount = 1)
                }
            },
            shelfGateway = NoOpShelfGateway,
            authTokenProvider = { "token" },
        )
        vm.onIntent(NoveliaDiscoverIntent.SetWebFilter(wordCount = NoveliaWordCountFilter.Above1M))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.active.hasMore)
        assertEquals(NoveliaWordCountFilter.Above1M, requested.last().second.wordCount)
        vm.onIntent(NoveliaDiscoverIntent.LoadNextPage(DiscoverSection.Web))
        advanceUntilIdle()
        assertEquals(listOf(0, 1), requested.map { it.first })
        assertEquals("Found", vm.uiState.value.active.items.single().title)
        assertTrue(!vm.uiState.value.active.hasMore)
        vm.onIntent(NoveliaDiscoverIntent.ResetFilters)
        advanceUntilIdle()
        assertEquals(NoveliaWordCountFilter.Any, requested.last().second.wordCount)
    }

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `switching section preserves previous items`() = runTest(testDispatcher) {
        val vm = viewModelWith(webPage(), wenkuPage())
        vm.onIntent(NoveliaDiscoverIntent.LoadInitial)
        advanceUntilIdle()
        vm.onIntent(NoveliaDiscoverIntent.SelectSection(DiscoverSection.Wenku))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.sections.getValue(DiscoverSection.Web).items.isNotEmpty())
        assertTrue(vm.uiState.value.sections.getValue(DiscoverSection.Wenku).items.isNotEmpty())
    }

    @Test
    fun `append failure keeps current list`() = runTest(testDispatcher) {
        val vm = viewModelWithAppendFailure()
        vm.onIntent(NoveliaDiscoverIntent.LoadInitial)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.active.items.isNotEmpty())
        vm.onIntent(NoveliaDiscoverIntent.LoadNextPage(DiscoverSection.Web))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.active.items.isNotEmpty())
        assertNotNull(vm.uiState.value.active.appendError)
    }

    @Test
    fun `es result window error stops further paging`() = runTest(testDispatcher) {
        val vm = viewModelWithResultWindowFailure()
        vm.onIntent(NoveliaDiscoverIntent.LoadInitial)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.active.hasMore)
        vm.onIntent(NoveliaDiscoverIntent.LoadNextPage(DiscoverSection.Web))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.active.items.isNotEmpty())
        assertTrue(!vm.uiState.value.active.hasMore)
        assertNotNull(vm.uiState.value.active.appendError)
    }

    @Test
    fun `load next page uses local index not api total pageNumber`() = runTest(testDispatcher) {
        val requestedPages = mutableListOf<Int>()
        val repo = FakeDiscoverRepository(
            webResponse = { page ->
                requestedPages += page
                // Upstream returns total page count (often 5000), not the current page index.
                NoveliaPage(
                    items = (1..20).map { i ->
                        NoveliaBookSummary(stableId = "syosetu:p$page-n$i", title = "Web Novel $page-$i")
                    },
                    pageNumber = 5000,
                )
            },
            wenkuResponse = { wenkuPage() },
        )
        val vm = NoveliaDiscoverViewModel(
            repository = repo,
            shelfGateway = NoOpShelfGateway,
            authTokenProvider = { "token" },
        )
        vm.onIntent(NoveliaDiscoverIntent.LoadInitial)
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.active.page)
        assertTrue(vm.uiState.value.active.hasMore)

        vm.onIntent(NoveliaDiscoverIntent.LoadNextPage(DiscoverSection.Web))
        advanceUntilIdle()
        assertEquals(listOf(0, 1), requestedPages)
        assertEquals(1, vm.uiState.value.active.page)
        assertEquals(40, vm.uiState.value.active.items.size)
        assertTrue(vm.uiState.value.active.hasMore)
    }

    @Test
    fun `soft refresh prepends only unseen books and keeps page`() = runTest(testDispatcher) {
        var call = 0
        val repo = FakeDiscoverRepository(
            webResponse = {
                call += 1
                if (call == 1) {
                    NoveliaPage(
                        items = listOf(
                            NoveliaBookSummary(stableId = "a:1", title = "Old 1"),
                            NoveliaBookSummary(stableId = "a:2", title = "Old 2"),
                        ),
                        pageNumber = 5000,
                    )
                } else {
                    NoveliaPage(
                        items = listOf(
                            NoveliaBookSummary(stableId = "a:0", title = "New 0"),
                            NoveliaBookSummary(stableId = "a:1", title = "Old 1"),
                        ),
                        pageNumber = 5000,
                    )
                }
            },
            wenkuResponse = { wenkuPage() },
        )
        val vm = NoveliaDiscoverViewModel(
            repository = repo,
            shelfGateway = NoOpShelfGateway,
            authTokenProvider = { "token" },
        )
        vm.onIntent(NoveliaDiscoverIntent.LoadInitial)
        advanceUntilIdle()
        assertEquals(listOf("a:1", "a:2"), vm.uiState.value.active.items.map { it.stableId })

        vm.onIntent(NoveliaDiscoverIntent.Refresh(DiscoverSection.Web))
        advanceUntilIdle()
        assertEquals(listOf("a:0", "a:1", "a:2"), vm.uiState.value.active.items.map { it.stableId })
        assertEquals(1, vm.uiState.value.active.scrollCompensateBy)
        assertEquals(0, vm.uiState.value.active.page)
    }

    @Test
    fun `browse stays catalog query after initial load`() = runTest(testDispatcher) {
        val queries = mutableListOf<Pair<NoveliaContentKind, String>>()
        val repo = FakeDiscoverRepository(
            webResponse = { page, query ->
                queries += NoveliaContentKind.Web to query
                NoveliaPage(
                    items = listOf(
                        NoveliaBookSummary(stableId = "web:$query-$page", title = "Web $query"),
                    ),
                    pageNumber = 1,
                )
            },
            wenkuResponse = { page, query ->
                queries += NoveliaContentKind.Wenku to query
                NoveliaPage(
                    items = listOf(
                        NoveliaBookSummary(stableId = "wenku:$query-$page", title = "Wenku $query"),
                    ),
                    pageNumber = 1,
                )
            },
        )
        val vm = NoveliaDiscoverViewModel(
            repository = repo,
            shelfGateway = NoOpShelfGateway,
            authTokenProvider = { "token" },
        )
        vm.onIntent(NoveliaDiscoverIntent.LoadInitial)
        advanceUntilIdle()
        assertEquals("", vm.uiState.value.query)
        assertEquals("", vm.uiState.value.sections.getValue(DiscoverSection.Web).loadedQuery)
        assertTrue(queries.any { it == NoveliaContentKind.Web to "" })
    }

    @Test
    fun `offline favorite requires explicit opt in`() = runTest(testDispatcher) {
        val gateway = RecordingShelfGateway()
        val vm = NoveliaDiscoverViewModel(
            repository = FakeDiscoverRepository(
                webResponse = { webPage() },
                wenkuResponse = { wenkuPage() },
            ),
            shelfGateway = gateway,
            authTokenProvider = { null },
            bookRepository = offlineRepository(mutableListOf()),
            offlineFavoritesEnabled = { false },
        )
        val effects = mutableListOf<NoveliaDiscoverEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        vm.onIntent(
            NoveliaDiscoverIntent.AddToShelf(
                item = NoveliaBookSummary("syosetu:1", "Offline"),
                section = DiscoverSection.Web,
            )
        )
        advanceUntilIdle()
        assertTrue(effects.any { it is NoveliaDiscoverEffect.RequireLogin })
        job.cancel()
    }

    @Test
    fun `offline favorite stores local mirror when enabled`() = runTest(testDispatcher) {
        val inserted = mutableListOf<Book>()
        val insertedSignal = CompletableDeferred<Unit>()
        val vm = NoveliaDiscoverViewModel(
            repository = FakeDiscoverRepository(
                webResponse = { webPage() },
                wenkuResponse = { wenkuPage() },
            ),
            shelfGateway = NoOpShelfGateway,
            authTokenProvider = { null },
            bookRepository = offlineRepository(inserted, insertedSignal),
            offlineFavoritesEnabled = { true },
        )
        val effects = mutableListOf<NoveliaDiscoverEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        vm.onIntent(
            NoveliaDiscoverIntent.AddToShelf(
                item = NoveliaBookSummary("syosetu:1", "Offline"),
                section = DiscoverSection.Web,
                favoredId = "folder-1",
            )
        )
        advanceUntilIdle()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { insertedSignal.await() }
        }
        advanceUntilIdle()
        assertEquals(1, inserted.size)
        assertEquals(
            "folder-1",
            io.novelia.app.data.novelia.NoveliaShelfMerger.favoredIdOf(inserted.single()),
        )
        assertTrue(
            effects.any {
                it is NoveliaDiscoverEffect.ShowToastRes &&
                    it.messageRes == io.novelia.app.R.string.offline_favorite_saved
            }
        )
        job.cancel()
    }

    @Test
    fun `create folder when logged out emits login and skips gateway`() = runTest(testDispatcher) {
        val gateway = RecordingShelfGateway()
        val vm = NoveliaDiscoverViewModel(
            repository = FakeDiscoverRepository(
                webResponse = { webPage() },
                wenkuResponse = { wenkuPage() },
            ),
            shelfGateway = gateway,
            authTokenProvider = { null },
        )
        val effects = mutableListOf<NoveliaDiscoverEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        var created: String? = "sentinel"
        vm.createFavoredFolder(NoveliaContentKind.Web, "新夹") { created = it }
        advanceUntilIdle()
        assertNull(created)
        assertTrue(effects.any { it is NoveliaDiscoverEffect.RequireLogin })
        assertTrue(gateway.created.isEmpty())
        job.cancel()
    }

    @Test
    fun `create folder when logged in returns new id`() = runTest(testDispatcher) {
        val gateway = RecordingShelfGateway()
        val vm = NoveliaDiscoverViewModel(
            repository = FakeDiscoverRepository(
                webResponse = { webPage() },
                wenkuResponse = { wenkuPage() },
            ),
            shelfGateway = gateway,
            authTokenProvider = { "token" },
        )
        var created: String? = null
        vm.createFavoredFolder(NoveliaContentKind.Web, "  追更  ") { created = it }
        advanceUntilIdle()
        assertEquals("new-追更", created)
        assertEquals(listOf(NoveliaContentKind.Web to "追更"), gateway.created)
    }

    @Test
    fun `delete folder only removes metadata`() = runTest(testDispatcher) {
        val gateway = RecordingShelfGateway()
        val vm = NoveliaDiscoverViewModel(
            repository = FakeDiscoverRepository(
                webResponse = { webPage() },
                wenkuResponse = { wenkuPage() },
            ),
            shelfGateway = gateway,
            authTokenProvider = { "token" },
        )
        vm.deleteFavoredFolder(NoveliaContentKind.Web, "folder-1", DeleteFolderMode.ONLY)
        advanceUntilIdle()
        assertEquals(listOf(NoveliaContentKind.Web to "folder-1"), gateway.deleted)
        assertTrue(gateway.unfavorited.isEmpty())
        assertTrue(gateway.migrated.isEmpty())
    }

    @Test
    fun `delete folder when logged out emits login`() = runTest(testDispatcher) {
        val gateway = RecordingShelfGateway()
        val vm = NoveliaDiscoverViewModel(
            repository = FakeDiscoverRepository(
                webResponse = { webPage() },
                wenkuResponse = { wenkuPage() },
            ),
            shelfGateway = gateway,
            authTokenProvider = { null },
        )
        val effects = mutableListOf<NoveliaDiscoverEffect>()
        val job = launch { vm.effects.collect { effects += it } }
        vm.deleteFavoredFolder(NoveliaContentKind.Web, "folder-1", DeleteFolderMode.ONLY)
        advanceUntilIdle()
        assertTrue(effects.any { it is NoveliaDiscoverEffect.RequireLogin })
        assertTrue(gateway.deleted.isEmpty())
        job.cancel()
    }

    private fun offlineRepository(
        inserted: MutableList<Book>,
        insertedSignal: CompletableDeferred<Unit> = CompletableDeferred(),
    ): BookRepository {
        val bookDao = Proxy.newProxyInstance(
            BookDao::class.java.classLoader,
            arrayOf(BookDao::class.java),
        ) { _, method, args ->
            when (method.name) {
                "flowShelfBookUrls" -> MutableStateFlow(emptyList<String>())
                "getBook" -> null
                "getMinOrder" -> -1
                "insert" -> {
                    @Suppress("UNCHECKED_CAST")
                    inserted += (args!![0] as Array<Book>).toList()
                    insertedSignal.complete(Unit)
                }
                else -> error("Unexpected BookDao method: ${method.name}")
            }
        } as BookDao
        val chapterDao = Proxy.newProxyInstance(
            BookChapterDao::class.java.classLoader,
            arrayOf(BookChapterDao::class.java),
        ) { _, method, _ ->
            error("Unexpected BookChapterDao method: ${method.name}")
        } as BookChapterDao
        return BookRepository(bookDao, chapterDao)
    }

    private fun webPage(pageNumber: Int = 5000): NoveliaPage<NoveliaBookSummary> {
        return NoveliaPage(
            items = (1..20).map { i ->
                NoveliaBookSummary(stableId = "syosetu:n$i-$pageNumber", title = "Web Novel $i")
            },
            pageNumber = pageNumber,
        )
    }

    private fun wenkuPage(): NoveliaPage<NoveliaBookSummary> {
        return NoveliaPage(
            items = listOf(
                NoveliaBookSummary(stableId = "wenku:1", title = "Wenku Book 1"),
                NoveliaBookSummary(stableId = "wenku:2", title = "Wenku Book 2"),
            ),
            pageNumber = 5000,
        )
    }

    private fun viewModelWith(
        webPage: NoveliaPage<NoveliaBookSummary>,
        wenkuPage: NoveliaPage<NoveliaBookSummary>,
    ): NoveliaDiscoverViewModel {
        val repo = FakeDiscoverRepository(
            webResponse = { webPage },
            wenkuResponse = { wenkuPage },
        )
        return NoveliaDiscoverViewModel(
            repository = repo,
            shelfGateway = NoOpShelfGateway,
            authTokenProvider = { "token" },
        )
    }

    private fun viewModelWithAppendFailure(): NoveliaDiscoverViewModel {
        var firstCall = true
        val repo = FakeDiscoverRepository(
            webResponse = {
                if (firstCall) {
                    firstCall = false
                    webPage()
                } else {
                    throw IOException("append failed")
                }
            },
            wenkuResponse = { wenkuPage() },
        )
        return NoveliaDiscoverViewModel(
            repository = repo,
            shelfGateway = NoOpShelfGateway,
            authTokenProvider = { "token" },
        )
    }

    private fun viewModelWithResultWindowFailure(): NoveliaDiscoverViewModel {
        var firstCall = true
        val repo = FakeDiscoverRepository(
            webResponse = {
                if (firstCall) {
                    firstCall = false
                    webPage()
                } else {
                    throw IOException(
                        "RequestIsWrong 400: Result window is too large, from + size must be " +
                            "less than or equal to: [10000] but was [10056]. " +
                            "See the scroll api for a more efficient way to request large data sets. " +
                            "This limit can be set by changing the [index.max_result_window] " +
                            "index level setting."
                    )
                }
            },
            wenkuResponse = { wenkuPage() },
        )
        return NoveliaDiscoverViewModel(
            repository = repo,
            shelfGateway = NoOpShelfGateway,
            authTokenProvider = { "token" },
        )
    }
}

private object NoOpShelfGateway : NoveliaShelfGateway by RecordingShelfGateway()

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

private class FakeDiscoverRepository(
    val webResponse: (page: Int, query: String) -> NoveliaPage<NoveliaBookSummary>,
    val wenkuResponse: (page: Int, query: String) -> NoveliaPage<NoveliaBookSummary>,
) : NoveliaDiscoverRepository {
    constructor(
        webResponse: (page: Int) -> NoveliaPage<NoveliaBookSummary>,
        wenkuResponse: (page: Int) -> NoveliaPage<NoveliaBookSummary>,
    ) : this(
        webResponse = { page, _ -> webResponse(page) },
        wenkuResponse = { page, _ -> wenkuResponse(page) },
    )

    override suspend fun list(
        kind: NoveliaContentKind,
        page: Int,
        pageSize: Int,
        query: String,
        filters: NoveliaSearchFilters,
    ): NoveliaPage<NoveliaBookSummary> {
        return if (kind == NoveliaContentKind.Web) {
            webResponse(page, query)
        } else {
            wenkuResponse(page, query)
        }
    }
}
