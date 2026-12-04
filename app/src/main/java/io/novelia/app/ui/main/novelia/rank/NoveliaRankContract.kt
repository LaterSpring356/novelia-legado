// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main.novelia.rank

import androidx.compose.runtime.Stable
import io.novelia.app.domain.novelia.NoveliaBookSummary
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Stable
data class NoveliaRankUiState(
    val items: ImmutableList<NoveliaBookSummary> = persistentListOf(),
    val selectedGenre: String? = null,
    val selectedRange: String = "",
    val selectedStatus: String = "",
    val page: Int = -1,
    val hasMore: Boolean = true,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val filterOpen: Boolean = false,
    val error: String? = null,
)

sealed interface NoveliaRankIntent {
    data object LoadInitial : NoveliaRankIntent
    data object Refresh : NoveliaRankIntent
    data object LoadNextPage : NoveliaRankIntent
    data object ShowFilters : NoveliaRankIntent
    data object DismissFilters : NoveliaRankIntent
    data object ResetFilters : NoveliaRankIntent
    data class SetGenre(val value: String) : NoveliaRankIntent
    data class SetRange(val value: String) : NoveliaRankIntent
    data class SetStatus(val value: String) : NoveliaRankIntent
}
