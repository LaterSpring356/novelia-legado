package io.novelia.app.ui.main.novelia.discover

import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.data.novelia.DeleteFolderMode
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.api.AuthTokenProvider
import io.novelia.app.data.novelia.api.toUserMessage
import io.novelia.app.data.novelia.collectNoveliaFolderBooks
import io.novelia.app.data.novelia.createNoveliaFavoredFolder
import io.novelia.app.data.novelia.deleteNoveliaFavoredFolderWithMode
import io.novelia.app.data.novelia.NoveliaFavoredFolderLoginRequired
import io.novelia.app.data.novelia.NoveliaFavoredFolderStore
import io.novelia.app.data.novelia.saveNoveliaOfflineFavorite
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaBanner
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaDiscoverRepository
import io.novelia.app.domain.novelia.NoveliaSearchFilters
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaCapabilities
import io.novelia.app.domain.novelia.NoveliaShelfGateway
import io.novelia.app.ui.main.MainUiJankProbe
import io.novelia.app.ui.main.novelia.NoveliaFeatureFlags
import io.novelia.app.ui.book.search.NoveliaProviders
import io.novelia.app.utils.NetworkUtils
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentSet
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import splitties.init.appCtx
import java.util.concurrent.ConcurrentHashMap

private data class DiscoverSessionState(
    val isLoggedIn: Boolean,
    val favoriteUrls: List<String>,
    val capabilities: NoveliaCapabilities,
    val offlineFavoritesAllowed: Boolean,
)

