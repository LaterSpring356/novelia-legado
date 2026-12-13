package io.novelia.app.ui.book.search

import io.novelia.app.data.novelia.api.AuthTokenProvider
import io.novelia.app.data.entities.SearchBook
import io.novelia.app.data.entities.SearchKeyword
import io.novelia.app.data.repository.MemoryNoveliaSearchHistoryStore
import io.novelia.app.data.repository.MemorySearchConfigStore
import io.novelia.app.data.repository.SearchConfig
import io.novelia.app.data.repository.MemorySearchQueryPresetStore
import io.novelia.app.data.repository.SearchQueryPresetStore
import io.novelia.app.data.repository.SearchRepository
import io.novelia.app.domain.usecase.BookShelfKey
import io.novelia.app.ui.main.bookshelf.BookShelfItem
import io.novelia.app.data.tagdict.TagDictDao
import io.novelia.app.data.tagdict.TagDictEntity
import io.novelia.app.data.tagdict.TagDictSourceEntity
import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaDiscoverRepository
import io.novelia.app.domain.novelia.NoveliaPage
import io.novelia.app.domain.novelia.NoveliaSearchFilters
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaUser
import io.novelia.app.domain.novelia.NoveliaUserRole
import io.novelia.app.domain.novelia.NoveliaShelfGateway
import io.novelia.app.domain.search.SearchCommittedQuery
import io.novelia.app.domain.search.SearchEditMode
import io.novelia.app.domain.search.SearchQueryPreset
import io.novelia.app.domain.search.SearchTagPolarity
import io.novelia.app.domain.tagdict.TagDictEntry
import io.novelia.app.domain.tagdict.TagDictRepository
import io.novelia.app.ui.main.MainRouteSearch
import io.novelia.app.ui.main.novelia.discover.DiscoverSection
import io.novelia.app.ui.main.novelia.discover.DiscoverWebFilter
import io.novelia.app.ui.main.novelia.discover.DiscoverWenkuFilter
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    @Test
    fun `word filter carries from discover into requests persistence and reset`() = runTest(dispatcher) {
        val filters = mutableListOf<NoveliaSearchFilters>()
        val store = MemorySearchConfigStore()
        val vm = viewModel(configStore = store, onFilters = { filters += it }) { kind, _, query -> page(kind, query) }
        vm.onIntent(SearchIntent.Initialize(MainRouteSearch(
            key = "test", fromDiscover = true,
            webWordCount = io.novelia.app.domain.novelia.NoveliaWordCountFilter.From100KTo500K,
        )))
        advanceUntilIdle()
        assertEquals(io.novelia.app.domain.novelia.NoveliaWordCountFilter.From100KTo500K, filters.last().wordCount)
        vm.onIntent(SearchIntent.SetWebFilter(wordCount = io.novelia.app.domain.novelia.NoveliaWordCountFilter.Above1M))
        advanceUntilIdle()
        assertEquals(io.novelia.app.domain.novelia.NoveliaWordCountFilter.Above1M, filters.last().wordCount)
        assertEquals(io.novelia.app.domain.novelia.NoveliaWordCountFilter.Above1M, store.config.webFilter.wordCount)
        vm.onIntent(SearchIntent.ResetFilters)
        advanceUntilIdle()
        assertEquals(io.novelia.app.domain.novelia.NoveliaWordCountFilter.Any, filters.last().wordCount)
        assertEquals(io.novelia.app.domain.novelia.NoveliaWordCountFilter.Any, store.config.webFilter.wordCount)
    }

    @Test
    fun `empty filtered search page can continue to matching books`() = runTest(dispatcher) {
        val pages = mutableListOf<Int>()
        val vm = viewModel { _, page, _ ->
            pages += page
            if (page == 0) NoveliaPage(emptyList(), 5000, unfilteredItemCount = 20)
            else NoveliaPage(listOf(NoveliaBookSummary("syosetu:1", "Found")), 5000, unfilteredItemCount = 1)
        }
        vm.onIntent(SearchIntent.Initialize(MainRouteSearch(key = "test")))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.active.items.isEmpty())
        assertTrue(vm.uiState.value.active.hasMore)
        vm.onIntent(SearchIntent.LoadMore)
        advanceUntilIdle()
        assertEquals(listOf(0, 1), pages)
        assertEquals("Found", vm.uiState.value.active.items.single().title)
        assertTrue(!vm.uiState.value.active.hasMore)
    }

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `constructing view model does not query tag dict on caller thread`() {
        var constructed = false
        val dao = object : TagDictDao by MemoryTagDictDao {
            override fun getAllEnabled(): List<TagDictEntity> {
                if (!constructed) error("tag dict queried during SearchViewModel construction")
                return MemoryTagDictDao.getAllEnabled()
            }
        }
        SearchViewModel(
            searchRepository = EmptySearchRepository,
            repository = object : NoveliaDiscoverRepository {
                override suspend fun list(
                    kind: NoveliaContentKind,
                    page: Int,
                    pageSize: Int,
                    query: String,
                    filters: NoveliaSearchFilters,
                ) = page(kind, query)
            },
            tagDictRepository = TagDictRepository(dao),
            historyStore = MemoryNoveliaSearchHistoryStore(),
            configStore = MemorySearchConfigStore(),
            shelfGateway = NoOpShelfGateway,
            authTokenProvider = AuthTokenProvider { "token" },
            presetStore = MemorySearchQueryPresetStore(),
        )
        constructed = true
    }

    @Test
    fun `apply preset fills advanced query without searching`() = runTest(dispatcher) {
        val queries = mutableListOf<String>()
        val presetStore = MemorySearchQueryPresetStore(
            listOf(SearchQueryPreset(id = "p1", name = "百合", queryRaw = "百合$|NTR$")),
        )
        val viewModel = viewModel(presetStore = presetStore) { _, _, query ->
            queries += query
            page(NoveliaContentKind.Web, query)
        }
        advanceUntilIdle()
        viewModel.onIntent(SearchIntent.ApplyPreset("p1"))
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(SearchEditMode.Advanced, state.committed.mode)
        assertEquals("百合$|NTR$", state.committed.advancedRaw)
        assertEquals(-1, state.web.page)
        assertEquals(-1, state.wenku.page)
        assertTrue(queries.isEmpty())
    }

    @Test
    fun `empty initialize stays idle without catalog fetch`() = runTest(dispatcher) {
        val queries = mutableListOf<Pair<NoveliaContentKind, String>>()
        val viewModel = viewModel { kind, _, query ->
            queries += kind to query
            page(kind, query)
        }
        viewModel.onIntent(SearchIntent.Initialize(MainRouteSearch()))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isIdle)
        assertTrue(queries.isEmpty())
    }

    @Test
    fun `restore history from idle starts a search`() = runTest(dispatcher) {
        val queries = mutableListOf<Pair<NoveliaContentKind, String>>()
        val viewModel = viewModel { kind, _, query ->
            queries += kind to query
            page(kind, query)
        }
        viewModel.onIntent(SearchIntent.Initialize(MainRouteSearch()))
        advanceUntilIdle()
        viewModel.onIntent(
            SearchIntent.RestoreHistory(
                SearchCommittedQuery(keyword = "刀剑")
            )
        )
        advanceUntilIdle()
        assertTrue(!viewModel.uiState.value.isIdle)
        assertTrue(queries.contains(NoveliaContentKind.Web to "刀剑"))
    }

    @Test
    fun `selecting a suggestion consumes the typed token`() = runTest(dispatcher) {
        val viewModel = viewModel { kind, _, query -> page(kind, query) }
        viewModel.onIntent(SearchIntent.Initialize(MainRouteSearch()))
        advanceUntilIdle()
        viewModel.onIntent(SearchIntent.UpdateQuery("百"))
        viewModel.onIntent(
            SearchIntent.SelectTagSuggestion(TagDictEntry("百合", "百合", "类型"))
        )
        advanceUntilIdle()
        assertEquals("", viewModel.uiState.value.draftKeyword)
        assertEquals("", viewModel.uiState.value.committed.keyword)
        assertEquals("百合", viewModel.uiState.value.committed.tags.single().src)
    }

    @Test
    fun `selecting a suggestion keeps unsubmitted words before the token`() = runTest(dispatcher) {
        val viewModel = viewModel { kind, _, query -> page(kind, query) }
        viewModel.onIntent(SearchIntent.Initialize(MainRouteSearch()))
        advanceUntilIdle()
        viewModel.onIntent(SearchIntent.UpdateQuery("小说 百"))
        viewModel.onIntent(
            SearchIntent.SelectTagSuggestion(TagDictEntry("百合", "百合", "类型"))
        )
        advanceUntilIdle()
        assertEquals("小说", viewModel.uiState.value.draftKeyword)
        assertEquals("", viewModel.uiState.value.committed.keyword)
        assertEquals("百合", viewModel.uiState.value.committed.tags.single().src)
    }

    @Test
    fun `selected tags and free text are sent to the discovery api`() = runTest(dispatcher) {
        val queries = mutableListOf<Pair<NoveliaContentKind, String>>()
        val viewModel = viewModel { kind, _, query ->
            queries += kind to query
            page(kind, query)
        }
        viewModel.onIntent(SearchIntent.Initialize(MainRouteSearch()))
        advanceUntilIdle()
        viewModel.onIntent(
            SearchIntent.SelectTagSuggestion(
                TagDictEntry(src = "異世界転生", dst = "异世界转生", category = "类型")
            )
        )
        advanceUntilIdle()
        viewModel.onIntent(SearchIntent.UpdateQuery(" 刀剑 "))
        viewModel.onIntent(SearchIntent.SubmitSearch)
        advanceUntilIdle()
        assertTrue(queries.contains(NoveliaContentKind.Web to "刀剑 異世界転生$"))
    }

    @Test
    fun `chip only search can page`() = runTest(dispatcher) {
        val calls = mutableListOf<Triple<NoveliaContentKind, Int, String>>()
        val viewModel = viewModel { kind, page, query ->
            calls += Triple(kind, page, query)
            NoveliaPage(
                items = List(20) { index ->
                    NoveliaBookSummary("${kind.name}:$page:$index", "$query-$page-$index")
                },
                pageNumber = page,
            )
        }
        viewModel.onIntent(SearchIntent.Initialize(MainRouteSearch()))
        advanceUntilIdle()
        viewModel.onIntent(
            SearchIntent.SelectTagSuggestion(TagDictEntry("百合", "百合", "类型"))
        )
        advanceUntilIdle()
        viewModel.onIntent(SearchIntent.LoadMore)
        advanceUntilIdle()
        assertTrue(calls.any { it == Triple(NoveliaContentKind.Web, 0, "百合$") })
        assertTrue(calls.any { it == Triple(NoveliaContentKind.Web, 1, "百合$") })
        assertTrue(viewModel.uiState.value.web.items.size > 20)
    }

    @Test
    fun `switching sections keeps independent results and requests wenku`() = runTest(dispatcher) {
        val calls = mutableListOf<Pair<NoveliaContentKind, String>>()
        val viewModel = viewModel { kind, page, query ->
            calls += kind to query
            NoveliaPage(
                items = listOf(
                    NoveliaBookSummary(
                        stableId = "${kind.name.lowercase()}:$page",
                        title = "${kind.name} $query",
                    )
                ),
                pageNumber = page,
            )
        }
        viewModel.onIntent(SearchIntent.Initialize(MainRouteSearch(key = "keyword")))
        advanceUntilIdle()
        viewModel.onIntent(SearchIntent.SelectSection(DiscoverSection.Wenku))
        advanceUntilIdle()
        assertEquals("web:0", viewModel.uiState.value.web.items.single().stableId)
        assertEquals("wenku:0", viewModel.uiState.value.wenku.items.single().stableId)
        assertTrue(calls.contains(NoveliaContentKind.Web to "keyword"))
        assertTrue(calls.contains(NoveliaContentKind.Wenku to "keyword"))
    }

    @Test
    fun `special keyword is quoted`() = runTest(dispatcher) {
        val queries = mutableListOf<String>()
        val viewModel = viewModel { _, _, query ->
            queries += query
            page(NoveliaContentKind.Web, query)
        }
        viewModel.onIntent(SearchIntent.Initialize(MainRouteSearch()))
        advanceUntilIdle()
        viewModel.onIntent(SearchIntent.UpdateQuery("-NTR"))
        viewModel.onIntent(SearchIntent.SubmitSearch)
        advanceUntilIdle()
        assertTrue(queries.contains("\"-NTR\""))
    }

    @Test
    fun `advanced or query cannot downgrade`() = runTest(dispatcher) {
        val viewModel = viewModel { kind, _, query -> page(kind, query) }
        viewModel.onIntent(SearchIntent.Initialize(MainRouteSearch()))
        advanceUntilIdle()
        viewModel.onIntent(SearchIntent.SetAdvancedEnabled)
        viewModel.onIntent(SearchIntent.UpdateQuery("百合$|NTR$"))
        viewModel.onIntent(SearchIntent.SetSimpleEnabled)
        advanceUntilIdle()
        assertEquals(SearchEditMode.Advanced, viewModel.uiState.value.committed.mode)
        assertEquals("百合$|NTR$", viewModel.uiState.value.committed.advancedRaw)
    }

    @Test
    fun `fromDiscover snapshot does not persist filters`() = runTest(dispatcher) {
        val store = MemorySearchConfigStore()
        val viewModel = viewModel(configStore = store) { kind, _, query -> page(kind, query) }
        viewModel.onIntent(
            SearchIntent.Initialize(
                MainRouteSearch(
                    fromDiscover = true,
                    webLevel = 2,
                    wenkuLevel = 6,
                    section = DiscoverSection.Wenku,
                )
            )
        )
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.webFilter.level)
        assertEquals(6, viewModel.uiState.value.wenkuFilter.level)
        assertEquals(DiscoverWebFilterDefaultLevel, store.config.webFilter.level)
        assertEquals(0, store.config.wenkuFilter.level)
    }

    @Test
    fun `toggle tag polarity reloads current tab`() = runTest(dispatcher) {
        val queries = mutableListOf<String>()
        val viewModel = viewModel { _, _, query ->
            queries += query
            page(NoveliaContentKind.Web, query)
        }
        viewModel.onIntent(SearchIntent.Initialize(MainRouteSearch()))
        advanceUntilIdle()
        viewModel.onIntent(SearchIntent.SelectTagSuggestion(TagDictEntry("NTR", "NTR", "")))
        advanceUntilIdle()
        viewModel.onIntent(SearchIntent.ToggleTagChip(0))
        advanceUntilIdle()
        assertEquals(SearchTagPolarity.Exclude, viewModel.uiState.value.committed.tags.single().polarity)
        assertTrue(queries.contains("-NTR$"))
    }

    @Test
    fun `bookshelf entry searches local shelf not discover`() = runTest(dispatcher) {
        val discoverQueries = mutableListOf<String>()
        val shelfQueries = mutableListOf<String>()
        val viewModel = viewModel(
            searchRepository = object : SearchRepository by EmptySearchRepository {
                override fun searchBookshelf(query: String): Flow<List<BookShelfItem>> {
                    shelfQueries += query
                    return flowOf(emptyList())
                }
            },
        ) { _, _, query ->
            discoverQueries += query
            page(NoveliaContentKind.Web, query)
        }
        viewModel.onIntent(SearchIntent.Initialize(MainRouteSearch(key = "刀剑", fromBookshelf = true)))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.fromBookshelf)
        assertEquals(listOf("刀剑"), shelfQueries)
        assertTrue(discoverQueries.isEmpty())
    }

    @Test
    fun `complete search config survives view model recreation`() = runTest(dispatcher) {
        val config = SearchConfig(
            webFilter = DiscoverWebFilter(
                providers = NoveliaProviders.DEFAULT_SELECTED.toImmutableSet(),
                type = 2,
                level = 2,
                translate = 1,
                sort = 2,
                wordCount = io.novelia.app.domain.novelia.NoveliaWordCountFilter.From100KTo500K,
            ),
            wenkuFilter = DiscoverWenkuFilter(level = 6),
            activeSection = DiscoverSection.Wenku,
            editMode = SearchEditMode.Advanced,
        )
        val store = MemorySearchConfigStore(config)

        listOf(true, false).forEach { firstLaunch ->
            val vm = viewModel(configStore = store) { kind, _, query -> page(kind, query) }
            vm.onIntent(SearchIntent.Initialize(MainRouteSearch()))
            advanceUntilIdle()

            val state = vm.uiState.value
            assertEquals(config.webFilter, state.webFilter)
            assertEquals(config.wenkuFilter, state.wenkuFilter)
            assertEquals(DiscoverSection.Wenku, state.activeSection)
            assertEquals(SearchEditMode.Advanced, state.editMode)
            if (firstLaunch) assertEquals(config, store.config)
        }
    }

    @Test
    fun `section and edit mode changes are persisted`() = runTest(dispatcher) {
        val store = MemorySearchConfigStore()
        val vm = viewModel(configStore = store) { kind, _, query -> page(kind, query) }
        vm.onIntent(SearchIntent.Initialize(MainRouteSearch()))
        advanceUntilIdle()

        vm.onIntent(SearchIntent.SelectSection(DiscoverSection.Wenku))
        vm.onIntent(SearchIntent.SetAdvancedEnabled)
        advanceUntilIdle()

        assertEquals(DiscoverSection.Wenku, store.config.activeSection)
        assertEquals(SearchEditMode.Advanced, store.config.editMode)
    }

    @Test
    fun `typed query is not persisted as search config`() = runTest(dispatcher) {
        val store = MemorySearchConfigStore()
        val vm = viewModel(configStore = store) { kind, _, query -> page(kind, query) }
        vm.onIntent(SearchIntent.Initialize(MainRouteSearch()))
        advanceUntilIdle()

        vm.onIntent(SearchIntent.UpdateQuery("临时查询"))
        advanceUntilIdle()

        assertEquals(SearchConfig(), store.config)
    }

    @Test
    fun `permission delay does not erase stored nsfw filters`() = runTest(dispatcher) {
        val store = MemorySearchConfigStore(
            SearchConfig(
                webFilter = DiscoverWebFilter.Default.copy(level = 2),
                wenkuFilter = DiscoverWenkuFilter(level = 6),
            ),
        )
        val auth = FakeSessionAuthTokenProvider()
        val requestedLevels = mutableListOf<String>()
        val vm = viewModel(
            configStore = store,
            authTokenProvider = auth,
            onFilters = { filters -> requestedLevels += filters.level },
        ) { kind, _, query -> page(kind, query) }

        advanceUntilIdle()
        vm.onIntent(SearchIntent.Initialize(MainRouteSearch(key = "test")))
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.webFilter.level)
        assertEquals(1, vm.uiState.value.effectiveWebFilter.level)
        assertEquals("1", requestedLevels.last())

        auth.emit(authorizedSession())
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canViewNsfw)
        assertEquals(2, vm.uiState.value.effectiveWebFilter.level)
        assertEquals("2", requestedLevels.last())
        assertEquals(2, store.config.webFilter.level)
        assertEquals(6, store.config.wenkuFilter.level)
    }
    private val DiscoverWebFilterDefaultLevel = 1

    private fun viewModel(
        configStore: MemorySearchConfigStore = MemorySearchConfigStore(),
        searchRepository: SearchRepository = EmptySearchRepository,
        presetStore: SearchQueryPresetStore = MemorySearchQueryPresetStore(),
        onFilters: (NoveliaSearchFilters) -> Unit = {},
        authTokenProvider: AuthTokenProvider = AuthTokenProvider { "token" },
        list: suspend (NoveliaContentKind, Int, String) -> NoveliaPage<NoveliaBookSummary>,
    ): SearchViewModel = SearchViewModel(
        repository = object : NoveliaDiscoverRepository {
            override suspend fun list(
                kind: NoveliaContentKind,
                page: Int,
                pageSize: Int,
                query: String,
                filters: NoveliaSearchFilters,
            ): NoveliaPage<NoveliaBookSummary> {
                onFilters(filters)
                return list(kind, page, query)
            }
        },
        tagDictRepository = TagDictRepository(MemoryTagDictDao),
        historyStore = MemoryNoveliaSearchHistoryStore(),
        configStore = configStore,
        searchRepository = searchRepository,
        shelfGateway = NoOpShelfGateway,
        authTokenProvider = authTokenProvider,
        presetStore = presetStore,
    )

    private fun page(kind: NoveliaContentKind, query: String) = NoveliaPage(
        items = listOf(NoveliaBookSummary("${kind.name}:$query", query)),
        pageNumber = 0,
    )
}

