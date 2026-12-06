package io.novelia.app.ui.main.novelia.home

import androidx.compose.runtime.Stable
import io.novelia.app.data.entities.Book
import io.novelia.app.domain.model.HomeReadingBook
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Stable
data class NoveliaHomeUiState(
    val continueHero: HomeReadingBook? = null,
    val continueWeb: ImmutableList<HomeReadingBook> = persistentListOf(),
    val continueWenku: ImmutableList<HomeReadingBook> = persistentListOf(),
    val addedWeb: ImmutableList<HomeReadingBook> = persistentListOf(),
    val addedWenku: ImmutableList<HomeReadingBook> = persistentListOf(),
    val totalReadTimeMillis: Long = 0,
    val totalReadBooks: Int = 0,
    val continueLoading: Boolean = true,
    val addedLoading: Boolean = true,
    val statisticsLoading: Boolean = true,
    val continueError: String? = null,
    val addedError: String? = null,
    val statisticsError: String? = null,
)

sealed interface NoveliaHomeIntent {
    data object Refresh : NoveliaHomeIntent
    data class OpenBook(val bookUrl: String) : NoveliaHomeIntent
    data class OpenBookInfo(val bookUrl: String) : NoveliaHomeIntent
    data object OpenReadRecord : NoveliaHomeIntent
    data object OpenReadRecordOverview : NoveliaHomeIntent
}

sealed interface NoveliaHomeEffect {
    data class OpenBook(val book: Book) : NoveliaHomeEffect
    data class OpenBookInfo(
        val name: String,
        val author: String,
        val bookUrl: String,
        val origin: String?,
        val coverPath: String?,
    ) : NoveliaHomeEffect
    data object OpenReadRecord : NoveliaHomeEffect
    data object OpenReadRecordOverview : NoveliaHomeEffect
    data class ShowToast(val message: String) : NoveliaHomeEffect
}