class NoveliaDiscoverViewModel(
    private val repository: NoveliaDiscoverRepository,
    private val shelfGateway: NoveliaShelfGateway,
    private val authTokenProvider: AuthTokenProvider,
    private val folderStore: NoveliaFavoredFolderStore = NoveliaFavoredFolderStore(),
    private val bookRepository: BookRepository? = null,
    private val offlineFavoritesEnabled: () -> Boolean = { false },
    private val bannerEnabled: () -> Boolean = { true },
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoveliaDiscoverUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<NoveliaDiscoverEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    private val sectionJobs = mutableMapOf<DiscoverSection, Job>()
    private val requestIds = mutableMapOf<DiscoverSection, Int>()
    private var bannerJob: Job? = null
    /** per-section 最近一次拉取完成时间（成功/失败都记）；静默刷新节流与手动刷新共用。 */
    private val lastRefreshAt = ConcurrentHashMap<DiscoverSection, Long>()
    @Volatile
    private var loggedIn = false

    init {
        viewModelScope.launch {
            val sessions = (authTokenProvider as? NoveliaSessionGateway)?.observeSession()
                ?.map { !it?.accessToken.isNullOrBlank() }
                ?: flow { emit(!authTokenProvider.accessToken().isNullOrBlank()) }
            val favorites = bookRepository?.flowShelfBookUrls(
                listOf(NoveliaBookMirror.ORIGIN_WEB, NoveliaBookMirror.ORIGIN_WENKU),
            ) ?: flowOf(emptyList())
            val capabilities = (authTokenProvider as? NoveliaSessionGateway)
                ?.observeSession()
                ?.map { session ->
                NoveliaCapabilities.from(
                    user = session?.user,
                    expiresAtMillis = session?.expiresAtMillis,
                    nowMillis = System.currentTimeMillis(),
                )
                }
                ?: flowOf(NoveliaCapabilities(false, false, false, false))
            val allowOfflineFavorites = snapshotFlow { offlineFavoritesEnabled() }
            combine(sessions, favorites, capabilities, allowOfflineFavorites) {
                    isLoggedIn,
                    urls,
                    caps,
                    offlineFavoritesAllowed,
                ->
                DiscoverSessionState(
                    isLoggedIn = isLoggedIn,
                    favoriteUrls = urls,
                    capabilities = caps,
                    offlineFavoritesAllowed = offlineFavoritesAllowed,
                )
            }.collect { state ->
                    loggedIn = state.isLoggedIn
                    val previous = _uiState.value
                    _uiState.update {
                        it.copy(
                            favoriteBookUrls = (
                                if (state.isLoggedIn || state.offlineFavoritesAllowed) {
                                    state.favoriteUrls
                                } else {
                                    emptyList()
                                }
                            ).toImmutableSet(),
                            canViewNsfw = state.capabilities.hasNsfwAccess,
                        )
                    }
                    val caps = state.capabilities
                    if (!caps.hasNsfwAccess) {
                        if (previous.webFilter.level > 1) {
                            applyWebFilterChanged(previous.webFilter.copy(level = 1))
                        }
                        if (previous.wenkuFilter.level > 4) {
                            applyWenkuFilterChanged(previous.wenkuFilter.copy(level = 4))
                        }
                    }
                }
        }
    }

    fun onIntent(intent: NoveliaDiscoverIntent) {
        when (intent) {
            is NoveliaDiscoverIntent.LoadInitial -> {
                val section = _uiState.value.activeSection
                ensureSectionLoaded(section)
                loadBannersIfNeeded()
            }
            is NoveliaDiscoverIntent.SelectSection -> {
                _uiState.update { it.copy(activeSection = intent.section) }
                ensureSectionLoaded(intent.section)
            }
            is NoveliaDiscoverIntent.LoadNextPage -> loadNextPage(intent.section)
            is NoveliaDiscoverIntent.Refresh -> {
                repository.invalidateListCache(intent.section.toContentKind())
                if (intent.section == DiscoverSection.Web) {
                    repository.invalidateBannerCache()
                }
                loadSection(intent.section, refresh = true)
                if (intent.section == DiscoverSection.Web) loadBanners(force = true)
            }
            is NoveliaDiscoverIntent.AddToShelf -> addToShelf(
                intent.item,
                intent.section,
                intent.favoredId,
            )
            is NoveliaDiscoverIntent.ConsumeScrollCompensate -> {
                updateSection(intent.section) { it.copy(scrollCompensateBy = 0) }
            }
            is NoveliaDiscoverIntent.BannerImageFailed -> _uiState.update { state ->
                state.copy(banners = state.banners.filterNot { it.id == intent.id }.toImmutableList())
            }
            is NoveliaDiscoverIntent.FilterToggle -> {
                _uiState.update { it.copy(isFilter = intent.enabled) }
            }
            is NoveliaDiscoverIntent.ToggleWebProvider -> {
                val current = _uiState.value.webFilter.providers
                val next = current.toMutableSet().apply {
                    if (intent.providerId in this) remove(intent.providerId) else add(intent.providerId)
                }
                // 空来源会被仓库回退为全来源，禁止稳定停留在「全空」
                val providers = if (next.isEmpty()) {
                    NoveliaProviders.DEFAULT_SELECTED
                } else {
                    next
                }.toPersistentSet()
                applyWebFilterChanged(_uiState.value.webFilter.copy(providers = providers))
            }
            is NoveliaDiscoverIntent.InvertWebProviders -> {
                val current = _uiState.value.webFilter.providers
                val inverted = NoveliaProviders.ALL.map { it.first }.filterNot { it in current }
                val providers = if (inverted.isEmpty()) {
                    NoveliaProviders.DEFAULT_SELECTED
                } else {
                    inverted
                }.toPersistentSet()
                applyWebFilterChanged(
                    _uiState.value.webFilter.copy(providers = providers),
                )
            }
            is NoveliaDiscoverIntent.SetWebFilter -> {
                val old = _uiState.value.webFilter
                applyWebFilterChanged(
                    old.copy(
                        type = intent.type ?: old.type,
                        level = intent.level ?: old.level,
                        translate = intent.translate ?: old.translate,
                        sort = intent.sort ?: old.sort,
                        wordCount = intent.wordCount ?: old.wordCount,
                    ),
                )
            }
            is NoveliaDiscoverIntent.SetWenkuFilter -> {
                applyWenkuFilterChanged(_uiState.value.wenkuFilter.copy(level = intent.level))
            }
            is NoveliaDiscoverIntent.ResetFilters -> {
                when (_uiState.value.activeSection) {
                    DiscoverSection.Web -> applyWebFilterChanged(DiscoverWebFilter.Default)
                    DiscoverSection.Wenku -> applyWenkuFilterChanged(DiscoverWenkuFilter.Default)
                }
            }
        }
    }

    private fun loadBannersIfNeeded() {
        if (
            bannerEnabled() &&
            NoveliaFeatureFlags.bannerEnabled &&
            _uiState.value.banners.isEmpty()
        ) {
            loadBanners(force = false)
        }
    }

    private fun loadBanners(force: Boolean) {
        if (!bannerEnabled()) return
        if (!force && _uiState.value.banners.isNotEmpty()) return
        if (bannerJob?.isActive == true) return
        if (force) repository.invalidateBannerCache()
        bannerJob = viewModelScope.launch {
            val banners = runCatching { repository.listBanners() }.getOrDefault(emptyList())
            _uiState.update { it.copy(banners = banners.toImmutableList()) }
        }
    }

    /** 筛选变更：当前 tab 硬重载，另一 tab 保持已有数据（filters 每次请求都会重新组装）。 */
    private fun applyWebFilterChanged(next: DiscoverWebFilter) {
        if (next == _uiState.value.webFilter) return
        _uiState.update { it.copy(webFilter = next) }
        loadSection(_uiState.value.activeSection, refresh = false, forceHard = true)
    }

    private fun applyWenkuFilterChanged(next: DiscoverWenkuFilter) {
        if (next == _uiState.value.wenkuFilter) return
        _uiState.update { it.copy(wenkuFilter = next) }
        loadSection(_uiState.value.activeSection, refresh = false, forceHard = true)
    }

    /** 组装当前 UI 状态对应的服务端筛选参数。providers 为空时交给仓库层回退默认来源。 */
    private fun filtersFor(section: DiscoverSection): NoveliaSearchFilters {
        return if (section == DiscoverSection.Web) {
            val f = _uiState.value.webFilter
            NoveliaSearchFilters(
                providers = f.providers.joinToString(","),
                type = f.type.toString(),
                level = (if (_uiState.value.canViewNsfw) f.level else f.level.coerceAtMost(1)).toString(),
                sort = f.sort.toString(),
                translate = f.translate.toString(),
                wordCount = f.wordCount,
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

    private fun ensureSectionLoaded(section: DiscoverSection) {
        val sectionState = getSectionState(section)
        val query = _uiState.value.query
        if (sectionState.loading || sectionState.refreshing) return
        val filters = filtersFor(section)
        val needsLoad = sectionState.items.isEmpty() ||
            sectionState.loadedQuery != query ||
            sectionState.loadedFilters != filters
        if (needsLoad) {
            loadSection(
                section,
                refresh = false,
                forceHard = sectionState.loadedQuery != query || sectionState.loadedFilters != filters,
            )
        }
    }

    /**
     * 静默刷新入口：屏幕变为可见（落到该 tab / 应用回前台）时调用。
     * 门 = 该 section 已加载过 + 距上次拉取超过 [SILENT_REFRESH_INTERVAL_MS] + 有网。
     * 无网直接跳过且不记时间（恢复网络后下次可见即刷）；失败不回滚时间戳，
     * 弱网下最多每 5 分钟重试一次。无任何 UI 反馈，走与手动刷新相同的 soft refresh 路径。
     */
    fun silentRefreshIfStale(section: DiscoverSection) {
        val state = getSectionState(section)
        if (state.loading || state.refreshing) return
        val last = lastRefreshAt[section] ?: return
        if (System.currentTimeMillis() - last < SILENT_REFRESH_INTERVAL_MS) return
        if (!NetworkUtils.isAvailable()) return
        loadSection(section, refresh = true)
    }

    private fun addToShelf(
        item: NoveliaBookSummary,
        section: DiscoverSection,
        favoredId: String,
    ) {
        viewModelScope.launch {
            val token = authTokenProvider.accessToken()
            if (token.isNullOrBlank()) {
                if (!offlineFavoritesEnabled()) {
                    _effects.tryEmit(NoveliaDiscoverEffect.RequireLogin())
                    return@launch
                }
                val repository = bookRepository
                    ?: error("BookRepository is required for offline favorites")
                saveNoveliaOfflineFavorite(
                    bookRepository = repository,
                    summary = item,
                    kind = when (section) {
                        DiscoverSection.Web -> NoveliaContentKind.Web
                        DiscoverSection.Wenku -> NoveliaContentKind.Wenku
                    },
                    favoredId = favoredId,
                )
                _effects.tryEmit(
                    NoveliaDiscoverEffect.ShowToastRes(R.string.offline_favorite_saved)
                )
                return@launch
            }
            try {
                when (section) {
                    DiscoverSection.Web -> {
                        val parts = item.stableId.split(':', limit = 2)
                        require(parts.size == 2) { "invalid web stableId" }
                        shelfGateway.addWeb(parts[0], parts[1], item, favoredId)
                    }
                    DiscoverSection.Wenku -> {
                        val novelId = item.stableId.removePrefix("wenku:")
                        shelfGateway.addWenku(novelId, item, favoredId)
                    }
                }
                _effects.tryEmit(NoveliaDiscoverEffect.ShowToastRes(R.string.ui_msg_added_to_shelf))
            } catch (e: Exception) {
                _effects.tryEmit(
                    NoveliaDiscoverEffect.ShowToast(e.toUserMessage(R.string.novelia_error_add_failed))
                )
            }
        }
    }

    fun isLoggedIn(): Boolean = loggedIn

    private suspend fun refreshLoggedIn(): Boolean {
        val next = !authTokenProvider.accessToken().isNullOrBlank()
        loggedIn = next
        return next
    }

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
                _effects.tryEmit(NoveliaDiscoverEffect.RequireLogin())
                onCreated(null)
            } catch (e: Exception) {
                _effects.tryEmit(
                    NoveliaDiscoverEffect.ShowToast(
                        when (e) {
                            is io.novelia.app.data.novelia.NoveliaFavoredFolderLimitReached ->
                                appCtx.getString(R.string.ui_msg_favorites_limit_reached)
                            else -> e.toUserMessage(R.string.novelia_error_create_failed)
                        }
                    )
                )
                onCreated(null)
            }
        }
    }

    fun deleteFavoredFolder(
        kind: NoveliaContentKind,
        folderId: String,
        mode: DeleteFolderMode = DeleteFolderMode.ONLY,
        targetFolderId: String? = null,
    ) {
        viewModelScope.launch {
            if (!refreshLoggedIn()) {
                _effects.tryEmit(NoveliaDiscoverEffect.RequireLogin())
                return@launch
            }
            try {
                val books = bookRepository?.let { collectNoveliaFolderBooks(it, kind, folderId) }
                    .orEmpty()
                val result = deleteNoveliaFavoredFolderWithMode(
                    shelfGateway = shelfGateway,
                    kind = kind,
                    folderId = folderId,
                    mode = mode,
                    targetFolderId = targetFolderId,
                    books = books,
                )
                val effect = when {
                    result.total == 0 -> NoveliaDiscoverEffect.ShowToastRes(
                        R.string.ui_msg_favorites_deleted_empty
                    )
                    result.failed > 0 ->
                        NoveliaDiscoverEffect.ShowToastRes(
                            R.string.ui_msg_favorites_deleted_partial,
                            listOf(result.failed, result.total),
                        )
                    else -> NoveliaDiscoverEffect.ShowToastRes(R.string.ui_msg_favorites_deleted)
                }
                _effects.tryEmit(effect)
            } catch (e: Exception) {
                _effects.tryEmit(
                    NoveliaDiscoverEffect.ShowToast(e.toUserMessage(R.string.novelia_error_delete_failed))
                )
            }
        }
    }

    private fun loadSection(
        section: DiscoverSection,
        refresh: Boolean,
        forceHard: Boolean = false,
    ) {
        sectionJobs[section]?.cancel()
        val requestId = (requestIds[section] ?: 0) + 1
        requestIds[section] = requestId

        val softRefresh = !forceHard && refresh && getSectionState(section).items.isNotEmpty()
        updateSection(section) {
            if (softRefresh) {
                it.copy(refreshing = true, error = null, appendError = null)
            } else {
                it.copy(
                    loading = true,
                    refreshing = refresh,
                    error = null,
                    appendError = null,
                    // 硬重载时先清空，避免旧 query 结果闪一下
                    items = if (forceHard) persistentListOf() else it.items,
                    page = if (forceHard) -1 else it.page,
                    hasMore = if (forceHard) true else it.hasMore,
                    scrollCompensateBy = if (forceHard) 0 else it.scrollCompensateBy,
                )
            }
        }

        sectionJobs[section] = viewModelScope.launch {
            try {
                val kind = section.toContentKind()
                val pageSize = pageSizeFor(section)
                val query = _uiState.value.query
                val filters = filtersFor(section)
                // Upstream pageNumber is total page count, not the current index — track locally.
                val requestedPage = 0
                MainUiJankProbe.event("discover.load ${section.name} page=0 qLen=${query.length}")
                val result = repository.list(kind, page = requestedPage, pageSize = pageSize, query = query, filters = filters)
                if (requestIds[section] != requestId) return@launch
                lastRefreshAt[section] = System.currentTimeMillis()
                updateSection(section) { state ->
                    if (softRefresh && state.items.isNotEmpty()) {
                        val existingIds = state.items.mapTo(HashSet()) { it.stableId }
                        val newItems = result.items
                            .distinctBy { it.stableId }
                            .filter { it.stableId !in existingIds }
                        state.copy(
                            items = (newItems + state.items).toImmutableList(),
                            loading = false,
                            refreshing = false,
                            error = null,
                            scrollCompensateBy = newItems.size,
                            loadedQuery = query,
                            loadedFilters = filters,
                        )
                    } else {
                        state.copy(
                            items = result.items.distinctBy { it.stableId }.toImmutableList(),
                            page = requestedPage,
                            hasMore = computeHasMore(requestedPage, pageSize, result.unfilteredItemCount ?: result.items.size),
                            loading = false,
                            refreshing = false,
                            error = null,
                            scrollCompensateBy = 0,
                            loadedQuery = query,
                            loadedFilters = filters,
                        )
                    }
                }
                MainUiJankProbe.event(
                    "discover.loaded ${section.name} n=${result.items.size} soft=$softRefresh",
                )
            } catch (e: Exception) {
                if (requestIds[section] != requestId) return@launch
                // 失败也记时间戳：静默重试由 5 分钟节流兜底，避免弱网反复横跳每次打网
                lastRefreshAt[section] = System.currentTimeMillis()
                MainUiJankProbe.event("discover.loadFail ${section.name} ${e.message}")
                updateSection(section) { state ->
                    state.copy(
                        loading = false,
                        refreshing = false,
                        error = e.toUserMessage(R.string.novelia_error_load_failed),
                    )
                }
            }
        }
    }

    private fun loadNextPage(section: DiscoverSection) {
        val state = getSectionState(section)
        if (state.loading || state.refreshing || !state.hasMore) return

        val pageSize = pageSizeFor(section)
        val nextPage = state.page + 1
        // Elasticsearch max_result_window: from + size must be <= 10000.
        if (!canRequestPage(nextPage, pageSize)) {
            updateSection(section) {
                it.copy(hasMore = false, appendError = null)
            }
            return
        }

        val requestId = (requestIds[section] ?: 0) + 1
        requestIds[section] = requestId

        updateSection(section) { it.copy(loading = true, appendError = null) }

        sectionJobs[section] = viewModelScope.launch {
            try {
                val kind = section.toContentKind()
                val query = _uiState.value.query
                val result = repository.list(kind, page = nextPage, pageSize = pageSize, query = query, filters = filtersFor(section))
                if (requestIds[section] != requestId) return@launch
                updateSection(section) { s ->
                    val merged = (s.items + result.items).distinctBy { it.stableId }
                    s.copy(
                        items = merged.toImmutableList(),
                        page = nextPage,
                        hasMore = computeHasMore(nextPage, pageSize, result.unfilteredItemCount ?: result.items.size),
                        loading = false,
                        appendError = null,
                        loadedQuery = query,
                    )
                }
            } catch (e: Exception) {
                if (requestIds[section] != requestId) return@launch
                val hitWindow = isEsResultWindowExceeded(e)
                updateSection(section) { s ->
                    s.copy(
                        loading = false,
                        hasMore = if (hitWindow) false else s.hasMore,
                        appendError = if (hitWindow) {
                            runCatching {
                                appCtx.getString(R.string.ui_discover_browse_limit)
                            }.getOrDefault("Browsing limit reached.")
                        } else {
                            e.toUserMessage(R.string.novelia_error_load_more_failed)
                        },
                    )
                }
            }
        }
    }

    private fun getSectionState(section: DiscoverSection): DiscoverSectionState {
        return _uiState.value.sections.getValue(section)
    }

    private fun updateSection(section: DiscoverSection, update: (DiscoverSectionState) -> DiscoverSectionState) {
        _uiState.update { state ->
            state.copy(
                sections = state.sections.put(section, update(state.sections.getValue(section))),
            )
        }
    }

    private fun pageSizeFor(section: DiscoverSection): Int =
        if (section == DiscoverSection.Web) WEB_PAGE_SIZE else WENKU_PAGE_SIZE

    private companion object {
        const val WEB_PAGE_SIZE = 20
        const val WENKU_PAGE_SIZE = 24
        /** 静默刷新节流：与书架云同步 TTL 对齐，均 5 分钟。 */
        const val SILENT_REFRESH_INTERVAL_MS = 5 * 60 * 1000L
        /** Upstream ES index.max_result_window default. */
        const val ES_MAX_RESULT_WINDOW = 10_000

        fun canRequestPage(page: Int, pageSize: Int): Boolean {
            if (page < 0 || pageSize <= 0) return false
            val from = page * pageSize
            return from + pageSize <= ES_MAX_RESULT_WINDOW
        }

        fun computeHasMore(currentPage: Int, pageSize: Int, loadedCount: Int): Boolean {
            if (loadedCount < pageSize) return false
            return canRequestPage(currentPage + 1, pageSize)
        }

        fun isEsResultWindowExceeded(error: Throwable): Boolean {
            val msg = error.message.orEmpty()
            return msg.contains("Result window is too large", ignoreCase = true) ||
                msg.contains("max_result_window", ignoreCase = true)
        }
    }
}
