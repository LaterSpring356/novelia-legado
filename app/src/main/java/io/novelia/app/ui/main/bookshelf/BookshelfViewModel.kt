package io.novelia.app.ui.main.bookshelf

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewModelScope
import coil.ImageLoader
import com.bumptech.glide.Glide
import io.novelia.app.R
import io.novelia.app.base.BaseRuleEvent
import io.novelia.app.base.BaseViewModel
import io.novelia.app.constant.AppConst
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.EventBus
import io.novelia.app.core.performance.PreloadRuntimeProvider
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookGroup
import io.novelia.app.data.repository.BookGroupRepository
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.data.repository.BookshelfRepository
import io.novelia.app.data.repository.UploadRepository
import io.novelia.app.domain.gateway.PrivateAccessGateway
import io.novelia.app.domain.gateway.PrivateContentGateway
import io.novelia.app.domain.model.PrivateAccessState
import io.novelia.app.domain.model.PrivateUnlockTarget
import io.novelia.app.domain.model.isPrivateBook
import io.novelia.app.domain.model.settings.PrivateAccessSettings
import io.novelia.app.domain.usecase.BatchCacheDownloadUseCase
import io.novelia.app.domain.usecase.ExportBookshelfUseCase
import io.novelia.app.domain.usecase.RefreshTocUseCase
import io.novelia.app.domain.usecase.BookshelfSeriesUseCase
import io.novelia.app.domain.usecase.DeleteBooksUseCase
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaCapabilities
import io.novelia.app.domain.novelia.NoveliaShelfGateway
import io.novelia.app.data.novelia.DeleteFolderMode
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.api.toUserMessage
import io.novelia.app.data.novelia.NoveliaFavoredFolderStore
import io.novelia.app.data.novelia.NoveliaFolderBookRef
import io.novelia.app.data.novelia.createNoveliaFavoredFolder
import io.novelia.app.data.novelia.createNoveliaFavoredFolderErrorMessage
import io.novelia.app.data.novelia.deleteNoveliaFavoredFolderWithMode
import io.novelia.app.data.novelia.toastMessage
import io.novelia.app.exception.NoStackTraceException
import io.novelia.app.help.config.AppConfig
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.pinnedFromVariable
import io.novelia.app.help.book.withPinnedVariable
import io.novelia.app.help.coroutine.Coroutine
import io.novelia.app.help.http.HttpCacheType
import io.novelia.app.help.http.clearHttpCache
import io.novelia.app.model.CacheBook
import io.novelia.app.service.CacheBookService
import io.novelia.app.ui.book.search.NoveliaProviders
import io.novelia.app.ui.config.bookshelfConfig.BookshelfConfig
import io.novelia.app.utils.eventBus.FlowEventBus
import io.novelia.app.utils.move
import io.novelia.app.utils.NetworkUtils
import io.novelia.app.utils.onEachParallel
import io.novelia.app.utils.postEvent
import io.novelia.app.utils.toastOnUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.novelia.app.ui.main.MainUiWarmup
import java.io.File
import java.util.LinkedList
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min

