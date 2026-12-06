package io.novelia.app.ui.main.novelia.forum

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.domain.novelia.ForumArticle
import io.novelia.app.domain.novelia.NoveliaAuthRepository
import io.novelia.app.domain.novelia.NoveliaForumRepository
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaStrike
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.LoadMoreFooter
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.tabRow.AppTabRow
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.koin.androidx.compose.koinViewModel
import splitties.init.appCtx

@androidx.compose.runtime.Stable
data class ForumProfileUiState(
    val loading: Boolean = true,
    val selected: Int = 0,
    val posts: ImmutableList<ForumArticle> = persistentListOf(),
    val favorites: ImmutableList<ForumArticle> = persistentListOf(),
    val page: Int = -1,
    val hasMore: Boolean = true,
    val error: String? = null,
    val strikes: List<NoveliaStrike> = emptyList(),
    val latestStrikeId: Long = 0,
) {
    val items: ImmutableList<ForumArticle> get() = if (selected == 0) posts else favorites
}

sealed interface ForumProfileIntent {
    data object Load : ForumProfileIntent
    data class SelectTab(val index: Int) : ForumProfileIntent
    data object LoadMore : ForumProfileIntent
    data object Refresh : ForumProfileIntent
}

sealed interface ForumProfileEffect {
    data class RequireLogin(val target: String) : ForumProfileEffect
    data class ShowToast(val message: String) : ForumProfileEffect
}

class NoveliaForumProfileViewModel(
    private val repository: NoveliaForumRepository,
    private val sessionGateway: NoveliaSessionGateway,
    private val authRepository: NoveliaAuthRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(ForumProfileUiState())
    val uiState = _state.asStateFlow()
    private val _effects = MutableSharedFlow<ForumProfileEffect>(extraBufferCapacity = 8)
    val effects = _effects.asSharedFlow()
    private var loadingJob: kotlinx.coroutines.Job? = null

    fun onIntent(intent: ForumProfileIntent) {
        when (intent) {
            ForumProfileIntent.Load -> load(false)
            ForumProfileIntent.Refresh -> load(true)
            is ForumProfileIntent.SelectTab -> {
                _state.update { it.copy(selected = intent.index, page = -1, hasMore = true) }
                load(false)
            }
            ForumProfileIntent.LoadMore -> loadMore()
        }
    }

    private fun load(refresh: Boolean) {
        if (loadingJob?.isActive == true) return
        loadingJob = viewModelScope.launch {
            if (sessionGateway.getSession()?.accessToken.isNullOrBlank()) {
                _effects.tryEmit(ForumProfileEffect.RequireLogin("forum/profile"))
                return@launch
            }
            _state.update { it.copy(loading = true, error = null, page = if (refresh) -1 else it.page) }
            launch {
                runCatching { authRepository.listStrikes(0) }.onSuccess { strikePage ->
                    _state.update { it.copy(strikes = strikePage.items, latestStrikeId = strikePage.latestStrikeId) }
                    if (strikePage.latestStrikeId > 0) {
                        runCatching { authRepository.markStrikesRead(strikePage.latestStrikeId) }
                    }
                }
            }
            runCatching {
                if (_state.value.selected == 0) repository.listMyArticles(0)
                else repository.listFavoriteArticles(0)
            }.onSuccess { result ->
                _state.update { state ->
                    if (state.selected == 0) state.copy(posts = result.items.toImmutableList(), page = 0, hasMore = result.hasMore(20), loading = false)
                    else state.copy(favorites = result.items.toImmutableList(), page = 0, hasMore = result.hasMore(20), loading = false)
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        loading = false,
                        error = error.message ?: appCtx.getString(R.string.forum_load_failed),
                    )
                }
            }
        }
    }

    private fun loadMore() {
        if (_state.value.loading || !_state.value.hasMore) return
        loadingJob = viewModelScope.launch {
            val next = _state.value.page + 1
            _state.update { it.copy(loading = true) }
            runCatching {
                if (_state.value.selected == 0) repository.listMyArticles(next)
                else repository.listFavoriteArticles(next)
            }.onSuccess { result ->
                _state.update { state ->
                    val merged = (state.items + result.items).distinctBy { it.id }.toImmutableList()
                    if (state.selected == 0) state.copy(posts = merged, page = next, hasMore = result.hasMore(20), loading = false)
                    else state.copy(favorites = merged, page = next, hasMore = result.hasMore(20), loading = false)
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        loading = false,
                        error = error.message ?: appCtx.getString(R.string.forum_load_failed),
                    )
                }
            }
        }
    }
}

@Composable
fun NoveliaForumProfileScreen(
    onBack: () -> Unit,
    onOpenArticle: (String) -> Unit,
    onRequireLogin: (String) -> Unit,
    viewModel: NoveliaForumProfileViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ForumProfileEffect.RequireLogin -> onRequireLogin(effect.target)
                is ForumProfileEffect.ShowToast -> Unit
            }
        }
    }
    LaunchedEffect(Unit) { viewModel.onIntent(ForumProfileIntent.Load) }
    AppScaffold(
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.forum_my_profile),
                navigationIcon = { TopBarNavigationButton(onClick = onBack) },
                bottomContent = {
                    AppTabRow(
                        tabTitles = listOf(
                            stringResource(R.string.forum_my_posts),
                            stringResource(R.string.forum_my_favorites),
                        ),
                        selectedTabIndex = state.selected,
                        onTabSelected = { viewModel.onIntent(ForumProfileIntent.SelectTab(it)) },
                    )
                },
            )
        },
    ) { padding ->
        // EmptyMessage 自身只有 wrapContentSize，必须由外层 Box 撑满并居中，否则图标贴顶。
        when {
            state.error != null && state.items.isEmpty() -> ProfilePlaceholder(padding) {
                EmptyMessage(state.error!!)
            }
            state.items.isEmpty() && state.loading -> ProfilePlaceholder(padding) {
                EmptyMessage(stringResource(R.string.forum_loading))
            }
            state.items.isEmpty() -> ProfilePlaceholder(padding) {
                EmptyMessage(
                    stringResource(
                        if (state.selected == 1) R.string.forum_no_favorites else R.string.forum_no_posts,
                    ),
                )
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.strikes.isNotEmpty()) {
                    item {
                        val colors = LegadoTheme.colorScheme
                        NormalCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = colors.surfaceContainer,
                            contentColor = colors.onSurface,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AppText(
                                    text = stringResource(R.string.forum_strikes_title),
                                    style = LegadoTheme.typography.titleSmallEmphasized,
                                )
                                state.strikes.forEach { strike ->
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            AppText(
                                                text = strike.reason,
                                                style = LegadoTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            AppText(
                                                text = stringResource(R.string.forum_strikes_points, strike.point),
                                                style = LegadoTheme.typography.labelMedium,
                                                color = colors.primary,
                                            )
                                        }
                                        if (strike.revokedAt != null) {
                                            AppText(
                                                text = stringResource(R.string.forum_strikes_revoked),
                                                style = LegadoTheme.typography.labelSmall,
                                                color = colors.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                items(state.items, key = { it.id }) { article -> ForumArticleCard(article, { onOpenArticle(article.id) }) }
                item {
                    LoadMoreFooter(isLoading = state.loading, errorMsg = state.error, isEnd = !state.hasMore, onRetry = { viewModel.onIntent(ForumProfileIntent.LoadMore) }, autoLoad = true)
                }
            }
        }
    }
}

/** 撑满内容区并把空态/加载态居中（EmptyMessage 自身只有 wrapContentSize）。 */
@Composable
private fun ProfilePlaceholder(
    contentPadding: PaddingValues,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding(),
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
