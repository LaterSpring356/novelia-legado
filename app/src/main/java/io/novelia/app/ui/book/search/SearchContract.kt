package io.novelia.app.ui.book.search

import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaWordCountFilter
import io.novelia.app.domain.search.SearchCommittedQuery
import io.novelia.app.domain.search.SearchEditMode
import io.novelia.app.domain.search.SearchQueryPreset
import io.novelia.app.domain.search.SearchTag
import io.novelia.app.domain.tagdict.TagDictEntry
import io.novelia.app.ui.main.MainRouteSearch
import io.novelia.app.ui.main.novelia.discover.DiscoverSection
import io.novelia.app.ui.main.novelia.discover.DiscoverWebFilter
import io.novelia.app.ui.main.bookshelf.BookShelfItem
import io.novelia.app.ui.main.novelia.discover.DiscoverWenkuFilter
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Stable
data class SearchSectionState(
    val items: ImmutableList<NoveliaBookSummary> = persistentListOf(),
    val page: Int = -1,
    val hasMore: Boolean = true,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
    val loadedFingerprint: String? = null,
)

@Stable
data class SearchUiState(
    val draftKeyword: String = "",
    val committed: SearchCommittedQuery = SearchCommittedQuery(),
    val history: ImmutableList<SearchCommittedQuery> = persistentListOf(),
    val web: SearchSectionState = SearchSectionState(),
    val wenku: SearchSectionState = SearchSectionState(),
    val webFilter: DiscoverWebFilter = DiscoverWebFilter.Default,
    val wenkuFilter: DiscoverWenkuFilter = DiscoverWenkuFilter.Default,
    val canViewNsfw: Boolean = false,
    val showFilter: Boolean = false,
    val showClearHistoryDialog: Boolean = false,
    val showPresetPicker: Boolean = false,
    val showSavePresetDialog: Boolean = false,
    val presets: ImmutableList<SearchQueryPreset> = persistentListOf(),
    val tagDictCount: Int = 0,
    val tagSuggestions: ImmutableList<TagDictEntry> = persistentListOf(),
    val showSuggestions: Boolean = true,
    val fromBookshelf: Boolean = false,
    val bookshelfItems: ImmutableList<BookShelfItem> = persistentListOf(),
    val bookshelfLoading: Boolean = false,
) {
    val effectiveWebFilter: DiscoverWebFilter
        get() = if (canViewNsfw) webFilter else webFilter.copy(level = webFilter.level.coerceAtMost(1))

    val effectiveWenkuFilter: DiscoverWenkuFilter
        get() = if (canViewNsfw) wenkuFilter else wenkuFilter.copy(level = wenkuFilter.level.coerceAtMost(4))

    val activeSection: DiscoverSection
        get() = committed.tab

    val active: SearchSectionState
        get() = if (activeSection == DiscoverSection.Web) web else wenku

    val selectedTags: ImmutableList<SearchTag>
        get() = committed.tags.toPersistentTags()

    val editMode: SearchEditMode
        get() = committed.mode

    val query: String
        get() = if (committed.mode == SearchEditMode.Advanced) {
            committed.advancedRaw
        } else {
            draftKeyword
        }

    val isIdle: Boolean
        get() = committed.isEmpty
}

private fun List<SearchTag>.toPersistentTags(): ImmutableList<SearchTag> =
    this.toImmutableList()

sealed interface SearchIntent {
    data class Initialize(val route: MainRouteSearch) : SearchIntent
    data class UpdateQuery(val query: String) : SearchIntent
    data object SubmitSearch : SearchIntent
    data object LoadMore : SearchIntent
    data object Refresh : SearchIntent
    data object ClearSearchInput : SearchIntent
    data class SelectSection(val section: DiscoverSection) : SearchIntent
    data class SelectTagSuggestion(val entry: TagDictEntry) : SearchIntent
    data class ToggleTagChip(val index: Int) : SearchIntent
    data class RemoveTagChip(val index: Int) : SearchIntent
    data object SetAdvancedEnabled : SearchIntent
    data object SetSimpleEnabled : SearchIntent
    data class RestoreHistory(val query: SearchCommittedQuery) : SearchIntent
    data class DeleteHistory(val query: SearchCommittedQuery) : SearchIntent
    data class SetClearHistoryDialogVisible(val visible: Boolean) : SearchIntent
    data object ConfirmClearHistory : SearchIntent
    data class SetFilterSheetVisible(val visible: Boolean) : SearchIntent
    data class ToggleWebProvider(val providerId: String) : SearchIntent
    data object InvertWebProviders : SearchIntent
    data class SetWebFilter(
        val type: Int? = null,
        val level: Int? = null,
        val translate: Int? = null,
        val sort: Int? = null,
        val wordCount: NoveliaWordCountFilter? = null,
    ) : SearchIntent
    data class SetWenkuFilter(val level: Int) : SearchIntent
    data object ResetFilters : SearchIntent
    data class OpenBook(val item: NoveliaBookSummary, val section: DiscoverSection) : SearchIntent
    data class OpenShelfBook(val item: BookShelfItem) : SearchIntent
    data class AddToShelf(
        val item: NoveliaBookSummary,
        val section: DiscoverSection,
        val favoredId: String,
    ) : SearchIntent
    data object OpenTagDictSettings : SearchIntent
    data class SetPresetPickerVisible(val visible: Boolean) : SearchIntent
    data class ApplyPreset(val id: String) : SearchIntent
    data class SetSavePresetDialogVisible(val visible: Boolean) : SearchIntent
    data class SaveCurrentAsPreset(val name: String) : SearchIntent
    data object OpenSearchPresetSettings : SearchIntent
}

sealed interface SearchEffect {
    data class OpenBook(val item: NoveliaBookSummary, val section: DiscoverSection) : SearchEffect
    data class OpenShelfBook(val item: BookShelfItem) : SearchEffect
    data class ShowMessage(val message: String) : SearchEffect
    data class ShowMessageRes(
        @StringRes val messageRes: Int,
        val args: List<Any> = emptyList(),
    ) : SearchEffect
    data class NavigateToTagDict(val initialTab: Int = 0) : SearchEffect
    data class RequireLogin(val returnTarget: String = "search") : SearchEffect
}
