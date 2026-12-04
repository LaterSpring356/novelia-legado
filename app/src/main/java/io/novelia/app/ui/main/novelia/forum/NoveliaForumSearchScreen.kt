package io.novelia.app.ui.main.novelia.forum

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.domain.novelia.ForumArticle
import io.novelia.app.ui.book.search.SearchTagField
import io.novelia.app.ui.theme.adaptiveHorizontalPaddingTab
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.LoadMoreFooter
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.distinctUntilChanged
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoveliaForumSearchScreen(
    category: ForumCategory,
    initialKeyword: String,
    onBack: () -> Unit,
    onOpenArticle: (String) -> Unit,
    viewModel: NoveliaForumSearchViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    val listState = rememberLazyListState()

    // 只播种一次：分类交给 VM（构造器收不到），初始关键词按列表页同款防抖起步。
    LaunchedEffect(Unit) {
        viewModel.onIntent(ForumSearchIntent.SetCategory(category))
        if (initialKeyword.isNotBlank()) {
            viewModel.onIntent(ForumSearchIntent.KeywordChanged(initialKeyword))
        }
    }

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.search),
                scrollBehavior = scrollBehavior,
                navigationIcon = { TopBarNavigationButton(onClick = onBack) },
                bottomContent = {
                    // 复用书架/发现搜索页的胶囊搜索框（圆角 Surface + 搜索图标 + 清除按钮 + IME 提交）。
                    SearchTagField(
                        query = state.keyword,
                        selectedTags = persistentListOf(),
                        onQueryChange = {
                            viewModel.onIntent(ForumSearchIntent.KeywordChanged(it))
                        },
                        onSearch = { viewModel.onIntent(ForumSearchIntent.Submit) },
                        onToggleChip = {},
                        onRemoveChip = {},
                        onClearAll = {
                            viewModel.onIntent(ForumSearchIntent.KeywordChanged(""))
                        },
                        placeholder = stringResource(R.string.forum_search_hint),
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveHorizontalPaddingTab()
                            .padding(bottom = 8.dp),
                    )
                },
            )
        },
    ) { contentPadding ->
        when {
            state.loading && state.items.isEmpty() -> {
                SearchPlaceholder(contentPadding) {
                    EmptyMessage(messageResId = R.string.forum_loading, isLoading = true)
                }
            }
            !state.error.isNullOrBlank() && state.items.isEmpty() -> {
                SearchPlaceholder(contentPadding) {
                    EmptyMessage(
                        message = state.error.orEmpty(),
                        buttonText = stringResource(R.string.reload),
                        buttonImageVector = Icons.Default.Refresh,
                        onButtonClick = { viewModel.onIntent(ForumSearchIntent.Submit) },
                    )
                }
            }
            state.items.isEmpty() -> {
                SearchPlaceholder(contentPadding) {
                    EmptyMessage(messageResId = R.string.forum_no_posts)
                }
            }
            else -> {
                ForumSearchResultList(
                    items = state.items,
                    loading = state.loading,
                    appendError = state.appendError,
                    hasMore = state.hasMore,
                    listState = listState,
                    contentPadding = contentPadding,
                    onOpenArticle = onOpenArticle,
                    onLoadMore = { viewModel.onIntent(ForumSearchIntent.LoadMore) },
                )
            }
        }
    }
}

/**
 * 空态 / 错误态占位：`EmptyMessage` 自身只 `wrapContentSize()`，
 * 必须由外层 `fillMaxSize` + `contentAlignment` 才居中（双轴），并让开顶栏。
 */
@Composable
private fun SearchPlaceholder(
    contentPadding: PaddingValues,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun ForumSearchResultList(
    items: List<ForumArticle>,
    loading: Boolean,
    appendError: String?,
    hasMore: Boolean,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onOpenArticle: (String) -> Unit,
    onLoadMore: () -> Unit,
) {
    val loadingMore = loading && items.isNotEmpty()

    LaunchedEffect(listState, items.size, loading, appendError) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = info.totalItemsCount
            total > 0 && last >= total - 3
        }
            .distinctUntilChanged()
            .collect { nearEnd ->
                if (nearEnd && !loading && appendError == null) {
                    onLoadMore()
                }
            }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items, key = { it.id }) { article ->
            ForumArticleCard(
                article = article,
                onClick = { onOpenArticle(article.id) },
            )
        }
        if (loadingMore || appendError != null || !hasMore) {
            item(key = "load-more-footer") {
                LoadMoreFooter(
                    isLoading = loadingMore,
                    errorMsg = appendError,
                    isEnd = !hasMore,
                    onRetry = onLoadMore,
                    autoLoad = false,
                )
            }
        }
    }
}
