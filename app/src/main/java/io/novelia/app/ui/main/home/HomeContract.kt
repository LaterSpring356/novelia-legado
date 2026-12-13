package io.novelia.app.ui.main.home

import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.domain.model.DEFAULT_DAILY_READING_GOAL_MINUTES
import io.novelia.app.domain.model.DEFAULT_HOME_DASHBOARD_SECTIONS
import io.novelia.app.domain.model.HomeDailyReadTime
import io.novelia.app.domain.model.HomeDashboardSection
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableSet

@Stable
data class HomeUiState(
    val isLoaded: Boolean = false,
    val totalReadBooks: Int = 0,
    val totalReadTimeMillis: Long = 0L,
    val todayReadTimeMillis: Long = 0L,
    val dailyGoalMinutes: Int = DEFAULT_DAILY_READING_GOAL_MINUTES,
    val weeklyReadTimes: List<HomeDailyReadTime> = emptyList(),
    val recentBooks: ImmutableList<HomeRecentBookUi> = persistentListOf(),
    val selectedSourceSetUrl: String? = null,
    val visibleSections: ImmutableSet<HomeDashboardSection> =
        DEFAULT_HOME_DASHBOARD_SECTIONS.toImmutableSet(),
    val activeDialog: HomeDialog? = null,
    val activeSheet: HomeSheet? = null,
)

@Stable
data class HomeRecentBookUi(
    val bookUrl: String?,
    val name: String,
    val author: String,
    val origin: String?,
    val coverPath: String?,
    val chapterTitle: String?,
    val chapterProgress: Float?,
)

/** 网络书不展示封面；文库 / 其他书仅在有真实封面时展示。 */
fun HomeRecentBookUi.displayCoverPath(): String? {
    if (origin == NoveliaBookMirror.ORIGIN_WEB) return null
    return coverPath?.takeIf { it.isNotBlank() }
}

sealed interface HomeIntent {
    data class OpenRecentBook(
        val bookUrl: String?,
        val fallbackName: String,
        val fallbackAuthor: String,
    ) : HomeIntent
    data class SelectSourceSet(val sourceUrl: String) : HomeIntent
    data object DashboardSettingsClick : HomeIntent
    data class SetSectionVisible(
        val section: HomeDashboardSection,
        val visible: Boolean,
    ) : HomeIntent
    data object ReadingGoalClick : HomeIntent
    data class UpdateReadingGoal(val minutes: Int) : HomeIntent
    data object DismissDialog : HomeIntent
    data object DismissSheet : HomeIntent
}

sealed interface HomeEffect {
    data class OpenBook(val book: Book) : HomeEffect
    data class ShowMessage(
        @param:StringRes val messageRes: Int,
        val detail: String? = null,
    ) : HomeEffect
}

@Stable
sealed interface HomeDialog {
    data class SetReadingGoal(val currentMinutes: Int) : HomeDialog
}

@Stable
sealed interface HomeSheet {
    data object DashboardSettings : HomeSheet
}