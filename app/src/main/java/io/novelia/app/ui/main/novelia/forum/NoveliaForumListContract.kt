package io.novelia.app.ui.main.novelia.forum

import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import io.novelia.app.R
import io.novelia.app.domain.novelia.ForumArticle
import io.novelia.app.domain.novelia.ForumListFilter
import io.novelia.app.domain.novelia.ForumSort
import io.novelia.app.domain.novelia.ForumTag
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

/**
 * 列表筛选用 [apiValue]（服务端 slug）；[labelRes] 走 i18n 资源。
 * 写入接口用的是数字 categoryId —— 由 repo 的 slug↔id 缓存换算，两者不可混。
 */
enum class ForumCategory(val apiValue: String, @param:StringRes val labelRes: Int) {
    Novel("novel", R.string.forum_category_novel),
    Announcements("announcements", R.string.forum_category_announcements),
    Feedback("feedback", R.string.forum_category_feedback),
}

/** 排序文案：domain 的 [ForumSort] 不持有资源 id，映射放在 UI 层。 */
@get:StringRes
val ForumSort.labelRes: Int
    get() = when (this) {
        ForumSort.Active -> R.string.forum_sort_active
        ForumSort.Newest -> R.string.forum_sort_newest
        ForumSort.Updated -> R.string.forum_sort_updated
        ForumSort.Views -> R.string.forum_sort_views
        ForumSort.Comments -> R.string.forum_sort_comments
    }

/**
 * 草稿里的分类兼容：S2 之前存的是 `General/Guide/Support`，现在必须是 slug。
 * 旧值与未知值一律回落到默认 `novel` —— 只换分类，**不丢弃草稿正文**。
 */
fun normalizeForumCategorySlug(raw: String?): String {
    val value = raw?.trim().orEmpty()
    return ForumCategory.entries
        .firstOrNull { it.apiValue.equals(value, ignoreCase = true) }
        ?.apiValue
        ?: ForumCategory.Novel.apiValue
}

@Stable
data class ForumCategoryState(
    val items: ImmutableList<ForumArticle> = persistentListOf(),
    val page: Int = -1,
    val hasMore: Boolean = true,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
    val appendError: String? = null,
    /** 筛选（`q`）：三个分类各自独立保存，切 tab 不互相覆盖。 */
    val keyword: String = "",
    /** 标签筛选（`tag`）：单选，对齐网页版的「全部标签 + 单个标签」。 */
    val selectedTagId: Int? = null,
    val sort: ForumSort = ForumSort.Active,
    /** 分类可用标签；空表示该分类没有标签维度（隐藏标签下拉）。 */
    val tags: ImmutableList<ForumTag> = persistentListOf(),
) {
    val filter: ForumListFilter
        get() = ForumListFilter(
            keyword = keyword,
            tagIds = listOfNotNull(selectedTagId),
            sort = sort,
        )

    /** 顶栏筛选入口是否高亮：关键词、标签、非默认排序任一命中即算有筛选。 */
    val hasActiveFilter: Boolean
        get() = keyword.isNotBlank() || selectedTagId != null || sort != ForumSort.Active
}

@Stable
data class NoveliaForumListUiState(
    val activeCategory: ForumCategory = ForumCategory.Novel,
    val categories: ImmutableList<ForumCategoryState> = persistentListOf(
        ForumCategoryState(),
        ForumCategoryState(),
        ForumCategoryState(),
    ),
) {
    val active: ForumCategoryState get() = categories[activeCategory.ordinal]
}

sealed interface NoveliaForumListIntent {
    data object LoadInitial : NoveliaForumListIntent
    data class SelectCategory(val category: ForumCategory) : NoveliaForumListIntent
    data class LoadNextPage(val category: ForumCategory) : NoveliaForumListIntent
    data class Refresh(val category: ForumCategory) : NoveliaForumListIntent
    data class SetKeyword(val category: ForumCategory, val keyword: String) : NoveliaForumListIntent
    data class SetSort(val category: ForumCategory, val sort: ForumSort) : NoveliaForumListIntent
    data class SetTag(val category: ForumCategory, val tagId: Int?) : NoveliaForumListIntent
    data object Publish : NoveliaForumListIntent
    data class OpenArticle(val articleId: String) : NoveliaForumListIntent
}

sealed interface NoveliaForumListEffect {
    data class RequireLogin(val returnTarget: String) : NoveliaForumListEffect
    data class NavigateToArticle(val articleId: String) : NoveliaForumListEffect
    data object NavigateToEditor : NoveliaForumListEffect
    data class ShowToast(val message: String) : NoveliaForumListEffect
}

