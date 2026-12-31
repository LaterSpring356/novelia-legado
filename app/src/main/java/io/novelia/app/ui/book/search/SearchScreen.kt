package io.novelia.app.ui.book.search

import android.content.res.Configuration
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.search.SearchCommittedQuery
import io.novelia.app.domain.search.SearchEditMode
import io.novelia.app.domain.search.SearchQueryCompiler
import io.novelia.app.ui.config.bookshelfConfig.BookshelfConfig
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.ui.main.bookshelf.BookShelfItem
import io.novelia.app.ui.main.bookshelf.FavoredFolderPickerSheet
import io.novelia.app.ui.main.novelia.bookcard.NoveliaBookCardContentType
import io.novelia.app.ui.main.novelia.bookcard.NoveliaBookCardMapper
import io.novelia.app.ui.main.novelia.bookcard.WebBookCard
import io.novelia.app.ui.main.novelia.bookcard.WenkuBookCard
import io.novelia.app.ui.main.novelia.discover.DiscoverSection
import io.novelia.app.ui.main.novelia.discover.NoveliaDiscoverFilterSheet
import io.novelia.app.ui.main.novelia.discover.toBookInfoNav
import io.novelia.app.ui.main.novelia.discover.toContentKind
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.adaptiveContentPaddingBookshelf
import io.novelia.app.ui.theme.adaptiveContentPaddingOnlyVertical
import io.novelia.app.ui.theme.adaptiveHorizontalPadding
import io.novelia.app.ui.widget.components.AppPullToRefresh
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.LoadMoreFooter
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.series.MediumPlainButton
import io.novelia.app.ui.widget.components.button.series.SmallPlainButton
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.widget.components.progressIndicator.AppCircularProgressIndicator
import io.novelia.app.ui.widget.components.tabRow.AppTabRow
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.app.utils.startActivityForBook
import io.novelia.app.utils.toastOnUi
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onOpenBookInfo: (
        name: String,
        author: String,
        bookUrl: String,
        origin: String?,
        coverPath: String?,
        sharedCoverKey: String?,
    ) -> Unit,
    onNavigateToTagDict: (initialTab: Int) -> Unit = {},
    onRequireLogin: (String) -> Unit = {},
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    /** 仅当该搜索页仍是当前顶层页面时才允许取焦，防止退出动画中重新弹出键盘。 */
    autoFocusEnabled: Boolean = true,
    /** 平板作为右栏展开时延迟取焦/弹键盘，避免与分栏动画抢帧。 */
    autoFocusDelayMillis: Long = 0L,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var allowAutoFocus by remember {
        mutableStateOf(autoFocusEnabled && autoFocusDelayMillis <= 0L)
    }
    LaunchedEffect(autoFocusEnabled, autoFocusDelayMillis) {
        if (!autoFocusEnabled) {
            allowAutoFocus = false
            return@LaunchedEffect
        }
        if (autoFocusDelayMillis > 0L) {
            delay(autoFocusDelayMillis)
        }
        allowAutoFocus = true
    }
    val activeState = state.active
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    val searchLabel = stringResource(R.string.search_book_key)
    val advancedLabel = stringResource(R.string.search_advanced_placeholder)
    val context = LocalContext.current
    var pendingShelf by remember {
        mutableStateOf<Pair<NoveliaBookSummary, DiscoverSection>?>(null)
    }
    val isAdvanced = state.editMode == SearchEditMode.Advanced
    val canSaveCurrentPreset = remember(state.committed, state.draftKeyword) {
        when (state.committed.mode) {
            SearchEditMode.Advanced -> state.committed.advancedRaw.isNotBlank()
            SearchEditMode.Simple -> SearchQueryCompiler.simpleToAdvancedRaw(
                state.committed.copy(keyword = state.draftKeyword),
            ).isNotBlank()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is SearchEffect.OpenBook -> {
                    val nav = effect.item.toBookInfoNav(effect.section)
                    onOpenBookInfo(
                        nav.name,
                        nav.author,
                        nav.bookUrl,
                        nav.origin,
                        nav.coverPath,
                        nav.bookUrl,
                    )
                }
                is SearchEffect.OpenShelfBook -> context.startActivityForBook(effect.item)
                is SearchEffect.ShowMessage -> context.toastOnUi(effect.message)
                is SearchEffect.ShowMessageRes -> context.toastOnUi(
                    context.getString(effect.messageRes, *effect.args.toTypedArray())
                )
                is SearchEffect.NavigateToTagDict -> onNavigateToTagDict(effect.initialTab)
                is SearchEffect.RequireLogin -> onRequireLogin(effect.returnTarget)
            }
        }
    }

    // 预测性返回：进度驱动页面朝手势边缘缩放/位移/淡出，放弃返回自动弹回原位，
    // 提交才真正出栈。自绘而非依赖 NavDisplay 预览——OneUI 等系统对 app 内导航
    // 不走 nav3 预览所需的事件链路（与 ForumCommentComposer 同款 appcompat 管线）。
    var backProgress by remember { mutableFloatStateOf(0f) }
    var backFromRightEdge by remember { mutableStateOf(false) }
    PredictiveBackHandler { progress ->
        try {
            progress.collect { event ->
                backProgress = event.progress
                backFromRightEdge = event.swipeEdge == BackEventCompat.EDGE_RIGHT
            }
            onBack()
        } finally {
            backProgress = 0f
        }
    }

    AppScaffold(
        modifier = Modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .graphicsLayer {
                if (backProgress > 0f) {
                    val edgeSign = if (backFromRightEdge) 1f else -1f
                    transformOrigin = TransformOrigin(
                        if (backFromRightEdge) 1f else 0f,
                        0.5f,
                    )
                    translationX = edgeSign * backProgress * 32.dp.toPx()
                    val scale = 1f - backProgress * 0.1f
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - backProgress * 0.3f
                }
            },
        topBar = {
            GlassMediumFlexibleTopAppBar(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.search),
                navigationIcon = {
                    TopBarNavigationButton(onClick = onBack, imageVector = AppIcons.Back)
                },
                actions = {
                    TopBarActionButton(
                        onClick = { viewModel.onIntent(SearchIntent.SetPresetPickerVisible(true)) },
                        imageVector = Icons.Default.BookmarkBorder,
                        contentDescription = stringResource(R.string.search_query_preset),
                    )
                    MediumPlainButton(
                        onClick = {
                            viewModel.onIntent(
                                if (isAdvanced) SearchIntent.SetSimpleEnabled else SearchIntent.SetAdvancedEnabled
                            )
                        },
                        selected = isAdvanced,
                        icon = Icons.Default.Code,
                        contentDescription = stringResource(R.string.search_mode_advanced),
                    )
                    if (!state.fromBookshelf) {
                        TopBarActionButton(
                            onClick = { viewModel.onIntent(SearchIntent.SetFilterSheetVisible(true)) },
                            imageVector = Icons.Default.FilterList,
                            contentDescription = stringResource(R.string.screen),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                bottomContent = {
                    SearchTagField(
                        query = state.query,
                        selectedTags = if (isAdvanced) persistentEmptyTags() else state.selectedTags,
                        onQueryChange = { viewModel.onIntent(SearchIntent.UpdateQuery(it)) },
                        onSearch = { viewModel.onIntent(SearchIntent.SubmitSearch) },
                        onToggleChip = { viewModel.onIntent(SearchIntent.ToggleTagChip(it)) },
                        onRemoveChip = { viewModel.onIntent(SearchIntent.RemoveTagChip(it)) },
                        onClearAll = { viewModel.onIntent(SearchIntent.ClearSearchInput) },
                        placeholder = if (isAdvanced) advancedLabel else searchLabel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveHorizontalPadding()
                            .padding(bottom = 8.dp),
                        autoFocus = allowAutoFocus,
                    )
                    if (!state.isIdle && !state.fromBookshelf) {
                        AppTabRow(
                            tabTitles = listOf(
                                stringResource(R.string.search_tab_web),
                                stringResource(R.string.search_tab_wenku),
                            ),
                            selectedTabIndex = state.activeSection.ordinal,
                            onTabSelected = { index ->
                                viewModel.onIntent(
                                    SearchIntent.SelectSection(
                                        if (index == 0) DiscoverSection.Web else DiscoverSection.Wenku
                                    )
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveHorizontalPadding()
                                .padding(bottom = 4.dp),
                        )
                    }
                    if (
                        !isAdvanced &&
                        state.showSuggestions &&
                        (state.tagSuggestions.isNotEmpty() || state.tagDictCount == 0)
                    ) {
                        TagSuggestionDropdown(
                            suggestions = state.tagSuggestions,
                            dictCount = state.tagDictCount,
                            onSelect = { viewModel.onIntent(SearchIntent.SelectTagSuggestion(it)) },
                            onImportClick = { viewModel.onIntent(SearchIntent.OpenTagDictSettings) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveHorizontalPadding()
                                .padding(bottom = 4.dp),
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        if (state.isIdle) {
            SearchHistoryList(
                history = state.history,
                contentPadding = paddingValues,
                onRestore = { viewModel.onIntent(SearchIntent.RestoreHistory(it)) },
                onDelete = { viewModel.onIntent(SearchIntent.DeleteHistory(it)) },
                onClear = { viewModel.onIntent(SearchIntent.SetClearHistoryDialogVisible(true)) },
            )
        } else if (state.fromBookshelf) {
            BookshelfSearchResults(
                items = state.bookshelfItems,
                loading = state.bookshelfLoading,
                contentPadding = paddingValues,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                onOpenBook = { viewModel.onIntent(SearchIntent.OpenShelfBook(it)) },
            )
        } else {
            SearchResults(
                state = state,
                activeState = activeState,
                contentPadding = paddingValues,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                onOpenBook = { item, section ->
                    viewModel.onIntent(SearchIntent.OpenBook(item, section))
                },
                onAddToShelf = { item, section -> pendingShelf = item to section },
                onLoadMore = { viewModel.onIntent(SearchIntent.LoadMore) },
                onRefresh = { viewModel.onIntent(SearchIntent.Refresh) },
            )
        }
    }

    NoveliaDiscoverFilterSheet(
        show = state.showFilter && !state.fromBookshelf,
        section = state.activeSection,
        webFilter = state.effectiveWebFilter,
        wenkuFilter = state.effectiveWenkuFilter,
        canViewNsfw = state.canViewNsfw,
        onDismissRequest = { viewModel.onIntent(SearchIntent.SetFilterSheetVisible(false)) },
        onToggleProvider = { viewModel.onIntent(SearchIntent.ToggleWebProvider(it)) },
        onInvertProviders = { viewModel.onIntent(SearchIntent.InvertWebProviders) },
        onSetWebFilter = { type, level, translate, sort ->
            viewModel.onIntent(SearchIntent.SetWebFilter(type, level, translate, sort))
        },
        onSetWenkuLevel = { viewModel.onIntent(SearchIntent.SetWenkuFilter(it)) },
        onSetWordCount = { viewModel.onIntent(SearchIntent.SetWebFilter(wordCount = it)) },
        onReset = { viewModel.onIntent(SearchIntent.ResetFilters) },
    )

    AppAlertDialog(
        show = state.showClearHistoryDialog,
        onDismissRequest = { viewModel.onIntent(SearchIntent.SetClearHistoryDialogVisible(false)) },
        title = stringResource(R.string.search_history),
        text = stringResource(R.string.sure_clear_search_history),
        confirmText = stringResource(R.string.ok),
        onConfirm = { viewModel.onIntent(SearchIntent.ConfirmClearHistory) },
        dismissText = stringResource(R.string.cancel),
        onDismiss = { viewModel.onIntent(SearchIntent.SetClearHistoryDialogVisible(false)) },
    )

    SearchPresetPickerSheet(
        show = state.showPresetPicker,
        presets = state.presets,
        canSaveCurrent = canSaveCurrentPreset,
        onDismiss = { viewModel.onIntent(SearchIntent.SetPresetPickerVisible(false)) },
        onApply = { viewModel.onIntent(SearchIntent.ApplyPreset(it)) },
        onSaveCurrent = {
            viewModel.onIntent(SearchIntent.SetPresetPickerVisible(false))
            viewModel.onIntent(SearchIntent.SetSavePresetDialogVisible(true))
        },
        onManage = { viewModel.onIntent(SearchIntent.OpenSearchPresetSettings) },
    )

    SaveSearchPresetDialog(
        show = state.showSavePresetDialog,
        onDismiss = { viewModel.onIntent(SearchIntent.SetSavePresetDialogVisible(false)) },
        onConfirm = { name -> viewModel.onIntent(SearchIntent.SaveCurrentAsPreset(name)) },
    )

    pendingShelf?.let { (item, section) ->
        FavoredFolderPickerSheet(
            show = true,
            kind = section.toContentKind(),
            currentFavoredId = item.favoredId,
            title = stringResource(R.string.bookshelf_select_favored),
            onDismissRequest = { pendingShelf = null },
            onConfirm = { favoredId ->
                pendingShelf = null
                viewModel.onIntent(SearchIntent.AddToShelf(item, section, favoredId))
            },
            isLoggedIn = viewModel.isLoggedIn(),
            onCreate = { title, onCreated ->
                viewModel.createFavoredFolder(section.toContentKind(), title, onCreated)
            },
        )
    }
}

@Composable
private fun SearchHistoryList(
    history: List<SearchCommittedQuery>,
    contentPadding: PaddingValues,
    onRestore: (SearchCommittedQuery) -> Unit,
    onDelete: (SearchCommittedQuery) -> Unit,
    onClear: () -> Unit,
) {
    if (history.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            AppText(
                text = stringResource(R.string.search_history_empty),
                style = LegadoTheme.typography.bodyMedium,
                color = LegadoTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = adaptiveContentPaddingOnlyVertical(
            top = contentPadding.calculateTopPadding(),
            bottom = 8.dp,
        ),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .adaptiveHorizontalPadding()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = stringResource(R.string.search_history),
                    style = LegadoTheme.typography.labelMedium,
                )
                SmallPlainButton(
                    onClick = onClear,
                    text = stringResource(R.string.clear),
                )
            }
        }
        items(history, key = { it.historyFingerprint }) { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onRestore(item) }
                    .adaptiveHorizontalPadding()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = historyLabel(item),
                    style = LegadoTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                SmallPlainButton(
                    onClick = { onDelete(item) },
                    icon = AppIcons.Close,
                    contentDescription = stringResource(R.string.delete),
                )
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun BookshelfSearchResults(
    items: List<BookShelfItem>,
    loading: Boolean,
    contentPadding: PaddingValues,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    onOpenBook: (BookShelfItem) -> Unit,
) {
    if (loading && items.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AppCircularProgressIndicator()
        }
        return
    }
    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = stringResource(R.string.search_empty))
        }
        return
    }
    val titleMaxLines by BookshelfConfig.bookshelfTitleMaxLinesState
    val titleSmallFont by BookshelfConfig.bookshelfTitleSmallFontState
    val coverShadow by BookshelfConfig.bookshelfCoverShadowState
    val showDivider by BookshelfConfig.bookshelfShowDividerState
    val listCoverWidth by BookshelfConfig.bookshelfListCoverWidthState
    val gridCoverWidth by BookshelfConfig.bookshelfGridCoverWidthState
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = adaptiveContentPaddingBookshelf(
            top = contentPadding.calculateTopPadding(),
            bottom = 8.dp,
            horizontal = 8.dp,
        ),
    ) {
        items(items, key = { it.bookUrl }) { item ->
            if (item.origin == NoveliaBookMirror.ORIGIN_WENKU) {
                val card = remember(item) { NoveliaBookCardMapper.wenkuFromShelfItem(item) }
                WenkuBookCard(
                    item = card,
                    isGrid = false,
                    titleMaxLines = titleMaxLines,
                    titleSmallFont = titleSmallFont,
                    coverShadow = coverShadow,
                    showDivider = showDivider,
                    listCoverWidth = listCoverWidth,
                    gridCoverWidth = gridCoverWidth,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    sharedCoverKey = item.bookUrl,
                    onClick = { onOpenBook(item) },
                )
            } else {
                val card = remember(item) { NoveliaBookCardMapper.webFromShelfItem(item) }
                WebBookCard(
                    item = card,
                    titleMaxLines = titleMaxLines.coerceAtMost(2),
                    titleSmallFont = true,
                    showDivider = showDivider,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    sharedCardKey = item.bookUrl,
                    onClick = { onOpenBook(item) },
                )
            }
        }
    }
}

@Composable
private fun SaveSearchPresetDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val nameState = rememberTextFieldState()
    LaunchedEffect(show) {
        if (show) {
            nameState.edit { replace(0, length, "") }
        }
    }
    AppAlertDialog(
        show = show,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.search_query_preset_save_current),
        content = {
            AppTextField(
                state = nameState,
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.search_query_preset_name),
            )
        },
        confirmText = stringResource(R.string.ok),
        onConfirm = { onConfirm(nameState.text.toString()) },
        dismissText = stringResource(R.string.cancel),
        onDismiss = onDismiss,
    )
}

private fun historyLabel(query: SearchCommittedQuery): String {
    return if (query.mode == SearchEditMode.Advanced) {
        query.advancedRaw.ifBlank { query.keyword }
    } else {
        SearchQueryCompiler.toApiQuery(query).ifBlank { query.keyword }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SearchResults(
    state: SearchUiState,
    activeState: SearchSectionState,
    contentPadding: PaddingValues,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    onOpenBook: (NoveliaBookSummary, DiscoverSection) -> Unit,
    onAddToShelf: (NoveliaBookSummary, DiscoverSection) -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
) {
    AppPullToRefresh(
        isRefreshing = activeState.refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        // 刷新中以下拉刷新圆圈为唯一反馈：内容区占位让位，避免两个圆圈同时出现
        if (activeState.loading && !activeState.refreshing && activeState.items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AppCircularProgressIndicator()
            }
            return@AppPullToRefresh
        }
        if (activeState.error != null && !activeState.refreshing && activeState.items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyMessage(
                    message = activeState.error,
                    buttonText = stringResource(R.string.reload),
                    buttonImageVector = Icons.Default.Refresh,
                    onButtonClick = if (activeState.page >= 0 && activeState.hasMore) onLoadMore else onRefresh,
                )
            }
            return@AppPullToRefresh
        }
        if (activeState.items.isEmpty()) {
            if (!activeState.refreshing) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val canContinue = activeState.hasMore && activeState.page >= 0
                    EmptyMessage(
                        message = if (canContinue) stringResource(R.string.novelia_filtered_page_empty)
                            else stringResource(R.string.search_empty),
                        buttonText = if (canContinue) stringResource(R.string.novelia_continue_search) else null,
                        onButtonClick = if (canContinue) onLoadMore else null,
                    )
                }
            }
            return@AppPullToRefresh
        }

        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val mode = if (isLandscape) {
            BookshelfConfig.bookshelfLayoutModeLandscapeState.value
        } else {
            BookshelfConfig.bookshelfLayoutModePortraitState.value
        }
        val gridColumns = if (isLandscape) {
            BookshelfConfig.bookshelfLayoutGridLandscapeState.value
        } else {
            BookshelfConfig.bookshelfLayoutGridPortraitState.value
        }
        val isGrid = state.activeSection == DiscoverSection.Wenku && mode != 0
        val titleMaxLines by BookshelfConfig.bookshelfTitleMaxLinesState
        val titleSmallFont by BookshelfConfig.bookshelfTitleSmallFontState
        val coverShadow by BookshelfConfig.bookshelfCoverShadowState
        val showDivider by BookshelfConfig.bookshelfShowDividerState
        val listCoverWidth by BookshelfConfig.bookshelfListCoverWidthState
        val gridCoverWidth by BookshelfConfig.bookshelfGridCoverWidthState
        val section = state.activeSection
        val listState = rememberLazyListState()
        val gridState = rememberLazyGridState()
        val shouldLoadMore by remember(isGrid, activeState.hasMore, activeState.loading) {
            derivedStateOf {
                if (!activeState.hasMore || activeState.loading) return@derivedStateOf false
                if (isGrid) {
                    val info = gridState.layoutInfo
                    val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                    val total = info.totalItemsCount
                    total > 0 && last >= total - 3
                } else {
                    val info = listState.layoutInfo
                    val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                    val total = info.totalItemsCount
                    total > 0 && last >= total - 3
                }
            }
        }
        LaunchedEffect(shouldLoadMore) {
            if (shouldLoadMore) onLoadMore()
        }

        if (isGrid) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns.coerceAtLeast(1)),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = adaptiveContentPaddingBookshelf(
                    top = contentPadding.calculateTopPadding(),
                    bottom = 8.dp,
                    horizontal = 8.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(activeState.items, key = { it.stableId }, contentType = { NoveliaBookCardContentType.WenkuGrid }) { item ->
                    val card = remember(item) { NoveliaBookCardMapper.wenkuFromSummary(item) }
                    val nav = remember(item) { item.toBookInfoNav(section) }
                    WenkuBookCard(
                        item = card,
                        isGrid = true,
                        titleMaxLines = titleMaxLines,
                        titleSmallFont = titleSmallFont,
                        coverShadow = coverShadow,
                        showDivider = showDivider,
                        listCoverWidth = listCoverWidth,
                        gridCoverWidth = gridCoverWidth,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        sharedCoverKey = nav.bookUrl,
                        onClick = { onOpenBook(item, section) },
                        onLongClick = { onAddToShelf(item, section) },
                    )
                }
                if ((activeState.loading && activeState.items.isNotEmpty()) || !activeState.hasMore) {
                    item(
                        key = "load-more-footer",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        LoadMoreFooter(
                            isLoading = activeState.loading && activeState.items.isNotEmpty(),
                            errorMsg = null,
                            isEnd = !activeState.hasMore,
                            onRetry = onLoadMore,
                            autoLoad = false,
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = adaptiveContentPaddingBookshelf(
                    top = contentPadding.calculateTopPadding(),
                    bottom = 8.dp,
                    horizontal = 8.dp,
                ),
            ) {
                items(activeState.items, key = { it.stableId }, contentType = { section.name }) { item ->
                    val card = remember(item, section) {
                        if (section == DiscoverSection.Web) NoveliaBookCardMapper.webFromSummary(item)
                        else NoveliaBookCardMapper.wenkuFromSummary(item)
                    }
                    val nav = remember(item, section) { item.toBookInfoNav(section) }
                    if (section == DiscoverSection.Web) {
                        WebBookCard(
                            item = card as io.novelia.app.ui.main.novelia.bookcard.WebBookCardUi,
                            titleMaxLines = titleMaxLines.coerceAtMost(2),
                            titleSmallFont = true,
                            showDivider = showDivider,
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            sharedCardKey = nav.bookUrl,
                            onClick = { onOpenBook(item, section) },
                            onLongClick = { onAddToShelf(item, section) },
                        )
                    } else {
                        WenkuBookCard(
                            item = card as io.novelia.app.ui.main.novelia.bookcard.WenkuBookCardUi,
                            isGrid = false,
                            titleMaxLines = titleMaxLines,
                            titleSmallFont = titleSmallFont,
                            coverShadow = coverShadow,
                            showDivider = showDivider,
                            listCoverWidth = listCoverWidth,
                            gridCoverWidth = gridCoverWidth,
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            sharedCoverKey = nav.bookUrl,
                            onClick = { onOpenBook(item, section) },
                            onLongClick = { onAddToShelf(item, section) },
                        )
                    }
                }
                if ((activeState.loading && activeState.items.isNotEmpty()) || !activeState.hasMore) {
                    item(key = "load-more-footer") {
                        LoadMoreFooter(
                            isLoading = activeState.loading && activeState.items.isNotEmpty(),
                            errorMsg = null,
                            isEnd = !activeState.hasMore,
                            onRetry = onLoadMore,
                            autoLoad = false,
                        )
                    }
                }
            }
        }
    }
}

private fun persistentEmptyTags() = emptyList<io.novelia.app.domain.search.SearchTag>().toImmutableList()