private class FakeSessionAuthTokenProvider : AuthTokenProvider, NoveliaSessionGateway {
    private val sessions = MutableSharedFlow<NoveliaSession?>(extraBufferCapacity = 1)

    override suspend fun accessToken(): String? = "token"

    override suspend fun getSession(): NoveliaSession? = null

    override fun observeSession(): Flow<NoveliaSession?> = sessions

    fun emit(session: NoveliaSession?) {
        sessions.tryEmit(session)
    }
}

private fun authorizedSession(): NoveliaSession {
    val now = System.currentTimeMillis()
    return NoveliaSession(
        accessToken = "token",
        user = NoveliaUser(
            id = "1",
            username = "reader",
            role = NoveliaUserRole.Member,
            createdAtMillis = now - 31L * 24 * 60 * 60 * 1000,
        ),
        expiresAtMillis = now + 60_000,
    )
}
private object MemoryTagDictDao : TagDictDao {
    private val tags = listOf(
        TagDictEntity(src = "異世界転生", dst = "异世界转生", category = "类型", sourceId = "1"),
        TagDictEntity(src = "百合", dst = "百合", category = "类型", sourceId = "1"),
        TagDictEntity(src = "NTR", dst = "NTR", category = "类型", sourceId = "1"),
    )
    private val source = TagDictSourceEntity(id = "1", name = "test", url = "https://example.com", enabled = true)