class BookshelfViewModel(
    application: Application,
    private val bookRepository: BookRepository,
    private val bookGroupRepository: BookGroupRepository,
    private val bookshelfRepository: BookshelfRepository,
    private val uploadRepository: UploadRepository,
    private val batchCacheDownloadUseCase: BatchCacheDownloadUseCase,
    private val refreshTocUseCase: RefreshTocUseCase,
    private val deleteBooksUseCase: DeleteBooksUseCase,
    private val exportBookshelfUseCase: ExportBookshelfUseCase,
    private val bookshelfSeriesUseCase: BookshelfSeriesUseCase,
    private val noveliaShelfGateway: NoveliaShelfGateway,
    private val noveliaSessionGateway: NoveliaSessionGateway,
    private val noveliaFavoredFolderStore: NoveliaFavoredFolderStore,
    private val coilImageLoader: ImageLoader,
    private val privateAccessGateway: PrivateAccessGateway,
    private val privateContentGateway: PrivateContentGateway,
    private val preloadRuntime: PreloadRuntimeProvider,
) : BaseViewModel(application) {
    private var addBookJob: Coroutine<*>? = null

    private val contentKindFlow = MutableStateFlow(resolveInitialContentKind())
    private val groupIdFlow = MutableStateFlow(resolveInitialTab(contentKindFlow.value))
    private val isLoggedInFlow = MutableStateFlow(false)
    private val canViewNsfwFlow = MutableStateFlow(false)
    private val isShelfSyncingFlow = MutableStateFlow(false)
    private val searchKeyFlow = MutableStateFlow("")
    private val searchModeFlow = MutableStateFlow(false)
    private val loadingTextFlow = MutableStateFlow<String?>(null)
    private val activeOverlayFlow = MutableStateFlow<BookshelfOverlay?>(null)
    private val isEditModeFlow = MutableStateFlow(false)
    private val selectedBookUrlsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val expandedSeriesIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val isInFolderRootFlow = MutableStateFlow(BookshelfConfig.bookGroupStyle == 2)
    private val isRefreshingFlow = MutableStateFlow(false)
    private val bookGroupStyleFlow = MutableStateFlow(BookshelfConfig.bookGroupStyle)
    private val draggingBooksFlow = MutableStateFlow<List<BookUiItem>?>(null)
    private val pendingSavedBooksFlow = MutableStateFlow<List<BookUiItem>?>(null)
    private val isInitialLoadingFlow = MutableStateFlow(true)
    private val subscribedGroupIdsFlow = MutableStateFlow(setOf(groupIdFlow.value))
    /** 云书架会话级本地筛选，不持久化 */
    private val cloudWebFilterFlow = MutableStateFlow(CloudWebFilter())
    private val cloudWenkuFilterFlow = MutableStateFlow(CloudWenkuFilter())

    /** 点击脱敏的私密书籍后挂起、等解锁成功再打开的目标书（上游 7b1e90e02a） */
    private val pendingOpenBookUrlFlow = MutableStateFlow<String?>(null)

    /** 私密解锁相关一次性事件（本仓书架 VM 无统一 effects 流，单列窄流） */
    private val _privateEffects = MutableSharedFlow<PrivateShelfEffect>(extraBufferCapacity = 8)
    val privateEffects: SharedFlow<PrivateShelfEffect> = _privateEffects.asSharedFlow()

    private data class BookshelfSortConfig(
        val sort: Int,
        val sortOrder: Int
    )

    private fun readSortConfig() = BookshelfSortConfig(
        sort = BookshelfConfig.bookshelfSort,
        sortOrder = BookshelfConfig.bookshelfSortOrder
    )

    private val sortConfigFlow: StateFlow<BookshelfSortConfig> = snapshotFlow {
        readSortConfig()
    }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), readSortConfig())

    // 更新相关
    private val updateQueueLock = Any()
    private val waitUpTocBooks = LinkedList<String>()
    private val onUpTocBooks = ConcurrentHashMap.newKeySet<String>()
    private val updatingBooksFlow = MutableStateFlow<Set<String>>(emptySet())
    private val upBooksCountFlow = MutableStateFlow(0)
    private var upTocJob: Job? = null
    private var cacheBookJob: Job? = null
    private var updatingBooksPublishJob: Job? = null

    val scrollTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val updateConcurrency: Int
        get() = AppConfig.threadCount.coerceIn(1, AppConst.MAX_THREAD)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val updateDispatcher: CoroutineDispatcher
        get() = Dispatchers.IO.limitedParallelism(updateConcurrency)

    protected val _eventChannel = Channel<BaseRuleEvent>()
    val events = _eventChannel.receiveAsFlow()

    /**
     * 合成 Tab：全部 + 当前 kind 云夹。
     * 不读 book_groups 的 Web/文库系统行。
     * folderId 映射走 SP 持久化，增夹不改旧夹 id。
     */
    private data class SyntheticShelfState(
        val kind: NoveliaContentKind,
        val groups: List<BookGroup>,
        val folderIds: Map<Long, String>,
    )

    private data class GroupBooksState(
        val kind: NoveliaContentKind,
        val books: ImmutableMap<Long, ImmutableList<BookUiItem>>,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val syntheticFlow: StateFlow<SyntheticShelfState> =
        contentKindFlow
            .flatMapLatest { kind ->
                noveliaFavoredFolderStore.observeFolders(kind).map { folders ->
                    val previous = BookshelfConfig.folderGroupIds(kind)
                    val (groups, folderIds, idByFavored) = NoveliaShelfTabs.buildSyntheticGroups(
                        kind = kind,
                        folders = folders,
                        allLabel = context.getString(R.string.all),
                        previousIds = previous,
                    )
                    BookshelfConfig.saveFolderGroupIds(kind, idByFavored)
                    SyntheticShelfState(kind, groups, folderIds)
                }
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                SyntheticShelfState(contentKindFlow.value, emptyList(), emptyMap()),
            )

    val groupsFlow: StateFlow<List<BookGroup>> = syntheticFlow
        .map { it.groups }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 合成 folder tab id -> 云夹 favoredId（从 syntheticFlow 派生，无独立状态写入） */
    val folderIdByGroupFlow: StateFlow<Map<Long, String>> = syntheticFlow
        .map { it.folderIds }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** 仍保留 Legado 全部分组（本地书移组 / 旧 GroupEdit 等）。
     *  Eagerly（上游 d02f3d4aed）：返回书架首帧数据已在手，避免跳变；
     *  VM 与 MainActivity 同生命周期，Room 流常驻订阅无额外泄漏面。 */
    val allGroupsFlow: StateFlow<List<BookGroup>> = bookGroupRepository.flowAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * 解锁态：进程内有效，重启应用即回到锁定。（上游 7b1e90e02a）
     * Eagerly 是为了点击时能同步读到当前值，决定"直接放行 / 弹生物框 / 弹密码框 / 引导设密码"。
     */
    private val privateAccessStateFlow: StateFlow<PrivateAccessState> =
        privateAccessGateway.state
            .stateIn(viewModelScope, SharingStarted.Eagerly, PrivateAccessState())

    private val privateAccessSettingsFlow: StateFlow<PrivateAccessSettings> =
        privateAccessGateway.settings
            .stateIn(viewModelScope, SharingStarted.Eagerly, PrivateAccessSettings())

    /** 解锁态与验证时机一起参与渲染，避免"关了验证却仍然显示锁定态"的分叉 */
    private val privateUiStateFlow: StateFlow<Pair<PrivateAccessState, PrivateAccessSettings>> =
        combine(privateAccessStateFlow, privateAccessSettingsFlow) { access, settings ->
            access to settings
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            PrivateAccessState() to PrivateAccessSettings()
        )

    /**
     * 私密判定所需的两个来源：私密分组掩码 + 被单独标记的书籍 url。
     * 判定在内存侧求并集，避免改动 BookDao 里十几处 BookShelfItem 投影。
     */
    private data class PrivateMarkers(
        val groupMask: Long,
        val bookUrls: Set<String>
    )

    private fun PrivateMarkers.isPrivate(item: BookShelfItem): Boolean =
        isPrivateBook(
            bookUrl = item.bookUrl,
            group = item.group,
            privateBookUrls = bookUrls,
            privateGroupMask = groupMask
        )

    private val privateMarkersFlow: StateFlow<PrivateMarkers> = combine(
        allGroupsFlow,
        privateContentGateway.flowPrivateBookUrls()
    ) { groups, privateBookUrls ->
        PrivateMarkers(
            groupMask = groups.fold(0L) { acc, group ->
                if (group.groupId > 0 && group.isPrivate) acc or group.groupId else acc
            },
            bookUrls = privateBookUrls
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PrivateMarkers(0L, emptySet()))

    private data class GroupPreviewState(
        val previews: ImmutableMap<Long, ImmutableList<BookUiItem>>,
        val counts: ImmutableMap<Long, Int>,
        val allBookCount: Int
    )

    private data class DataForPreviews(
        val groups: List<BookGroup>,
        val bookGroupStyle: Int,
        val systemCountsMap: Map<Long, Int>,
        val allBookCount: Int,
        val allGroupBooks: ImmutableMap<Long, ImmutableList<BookUiItem>> = persistentMapOf(),
    )

    val groupSelectorState: StateFlow<BookshelfGroupSelectorState> = combine(
        groupsFlow,
        groupIdFlow,
        folderIdByGroupFlow,
    ) { groups, selectedGroupId, folderIds ->
        BookshelfGroupSelectorState(
            groups = groups.map { it.toBookGroupUi(folderIds[it.groupId]) }.toImmutableList(),
            selectedGroupIndex = groups.indexOfFirst { it.groupId == selectedGroupId }
                .coerceAtLeast(0),
            selectedGroupId = selectedGroupId
        )
    }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BookshelfGroupSelectorState())

    /**
     * 云 Tab 共用 origin 查询一次，再内存 fan-out 到「全部 / 各夹」。
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val allGroupBooksStateFlow: StateFlow<GroupBooksState> =
        combine(
            combine(
                syntheticFlow,
                sortConfigFlow,
                groupIdFlow,
                subscribedGroupIdsFlow,
                cloudWebFilterFlow,
            ) { synthetic, sortConfig, selectedId, subscribedIds, webFilter ->
                GroupSubscriptionState(
                    kind = synthetic.kind,
                    groups = synthetic.groups,
                    sortConfig = sortConfig,
                    selectedId = selectedId,
                    subscribedIds = subscribedIds,
                    folderIds = synthetic.folderIds,
                    webFilter = webFilter,
                )
            },
            cloudWenkuFilterFlow,
        ) { state, wenkuFilter ->
            state.copy(wenkuFilter = wenkuFilter)
        }.flatMapLatest { state ->
            val groups = state.groups
            if (groups.isEmpty()) {
                flowOf(GroupBooksState(state.kind, persistentMapOf()))
            } else {
                val wantCloud = state.subscribedIds.any { NoveliaShelfTabs.isCloudTab(it) }
                val sortGroup = BookGroup(
                    groupId = NoveliaShelfTabs.ALL,
                    groupName = "",
                    bookSort = -1,
                )
                val flows = buildList<Flow<ImmutableMap<Long, ImmutableList<BookUiItem>>>> {
                    if (wantCloud) {
                        val originId = NoveliaShelfTabs.originGroupId(state.kind)
                        add(
                            bookRepository.flowBookShelfByGroup(originId).onEach {
                                if (NoveliaShelfTabs.isCloudTab(state.selectedId) &&
                                    isInitialLoadingFlow.value
                                ) {
                                    isInitialLoadingFlow.value = false
                                }
                            }.map { books ->
                                val filtered = when (state.kind) {
                                    NoveliaContentKind.Web -> {
                                        val filter = state.webFilter
                                        if (filter.isActive) {
                                            books.filter {
                                                filter.matches(it.variable, it.bookUrl)
                                            }
                                        } else books
                                    }
                                    NoveliaContentKind.Wenku -> {
                                        val filter = state.wenkuFilter
                                        if (filter.isActive) {
                                            books.filter { filter.matches(it.variable) }
                                        } else books
                                    }
                                }
                                val sorted = bookshelfRepository.sortBooks(
                                    filtered,
                                    sortGroup,
                                    state.sortConfig.sort,
                                    state.sortConfig.sortOrder,
                                ).map { it.toUiItem() }
                                fanOutCloudTabs(
                                    sorted = sorted,
                                    groups = groups,
                                    folderIds = state.folderIds,
                                )
                            }
                        )
                    }
                }
                if (flows.isEmpty()) {
                    if (isInitialLoadingFlow.value) isInitialLoadingFlow.value = false
                    flowOf(GroupBooksState(state.kind, persistentMapOf()))
                } else {
                    combine(flows) { maps ->
                        GroupBooksState(
                            kind = state.kind,
                            books = maps.fold(persistentMapOf<Long, ImmutableList<BookUiItem>>()) { acc, map ->
                                map.entries.fold(acc) { a, (id, list) -> a.put(id, list) }
                            },
                        )
                    }
                }
            }
        }.distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                GroupBooksState(contentKindFlow.value, persistentMapOf()),
            )

    private data class GroupSubscriptionState(
        val kind: NoveliaContentKind,
        val groups: List<BookGroup>,
        val sortConfig: BookshelfSortConfig,
        val selectedId: Long,
        val subscribedIds: Set<Long>,
        val folderIds: Map<Long, String>,
        val webFilter: CloudWebFilter = CloudWebFilter(),
        val wenkuFilter: CloudWenkuFilter = CloudWenkuFilter(),
    )

    // Prefer the already-subscribed allGroupBooks map so changing tabs does not
    // tear down/rebuild a second Room flow for the same group (settle hitch).
    val booksFlow: Flow<List<BookUiItem>> = combine(
        groupIdFlow,
        syntheticFlow,
        allGroupBooksStateFlow,
    ) { groupId, synthetic, groupBooks ->
        if (synthetic.kind == groupBooks.kind) {
            groupBooks.books[groupId] ?: emptyList()
        } else {
            emptyList()
        }
    }.distinctUntilChanged()

    private val visibleBooksFlow: Flow<List<BookUiItem>> = combine(
        booksFlow,
        searchKeyFlow,
        searchModeFlow,
        privateUiStateFlow
    ) { books, searchKey, isSearchMode, (privateAccess, privateSettings) ->
        filterBooks(
            books = books,
            searchKey = searchKey,
            isSearchMode = isSearchMode,
            hidePrivate = { item ->
                item.isLocked(privateAccess, privateSettings.verifyOnOpenBook)
            }
        )
    }.distinctUntilChanged()

    private val selectedGroupCanReorderFlow = combine(
        isEditModeFlow,
        searchModeFlow,
        groupIdFlow,
        groupsFlow,
        sortConfigFlow
    ) { isEditMode, isSearchMode, groupId, groups, sortConfig ->
        val group = groups.find { it.groupId == groupId }
        val bookSort = group?.bookSort?.takeIf { it >= 0 } ?: sortConfig.sort
        isEditMode && !isSearchMode && bookSort == 3
    }.distinctUntilChanged()

    private val selectedVisibleBookUrlsFlow = combine(
        selectedBookUrlsFlow,
        visibleBooksFlow
    ) { selectedBookUrls, visibleBooks ->
        val visibleBookUrls = visibleBooks.mapTo(hashSetOf()) { it.book.bookUrl }
        selectedBookUrls.intersect(visibleBookUrls)
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val groupPreviewsFlow = bookGroupStyleFlow.flatMapLatest { bookGroupStyle ->
        // Folder/preview styles need heavy count+preview queries; tab style does not —
        // avoid permanently subscribing flowSystemGroupCounts (big UNION ALL on books).
        if (bookGroupStyle !in 2..3) {
            bookRepository.flowAllBookShelfCount()
                .map { GroupPreviewState(persistentMapOf(), persistentMapOf(), it) }
                .distinctUntilChanged()
        } else {
            // 合成 id (ALL/folder/LOCAL) count+preview 从内存 allGroupBooksStateFlow 取；真实用户组走 Room
            combine(
                syntheticFlow,
                allGroupBooksStateFlow,
                bookRepository.flowSystemGroupCounts(),
                bookRepository.flowAllBookShelfCount()
            ) { synthetic, groupBooks, systemCounts, totalCount ->
                DataForPreviews(
                    synthetic.groups,
                    bookGroupStyle,
                    systemCounts.associate { it.groupId to it.count },
                    totalCount,
                    if (synthetic.kind == groupBooks.kind) groupBooks.books else persistentMapOf(),
                )
            }.flatMapLatest { data ->
                val groups = data.groups
                val systemCountsMap = data.systemCountsMap
                val allBookCount = data.allBookCount
                val allGroupBooks = data.allGroupBooks
                if (groups.isEmpty()) {
                    flowOf(GroupPreviewState(persistentMapOf(), persistentMapOf(), allBookCount))
                } else {
                    val groupFlows = groups.map { group ->
                        val gid = group.groupId
                        if (NoveliaShelfTabs.isCloudTab(gid)) {
                            // 合成 Tab：从内存 fan-out 结果取 count + preview
                            val books = allGroupBooks[gid] ?: emptyList()
                            val preview = books.take(4)
                            flowOf(Triple(gid, books.size, preview))
                        } else if (gid > 0) {
                            // 真实用户组：走 Room
                            val countFlow: Flow<Int> = bookRepository.flowUserGroupBookCount(gid)
                            val previewFlow = bookRepository.flowGroupPreview(gid)
                            combine(countFlow, previewFlow) { count, preview ->
                                Triple(gid, count, preview.map { it.toUiItem() })
                            }
                        } else {
                            // 系统组 (IdAll 等非合成负 id)
                            val count = systemCountsMap[gid] ?: 0
                            val previewFlow = bookRepository.flowGroupPreview(gid)
                            previewFlow.map { Triple(gid, count, it.map { item -> item.toUiItem() }) }
                        }
                    }
                    combine(groupFlows) { results ->
                        var previews = persistentMapOf<Long, ImmutableList<BookUiItem>>()
                        var counts = persistentMapOf<Long, Int>()
                        results.forEach { (groupId, count, preview) ->
                            counts = counts.put(groupId, count)
                            previews = previews.put(groupId, preview.toImmutableList())
                        }
                        GroupPreviewState(previews, counts, allBookCount)
                    }
                }
            }
        }
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    private val internalStateFlow = combine(
        groupIdFlow,
        searchKeyFlow,
        searchModeFlow,
        loadingTextFlow,
        combine(updatingBooksFlow, upBooksCountFlow, sortConfigFlow) { a, b, c ->
            Triple(a, b, c)
        }
    ) { groupId, searchKey, isSearchMode, loadingText, (updatingBooks, upBooksCount, sortConfig) ->
        InternalState(
            groupId = groupId,
            searchKey = searchKey,
            isSearchMode = isSearchMode,
            loadingText = loadingText,
            updatingBooks = updatingBooks,
            upBooksCount = upBooksCount,
            sortConfig = sortConfig
        )
    }

    private data class InternalState(
        val groupId: Long,
        val searchKey: String,
        val isSearchMode: Boolean,
        val loadingText: String?,
        val updatingBooks: Set<String>,
        val upBooksCount: Int,
        val sortConfig: BookshelfSortConfig
    )

    data class BookshelfInteractionState(
        val activeOverlay: BookshelfOverlay?,
        val isEditMode: Boolean,
        val selectedBookUrls: Set<String>,
        val isInFolderRoot: Boolean,
        val isRefreshing: Boolean,
        val bookGroupStyle: Int,
        val draggingBooks: List<BookUiItem>?,
        val pendingSavedBooks: List<BookUiItem>?,
        val isShelfSyncing: Boolean,
    )

    private val interactionStateFlow = combine(
        activeOverlayFlow,
        isEditModeFlow,
        selectedVisibleBookUrlsFlow,
        isInFolderRootFlow,
        isRefreshingFlow
    ) { activeOverlay, isEditMode, selectedBookUrls, isInFolderRoot, isRefreshing ->
        BookshelfInteractionState(
            activeOverlay = activeOverlay,
            isEditMode = isEditMode,
            selectedBookUrls = selectedBookUrls,
            isInFolderRoot = isInFolderRoot,
            isRefreshing = isRefreshing,
            bookGroupStyle = 0,
            draggingBooks = null,
            pendingSavedBooks = null,
            isShelfSyncing = false,
        )
    }.combine(
        combine(
            bookGroupStyleFlow,
            draggingBooksFlow,
            pendingSavedBooksFlow,
            isShelfSyncingFlow,
        ) { a, b, c, d ->
            Quadruple(a, b, c, d)
        }
    ) { interaction, (bookGroupStyle, draggingBooks, pendingSavedBooks, isShelfSyncing) ->
        interaction.copy(
            bookGroupStyle = bookGroupStyle,
            draggingBooks = draggingBooks,
            pendingSavedBooks = pendingSavedBooks,
            isShelfSyncing = isShelfSyncing,
        )
    }

    private val groupPreviewsStateFlow = MutableStateFlow(
        GroupPreviewState(persistentMapOf(), persistentMapOf(), 0)
    )

    private val dataStateFlow = combine(
        booksFlow,
        syntheticFlow,
        allGroupsFlow,
        groupPreviewsStateFlow,
        internalStateFlow
    ) { books, synthetic, allGroups, previews, internal ->
        BookshelfDataCore(books, synthetic, allGroups, previews, internal)
    }.combine(
        combine(allGroupBooksStateFlow, isLoggedInFlow) { groupBooks, isLoggedIn ->
            groupBooks to isLoggedIn
        }
    ) { core, (groupBooks, isLoggedIn) ->
        val synthetic = core.synthetic
        val sameKind = synthetic.kind == groupBooks.kind
        BookshelfDataState(
            books = core.books,
            groups = synthetic.groups.map { it.toBookGroupUi(synthetic.folderIds[it.groupId]) },
            allGroups = core.allGroups.map { it.toBookGroupUi() },
            previews = core.previews,
            internal = core.internal,
            allGroupBooks = if (sameKind) groupBooks.books else persistentMapOf(),
            contentKind = synthetic.kind,
            isLoggedIn = isLoggedIn,
            contentReady = sameKind,
        )
    }

    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    private data class BookshelfDataCore(
        val books: List<BookUiItem>,
        val synthetic: SyntheticShelfState,
        val allGroups: List<BookGroup>,
        val previews: GroupPreviewState,
        val internal: InternalState
    )

    private data class BookshelfDataState(
        val books: List<BookUiItem>,
        val groups: List<BookGroupUi>,
        val allGroups: List<BookGroupUi>,
        val previews: GroupPreviewState,
        val internal: InternalState,
        val allGroupBooks: ImmutableMap<Long, ImmutableList<BookUiItem>>,
        val contentKind: NoveliaContentKind,
        val isLoggedIn: Boolean,
        val contentReady: Boolean,
    )

    // 组装点任一输入（选中态/加载文案/同步中…）变化都会整段重跑，而私密打标要逐项 copy
    // 整库书目，代价与书量成正比。用实例同一性做键：只有数据源或私密标记实例真正变化
    // 才重建，其余发射直接复用上一代列表（顺带让 BookshelfUiState 等值去重能命中）。
    private var markedAllKey: Pair<Any, Any>? = null
    private var markedAllGroupBooksCache: ImmutableMap<Long, ImmutableList<BookUiItem>> = persistentMapOf()
    private var markedPreviewsKey: Pair<Any, Any>? = null
    private var markedPreviewsCache: ImmutableMap<Long, ImmutableList<BookUiItem>> = persistentMapOf()
    private var markedFilteredKey: Pair<Any, Any>? = null
    private var markedFilteredCache: ImmutableList<BookUiItem> = persistentListOf()

    private data class SeriesCatalog(
        val series: List<io.novelia.app.data.entities.BookSeries>,
        val assignments: List<io.novelia.app.data.dao.BookSeriesAssignment>,
        val expanded: Set<String>,
    )

    private val seriesCatalogFlow = combine(
        bookshelfSeriesUseCase.observeSeries(),
        bookshelfSeriesUseCase.observeAssignments(),
        expandedSeriesIdsFlow,
    ) { series, assignments, expanded ->
        SeriesCatalog(series, assignments, expanded)
    }

    private fun buildSeriesUi(
        books: List<BookUiItem>,
        catalog: SeriesCatalog,
    ): ImmutableList<BookshelfSeriesUi> {
        val bookByUrl = books.associateBy { it.book.bookUrl }
        val orderByUrl = catalog.assignments.associate {
            it.bookUrl to it.seriesOrder
        }
        val booksBySeries = catalog.assignments
            .asSequence()
            .mapNotNull { assignment ->
                bookByUrl[assignment.bookUrl]?.let { assignment.seriesId to it }
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, members) ->
                members.sortedWith(
                    compareBy<BookUiItem> { orderByUrl[it.book.bookUrl] ?: Int.MAX_VALUE }
                        .thenBy { it.book.name }
                )
            }
        return catalog.series.mapNotNull { entity ->
            val members = booksBySeries[entity.name].orEmpty()
            if (members.isEmpty()) {
                null
            } else {
                BookshelfSeriesUi(
                    name = entity.name,
                    cover = entity.cover ?: members.first().book.getDisplayCover(),
                    books = members.toImmutableList(),
                )
            }
        }.toImmutableList()
    }

    private val rawUiState: Flow<Pair<BookshelfUiState, Boolean>> = combine(
        combine(
            dataStateFlow,
            interactionStateFlow,
            visibleBooksFlow,
            isInitialLoadingFlow,
        ) { data, interaction, filteredBooks, isInitialLoading ->
            Quadruple(data, interaction, filteredBooks, isInitialLoading)
        },
        combine(
            cloudWebFilterFlow,
            cloudWenkuFilterFlow,
        ) { webFilter, wenkuFilter -> webFilter to wenkuFilter },
        privateUiStateFlow,
        privateMarkersFlow,
        combine(pendingOpenBookUrlFlow, canViewNsfwFlow) { pendingOpenBookUrl, canViewNsfw ->
            pendingOpenBookUrl to canViewNsfw
        },
    ) { core, cloudFilters, privateUi, markers, accountState ->
        val (pendingOpenBookUrl, canViewNsfw) = accountState
        val (cloudWebFilter, cloudWenkuFilter) = cloudFilters
        val (data, interaction, filteredBooks, isInitialLoading) = core
        val (privateAccess, privateSettings) = privateUi
        // 私密并集在组装点统一打标（上游在投影处，判定同为 isPrivateBook 纯函数）
        fun BookUiItem.markPrivate(): BookUiItem =
            copy(isPrivate = markers.isPrivate(book))
        if (markedFilteredKey?.first !== filteredBooks || markedFilteredKey?.second !== markers) {
            markedFilteredKey = filteredBooks to markers
            markedFilteredCache = filteredBooks.map { it.markPrivate() }.toImmutableList()
        }
        if (markedAllKey?.first !== data.allGroupBooks || markedAllKey?.second !== markers) {
            markedAllKey = data.allGroupBooks to markers
            markedAllGroupBooksCache = data.allGroupBooks.mapValues { (_, books) ->
                books.map { it.markPrivate() }.toImmutableList()
            }.toImmutableMap()
        }
        if (markedPreviewsKey?.first !== data.previews.previews || markedPreviewsKey?.second !== markers) {
            markedPreviewsKey = data.previews.previews to markers
            markedPreviewsCache = data.previews.previews.mapValues { (_, list) ->
                list.map { it.markPrivate() }.toImmutableList()
            }.toImmutableMap()
        }
        val markedFilteredBooks = markedFilteredCache
        val markedAllGroupBooks = markedAllGroupBooksCache
        val markedPreviews = markedPreviewsCache
        val books = data.books
        val groups = data.groups
        val allGroups = data.allGroups
        val previews = data.previews
        val internal = data.internal
        val selectedGroupIndex = groups.indexOfFirst { it.groupId == internal.groupId }
            .coerceAtLeast(0)
        val currentGroupName = groups.getOrNull(selectedGroupIndex)?.groupName
            ?: allGroups.firstOrNull { it.groupId == internal.groupId }?.groupName
        val selectedIds = interaction.selectedBookUrls.mapTo(linkedSetOf<Any>()) { it }
        val title = buildTitle(
            bookGroupStyle = interaction.bookGroupStyle,
            isInFolderRoot = interaction.isInFolderRoot,
            isEditMode = interaction.isEditMode,
            isSearchMode = internal.isSearchMode,
            currentGroupName = currentGroupName,
            upBooksCount = internal.upBooksCount
        )

        val nextState = BookshelfUiState(
            items = markedFilteredBooks.toImmutableList(),
            selectedIds = selectedIds.toImmutableSet(),
            isInitialLoading = isInitialLoading,
            groups = groups.toImmutableList(),
            allGroups = allGroups.toImmutableList(),
            groupPreviews = markedPreviews,
            groupBookCounts = previews.counts,
            currentGroupBookCount = books.size,
            allBooksCount = previews.allBookCount,
            selectedGroupIndex = selectedGroupIndex,
            selectedGroupId = internal.groupId,
            contentKind = data.contentKind,
            isLoggedIn = data.isLoggedIn,
            canViewNsfw = canViewNsfw,
            searchKey = internal.searchKey,
            isSearch = internal.isSearchMode,
            isLoading = internal.loadingText != null,
            loadingText = internal.loadingText,
            upBooksCount = internal.upBooksCount,
            updatingBooks = internal.updatingBooks.toImmutableSet(),
            activeOverlay = interaction.activeOverlay,
            isEditMode = interaction.isEditMode,
            selectedBookUrls = interaction.selectedBookUrls.toImmutableSet(),
            isInFolderRoot = interaction.isInFolderRoot,
            isRefreshing = interaction.isRefreshing,
            isShelfSyncing = interaction.isShelfSyncing,
            bookGroupStyle = interaction.bookGroupStyle,
            bookshelfSort = internal.sortConfig.sort,
            bookshelfSortOrder = internal.sortConfig.sortOrder,
            title = title,
            subtitle = when {
                interaction.isEditMode -> {
                    context.getString(R.string.bookshelf_total_count, previews.allBookCount)
                }

                internal.isSearchMode -> {
                    context.getString(R.string.bookshelf_total_count, filteredBooks.size)
                }

                else -> null
            },
            currentGroupName = currentGroupName,
            draggingBooks = interaction.draggingBooks?.toImmutableList(),
            pendingSavedBooks = interaction.pendingSavedBooks?.toImmutableList(),
            allGroupBooks = markedAllGroupBooks,
            cloudWebFilter = cloudWebFilter,
            cloudWenkuFilter = cloudWenkuFilter,
            privateAccess = privateAccess,
            privateSettings = privateSettings,
            pendingOpenBookUrl = pendingOpenBookUrl,
        )
        nextState to data.contentReady
    }.flowOn(Dispatchers.Default)

    private val rawUiStateWithSeries: Flow<Pair<BookshelfUiState, Boolean>> =
        rawUiState.combine(seriesCatalogFlow) { (state, ready), catalog ->
            val series = buildSeriesUi(state.items, catalog)
            state.copy(
                series = series,
                expandedSeriesIds = catalog.expanded.toImmutableSet(),
            ) to ready
        }

    val uiState: StateFlow<BookshelfUiState> = rawUiStateWithSeries
        // Kind switching updates groups and books through different async flows. Keep the
        // previous complete UI until the new kind owns both, then swap in one emission.
        .scan<Pair<BookshelfUiState, Boolean>, Pair<BookshelfUiState, Boolean>?>(null) { previous, next ->
            if (previous != null && !next.second) previous else next
        }
        .filterNotNull()
        .map { it.first }
        // Eagerly（上游 d02f3d4aed）：返回书架首帧不跳变；VM 存活期与 MainActivity 一致，
        // 订阅常驻不构成泄漏面
        .stateIn(viewModelScope, SharingStarted.Eagerly, BookshelfUiState())

    init {
        viewModelScope.launch {
            MainUiWarmup.isWarm.first { it }
            prefetchAdjacentGroups(groupIdFlow.value)
        }
        // groupsFlow 副作用外移：当 groups 变化时校验当前 tab 是否仍有效
        viewModelScope.launch {
            groupsFlow.collect { groups ->
                ensureSelectedTabValid(groups)
            }
        }
        viewModelScope.launch {
            noveliaSessionGateway.observeSession()
                .map { session ->
                    NoveliaCapabilities.from(
                        user = session?.user,
                        expiresAtMillis = session?.expiresAtMillis,
                        nowMillis = System.currentTimeMillis(),
                    ).hasNsfwAccess
                }
                .distinctUntilChanged()
                .collect { canViewNsfw ->
                    canViewNsfwFlow.value = canViewNsfw
                    if (!canViewNsfw) {
                        cloudWebFilterFlow.update { it.copy(level = it.level.coerceAtMost(1)) }
                        cloudWenkuFilterFlow.update { it.copy(level = it.level.coerceAtMost(4)) }
                    }
                }
        }
        viewModelScope.launch {
            // 登录后：folders + 当前 kind（TTL）；停留在用户当前所在种类
            var sessionObserved = false
            var wasSignedIn = false
            noveliaSessionGateway.observeSession()
                .map { session -> !session?.accessToken.isNullOrBlank() }
                .distinctUntilChanged()
                .collectLatest { signedIn ->
                    val loginTransition = sessionObserved && signedIn && !wasSignedIn
                    sessionObserved = true
                    wasSignedIn = signedIn
                    isLoggedInFlow.value = signedIn
                    if (!signedIn) {
                        isShelfSyncingFlow.value = false
                        // 登出清 TTL：重新登录（含换账号）强制重拉，
                        // 避免上一会话的镜像书按旧 TTL 被钉住
                        noveliaShelfGateway.invalidate(NoveliaContentKind.Web)
                        noveliaShelfGateway.invalidate(NoveliaContentKind.Wenku)
                        return@collectLatest
                    }
                    // 应用启动同步受设置控制；明确登录必须同步一次，确保离线收藏被账号云书架覆盖。
                    if (loginTransition || BookshelfConfig.syncCloudShelfOnLaunch) {
                        isShelfSyncingFlow.value = true
                        try {
                            MainUiWarmup.isWarm.first { it }
                            delay(preloadRuntime.currentPolicy().postWarmSyncDelayMs)
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    noveliaShelfGateway.syncFolders()
                                    noveliaShelfGateway.syncKind(contentKindFlow.value, force = false)
                                }
                            }.onFailure {
                                AppLog.put("Novelia shelf sync failed", it)
                                // 夹 Tab 依赖这次拉网；失败时给用户可见反馈（常见：token 过期）
                                context.toastOnUi(it.toUserMessage(R.string.novelia_error_sync_favorites_failed))
                            }
                        } finally {
                            isShelfSyncingFlow.value = false
                        }
                    }
                }
        }
        viewModelScope.launch {
            FlowEventBus.with<Unit>(EventBus.UP_ALL_BOOK_TOC).collect {
                MainUiWarmup.isWarm.first { it }
                delay((preloadRuntime.currentPolicy().postWarmSyncDelayMs / 2).coerceAtLeast(750))
                upAllBookToc()
            }
        }
        viewModelScope.launch {
            snapshotFlow { BookshelfConfig.bookGroupStyle }
                .distinctUntilChanged()
                .collect { style ->
                    updateBookGroupStyle(style)
                }
        }
        viewModelScope.launch {
            snapshotFlow { BookshelfConfig.showWaitUpCount }
                .distinctUntilChanged()
                .collect {
                    postUpBooksCount()
                }
        }

        viewModelScope.launch {
            groupPreviewsFlow.collect { groupPreviewsStateFlow.value = it }
        }
        viewModelScope.launch {
            combine(booksFlow, selectedGroupCanReorderFlow) { books, canReorderBooks ->
                books to canReorderBooks
            }.collect { (books, canReorderBooks) ->
                syncDragState(books, canReorderBooks)
            }
        }

        viewModelScope.launch {
            isInitialLoadingFlow.filter { !it }.collect {
                if (BookshelfConfig.autoRefreshBook) {
                    MainUiWarmup.isWarm.first { it }
                    delay(preloadRuntime.currentPolicy().postWarmSyncDelayMs + 1_500)
                    // 仅刷新非云书 TOC；云书靠 syncKind，不再 auto syncAll
                    upAllBookToc()
                }
            }
        }
    }

    private fun filterBooks(
        books: List<BookUiItem>,
        searchKey: String,
        isSearchMode: Boolean,
        hidePrivate: (BookUiItem) -> Boolean = { false }
    ): List<BookUiItem> {
        // 仍处于锁定态的私密书籍先剔掉，再谈匹配（上游 7b1e90e02a）：
        // 否则"能不能搜到"本身就是泄漏
        val candidates = if (isSearchMode && searchKey.isNotBlank()) {
            books.filterNot(hidePrivate)
        } else {
            books
        }
        return if (!isSearchMode || searchKey.isBlank()) {
            candidates
        } else {
            candidates.filter { it.matches(searchKey) }
        }
    }

    private fun buildTitle(
        bookGroupStyle: Int,
        isInFolderRoot: Boolean,
        isEditMode: Boolean,
        isSearchMode: Boolean,
        currentGroupName: String?,
        upBooksCount: Int
    ): String {
        val bookshelfTitle = context.getString(R.string.bookshelf)
        val baseTitle = when {
            isSearchMode && bookGroupStyle == 0 -> bookshelfTitle
            isSearchMode -> currentGroupName ?: bookshelfTitle
            bookGroupStyle == 1 -> currentGroupName ?: bookshelfTitle
            bookGroupStyle == 2 -> if (isInFolderRoot) {
                bookshelfTitle
            } else {
                currentGroupName ?: bookshelfTitle
            }

            else -> bookshelfTitle
        }
        return when {
            isEditMode -> bookshelfTitle
            upBooksCount > 0 -> "$baseTitle ($upBooksCount)"
            else -> baseTitle
        }
    }

    fun changeGroup(groupId: Long) {
        if (groupIdFlow.value != groupId) {
            // "每次验证"频率下离开分组即撤销授权，下次进来要重新验证（上游 7b1e90e02a）
            privateAccessGateway.revoke(PrivateUnlockTarget.Group(groupIdFlow.value))
            subscribedGroupIdsFlow.value = subscribedGroupIdsFlow.value + groupId
            groupIdFlow.value = groupId
            persistCurrentTab(groupId)
            clearSelection()
            clearDragState()
            // 切分组即放弃"解锁后打开"的挂起目标：这本书已经不在当前分组里了，
            // 留着它会在以后某次回到该分组时莫名把书弹开
            pendingOpenBookUrlFlow.value = null
            if (MainUiWarmup.isWarm.value) {
                prefetchAdjacentGroups(groupId)
            }
        }
        // 进入私密分组不在这里申请权限：先呈现锁定页，由用户点"验证并查看"时再申请。
        // 否则左右滑动浏览分组会被连续弹窗打断，而用户此刻可能只是想路过这个分组。
    }

    /** 网络 / 文库 segmented */
    fun changeContentKind(kind: NoveliaContentKind) {
        val previous = contentKindFlow.value
        if (previous == kind) return
        persistLastTab(previous, groupIdFlow.value)
        contentKindFlow.value = kind
        BookshelfConfig.noveliaShelfKind = kind.ordinal
        val nextTab = loadLastTab(kind)
        groupIdFlow.value = nextTab
        subscribedGroupIdsFlow.value = setOf(nextTab)
        persistCurrentTab(nextTab)
        clearSelection()
        clearDragState()
        if (MainUiWarmup.isWarm.value) {
            prefetchAdjacentGroups(nextTab)
        }
        if (isLoggedInFlow.value) {
            viewModelScope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        // 切种类：仅当前 kind 按 TTL 补拉（夹列表已在进入时同步）
                        noveliaShelfGateway.syncKind(kind, force = false)
                    }
                }.onFailure { AppLog.put("Novelia shelf kind sync failed", it) }
            }
        }
    }

    private fun prefetchAdjacentGroups(groupId: Long) {
        val groups = groupsFlow.value
        val selectedIndex = groups.indexOfFirst { it.groupId == groupId }
        if (selectedIndex < 0) {
            subscribedGroupIdsFlow.value = subscribedGroupIdsFlow.value + groupId
            return
        }
        val radius = preloadRuntime.currentPolicy().shelfAdjacentGroups.coerceAtLeast(0)
        val adjacentIds = buildSet {
            add(groupId)
            for (distance in 1..radius) {
                groups.getOrNull(selectedIndex - distance)?.let { add(it.groupId) }
                groups.getOrNull(selectedIndex + distance)?.let { add(it.groupId) }
            }
        }
        subscribedGroupIdsFlow.value = subscribedGroupIdsFlow.value + adjacentIds
    }

    fun onIntent(intent: BookshelfIntent) {
        when (intent) {
            is BookshelfIntent.SetSearchMode -> setSearchMode(intent.active)
            is BookshelfIntent.SetShowTags -> BookshelfConfig.bookshelfShowTag = intent.show
            is BookshelfIntent.SetTagContent -> {
                BookshelfConfig.bookshelfShowCustomTags = intent.showCustomTags
                BookshelfConfig.bookshelfShowSourceTags = intent.showSourceTags
                BookshelfConfig.bookshelfShowWordCount = intent.showWordCount
            }
        }
    }

    fun setSearchKey(key: String) {
        searchKeyFlow.value = key
    }

    fun setSearchMode(active: Boolean) {
        searchModeFlow.value = active
        if (!active) {
            searchKeyFlow.value = ""
        }
        clearSelection()
    }

    fun showOverlay(overlay: BookshelfOverlay) {
        activeOverlayFlow.value = overlay
    }

    fun toggleCloudWebProvider(providerId: String) {
        val current = cloudWebFilterFlow.value
        val next = current.copy(
            providers = if (providerId in current.providers) {
                current.providers - providerId
            } else {
                current.providers + providerId
            }
        )
        cloudWebFilterFlow.value = next
    }

    fun invertCloudWebProviders() {
        val current = cloudWebFilterFlow.value
        val allIds = NoveliaProviders.ALL.map { it.first }
        cloudWebFilterFlow.value = current.copy(
            providers = allIds.filterNot { it in current.providers }.toSet(),
        )
    }

    fun setCloudWebFilter(
        providers: Set<String>? = null,
        type: Int? = null,
        level: Int? = null
    ) {
        val current = cloudWebFilterFlow.value
        cloudWebFilterFlow.value = current.copy(
            providers = providers ?: current.providers,
            type = type ?: current.type,
            level = (level ?: current.level).let {
                if (canViewNsfwFlow.value) it else it.coerceAtMost(1)
            }
        )
    }

    fun clearCloudWebFilter() {
        cloudWebFilterFlow.value = CloudWebFilter()
    }

    fun setCloudWenkuFilter(level: Int) {
        cloudWenkuFilterFlow.value = CloudWenkuFilter(
            level = if (canViewNsfwFlow.value) level else level.coerceAtMost(4),
        )
    }

    fun clearCloudWenkuFilter() {
        cloudWenkuFilterFlow.value = CloudWenkuFilter()
    }

    fun dismissOverlay() {
        if (activeOverlayFlow.value is BookshelfOverlay.PrivatePassword) {
            pendingOpenBookUrlFlow.value = null
        }
        activeOverlayFlow.value = null
    }

    /**
     * 私密内容的统一入口：已解锁直接放行，否则按"生物快捷 → 应用内密码 → 引导设密码"降级。
     * （上游 7b1e90e02a，动作以函数而非 Intent 暴露，匹配本仓书架 VM 现有风格）
     */
    fun requestPrivateUnlock(target: PrivateUnlockTarget) {
        val access = privateAccessStateFlow.value
        if (target is PrivateUnlockTarget.Book) {
            // 打开书籍落成状态：解锁后列表才会重新包含这本书，此时再打开才不会丢事件
            pendingOpenBookUrlFlow.value = target.bookUrl
        }
        if (access.isUnlocked) return
        if (!access.hasPassword) {
            // 没有密码就没有解锁路径：把刚挂上的目标一起撤掉，
            // 否则以后任意一次授权（进分组、启动验证）都会让这本旧书被自动打开
            pendingOpenBookUrlFlow.value = null
            _privateEffects.tryEmit(PrivateShelfEffect.NavigateToLocalPasswordSettings)
            return
        }
        if (access.canUseBiometricShortcut) {
            _privateEffects.tryEmit(PrivateShelfEffect.RequestBiometricUnlock(target))
        } else {
            activeOverlayFlow.value = BookshelfOverlay.PrivatePassword(target)
        }
    }

    fun submitPrivatePassword(target: PrivateUnlockTarget, password: String) {
        if (password.isEmpty()) return
        viewModelScope.launch {
            if (privateAccessGateway.verifyPassword(password, target)) {
                activeOverlayFlow.value = null
            } else {
                // 校验失败就把挂起动作一起清掉，避免之后某次成功解锁误打开旧目标
                pendingOpenBookUrlFlow.value = null
                _privateEffects.tryEmit(
                    PrivateShelfEffect.ShowMessage(
                        context.getString(R.string.private_unlock_password_error)
                    )
                )
            }
        }
    }

    /** 待打开的私密书已经处理完（解锁后由 Screen 消费），清空挂起目标 */
    fun consumePendingOpenBook() {
        pendingOpenBookUrlFlow.value = null
    }

    /** 生物信封内存快照（平台侧弹框前的同步读） */
    fun biometricEnvelopeSnapshot(): Pair<String, String>? =
        privateAccessGateway.biometricEnvelopeSnapshot()

    /** 编辑态批量标记/取消书籍私密（上游 7b1e90e02a） */
    fun setBooksPrivate(bookUrls: Set<String>, isPrivate: Boolean) {
        if (bookUrls.isEmpty()) return
        execute {
            privateContentGateway.setBooksPrivate(bookUrls, isPrivate)
        }.onSuccess {
            _privateEffects.tryEmit(
                PrivateShelfEffect.ShowMessage(
                    context.getString(R.string.private_marked_books, bookUrls.size)
                )
            )
        }.onError {
            _privateEffects.tryEmit(
                PrivateShelfEffect.ShowMessage(
                    context.getString(R.string.private_mark_failed, it.localizedMessage.orEmpty())
                )
            )
        }
    }

    fun onDeleteFolderRequested(folderId: String) {
        dismissOverlay()
        deleteFavoredFolderWithMode(folderId, DeleteFolderMode.ONLY)
    }

    fun onDeleteFolderFromPicker(folderId: String) {
        deleteFavoredFolderWithMode(folderId, DeleteFolderMode.ONLY)
    }

    fun toggleEditMode() {
        if (isEditModeFlow.value) {
            exitEditMode()
            return
        }
        if (bookGroupStyleFlow.value == 2 && isInFolderRootFlow.value) {
            isInFolderRootFlow.value = false
        }
        isEditModeFlow.value = true
        clearSelection()
    }

    fun exitEditMode() {
        isEditModeFlow.value = false
        clearSelection()
        clearDragState()
    }

    fun clearSelection() {
        selectedBookUrlsFlow.value = emptySet()
    }

    fun requestCreateSeries() {
        val selected = selectedBookUrlsFlow.value
        if (selected.isEmpty()) return
        showOverlay(BookshelfOverlay.CreateSeries(selected))
    }

    fun createSeries(name: String) {
        val overlay = activeOverlayFlow.value as? BookshelfOverlay.CreateSeries ?: return
        viewModelScope.launch {
            runCatching {
                val cover = overlay.bookUrls.firstNotNullOfOrNull { url ->
                    uiState.value.items.firstOrNull { it.book.bookUrl == url }?.book?.getDisplayCover()
                }
                val normalized = bookshelfSeriesUseCase.createSeries(
                    rawName = name,
                    bookUrls = overlay.bookUrls,
                    cover = cover,
                )
                expandedSeriesIdsFlow.value = expandedSeriesIdsFlow.value + normalized
                selectedBookUrlsFlow.value = emptySet()
                isEditModeFlow.value = false
                activeOverlayFlow.value = null
            }.onFailure {
                _privateEffects.tryEmit(
                    PrivateShelfEffect.ShowMessage(context.getString(R.string.bookshelf_series_create_failed))
                )
            }
        }
    }

    fun requestRenameSeries(name: String) {
        showOverlay(BookshelfOverlay.RenameSeries(name))
    }

    fun renameSeries(oldName: String, newName: String) {
        viewModelScope.launch {
            runCatching {
                val renamed = bookshelfSeriesUseCase.renameSeries(oldName, newName)
                if (oldName in expandedSeriesIdsFlow.value) {
                    expandedSeriesIdsFlow.value =
                        expandedSeriesIdsFlow.value - oldName + renamed
                }
                activeOverlayFlow.value = null
            }.onFailure {
                _privateEffects.tryEmit(
                    PrivateShelfEffect.ShowMessage(context.getString(R.string.bookshelf_series_rename_failed))
                )
            }
        }
    }

    fun requestDissolveSeries(name: String) {
        showOverlay(BookshelfOverlay.DissolveSeries(name))
    }

    fun dissolveSeries(name: String) {
        viewModelScope.launch {
            runCatching {
                bookshelfSeriesUseCase.dissolveSeries(name)
                expandedSeriesIdsFlow.value = expandedSeriesIdsFlow.value - name
                activeOverlayFlow.value = null
            }.onFailure {
                _privateEffects.tryEmit(
                    PrivateShelfEffect.ShowMessage(context.getString(R.string.bookshelf_series_dissolve_failed))
                )
            }
        }
    }

    fun toggleSeriesExpanded(name: String) {
        expandedSeriesIdsFlow.value = if (name in expandedSeriesIdsFlow.value) {
            expandedSeriesIdsFlow.value - name
        } else {
            expandedSeriesIdsFlow.value + name
        }
    }

    fun setSeriesCoverFromFirstBook(name: String) {
        val series = uiState.value.series.firstOrNull { it.name == name } ?: return
        val cover = series.books.firstOrNull()?.book?.getDisplayCover() ?: return
        viewModelScope.launch {
            runCatching { bookshelfSeriesUseCase.setCover(name, cover) }
                .onFailure {
                    _privateEffects.tryEmit(
                        PrivateShelfEffect.ShowMessage(
                            context.getString(R.string.bookshelf_series_cover_failed)
                        )
                    )
                }
        }
    }

    fun selectAllVisible() {
        selectedBookUrlsFlow.value = uiState.value.items.mapTo(hashSetOf()) { it.book.bookUrl }
    }

    fun invertVisibleSelection() {
        val visibleBookUrls = uiState.value.items.mapTo(hashSetOf()) { it.book.bookUrl }
        selectedBookUrlsFlow.value = visibleBookUrls - selectedBookUrlsFlow.value
    }

    fun toggleBookSelection(bookUrl: String) {
        selectedBookUrlsFlow.value = if (selectedBookUrlsFlow.value.contains(bookUrl)) {
            selectedBookUrlsFlow.value - bookUrl
        } else {
            selectedBookUrlsFlow.value + bookUrl
        }
    }

    fun setInFolderRoot(isInFolderRoot: Boolean) {
        if (isInFolderRootFlow.value != isInFolderRoot) {
            isInFolderRootFlow.value = isInFolderRoot
            clearSelection()
            clearDragState()
        }
    }

    private fun updateBookGroupStyle(bookGroupStyle: Int) {
        val previousStyle = bookGroupStyleFlow.value
        if (previousStyle == bookGroupStyle) return
        bookGroupStyleFlow.value = bookGroupStyle
        if (bookGroupStyle == 2 && previousStyle != 2) {
            isInFolderRootFlow.value = true
        } else if (bookGroupStyle != 2) {
            isInFolderRootFlow.value = false
        }
        clearSelection()
        clearDragState()
    }

    fun moveBooksToFavoredFolder(bookUrls: Set<String>, favoredId: String) {
        if (bookUrls.isEmpty()) return
        execute {
            var moved = 0
            var skipped = 0
            bookUrls.forEach { url ->
                val book = bookRepository.getBook(url)
                if (book == null || !NoveliaBookMirror.isCloudOrigin(book.origin)) {
                    skipped++
                    return@forEach
                }
                noveliaShelfGateway.putFavorite(url, book.origin, favoredId)
                moved++
            }
            moved to skipped
        }.onSuccess { (moved, skipped) ->
            when {
                moved == 0 && skipped > 0 ->
            context.toastOnUi(R.string.ui_msg_local_books_use_groups)
                skipped > 0 ->
            context.toastOnUi(
                context.getString(R.string.ui_msg_moved_books_skipped_local, moved, skipped)
            )
                moved > 0 ->
            context.toastOnUi(R.string.ui_msg_moved_to_favorites)
            }
        }.onError {
            context.toastOnUi(
                context.getString(
                    R.string.ui_msg_move_favorites_failed_reason,
                    it.localizedMessage ?: context.getString(R.string.unknown_error),
                )
            )
        }
    }

    fun toggleBookPinned(bookUrl: String) {
        execute {
            val book = bookRepository.getBook(bookUrl) ?: return@execute
            val pinned = pinnedFromVariable(book.variable)
            book.variable = withPinnedVariable(book.variable, !pinned)
            bookRepository.update(book)
        }.onError {
            context.toastOnUi(
                context.getString(
                    R.string.ui_msg_pin_failed_reason,
                    it.localizedMessage ?: context.getString(R.string.unknown_error),
                )
            )
        }
    }

    /** Remove only device-local Web/Wenku mirrors and caches; cloud favorites stay untouched. */
    fun clearLocalShelf() {
        dismissOverlay()
        execute {
            val cloudOrigins = listOf(
                NoveliaBookMirror.ORIGIN_WEB,
                NoveliaBookMirror.ORIGIN_WENKU,
                NoveliaBookMirror.ORIGIN_WENKU_VOLUME,
            )
            val books = bookRepository.getBooksByOrigins(cloudOrigins)
            if (books.isEmpty()) return@execute 0

            books.asSequence()
                .filter { it.origin == NoveliaBookMirror.ORIGIN_WENKU }
                .mapNotNull { NoveliaBookMirror.parseWenkuBookUrl(it.bookUrl) }
                .distinct()
                .forEach(BookHelp::clearWenkuEpubCache)
            books.forEach(BookHelp::clearCache)
            deleteBooksUseCase.execute(
                bookUrls = books.mapTo(linkedSetOf()) { it.bookUrl },
                deleteOriginal = false,
            ).size
        }.onSuccess { deletedCount ->
            exitEditMode()
            context.toastOnUi(
                if (deletedCount > 0) {
                    R.string.bookshelf_clear_local_cache_done
                } else {
                    R.string.bookshelf_clear_local_cache_empty
                }
            )
        }.onError {
            context.toastOnUi(
                context.getString(
                    R.string.ui_msg_delete_failed_reason,
                    it.localizedMessage ?: context.getString(R.string.unknown_error),
                )
            )
        }
    }

    fun removeFavoriteFromShelf(bookUrl: String) {
        execute {
            val book = bookRepository.getBook(bookUrl)
            if (book == null || !NoveliaBookMirror.isCloudOrigin(book.origin)) {
            context.toastOnUi(R.string.ui_msg_only_cloud_favorites)
                return@execute
            }
            if (!isLoggedInFlow.value && BookshelfConfig.allowOfflineNoveliaFavorites) {
                deleteBooksUseCase.execute(setOf(bookUrl), deleteOriginal = false)
            } else {
                noveliaShelfGateway.removeByBookUrl(bookUrl, book.origin)
            }
        }.onSuccess {
            context.toastOnUi(R.string.ui_msg_favorite_removed)
        }.onError {
            context.toastOnUi(
                context.getString(
                    R.string.ui_msg_remove_favorite_failed_reason,
                    it.localizedMessage ?: context.getString(R.string.unknown_error),
                )
            )
        }
    }

    fun createFavoredFolder(title: String, finally: () -> Unit = {}) {
        createFavoredFolderForResult(title) { finally() }
    }

    fun createFavoredFolderForResult(
        title: String,
        onResult: (String?) -> Unit,
    ) {
        val kind = contentKindFlow.value
        execute {
            createNoveliaFavoredFolder(
                isLoggedIn = isLoggedInFlow.value,
                folderStore = noveliaFavoredFolderStore,
                shelfGateway = noveliaShelfGateway,
                kind = kind,
                title = title,
            )
        }.onSuccess { id ->
            onResult(id)
        }.onError {
            context.toastOnUi(createNoveliaFavoredFolderErrorMessage(context, it))
            onResult(null)
        }
    }

    fun renameFavoredFolder(id: String, title: String, finally: () -> Unit = {}) {
        val kind = contentKindFlow.value
        execute {
            noveliaShelfGateway.renameFolder(kind, id, title.trim())
        }.onSuccess {
            finally()
        }.onError {
            context.toastOnUi(it.localizedMessage ?: context.getString(R.string.ui_msg_rename_failed))
            finally()
        }
    }

    /** 本地夹排序：立即生效并持久化，不走网络。 */
    fun reorderFavoredFolders(orderedIds: List<String>) {
        val kind = contentKindFlow.value
        noveliaFavoredFolderStore.reorderFolders(kind, orderedIds)
    }

    /**
     * 解散收藏夹：删夹元数据，书回到默认收藏夹（「全部」可见）。
     * 夹已删不回滚。
     */
    fun deleteFavoredFolderWithMode(
        folderId: String,
        mode: DeleteFolderMode,
        targetFolderId: String? = null,
        finally: () -> Unit = {},
    ) {
        val kind = contentKindFlow.value
        execute {
            val books = collectFolderBookRefs(folderId)
            val result = deleteNoveliaFavoredFolderWithMode(
                shelfGateway = noveliaShelfGateway,
                kind = kind,
                folderId = folderId,
                mode = mode,
                targetFolderId = targetFolderId,
                books = books,
            )
            val current = groupIdFlow.value
            if (folderIdByGroupFlow.value[current] == folderId) {
                changeGroup(NoveliaShelfTabs.ALL)
            }
            result
        }.onSuccess { result ->
            context.toastOnUi(result.toastMessage(context))
            finally()
        }.onError {
            context.toastOnUi(it.localizedMessage ?: context.getString(R.string.ui_msg_delete_failed))
            finally()
        }
    }

    /**
     * 收集某夹下的书：优先从带种类快照的 allGroupBooksStateFlow 取（已 fan-out），
     * fallback 到 DB 查 cloud origin 书再按 variable.favoredId 过滤。
     */
    private suspend fun collectFolderBookRefs(favoredId: String): List<NoveliaFolderBookRef> {
        val folderIds = folderIdByGroupFlow.value
        val groupId = folderIds.entries.firstOrNull { it.value == favoredId }?.key
        if (groupId != null) {
            val groupBooks = allGroupBooksStateFlow.value
            if (groupBooks.kind == contentKindFlow.value) {
                val books = groupBooks.books[groupId]
                if (books != null && books.isNotEmpty()) {
                    return books.map { NoveliaFolderBookRef(it.book.bookUrl, it.book.origin) }
                }
            }
        }
        val kind = contentKindFlow.value
        val origin = NoveliaBookMirror.origin(kind)
        return appDb.bookDao.getBooksByOrigins(listOf(origin))
            .filter { NoveliaShelfTabs.favoredIdFromVariable(it.variable) == favoredId }
            .map { NoveliaFolderBookRef(it.bookUrl, it.origin) }
    }

    fun saveBookOrder(reorderedBooks: List<BookUiItem>) {
        if (reorderedBooks.isEmpty()) return
        val isDescending = BookshelfConfig.bookshelfSortOrder == 1
        val maxOrder = reorderedBooks.size
        execute {
            val updates = reorderedBooks.mapIndexedNotNull { index, bookUi ->
                appDb.bookDao.getBook(bookUi.book.bookUrl)?.apply {
                    order = if (isDescending) maxOrder - index else index + 1
                }
            }
            if (updates.isNotEmpty()) {
                appDb.bookDao.update(*updates.toTypedArray())
            }
        }.onError {
            context.toastOnUi(
                context.getString(
                    R.string.ui_msg_sort_save_failed_reason,
                    it.localizedMessage ?: context.getString(R.string.unknown_error),
                )
            )
        }
    }

    fun downloadBooks(bookUrls: Set<String>, downloadAllChapters: Boolean = false) {
        if (bookUrls.isEmpty()) return
        execute {
            batchCacheDownloadUseCase.execute(
                bookUrls = bookUrls,
                downloadAllChapters = downloadAllChapters,
                skipAudioBooks = true
            )
        }.onSuccess { count ->
            if (count > 0) {
            context.toastOnUi(context.getString(R.string.ui_msg_cache_queue_added, count))
            } else {
                context.toastOnUi(R.string.no_download)
            }
        }.onError {
            context.toastOnUi(
                context.getString(
                    R.string.ui_msg_batch_cache_failed_reason,
                    it.localizedMessage ?: context.getString(R.string.unknown_error),
                )
            )
        }
    }

    fun refreshBooks(books: List<BookUiItem>) {
        if (isRefreshingFlow.value) return
        isRefreshingFlow.value = true
        viewModelScope.launch {
            if (isLoggedInFlow.value) {
                runCatching {
                    withContext(Dispatchers.IO) {
                        noveliaShelfGateway.syncFolders()
                        noveliaShelfGateway.syncKind(contentKindFlow.value, force = true)
                    }
                }.onFailure {
                    AppLog.put("Novelia shelf sync failed", it)
            context.toastOnUi(it.localizedMessage ?: context.getString(R.string.ui_msg_sync_failed))
                }
            }
            val limit = BookshelfConfig.bookshelfRefreshingLimit
            val list = if (limit > 0) books.take(limit) else books
            enqueueTocUpdate(list.map { it.book }, resetRefreshWhenIdle = true)
        }
    }

    /**
     * 静默同步：屏幕变为可见（切到书架 Tab / 应用回前台）时调用。
     * 门 = 已登录 + 有网；TTL 由 syncKind 内部兜底（未过期直接返回，零网络）。
     * 完全无 UI 反馈：不亮 isShelfSyncing、不 toast，失败仅记日志。
     * 无网时直接跳过且不作任何状态变更，恢复网络后下次可见即会重试。
     */
    fun silentSyncIfStale() {
        if (!isLoggedInFlow.value) return
        if (!NetworkUtils.isAvailable()) return
        viewModelScope.launch {
            MainUiWarmup.isWarm.first { it }
            runCatching {
                withContext(Dispatchers.IO) {
                    noveliaShelfGateway.syncKind(contentKindFlow.value, force = false)
                }
            }.onFailure {
                AppLog.put("Novelia shelf silent sync failed", it)
            }
        }
    }

    /** 清云夹 TTL 并重拉夹列表 + 当前 kind 书架；另一 kind TTL 已清，切 Tab 时自动重拉。 */
    fun refreshShelfCache() {
        if (isShelfSyncingFlow.value) return
        if (!isLoggedInFlow.value) {
            context.toastOnUi(R.string.ui_msg_sign_in_refresh_shelf_cache)
            return
        }
        viewModelScope.launch {
            isShelfSyncingFlow.value = true
            try {
                MainUiWarmup.isWarm.first { it }
                noveliaShelfGateway.invalidate(NoveliaContentKind.Web)
                noveliaShelfGateway.invalidate(NoveliaContentKind.Wenku)
                runCatching {
                    withContext(Dispatchers.IO) {
                        noveliaShelfGateway.syncFolders()
                        noveliaShelfGateway.syncKind(contentKindFlow.value, force = true)
                    }
                }.onFailure {
                    AppLog.put("Novelia shelf cache refresh failed", it)
                    context.toastOnUi(it.toUserMessage(R.string.novelia_error_refresh_cache_failed))
                }
                clearCoverCaches()
                context.toastOnUi(R.string.ui_msg_shelf_cache_refreshed)
            } finally {
                isShelfSyncingFlow.value = false
            }
        }
    }

    /** 书架封面缓存：Coil 内存/磁盘 + OkHttp 封面响应（CoverFetcher 同一 client）；Glide 供书籍详情等 View 界面。 */
    private suspend fun clearCoverCaches() {
        withContext(Dispatchers.IO) {
            runCatching {
                coilImageLoader.memoryCache?.clear()
                coilImageLoader.diskCache?.clear()
            }.onFailure {
                AppLog.put("Clear coil cover cache failed", it)
            }
            runCatching { clearHttpCache(HttpCacheType.COVER) }
                .onFailure { AppLog.put("Clear okhttp cover cache failed", it) }
            runCatching { Glide.get(context).clearDiskCache() }
                .onFailure { AppLog.put("Clear glide disk cache failed", it) }
        }
        // Glide 内存缓存要求主线程调用
        withContext(Dispatchers.Main) {
            runCatching { Glide.get(context).clearMemory() }
        }
    }

    fun startDraggingBooks(books: List<BookUiItem>) {
        draggingBooksFlow.value = books
    }

    fun moveDraggingBook(fromIndex: Int, toIndex: Int, fallbackBooks: List<BookUiItem>) {
        if (fromIndex == toIndex) return
        val sourceBooks = draggingBooksFlow.value ?: fallbackBooks
        if (fromIndex !in sourceBooks.indices || toIndex !in sourceBooks.indices) return
        draggingBooksFlow.value = sourceBooks.toMutableList().apply {
            move(fromIndex, toIndex)
        }
    }

    fun finishDraggingBooks() {
        val reorderedUiBooks = draggingBooksFlow.value ?: return
        pendingSavedBooksFlow.value = reorderedUiBooks
        draggingBooksFlow.value = null
        saveBookOrder(reorderedUiBooks)
    }

    private fun syncDragState(books: List<BookUiItem>, canReorderBooks: Boolean) {
        if (!canReorderBooks) {
            clearDragState()
            return
        }
        val pending = pendingSavedBooksFlow.value ?: return
        if (books.map { it.book.bookUrl } == pending.map { it.book.bookUrl }) {
            pendingSavedBooksFlow.value = null
        }
    }

    private fun clearDragState() {
        draggingBooksFlow.value = null
        pendingSavedBooksFlow.value = null
    }

    fun gotoTop() {
        scrollTrigger.tryEmit(Unit)
    }
    fun upAllBookToc() {
        execute {
            // Cloud mirrors are refreshed by NoveliaShelfSync; skipping them avoids a
            // second write storm right after syncAll.
            addToWaitUp(
                appDb.bookDao.hasUpdateBooks.filterNot {
                    NoveliaBookMirror.isCloudOrigin(it.origin)
                }
            )
        }
    }

    fun upToc(books: List<BookUiItem>) {
        val limit = BookshelfConfig.bookshelfRefreshingLimit
        val list = if (limit > 0) books.take(limit) else books
        enqueueTocUpdate(list.map { it.book }, resetRefreshWhenIdle = false)
    }

    private fun enqueueTocUpdate(
        books: List<BookShelfItem>,
        resetRefreshWhenIdle: Boolean
    ) {
        execute(context = updateDispatcher) {
            val bookUrls = books.filter {
                !it.isLocal &&
                    it.canUpdate &&
                    !NoveliaBookMirror.isCloudOrigin(it.origin)
            }.map { it.bookUrl }
            val fullBooks = bookUrls.mapNotNull { appDb.bookDao.getBook(it) }
            addToWaitUp(fullBooks)
        }.onError {
            if (resetRefreshWhenIdle) {
                isRefreshingFlow.value = false
            }
        }.onFinally {
            if (resetRefreshWhenIdle) {
                completeRefreshIfIdle()
            }
        }
    }

    private fun addToWaitUp(books: List<Book>) {
        synchronized(updateQueueLock) {
            books.forEach { book ->
                if (!waitUpTocBooks.contains(book.bookUrl) &&
                    !onUpTocBooks.contains(book.bookUrl)
                ) {
                    waitUpTocBooks.add(book.bookUrl)
                }
            }
            if (upTocJob == null && waitUpTocBooks.isNotEmpty()) {
                startUpTocJobLocked()
            }
        }
        postUpBooksCount()
    }

    private fun startUpTocJobLocked() {
        upTocJob = viewModelScope.launch(updateDispatcher) {
            var completedWithoutFlowError = true
            flow {
                while (true) {
                    emit(pollWaitUpBookUrl() ?: break)
                }
            }.onEachParallel(updateConcurrency) {
                markBookUpdateStarted(it)
                try {
                    postEvent(EventBus.UP_BOOKSHELF, it)
                    updateToc(it)
                } finally {
                    markBookUpdateFinished(it)
                }
            }.catch {
                completedWithoutFlowError = false
                AppLog.put("更新目录出错\n${it.localizedMessage}", it)
            }.collect()

            finishUpTocJob(completedWithoutFlowError)
        }
        postUpBooksCount()
    }

    private fun pollWaitUpBookUrl(): String? = synchronized(updateQueueLock) {
        waitUpTocBooks.poll()
    }

    private fun markBookUpdateStarted(bookUrl: String) {
        synchronized(updateQueueLock) {
            onUpTocBooks.add(bookUrl)
        }
        scheduleUpdatingBooksPublish()
    }

    private fun markBookUpdateFinished(bookUrl: String) {
        synchronized(updateQueueLock) {
            onUpTocBooks.remove(bookUrl)
        }
        scheduleUpdatingBooksPublish()
        postEvent(EventBus.UP_BOOKSHELF, bookUrl)
        postUpBooksCount()
    }

    /** Coalesce per-book updating set emissions so uiState is not rebuilt N times/sec. */
    private fun scheduleUpdatingBooksPublish() {
        if (updatingBooksPublishJob?.isActive == true) return
        updatingBooksPublishJob = viewModelScope.launch {
            delay(150)
            updatingBooksFlow.value = onUpTocBooksSnapshot()
        }
    }

    private fun onUpTocBooksSnapshot(): Set<String> = synchronized(updateQueueLock) {
        onUpTocBooks.toSet()
    }

    private fun finishUpTocJob(completedWithoutFlowError: Boolean) {
        val restarted = synchronized(updateQueueLock) {
            upTocJob = null
            if (waitUpTocBooks.isNotEmpty()) {
                startUpTocJobLocked()
                true
            } else {
                false
            }
        }

        if (!restarted) {
            completeRefreshIfIdle()
        }
        if (!restarted && completedWithoutFlowError && cacheBookJob == null && !CacheBookService.isRun) {
            cacheBook()
        }
    }

    private fun completeRefreshIfIdle() {
        val isIdle = synchronized(updateQueueLock) {
            upTocJob == null && waitUpTocBooks.isEmpty() && onUpTocBooks.isEmpty()
        }
        if (isIdle) {
            isRefreshingFlow.value = false
        }
    }

    private suspend fun updateToc(bookUrl: String) {
        refreshTocUseCase.execute(bookUrl) { book ->
            addDownload(book)
        }
    }

    private fun postUpBooksCount() {
        val count = if (BookshelfConfig.showWaitUpCount) {
            synchronized(updateQueueLock) {
                waitUpTocBooks.size + onUpTocBooks.size
            }
        } else {
            0
        }
        upBooksCountFlow.value = count
    }

    private fun addDownload(book: Book) {
        if (AppConfig.preDownloadNum == 0) return
        val endIndex =
            min(book.totalChapterNum - 1, book.durChapterIndex + AppConfig.preDownloadNum)
        val cacheBook = CacheBook.getOrCreate(book)
        cacheBook.addDownload(book.durChapterIndex, endIndex)
    }

    private fun cacheBook() {
        if (AppConfig.preDownloadNum == 0) return
        cacheBookJob?.cancel()
        cacheBookJob = viewModelScope.launch(updateDispatcher) {
            launch {
                while (isActive && CacheBook.isRun) {
                    CacheBook.setWorkingState(isUpdateQueueIdle())
                    delay(1000)
                }
            }
            CacheBook.startProcessJob(updateDispatcher)
        }
    }

    private fun isUpdateQueueIdle(): Boolean = synchronized(updateQueueLock) {
        waitUpTocBooks.isEmpty() && onUpTocBooks.isEmpty()
    }

    fun exportToUri(uri: Uri, items: List<BookUiItem>) {
        execute {
            exportBookshelfUseCase.exportToUri(uri, items).getOrThrow()
        }.onSuccess {
            _eventChannel.trySend(BaseRuleEvent.ShowSnackbar(context.getString(R.string.export_success)))
        }.onError {
            _eventChannel.trySend(
                BaseRuleEvent.ShowSnackbar(
                    context.getString(
                        R.string.ui_msg_export_failed_reason,
                        it.localizedMessage ?: context.getString(R.string.unknown_error),
                    )
                )
            )
        }
    }

    fun uploadBookshelf(items: List<BookUiItem>) {
        execute {
            val json = exportBookshelfUseCase.exportToJson(items).getOrThrow()
            uploadRepository.upload(
                fileName = "bookshelf.json",
                file = json,
                contentType = "application/json"
            )
        }.onSuccess { url ->
            _eventChannel.trySend(
                BaseRuleEvent.ShowSnackbar(
                    message = context.getString(R.string.upload_success_url, url),
                    actionLabel = context.getString(R.string.copy_link),
                    url = url
                )
            )
        }.onError {
            _eventChannel.trySend(
                BaseRuleEvent.ShowSnackbar(
                    message = context.getString(
                        R.string.upload_failed_reason,
                        it.localizedMessage,
                    )
                )
            )
        }
    }

    fun exportBookshelf(items: List<BookUiItem>?, success: (file: File) -> Unit) {
        execute {
            items ?: throw NoStackTraceException("书籍不能为空")
            exportBookshelfUseCase.exportToFile(items).getOrThrow()
        }.onSuccess {
            success(it)
        }.onError {
            context.toastOnUi(
                context.getString(
                    R.string.ui_msg_export_books_failed_reason,
                    it.localizedMessage ?: context.getString(R.string.unknown_error),
                )
            )
        }
    }

    private fun BookShelfItem.matchesSearchKey(searchKey: String): Boolean {
        return name.contains(searchKey, true) ||
                author.contains(searchKey, true) ||
                originName.contains(searchKey, true)
    }

    /** origin 列表 fan-out 到「全部」+ 各 folder tab */
    private fun fanOutCloudTabs(
        sorted: List<BookUiItem>,
        groups: List<BookGroup>,
        folderIds: Map<Long, String>,
    ): ImmutableMap<Long, ImmutableList<BookUiItem>> {
        // 预解析一次 url -> favoredId，避免每夹重复 GSON.fromJsonObject
        val favoredByBook = sorted.associate { it.book.bookUrl to NoveliaShelfTabs.favoredIdFromVariable(it.book.variable) }
        var map = persistentMapOf<Long, ImmutableList<BookUiItem>>()
        for (group in groups) {
            when {
                NoveliaShelfTabs.isAll(group.groupId) -> {
                    map = map.put(group.groupId, sorted.toImmutableList())
                }
                NoveliaShelfTabs.isFolder(group.groupId) -> {
                    val favoredId = folderIds[group.groupId] ?: continue
                    val filtered = sorted.filter {
                        favoredByBook[it.book.bookUrl] == favoredId
                    }.toImmutableList()
                    map = map.put(group.groupId, filtered)
                }
            }
        }
        return map
    }

    private fun ensureSelectedTabValid(groups: List<BookGroup>) {
        if (groups.isEmpty()) return
        val current = groupIdFlow.value
        if (groups.none { it.groupId == current }) {
            val fallback = NoveliaShelfTabs.ALL
            groupIdFlow.value = fallback
            persistCurrentTab(fallback)
            subscribedGroupIdsFlow.value = subscribedGroupIdsFlow.value + fallback
        }
    }

    private fun resolveInitialContentKind(): NoveliaContentKind {
        NoveliaShelfTabs.kindFromLegacyTab(BookshelfConfig.saveTabPosition)?.let { legacy ->
            BookshelfConfig.noveliaShelfKind = legacy.ordinal
            return legacy
        }
        return when (BookshelfConfig.noveliaShelfKind) {
            1 -> NoveliaContentKind.Wenku
            else -> NoveliaContentKind.Web
        }
    }

    private fun resolveInitialTab(kind: NoveliaContentKind): Long {
        val legacy = BookshelfConfig.saveTabPosition
        NoveliaShelfTabs.kindFromLegacyTab(legacy)?.let {
            // 旧 Web/文库 tab → 全部
            val tab = NoveliaShelfTabs.ALL
            persistLastTab(kind, tab)
            return tab
        }
        return loadLastTab(kind)
    }

    private fun loadLastTab(kind: NoveliaContentKind): Long {
        val raw = when (kind) {
            NoveliaContentKind.Web -> BookshelfConfig.noveliaWebTabId
            NoveliaContentKind.Wenku -> BookshelfConfig.noveliaWenkuTabId
        }
        return NoveliaShelfTabs.migrateSavedTab(raw)
    }

    private fun persistLastTab(kind: NoveliaContentKind, tabId: Long) {
        val migrated = NoveliaShelfTabs.migrateSavedTab(tabId)
        when (kind) {
            NoveliaContentKind.Web -> BookshelfConfig.noveliaWebTabId = migrated
            NoveliaContentKind.Wenku -> BookshelfConfig.noveliaWenkuTabId = migrated
        }
    }

    private fun persistCurrentTab(tabId: Long) {
        val migrated = NoveliaShelfTabs.migrateSavedTab(tabId)
        persistLastTab(contentKindFlow.value, migrated)
        BookshelfConfig.saveTabPosition = migrated
    }

}

