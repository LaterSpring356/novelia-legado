package io.novelia.app.ui.main.novelia.forum

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.data.novelia.api.toUserMessage
import io.novelia.app.domain.novelia.ForumListFilter
import io.novelia.app.domain.novelia.ForumSort
import io.novelia.app.domain.novelia.NoveliaForumRepository
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 帖子搜索页 VM：同一时刻只有一条在途请求，换关键词即作废旧结果。
 *
 * 错误兜底文案通过资源 ID 在渲染前解析，避免 JVM 单测触碰 Android Context。
 */
class NoveliaForumSearchViewModel(
    private val repository: NoveliaForumRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ForumSearchUiState())
    val uiState = _uiState.asStateFlow()

    /** 搜索分类；由页面进入时经 [ForumSearchIntent.SetCategory] 带入。 */
    private var category: ForumCategory = ForumCategory.Novel

    private var loadJob: Job? = null
    private var keywordJob: Job? = null

    /**
     * 请求序号：关键词一变、或重新查首页即自增，在途请求回来时对不上就丢弃。
     * 被 `cancel()` 的协程会以 `CancellationException` 走 catch 分支，这里一并挡住。
     */
    private var requestId = 0

    fun onIntent(intent: ForumSearchIntent) {
        when (intent) {
            is ForumSearchIntent.SetCategory -> category = intent.category
            is ForumSearchIntent.KeywordChanged -> setKeyword(intent.value)
            ForumSearchIntent.Submit -> submit()
            ForumSearchIntent.LoadMore -> loadMore()
        }
    }

    /** 输入防抖：停止输入 350ms 才真正打 `q`；旧结果立刻清空并进入加载态（沿用列表页）。 */
    private fun setKeyword(value: String) {
        if (_uiState.value.keyword == value) return
        keywordJob?.cancel()
        loadJob?.cancel()
        requestId++
        _uiState.update {
            it.copy(
                keyword = value,
                items = persistentListOf(),
                page = -1,
                hasMore = true,
                loading = true,
                error = null,
                appendError = null,
            )
        }
        keywordJob = viewModelScope.launch {
            delay(KEYWORD_DEBOUNCE_MS)
            loadFirstPage()
        }
    }

    /** 输入法搜索键：跳过防抖立刻查。 */
    private fun submit() {
        keywordJob?.cancel()
        loadFirstPage()
    }

    private fun loadFirstPage() {
        loadJob?.cancel()
        val id = ++requestId
        val keyword = _uiState.value.keyword
        _uiState.update { it.copy(loading = true, error = null, appendError = null) }
        loadJob = viewModelScope.launch {
            try {
                val requestedPage = 0
                val result = repository.listArticles(
                    page = requestedPage,
                    category = category.apiValue,
                    filter = ForumListFilter(keyword = keyword, sort = ForumSort.Active),
                    force = false,
                )
                if (id != requestId) return@launch
                _uiState.update { state ->
                    state.copy(
                        items = result.items.distinctBy { it.id }.toImmutableList(),
                        page = requestedPage,
                        hasMore = result.hasMore(PAGE_SIZE),
                        loading = false,
                        error = null,
                        appendError = null,
                    )
                }
            } catch (e: Exception) {
                if (id != requestId) return@launch
                _uiState.update {
                    it.copy(loading = false, error = e.toUserMessage(R.string.forum_load_failed))
                }
            }
        }
    }

    private fun loadMore() {
        val state = _uiState.value
        if (state.loading || !state.hasMore) return
        val nextPage = state.page + 1
        val keyword = state.keyword
        val id = ++requestId
        _uiState.update { it.copy(loading = true, appendError = null) }
        loadJob = viewModelScope.launch {
            try {
                val result = repository.listArticles(
                    page = nextPage,
                    category = category.apiValue,
                    filter = ForumListFilter(keyword = keyword, sort = ForumSort.Active),
                    force = false,
                )
                if (id != requestId) return@launch
                _uiState.update { s ->
                    s.copy(
                        items = (s.items + result.items).distinctBy { it.id }.toImmutableList(),
                        page = nextPage,
                        hasMore = result.hasMore(PAGE_SIZE),
                        loading = false,
                        appendError = null,
                    )
                }
            } catch (e: Exception) {
                if (id != requestId) return@launch
                _uiState.update {
                    it.copy(
                        loading = false,
                        appendError = e.toUserMessage(R.string.forum_load_more_failed),
                    )
                }
            }
        }
    }

    private companion object {
        const val PAGE_SIZE = 20

        /** 输入停止多久后才打 `q`（与列表页同一档防抖）。 */
        const val KEYWORD_DEBOUNCE_MS = 350L
    }
}