    override fun getAll() = tags
    override fun getAllEnabled() = tags
    override fun translateSrcToDst(src: String): String? = tags.firstOrNull { it.src == src }?.dst
    override fun searchByDst(query: String) = tags.filter { it.dst.contains(query) }
    override fun searchBySrc(query: String) = tags.filter { it.src.contains(query) }
    override fun getByCategory(category: String) = tags.filter { it.category == category }
    override fun getAllCategories() = tags.map { it.category }.distinct()
    override fun count() = tags.size
    override fun countEnabled() = tags.size
    override fun countBySource(sourceId: String) = tags.size
    override fun upsertAll(tags: List<TagDictEntity>) = Unit
    override fun deleteAll() = Unit
    override fun deleteBySource(sourceId: String) = Unit
    override fun getAllSources() = listOf(source)
    override fun getSource(id: String) = source
    override fun getSourceByUrl(url: String) = source
    override fun upsertSource(source: TagDictSourceEntity) = Unit
    override fun updateSource(source: TagDictSourceEntity) = Unit
    override fun deleteSource(id: String) = Unit
}

private object EmptySearchRepository : SearchRepository {
    override val bookshelfKeys: Flow<Set<BookShelfKey>> = flowOf(emptySet())
    override fun searchBookshelf(query: String): Flow<List<BookShelfItem>> = flowOf(emptyList())
    override fun searchHistory(query: String): Flow<List<SearchKeyword>> = flowOf(emptyList())
    override suspend fun saveSearchKeyword(keyword: String) = Unit
    override suspend fun deleteSearchKeyword(item: SearchKeyword) = Unit
    override suspend fun clearSearchKeywords() = Unit
    override suspend fun saveSearchBooks(books: List<SearchBook>) = Unit
    override suspend fun saveSearchBook(book: SearchBook) = Unit
}

private object NoOpShelfGateway : NoveliaShelfGateway {
    override suspend fun syncFolders() = Unit
    override suspend fun syncKind(kind: NoveliaContentKind, force: Boolean, pageSize: Int) = Unit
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
    override suspend fun putFavorite(bookUrl: String, origin: String, favoredId: String) = Unit
    override suspend fun deleteFavorite(bookUrl: String, origin: String) = Unit
    override suspend fun removeByBookUrl(bookUrl: String, origin: String) = Unit
    override suspend fun createFolder(kind: NoveliaContentKind, title: String): String = "new"
    override suspend fun renameFolder(kind: NoveliaContentKind, id: String, title: String) = Unit
    override suspend fun deleteFolder(kind: NoveliaContentKind, id: String) = Unit
}
