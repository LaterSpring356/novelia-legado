package io.novelia.app.ui.book.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.data.novelia.NoveliaFavoredFolderLoginRequired
import io.novelia.app.data.novelia.NoveliaFavoredFolderStore
import io.novelia.app.data.novelia.api.AuthTokenProvider
import io.novelia.app.data.novelia.api.toUserMessage
import io.novelia.app.data.novelia.createNoveliaFavoredFolder
import io.novelia.app.data.repository.NoveliaSearchHistoryStore
import io.novelia.app.data.repository.SearchFilterStore
import io.novelia.app.data.repository.SearchQueryPresetStore
import io.novelia.app.data.repository.SearchRepository
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaDiscoverRepository
import io.novelia.app.domain.novelia.NoveliaSearchFilters
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaCapabilities
import io.novelia.app.domain.novelia.NoveliaShelfGateway
import io.novelia.app.domain.search.SearchCommittedQuery
import io.novelia.app.domain.search.SearchEditMode
import io.novelia.app.domain.search.SearchQueryCompiler
import io.novelia.app.domain.search.SearchQueryPreset
import io.novelia.app.domain.search.SearchTag
import io.novelia.app.domain.search.SearchTagPolarity
import io.novelia.app.domain.tagdict.TagDictEntry
import io.novelia.app.domain.tagdict.TagDictRepository
import io.novelia.app.ui.main.MainRouteSearch
import io.novelia.app.ui.main.novelia.discover.DiscoverSection
import io.novelia.app.ui.main.novelia.discover.DiscoverWebFilter
import io.novelia.app.ui.main.bookshelf.BookShelfItem
import io.novelia.app.ui.main.novelia.discover.DiscoverWenkuFilter
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SearchViewModel(
    private val repository: NoveliaDiscoverRepository,
    private val tagDictRepository: TagDictRepository,
    private val historyStore: NoveliaSearchHistoryStore,
    private val filterStore: SearchFilterStore,
    private val searchRepository: SearchRepository,
    private val shelfGateway: NoveliaShelfGateway,
    private val authTokenProvider: AuthTokenProvider,
    private val presetStore: SearchQueryPresetStore,
    private val folderStore: NoveliaFavoredFolderStore = NoveliaFavoredFolderStore(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<SearchEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    private val jobs = mutableMapOf<DiscoverSection, Job>()
    private val requestIds = mutableMapOf<DiscoverSection, Int>()
    private var initializedRoute: MainRouteSearch? = null
    private var bookshelfSearchJob: Job? = null
    @Volatile
    private var loggedIn = false

    init {
        viewModelScope.launch {
            val sessions = authTokenProvider as? NoveliaSessionGateway
            if (sessions != null) {
                sessions.observeSession().collect { session ->
                    loggedIn = !session?.accessToken.isNullOrBlank()
                    val canViewNsfw = NoveliaCapabilities.from(
                        user = session?.user,
                        expiresAtMillis = session?.expiresAtMillis,
                        nowMillis = System.currentTimeMillis(),
                    ).hasNsfwAccess
                    val previous = _uiState.value
                    val webFilter = if (canViewNsfw) previous.webFilter else {
                        previous.webFilter.copy(level = previous.webFilter.level.coerceAtMost(1))
                    }
                    val wenkuFilter = if (canViewNsfw) previous.wenkuFilter else {
                        previous.wenkuFilter.copy(level = previous.wenkuFilter.level.coerceAtMost(4))
                    }
                    _uiState.update {
                        it.copy(
                            canViewNsfw = canViewNsfw,
                            webFilter = webFilter,
                            wenkuFilter = wenkuFilter,
                        )
                    }
                    if (webFilter != previous.webFilter || wenkuFilter != previous.wenkuFilter) {
                        persistWeb(webFilter)
                        persistWenku(wenkuFilter)
                        reloadActive()
                    }
                }
            } else {
                loggedIn = !authTokenProvider.accessToken().isNullOrBlank()
            }
        }
        viewModelScope.launch {
            historyStore.observe().collect { history ->
                _uiState.update { it.copy(history = history.toImmutableList()) }
            }
        }
        viewModelScope.launch {
            presetStore.observe().collect { presets ->
                _uiState.update { it.copy(presets = presets.toImmutableList()) }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            refreshTagDictUi()
            tagDictRepository.changes.collect {
                refreshTagDictUi()
            }
        }
    }

    fun onIntent(intent: SearchIntent) {
        when (intent) {
            is SearchIntent.Initialize -> initialize(intent.route)
            is SearchIntent.UpdateQuery -> updateQuery(intent.query)
            SearchIntent.SubmitSearch -> submitSearch()
            SearchIntent.LoadMore -> {
                if (!_uiState.value.isIdle) loadMore(_uiState.value.activeSection)
            }
            SearchIntent.Refresh -> {
                if (!_uiState.value.isIdle) {
                    loadSection(_uiState.value.activeSection, refresh = true, hard = true)
                }
            }
            SearchIntent.ClearSearchInput -> clearInput()
            is SearchIntent.SelectSection -> selectSection(intent.section)
            is SearchIntent.SelectTagSuggestion -> selectTag(intent.entry)
            is SearchIntent.ToggleTagChip -> toggleTag(intent.index)
            is SearchIntent.RemoveTagChip -> removeTag(intent.index)
            SearchIntent.SetAdvancedEnabled -> switchToAdvanced()
            SearchIntent.SetSimpleEnabled -> switchToSimple()
            is SearchIntent.RestoreHistory -> restoreHistory(intent.query)
            is SearchIntent.DeleteHistory -> viewModelScope.launch { historyStore.delete(intent.query) }
            is SearchIntent.SetClearHistoryDialogVisible -> {
                _uiState.update { it.copy(showClearHistoryDialog = intent.visible) }
            }
            SearchIntent.ConfirmClearHistory -> {
                _uiState.update { it.copy(showClearHistoryDialog = false) }
                viewModelScope.launch { historyStore.clear() }
            }
            is SearchIntent.SetFilterSheetVisible -> {
                _uiState.update { it.copy(showFilter = intent.visible) }
            }
            is SearchIntent.ToggleWebProvider -> toggleWebProvider(intent.providerId)
            SearchIntent.InvertWebProviders -> invertWebProviders()
            is SearchIntent.SetWebFilter -> setWebFilter(intent)
            is SearchIntent.SetWenkuFilter -> {
                val next = DiscoverWenkuFilter(intent.level)
                _uiState.update { it.copy(wenkuFilter = next) }
                persistWenku(next)
                reloadActive()
            }
            SearchIntent.ResetFilters -> resetFilters()
            is SearchIntent.OpenBook -> _effects.tryEmit(SearchEffect.OpenBook(intent.item, intent.section))
            is SearchIntent.OpenShelfBook -> _effects.tryEmit(SearchEffect.OpenShelfBook(intent.item))
            is SearchIntent.AddToShelf -> addToShelf(intent)
            SearchIntent.OpenTagDictSettings -> _effects.tryEmit(SearchEffect.NavigateToTagDict(initialTab = 0))
            is SearchIntent.SetPresetPickerVisible -> {
                _uiState.update { it.copy(showPresetPicker = intent.visible) }
            }
            is SearchIntent.ApplyPreset -> applyPreset(intent.id)
            is SearchIntent.SetSavePresetDialogVisible -> {
                _uiState.update { it.copy(showSavePresetDialog = intent.visible) }
            }
            is SearchIntent.SaveCurrentAsPreset -> saveCurrentAsPreset(intent.name)
            SearchIntent.OpenSearchPresetSettings -> {
                _uiState.update { it.copy(showPresetPicker = false) }
                _effects.tryEmit(SearchEffect.NavigateToTagDict(initialTab = 1))
            }
        }
    }

    fun isLoggedIn(): Boolean = loggedIn

    fun createFavoredFolder(
        kind: NoveliaContentKind,
        title: String,
        onCreated: (String?) -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val id = createNoveliaFavoredFolder(
                    isLoggedIn = refreshLoggedIn(),
                    folderStore = folderStore,
                    shelfGateway = shelfGateway,
                    kind = kind,
                    title = title,
                )
                onCreated(id)
            } catch (e: NoveliaFavoredFolderLoginRequired) {
                _effects.tryEmit(SearchEffect.RequireLogin())
                onCreated(null)
            } catch (e: Exception) {
                _effects.tryEmit(SearchEffect.ShowMessage(e.toUserMessage(R.string.novelia_error_create_failed)))
                onCreated(null)
            }
        }
    }

    private fun initialize(route: MainRouteSearch) {
        if (initializedRoute == route) return
        initializedRoute = route
        viewModelScope.launch {
            val persistedWeb = filterStore.loadWeb()
            val persistedWenku = filterStore.loadWenku()
            val snapshotWeb = if (route.fromDiscover) route.toWebFilter(persistedWeb) else persistedWeb
            val snapshotWenku = if (route.fromDiscover) route.toWenkuFilter(persistedWenku) else persistedWenku
            val allowedWeb = if (_uiState.value.canViewNsfw) snapshotWeb
            else snapshotWeb.copy(level = snapshotWeb.level.coerceAtMost(1))
            val allowedWenku = if (_uiState.value.canViewNsfw) snapshotWenku
            else snapshotWenku.copy(level = snapshotWenku.level.coerceAtMost(4))
            val tab = route.section ?: DiscoverSection.Web
            val key = route.key?.trim().orEmpty()
            val looksAdvanced = key.any { it == '$' || it == '|' || it == '(' || it == ')' }
            val committed = if (looksAdvanced) {
                SearchCommittedQuery(
                    mode = SearchEditMode.Advanced,
                    advancedRaw = key,
                    tab = tab,
                )
            } else {
                SearchCommittedQuery(
                    keyword = key,
                    tab = tab,
                )
            }
            _uiState.update {
                it.copy(
                    draftKeyword = if (looksAdvanced) "" else key,
                    committed = committed,
                    webFilter = allowedWeb,
                    wenkuFilter = allowedWenku,
                    showSuggestions = key.isBlank(),
                    fromBookshelf = route.fromBookshelf,
                    showFilter = false,
                    web = SearchSectionState(),
                    wenku = SearchSectionState(),
                    bookshelfItems = persistentListOf(),
                    bookshelfLoading = route.fromBookshelf && key.isNotBlank(),
                )
            }
            if (key.isNotBlank()) {
                historyStore.save(committed)
                if (route.fromBookshelf) {
                    searchBookshelf(committed)
                } else {
                    loadSection(tab, refresh = false, hard = true)
                }
            }
            launch(Dispatchers.IO) { refreshTagDictUi() }
        }
    }

    private fun updateQuery(query: String) {
        val state = _uiState.value
        if (state.committed.mode == SearchEditMode.Advanced) {
            _uiState.update {
                it.copy(
                    committed = it.committed.copy(advancedRaw = query),
                    showSuggestions = false,
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                draftKeyword = query,
                showSuggestions = true,
            )
        }
        viewModelScope.launch(Dispatchers.IO) { refreshTagDictUi() }
    }

    private fun submitSearch() {
        val state = _uiState.value
        val committed = if (state.committed.mode == SearchEditMode.Advanced) {
            state.committed.copy(advancedRaw = state.committed.advancedRaw.trim())
        } else {
            state.committed.copy(keyword = state.draftKeyword.trim())
        }
        if (committed.isEmpty) return
        _uiState.update {
            it.copy(
                committed = committed,
                draftKeyword = if (committed.mode == SearchEditMode.Simple) committed.keyword else it.draftKeyword,
                showSuggestions = false,
            )
        }
        viewModelScope.launch { historyStore.save(committed) }
        if (_uiState.value.fromBookshelf) searchBookshelf(committed) else reloadActive()
    }

    private fun selectTag(entry: TagDictEntry) {
        val chip = SearchTag(src = entry.src, dst = entry.dst)
        val state = _uiState.value
        val remainingDraft = consumeSuggestionToken(state.draftKeyword)
        val tags = state.committed.tags.filterNot { it.src == entry.src } + chip
        val committed = state.committed.copy(
            mode = SearchEditMode.Simple,
            tags = tags,
        )
        _uiState.update {
            it.copy(
                committed = committed,
                draftKeyword = remainingDraft,
                showSuggestions = remainingDraft.isNotBlank(),
                tagSuggestions = persistentListOf(),
            )
        }
        viewModelScope.launch { historyStore.save(committed) }
        if (remainingDraft.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) { refreshTagDictUi() }
        }
        reloadActive()
    }

    private fun consumeSuggestionToken(draft: String): String {
        val trimmed = draft.trimEnd()
        if (trimmed.isEmpty()) return ""
        val lastSpace = trimmed.indexOfLast { it.isWhitespace() }
        return if (lastSpace < 0) "" else trimmed.substring(0, lastSpace).trimEnd()
    }

    private fun toggleTag(index: Int) {
        val tags = _uiState.value.committed.tags.toMutableList()
        if (index !in tags.indices) return
        val tag = tags[index]
        tags[index] = tag.copy(
            polarity = if (tag.polarity == SearchTagPolarity.Include) {
                SearchTagPolarity.Exclude
            } else {
                SearchTagPolarity.Include
            }
        )
        commitTags(tags)
    }

    private fun removeTag(index: Int) {
        val tags = _uiState.value.committed.tags
        if (index !in tags.indices) return
        commitTags(tags.filterIndexed { i, _ -> i != index })
    }

    private fun commitTags(tags: List<SearchTag>) {
        val committed = _uiState.value.committed.copy(mode = SearchEditMode.Simple, tags = tags)
        _uiState.update {
            it.copy(
                committed = committed,
                showSuggestions = committed.isEmpty,
                tagSuggestions = if (committed.isEmpty) persistentListOf() else it.tagSuggestions,
                web = if (committed.isEmpty) SearchSectionState() else it.web,
                wenku = if (committed.isEmpty) SearchSectionState() else it.wenku,
            )
        }
        if (!committed.isEmpty) {
            viewModelScope.launch { historyStore.save(committed) }
        }
        reloadActive()
    }

    private fun clearInput() {
        val committed = _uiState.value.committed.copy(
            keyword = "",
            tags = emptyList(),
            advancedRaw = "",
            mode = SearchEditMode.Simple,
        )
        _uiState.update {
            it.copy(
                draftKeyword = "",
                committed = committed,
                showSuggestions = true,
                tagSuggestions = persistentListOf(),
                web = SearchSectionState(),
                wenku = SearchSectionState(),
                bookshelfItems = persistentListOf(),
                bookshelfLoading = false,
            )
        }
        bookshelfSearchJob?.cancel()
    }

    private fun switchToAdvanced() {
        val state = _uiState.value
        if (state.committed.mode == SearchEditMode.Advanced) return
        val raw = SearchQueryCompiler.simpleToAdvancedRaw(
            state.committed.copy(keyword = state.draftKeyword)
        )
        _uiState.update {
            it.copy(
                committed = it.committed.copy(
                    mode = SearchEditMode.Advanced,
                    advancedRaw = raw,
                ),
                showSuggestions = false,
            )
        }
    }

    private fun applyPreset(id: String) {
        val preset = _uiState.value.presets.firstOrNull { it.id == id } ?: return
        val queryRaw = preset.queryRaw.trim()
        if (queryRaw.isEmpty()) return
        _uiState.update {
            it.copy(
                draftKeyword = "",
                committed = it.committed.copy(
                    mode = SearchEditMode.Advanced,
                    keyword = "",
                    tags = emptyList(),
                    advancedRaw = queryRaw,
                ),
                showSuggestions = false,
                showPresetPicker = false,
                tagSuggestions = persistentListOf(),
            )
        }
    }

    private fun currentQueryRaw(): String {
        val state = _uiState.value
        return when (state.committed.mode) {
            SearchEditMode.Advanced -> state.committed.advancedRaw.trim()
            SearchEditMode.Simple -> SearchQueryCompiler.simpleToAdvancedRaw(
                state.committed.copy(keyword = state.draftKeyword),
            ).trim()
        }
    }

    private fun saveCurrentAsPreset(name: String) {
        val queryRaw = currentQueryRaw()
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || queryRaw.isEmpty()) {
                _effects.tryEmit(SearchEffect.ShowMessageRes(R.string.ui_msg_query_name_empty))
            return
        }
        viewModelScope.launch {
            runCatching {
                presetStore.upsert(
                    SearchQueryPreset(
                        id = "",
                        name = trimmedName,
                        queryRaw = queryRaw,
                    ),
                )
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        showSavePresetDialog = false,
                        showPresetPicker = false,
                    )
                }
            }.onFailure {
                _effects.tryEmit(SearchEffect.ShowMessage(it.localizedMessage ?: "ERROR"))
            }
        }
    }

    private fun switchToSimple() {
        val state = _uiState.value
        if (state.committed.mode != SearchEditMode.Advanced) return
        viewModelScope.launch(Dispatchers.IO) {
            val parsed = SearchQueryCompiler.tryParseSimple(state.committed.advancedRaw) { src ->
                tagDictRepository.getEntry(src)?.dst ?: tagDictRepository.translateSrcToDst(src)
            }
            if (parsed == null) {
                _effects.tryEmit(SearchEffect.ShowMessageRes(R.string.ui_msg_advanced_query_syntax))
                return@launch
            }
            val committed = parsed.copy(tab = state.committed.tab)
            _uiState.update {
                it.copy(
                    committed = committed,
                    draftKeyword = committed.keyword,
                    showSuggestions = committed.keyword.isBlank(),
                )
            }
            refreshTagDictUi()
            withContext(Dispatchers.Main.immediate) {
                if (_uiState.value.fromBookshelf) searchBookshelf(committed) else reloadActive()
            }
        }
    }

    private fun restoreHistory(query: SearchCommittedQuery) {
        _uiState.update {
            it.copy(
                committed = query,
                draftKeyword = if (query.mode == SearchEditMode.Simple) query.keyword else query.advancedRaw,
                showSuggestions = false,
                tagSuggestions = persistentListOf(),
            )
        }
        viewModelScope.launch { historyStore.save(query) }
        if (_uiState.value.fromBookshelf) searchBookshelf(query) else reloadActive()
    }

    private fun selectSection(section: DiscoverSection) {
        val state = _uiState.value
        if (state.committed.tab == section) return
        _uiState.update { it.copy(committed = it.committed.copy(tab = section), showSuggestions = false) }
        val sectionState = if (section == DiscoverSection.Web) _uiState.value.web else _uiState.value.wenku
        if (sectionState.loadedFingerprint != _uiState.value.committed.queryFingerprint) {
            loadSection(section, refresh = false, hard = true)
        }
    }

    private fun toggleWebProvider(providerId: String) {
        val current = _uiState.value.webFilter.providers
        val next = current.toMutableSet().apply {
            if (!add(providerId)) remove(providerId)
        }
        val providers = if (next.isEmpty()) {
            NoveliaProviders.DEFAULT_SELECTED
        } else {
            next
        }.toImmutableSet()
        val filter = _uiState.value.webFilter.copy(providers = providers)
        _uiState.update { it.copy(webFilter = filter) }
        persistWeb(filter)
        reloadActive()
    }

    private fun invertWebProviders() {
        val all = NoveliaProviders.ALL.map { it.first }
        val current = _uiState.value.webFilter.providers
        val next = all.filterNot { it in current }.ifEmpty { NoveliaProviders.DEFAULT_SELECTED.toList() }
        val filter = _uiState.value.webFilter.copy(providers = next.toImmutableSet())
        _uiState.update { it.copy(webFilter = filter) }
        persistWeb(filter)
        reloadActive()
    }

    private fun setWebFilter(intent: SearchIntent.SetWebFilter) {
        val old = _uiState.value.webFilter
        val next = old.copy(
            type = intent.type ?: old.type,
            level = intent.level ?: old.level,
            translate = intent.translate ?: old.translate,
            sort = intent.sort ?: old.sort,
            wordCount = intent.wordCount ?: old.wordCount,
        )
        _uiState.update { it.copy(webFilter = next) }
        persistWeb(next)
        reloadActive()
    }

    private fun resetFilters() {
        val web = DiscoverWebFilter.Default
        val wenku = DiscoverWenkuFilter.Default
        _uiState.update {
            it.copy(
                webFilter = web,
                wenkuFilter = wenku,
                showFilter = false,
            )
        }
        persistWeb(web)
        persistWenku(wenku)
        reloadActive()
    }

    private fun persistWeb(filter: DiscoverWebFilter) {
        viewModelScope.launch { filterStore.saveWeb(filter) }
    }

    private fun persistWenku(filter: DiscoverWenkuFilter) {
        viewModelScope.launch { filterStore.saveWenku(filter) }
    }

    private fun reloadActive() {
        if (_uiState.value.isIdle) return
        if (_uiState.value.fromBookshelf) {
            searchBookshelf(_uiState.value.committed)
            return
        }
        loadSection(_uiState.value.activeSection, refresh = false, hard = true)
    }

    private fun searchBookshelf(query: SearchCommittedQuery) {
        bookshelfSearchJob?.cancel()
        if (query.isEmpty) {
            _uiState.update { it.copy(bookshelfItems = persistentListOf(), bookshelfLoading = false) }
            return
        }
        _uiState.update { it.copy(bookshelfLoading = true) }
        val keyword = when (query.mode) {
            SearchEditMode.Advanced -> query.advancedRaw.trim()
            SearchEditMode.Simple -> query.keyword.trim().ifBlank {
                query.tags.joinToString(" ") { tag -> tag.displayDst }
            }
        }
        bookshelfSearchJob = viewModelScope.launch {
            searchRepository.searchBookshelf(keyword).collectLatest { items ->
                _uiState.update {
                    it.copy(
                        bookshelfItems = items.toImmutableList(),
                        bookshelfLoading = false,
                    )
                }
            }
        }
    }

    private fun loadSection(section: DiscoverSection, refresh: Boolean, hard: Boolean) {
        jobs[section]?.cancel()
        val requestId = (requestIds[section] ?: 0) + 1
        requestIds[section] = requestId
        val fingerprint = _uiState.value.committed.queryFingerprint
        updateSection(section) {
            it.copy(
                loading = true,
                refreshing = refresh,
                error = null,
                items = if (hard) persistentListOf() else it.items,
                page = if (hard) -1 else it.page,
                hasMore = if (hard) true else it.hasMore,
                loadedFingerprint = fingerprint,
            )
        }
        jobs[section] = viewModelScope.launch {
            try {
                val pageSize = if (section == DiscoverSection.Web) WEB_PAGE_SIZE else WENKU_PAGE_SIZE
                val result = repository.list(
                    kind = section.toKind(),
                    page = 0,
                    pageSize = pageSize,
                    query = SearchQueryCompiler.toApiQuery(_uiState.value.committed),
                    filters = filtersFor(section),
                )
                if (requestIds[section] != requestId) return@launch
                updateSection(section) {
                    it.copy(
                        items = result.items.distinctBy { item -> item.stableId }.toImmutableList(),
                        page = 0,
                        hasMore = result.hasMore(pageSize),
                        loading = false,
                        refreshing = false,
                        loadedFingerprint = fingerprint,
                    )
                }
            } catch (error: Exception) {
                if (requestIds[section] != requestId) return@launch
                updateSection(section) {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = error.toUserMessage(R.string.novelia_error_load_failed),
                    )
                }
            }
        }
    }

    private fun loadMore(section: DiscoverSection) {
        val state = if (section == DiscoverSection.Web) _uiState.value.web else _uiState.value.wenku
        if (state.loading || !state.hasMore) return
        val pageSize = if (section == DiscoverSection.Web) WEB_PAGE_SIZE else WENKU_PAGE_SIZE
        val nextPage = state.page + 1
        val requestId = (requestIds[section] ?: 0) + 1
        requestIds[section] = requestId
        val fingerprint = _uiState.value.committed.queryFingerprint
        updateSection(section) { it.copy(loading = true, error = null) }
        jobs[section] = viewModelScope.launch {
            try {
                val result = repository.list(
                    kind = section.toKind(),
                    page = nextPage,
                    pageSize = pageSize,
                    query = SearchQueryCompiler.toApiQuery(_uiState.value.committed),
                    filters = filtersFor(section),
                )
                if (requestIds[section] != requestId) return@launch
                updateSection(section) {
                    it.copy(
                        items = (it.items + result.items).distinctBy { item -> item.stableId }.toImmutableList(),
                        page = nextPage,
                        hasMore = result.hasMore(pageSize),
                        loading = false,
                        loadedFingerprint = fingerprint,
                    )
                }
            } catch (error: Exception) {
                if (requestIds[section] != requestId) return@launch
                updateSection(section) {
                    it.copy(
                        loading = false,
                        error = error.toUserMessage(R.string.novelia_error_load_more_failed),
                    )
                }
            }
        }
    }

    private fun updateSection(
        section: DiscoverSection,
        transform: (SearchSectionState) -> SearchSectionState,
    ) {
        _uiState.update { state ->
            if (section == DiscoverSection.Web) state.copy(web = transform(state.web))
            else state.copy(wenku = transform(state.wenku))
        }
    }

    private fun filtersFor(section: DiscoverSection): NoveliaSearchFilters {
        return if (section == DiscoverSection.Web) {
            val filter = _uiState.value.webFilter
            NoveliaSearchFilters(
                providers = filter.providers.joinToString(","),
                type = filter.type.toString(),
                level = (
                    if (_uiState.value.canViewNsfw) filter.level
                    else filter.level.coerceAtMost(1)
                ).toString(),
                sort = filter.sort.toString(),
                translate = filter.translate.toString(),
                wordCount = filter.wordCount,
            )
        } else {
            NoveliaSearchFilters(
                wenkuLevel = (
                    if (_uiState.value.canViewNsfw) _uiState.value.wenkuFilter.level
                    else _uiState.value.wenkuFilter.level.coerceAtMost(4)
                ).toString(),
            )
        }
    }

    private fun refreshTagDictUi() {
        val state = _uiState.value
        val suggestions = suggestTags(state.draftKeyword, state.committed.tags)
        _uiState.update {
            it.copy(
                tagDictCount = tagDictRepository.count(),
                tagSuggestions = suggestions.toImmutableList(),
            )
        }
    }

    private fun suggestTags(query: String, selectedTags: List<SearchTag>): List<TagDictEntry> {
        val token = query.trim().substringAfterLast(' ').trim().trimStart('|', '-')
        if (token.isEmpty() || token.endsWith('$') || token.startsWith('"') || token == "(") {
            return emptyList()
        }
        val selected = selectedTags.map { it.src }.toSet()
        return tagDictRepository.searchByDstFuzzy(token, 20).filter { it.src !in selected }
    }

    private fun addToShelf(intent: SearchIntent.AddToShelf) {
        viewModelScope.launch {
            if (authTokenProvider.accessToken().isNullOrBlank()) {
                _effects.tryEmit(SearchEffect.RequireLogin())
                return@launch
            }
            try {
                when (intent.section) {
                    DiscoverSection.Web -> {
                        val parts = intent.item.stableId.split(':', limit = 2)
                        require(parts.size == 2) { "invalid web stableId" }
                        shelfGateway.addWeb(parts[0], parts[1], intent.item, intent.favoredId)
                    }
                    DiscoverSection.Wenku -> {
                        shelfGateway.addWenku(
                            intent.item.stableId.removePrefix("wenku:"),
                            intent.item,
                            intent.favoredId,
                        )
                    }
                }
                _effects.tryEmit(SearchEffect.ShowMessageRes(R.string.ui_msg_added_to_shelf))
            } catch (e: Exception) {
                _effects.tryEmit(SearchEffect.ShowMessage(e.toUserMessage(R.string.novelia_error_add_failed)))
            }
        }
    }

    private suspend fun refreshLoggedIn(): Boolean {
        val next = !authTokenProvider.accessToken().isNullOrBlank()
        loggedIn = next
        return next
    }

    private fun DiscoverSection.toKind(): NoveliaContentKind = when (this) {
        DiscoverSection.Web -> NoveliaContentKind.Web
        DiscoverSection.Wenku -> NoveliaContentKind.Wenku
    }

    private fun MainRouteSearch.toWebFilter(fallback: DiscoverWebFilter): DiscoverWebFilter {
        val providers = webProviders
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toImmutableSet()
            ?: fallback.providers
        return DiscoverWebFilter(
            providers = providers,
            type = webType ?: fallback.type,
            level = webLevel ?: fallback.level,
            translate = webTranslate ?: fallback.translate,
            sort = webSort ?: fallback.sort,
            wordCount = webWordCount ?: fallback.wordCount,
        )
    }

    private fun MainRouteSearch.toWenkuFilter(fallback: DiscoverWenkuFilter): DiscoverWenkuFilter {
        return DiscoverWenkuFilter(level = wenkuLevel ?: fallback.level)
    }

    private companion object {
        const val WEB_PAGE_SIZE = 20
        const val WENKU_PAGE_SIZE = 24
    }
}
