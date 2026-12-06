package io.novelia.app.ui.main.novelia.forum

import androidx.compose.runtime.Stable
import io.novelia.app.domain.novelia.ForumArticle
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** 帖子搜索页状态：单分类、单关键词，翻页语义与列表页的 `page` / `hasMore` 一致。 */
@Stable
data class ForumSearchUiState(
    val keyword: String = "",
    val items: ImmutableList<ForumArticle> = persistentListOf(),
    val page: Int = -1,
    val hasMore: Boolean = true,
    val loading: Boolean = false,
    val error: String? = null,
    val appendError: String? = null,
)

sealed interface ForumSearchIntent {
    /**
     * 路由带入的搜索分类。VM 构造器只收 repository（Koin `viewModelOf`），
     * 分类只能由页面在进入时经这里交给 VM。
     */
    data class SetCategory(val category: ForumCategory) : ForumSearchIntent
    data class KeywordChanged(val value: String) : ForumSearchIntent
    data object Submit : ForumSearchIntent
    data object LoadMore : ForumSearchIntent
}
