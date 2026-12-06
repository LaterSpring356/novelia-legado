package io.novelia.app.ui.main.novelia.discover

import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaBanner
import io.novelia.app.domain.novelia.NoveliaSearchFilters
import io.novelia.app.domain.novelia.NoveliaWordCountFilter
import io.novelia.app.ui.book.search.NoveliaProviders
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet

enum class DiscoverSection { Web, Wenku }

/** Web tab 初步筛选，对应上游 /novel 的 ListFilter。 */
@Stable
data class DiscoverWebFilter(
    val providers: ImmutableSet<String> = NoveliaProviders.DEFAULT_SELECTED.toImmutableSet(),
    val type: Int = 0,
    val level: Int = 1,
    val translate: Int = 0,
    val sort: Int = 0,
    val wordCount: NoveliaWordCountFilter = NoveliaWordCountFilter.Any,
) {
    val isActive: Boolean
        get() = this != Default

    companion object {
        val Default = DiscoverWebFilter()
    }
}

/** 文库 tab 初步筛选，对应上游 /wenku 的 ListFilter。 */
@Stable
data class DiscoverWenkuFilter(
    val level: Int = 0,
) {
    val isActive: Boolean
        get() = this != Default

    companion object {
        val Default = DiscoverWenkuFilter()
    }
}

@Stable
data class DiscoverSectionState(
    val items: ImmutableList<NoveliaBookSummary> = persistentListOf(),
    val page: Int = -1,
    val hasMore: Boolean = true,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
    val appendError: String? = null,
    /** Prepended item count for LazyGrid scroll compensation after soft refresh. */
    val scrollCompensateBy: Int = 0,
    /** 本页列表对应的服务端 query，切 tab / 改搜索时用于判断是否需重载。 */
    val loadedQuery: String = "",
    /** 本页列表对应的服务端筛选参数，筛选变更时用于判断是否需重载。 */
    val loadedFilters: NoveliaSearchFilters? = null,
)

@Stable
data class NoveliaDiscoverUiState(
    val activeSection: DiscoverSection = DiscoverSection.Web,
    /** 各 section 独立列表状态；webFilter / wenkuFilter 因结构异构保持平行字段。 */
    val sections: PersistentMap<DiscoverSection, DiscoverSectionState> = persistentMapOf(
        DiscoverSection.Web to DiscoverSectionState(),
        DiscoverSection.Wenku to DiscoverSectionState(),
    ),
    val isFilter: Boolean = false,
    val webFilter: DiscoverWebFilter = DiscoverWebFilter.Default,
    val wenkuFilter: DiscoverWenkuFilter = DiscoverWenkuFilter.Default,
    val favoriteBookUrls: ImmutableSet<String> = persistentSetOf(),
    val canViewNsfw: Boolean = false,
    val banners: ImmutableList<NoveliaBanner> = persistentListOf(),
) {
    val active: DiscoverSectionState
        get() = sections.getValue(activeSection)

    val query: String
        get() = ""

    val filterActive: Boolean
        get() = if (activeSection == DiscoverSection.Web) webFilter.isActive else wenkuFilter.isActive
}

sealed interface NoveliaDiscoverIntent {
    data object LoadInitial : NoveliaDiscoverIntent
    data class SelectSection(val section: DiscoverSection) : NoveliaDiscoverIntent
    /** Pager 双页常驻时必须带 section，避免非活动页触底误加载。 */
    data class LoadNextPage(val section: DiscoverSection) : NoveliaDiscoverIntent
    data class Refresh(val section: DiscoverSection) : NoveliaDiscoverIntent
    data class AddToShelf(
        val item: NoveliaBookSummary,
        val section: DiscoverSection,
        val favoredId: String = io.novelia.app.domain.novelia.NoveliaShelfIds.DEFAULT_FOLDER,
    ) : NoveliaDiscoverIntent
    data class ConsumeScrollCompensate(val section: DiscoverSection) : NoveliaDiscoverIntent
    data class BannerImageFailed(val id: String) : NoveliaDiscoverIntent
    data class FilterToggle(val enabled: Boolean) : NoveliaDiscoverIntent
    data class ToggleWebProvider(val providerId: String) : NoveliaDiscoverIntent
    data object InvertWebProviders : NoveliaDiscoverIntent
    data class SetWebFilter(val type: Int? = null, val level: Int? = null, val translate: Int? = null, val sort: Int? = null, val wordCount: NoveliaWordCountFilter? = null) : NoveliaDiscoverIntent
    data class SetWenkuFilter(val level: Int) : NoveliaDiscoverIntent
    data object ResetFilters : NoveliaDiscoverIntent
}

sealed interface NoveliaDiscoverEffect {
    data class ShowToast(val message: String) : NoveliaDiscoverEffect
    data class ShowToastRes(
        @StringRes val messageRes: Int,
        val args: List<Any> = emptyList(),
    ) : NoveliaDiscoverEffect
    data class RequireLogin(val returnTarget: String = "discover") : NoveliaDiscoverEffect
}

