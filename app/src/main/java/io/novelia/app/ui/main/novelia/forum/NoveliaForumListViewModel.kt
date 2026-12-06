package io.novelia.app.ui.main.novelia.forum

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.data.novelia.api.toUserMessage
import io.novelia.app.data.novelia.forum.ForumBlacklistGateway
import io.novelia.app.domain.novelia.ForumSort
import io.novelia.app.domain.novelia.NoveliaForumRepository
import io.novelia.app.domain.novelia.NoveliaCapabilities
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import splitties.init.appCtx

class NoveliaForumListViewModel(
    private val repository: NoveliaForumRepository,
    private val sessionGateway: NoveliaSessionGateway,
    private val blacklistStore: ForumBlacklistGateway,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoveliaForumListUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<NoveliaForumListEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    private val categoryJobs = mutableMapOf<ForumCategory, Job>()
    private val requestIds = mutableMapOf<ForumCategory, Int>()

    /** 输入防抖：只有停止输入后才真正打 `q`。 */
    private val keywordJobs = mutableMapOf<ForumCategory, Job>()

    init {
        // 黑名单变更时清空所有分类并重拉（覆盖"返回后陈旧快照"）
        viewModelScope.launch {
            blacklistStore.observe().collect {
                ForumCategory.entries.forEach { category ->
                    updateCategory(category.ordinal) { state -> state.copy(items = kotlinx.collections.immutable.persistentListOf()) }
                    loadCategory(category, refresh = false)
                }
            }
        }
    }

    fun onIntent(intent: NoveliaForumListIntent) {
        when (intent) {
            is NoveliaForumListIntent.LoadInitial -> {
                val category = _uiState.value.activeCategory
                ensureTagsLoaded(category)
                val state = getCategoryState(category)
                if (state.items.isEmpty() && !state.loading && !state.refreshing) {
                    loadCategory(category, refresh = false)
                }
            }
            is NoveliaForumListIntent.SelectCategory -> {
                _uiState.update { it.copy(activeCategory = intent.category) }
                ensureTagsLoaded(intent.category)
                val state = getCategoryState(intent.category)
                if (state.items.isEmpty() && !state.loading && !state.refreshing) {
                    loadCategory(intent.category, refresh = false)
                }
            }
            is NoveliaForumListIntent.LoadNextPage -> loadNextPage(intent.category)
            is NoveliaForumListIntent.Refresh -> loadCategory(intent.category, refresh = true)
            is NoveliaForumListIntent.SetKeyword -> setKeyword(intent.category, intent.keyword)
            is NoveliaForumListIntent.SetSort -> setSort(intent.category, intent.sort)
            is NoveliaForumListIntent.SetTag -> setTag(intent.category, intent.tagId)
            is NoveliaForumListIntent.Publish -> handlePublish()
            is NoveliaForumListIntent.OpenArticle -> {
                _effects.tryEmit(NoveliaForumListEffect.NavigateToArticle(intent.articleId))
            }
        }
    }

    /**
     * 分类标签只在首次进入时取（repo 内 `GET category` 已缓存，重复调用不打网）。
     * 空结果不写状态，避免把「确实没有标签」当成「还没取过」反复请求。
     */
    private fun ensureTagsLoaded(category: ForumCategory) {
        if (getCategoryState(category).tags.isNotEmpty()) return
        viewModelScope.launch {
            val tags = runCatching { repository.categoryTags(category.apiValue) }.getOrDefault(emptyList())
            if (tags.isNotEmpty()) {
                updateCategory(category.ordinal) { it.copy(tags = tags.toImmutableList()) }
            }
        }
    }

    private fun setKeyword(category: ForumCategory, keyword: String) {
        if (getCategoryState(category).keyword == keyword) return
        keywordJobs[category]?.cancel()
        categoryJobs[category]?.cancel()
        requestIds[category] = (requestIds[category] ?: 0) + 1
        updateCategory(category.ordinal) {
            it.copy(keyword = keyword, items = kotlinx.collections.immutable.persistentListOf(), page = -1,
                hasMore = true, loading = true, refreshing = false, error = null, appendError = null)
        }
        keywordJobs[category] = viewModelScope.launch {
            delay(KEYWORD_DEBOUNCE_MS)
            loadCategory(category, refresh = false)
        }
    }

    private fun setSort(category: ForumCategory, sort: ForumSort) {
        if (getCategoryState(category).sort == sort) return
        updateCategory(category.ordinal) { it.copy(sort = sort) }
        loadCategory(category, refresh = false)
    }

    private fun setTag(category: ForumCategory, tagId: Int?) {
        if (getCategoryState(category).selectedTagId == tagId) return
        updateCategory(category.ordinal) { it.copy(selectedTagId = tagId) }
        loadCategory(category, refresh = false)
    }

    private fun handlePublish() {
        viewModelScope.launch {
            val token = sessionGateway.getSession()?.accessToken
            val session = sessionGateway.getSession()
            if (token.isNullOrBlank()) {
                _effects.tryEmit(NoveliaForumListEffect.RequireLogin("forum/publish"))
            } else if (!NoveliaCapabilities.mayAttemptWrite(
                    session?.user,
                    session?.expiresAtMillis,
                    System.currentTimeMillis(),
                )
            ) {
                _effects.tryEmit(
                    NoveliaForumListEffect.ShowToast(appCtx.getString(R.string.novelia_write_permission_required))
                )
            } else {
                _effects.tryEmit(NoveliaForumListEffect.NavigateToEditor)
            }
        }
    }

    private fun loadCategory(category: ForumCategory, refresh: Boolean) {
        categoryJobs[category]?.cancel()
        val requestId = (requestIds[category] ?: 0) + 1
        requestIds[category] = requestId

        val softRefresh = refresh && getCategoryState(category).items.isNotEmpty()
        updateCategory(category.ordinal) {
            if (softRefresh) {
                it.copy(refreshing = true, error = null, appendError = null)
            } else {
                it.copy(
                    loading = true,
                    refreshing = refresh,
                    error = null,
                    appendError = null,
                )
            }
        }

        categoryJobs[category] = viewModelScope.launch {
            try {
                val requestedPage = 0
                val result = repository.listArticles(
                    page = requestedPage,
                    category = category.apiValue,
                    filter = getCategoryState(category).filter,
                    force = refresh,
                )
                if (requestIds[category] != requestId) return@launch
                updateCategory(category.ordinal) { state ->
                    // soft-refresh 改整体替换（服务端剔除被拉黑作者可进列表）
                    state.copy(
                        items = result.items.distinctBy { it.id }.toImmutableList(),
                        page = requestedPage,
                        hasMore = result.hasMore(PAGE_SIZE),
                        loading = false,
                        refreshing = false,
                        error = null,
                    )
                }
            } catch (e: Exception) {
                if (requestIds[category] != requestId) return@launch
                updateCategory(category.ordinal) {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = e.toUserMessage(R.string.forum_load_failed),
                    )
                }
            }
        }
    }

    private fun loadNextPage(category: ForumCategory) {
        val categoryIndex = category.ordinal
        val state = getCategoryState(category)
        if (state.loading || state.refreshing || !state.hasMore) return
        val nextPage = state.page + 1
        val requestId = (requestIds[category] ?: 0) + 1
        requestIds[category] = requestId
        updateCategory(categoryIndex) { it.copy(loading = true, appendError = null) }
        categoryJobs[category] = viewModelScope.launch {
            try {
                val result = repository.listArticles(
                    page = nextPage,
                    category = category.apiValue,
                    filter = getCategoryState(category).filter,
                    force = false,
                )
                if (requestIds[category] != requestId) return@launch
                updateCategory(categoryIndex) { s ->
                    val merged = (s.items + result.items).distinctBy { it.id }
                    s.copy(
                        items = merged.toImmutableList(),
                        page = nextPage,
                        hasMore = result.hasMore(PAGE_SIZE),
                        loading = false,
                        appendError = null,
                    )
                }
            } catch (e: Exception) {
                if (requestIds[category] != requestId) return@launch
                updateCategory(categoryIndex) {
                    it.copy(
                        loading = false,
                        appendError = e.toUserMessage(R.string.forum_load_more_failed),
                    )
                }
            }
        }
    }

    private fun getCategoryState(category: ForumCategory): ForumCategoryState {
        return _uiState.value.categories[category.ordinal]
    }

    private fun updateCategory(index: Int, update: (ForumCategoryState) -> ForumCategoryState) {
        _uiState.update { state ->
            state.copy(
                categories = state.categories.toMutableList().apply {
                    this[index] = update(this[index])
                }.toImmutableList()
            )
        }
    }

    private companion object {
        const val PAGE_SIZE = 20

        /** 输入停止多久后才打 `q`（网页版是回车提交，移动端补一层防抖避免逐字请求）。 */
        const val KEYWORD_DEBOUNCE_MS = 350L
    }
}

