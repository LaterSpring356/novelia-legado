// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main.novelia.rank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.core.performance.PreloadRuntimeProvider
import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.ui.main.novelia.bookcard.NoveliaBookCardMapper
import io.novelia.app.ui.main.novelia.bookcard.WebBookCard
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.adaptiveContentPaddingOnlyVertical
import io.novelia.app.ui.theme.adaptiveHorizontalPadding
import io.novelia.app.ui.widget.components.AppPullToRefresh
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.button.ToggleChip
import io.novelia.app.ui.main.pager.LocalMainPageIndex
import io.novelia.app.ui.main.pager.LocalMainPagerTopBarHost
import io.novelia.app.ui.main.pager.MainPagerPageChromeEffect
import io.novelia.app.ui.widget.components.button.series.MediumPlainButton
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetActionStyle
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import kotlinx.coroutines.flow.distinctUntilChanged
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun NoveliaRankScreen(
    viewModel: NoveliaRankViewModel = koinViewModel(),
    onBack: () -> Unit,
    onOpenBookInfo: (NoveliaBookSummary) -> Unit,
    showBackButton: Boolean = true,
    onSelectRank: ((NoveliaRankDescriptor) -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val preloadPolicy by koinInject<PreloadRuntimeProvider>()
        .coordinator.policy.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    var rankMenuExpanded by remember { mutableStateOf(false) }
    val pageTitle = stringResource(
        if (onSelectRank == null) viewModel.descriptor.titleRes else R.string.rank
    )
    val pageSubtitle = if (onSelectRank == null) {
        null
    } else {
        stringResource(viewModel.descriptor.titleRes)
    }
    val pagerTopBarHost = LocalMainPagerTopBarHost.current
    val mainPageIndex = LocalMainPageIndex.current
    val rankTopBarActions: @Composable RowScope.() -> Unit = {
        if (onSelectRank != null) {
            Box {
                TopBarActionButton(
                    onClick = { rankMenuExpanded = true },
                    imageVector = Icons.Default.Leaderboard,
                    contentDescription = stringResource(R.string.novelia_rank_switch),
                )
                RoundDropdownMenu(
                    expanded = rankMenuExpanded,
                    onDismissRequest = { rankMenuExpanded = false },
                ) { dismiss ->
                    NOVELIA_RANK_DESCRIPTORS.forEach { descriptor ->
                        RoundDropdownMenuItem(
                            text = stringResource(descriptor.titleRes),
                            isSelected = descriptor == viewModel.descriptor,
                            onClick = {
                                onSelectRank(descriptor)
                                dismiss()
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                )
                            },
                        )
                    }
                }
            }
        }
        TopBarActionButton(
            onClick = { viewModel.onIntent(NoveliaRankIntent.ShowFilters) },
            imageVector = AppIcons.Filter,
            contentDescription = stringResource(R.string.novelia_rank_filters),
        )
    }
    if (pagerTopBarHost != null) {
        MainPagerPageChromeEffect(
            host = pagerTopBarHost,
            pageIndex = mainPageIndex,
            subtitle = pageSubtitle,
            actions = rankTopBarActions,
        )
    }

    LaunchedEffect(listState, state.items.size, state.hasMore, state.loadingMore) {
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index to listState.isScrollInProgress
        }
            .distinctUntilChanged()
            .collect { (lastIndex, isScrolling) ->
                val lookaheadItems = preloadPolicy.networkPagePrefetch.coerceIn(0, 1)
                if (lastIndex != null &&
                    !isScrolling &&
                    state.hasMore &&
                    !state.loading &&
                    !state.refreshing &&
                    !state.loadingMore &&
                    lastIndex >= state.items.size - 1 - lookaheadItems
                ) {
                    viewModel.onIntent(NoveliaRankIntent.LoadNextPage)
                }
            }
    }

    AppScaffold(
        modifier = if (pagerTopBarHost != null) {
            Modifier
        } else {
            Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
        },
        contentWindowInsets = if (pagerTopBarHost != null) {
            WindowInsets(0)
        } else {
            ScaffoldDefaults.contentWindowInsets
        },
        topBar = {
            if (pagerTopBarHost == null) {
                GlassMediumFlexibleTopAppBar(
                    title = pageTitle,
                    subtitle = pageSubtitle,
                    navigationIcon = {
                        if (showBackButton) TopBarNavigationButton(onClick = onBack)
                    },
                    actions = rankTopBarActions,
                    scrollBehavior = scrollBehavior,
                )
            }
        },
    ) { padding ->
        AppPullToRefresh(
            isRefreshing = state.refreshing,
            onRefresh = { viewModel.onIntent(NoveliaRankIntent.Refresh) },
            modifier = Modifier.fillMaxSize(),
            topPadding = padding.calculateTopPadding(),
        ) {
            when {
                state.loading && state.items.isEmpty() -> EmptyMessage(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    message = stringResource(R.string.loading),
                    isLoading = true,
                )

                state.error != null && state.items.isEmpty() -> EmptyMessage(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    message = state.error.orEmpty(),
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = adaptiveContentPaddingOnlyVertical(
                        top = padding.calculateTopPadding(),
                        bottom = padding.calculateBottomPadding() + 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(state.items, key = { it.stableId }) { summary ->
                        val card = remember(summary) {
                            NoveliaBookCardMapper.webFromSummary(summary)
                        }
                        WebBookCard(
                            item = card,
                            showDivider = true,
                            modifier = Modifier.adaptiveHorizontalPadding(),
                            onClick = { onOpenBookInfo(summary) },
                        )
                    }
                    if (state.loadingMore) {
                        item(key = "rank-loading-more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    } else if (state.error != null) {
                        item(key = "rank-append-error") {
                            AppText(
                                text = state.error.orEmpty(),
                                style = LegadoTheme.typography.bodySmall,
                                color = LegadoTheme.colorScheme.error,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    RankFilterSheet(
        show = state.filterOpen,
        descriptor = viewModel.descriptor,
        state = state,
        onDismiss = { viewModel.onIntent(NoveliaRankIntent.DismissFilters) },
        onReset = { viewModel.onIntent(NoveliaRankIntent.ResetFilters) },
        onGenre = { viewModel.onIntent(NoveliaRankIntent.SetGenre(it)) },
        onRange = { viewModel.onIntent(NoveliaRankIntent.SetRange(it)) },
        onStatus = { viewModel.onIntent(NoveliaRankIntent.SetStatus(it)) },
    )
}

@Composable
private fun RankFilterSheet(
    show: Boolean,
    descriptor: NoveliaRankDescriptor,
    state: NoveliaRankUiState,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onGenre: (String) -> Unit,
    onRange: (String) -> Unit,
    onStatus: (String) -> Unit,
) {
    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismiss,
        title = stringResource(descriptor.titleRes),
        startSheetAction = SheetAction(
            onClick = onReset,
            text = stringResource(R.string.reset),
            style = SheetActionStyle.PLAIN,
        ),
        endSheetAction = SheetAction(
            onClick = onDismiss,
            icon = AppIcons.Check,
            contentDescription = stringResource(R.string.ok),
            style = SheetActionStyle.PLAIN,
        ),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
        ) {
            if (descriptor.genreOptions.isNotEmpty()) {
                RankFilterSection(
                    title = stringResource(R.string.novelia_rank_genre),
                    options = descriptor.genreOptions,
                    selected = state.selectedGenre,
                    onSelect = onGenre,
                )
                Spacer(Modifier.height(12.dp))
            }
            RankFilterSection(
                title = stringResource(R.string.novelia_rank_range),
                options = descriptor.rangeOptions,
                selected = state.selectedRange,
                onSelect = onRange,
            )
            Spacer(Modifier.height(12.dp))
            RankFilterSection(
                title = stringResource(R.string.novelia_rank_status),
                options = descriptor.statusOptions,
                selected = state.selectedStatus,
                onSelect = onStatus,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RankFilterSection(
    title: String,
    options: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AppText(text = title, style = LegadoTheme.typography.titleSmall)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            options.forEach { option ->
                ToggleChip(
                    label = option,
                    selected = option == selected,
                    onToggle = { onSelect(option) },
                )
            }
        }
    }
}
