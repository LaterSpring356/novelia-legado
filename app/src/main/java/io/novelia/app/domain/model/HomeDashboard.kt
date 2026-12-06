package io.novelia.app.domain.model

import java.time.LocalDate

data class HomeDashboard(
    val totalReadBooks: Int,
    val totalReadTimeMillis: Long,
    val todayReadTimeMillis: Long,
    val dailyGoalMinutes: Int,
    val recentBooks: List<HomeReadingBook>,
    val weeklyReadTimes: List<HomeDailyReadTime> = emptyList(),
)

data class HomeDailyReadTime(
    val date: String,
    val readTimeMillis: Long,
)

fun fillDailyReadTimes(
    start: String,
    end: String,
    raw: Map<String, Long>,
): List<HomeDailyReadTime> {
    val startDate = LocalDate.parse(start)
    val endDate = LocalDate.parse(end)
    if (endDate.isBefore(startDate)) return emptyList()
    return generateSequence(startDate) { current ->
        current.plusDays(1).takeUnless { it.isAfter(endDate) }
    }.map { day ->
        val date = day.toString()
        HomeDailyReadTime(
            date = date,
            readTimeMillis = raw[date] ?: 0L,
        )
    }.toList()
}

data class HomeReadingBook(
    val bookUrl: String?,
    val name: String,
    val author: String,
    val origin: String?,
    val coverPath: String?,
    val chapterTitle: String?,
    val chapterProgress: Float?,
    val originName: String = "",
    val type: Int = 0,
    val kind: String? = null,
    val variable: String? = null,
    val latestChapterTitle: String? = null,
    val latestChapterTime: Long = 0L,
    val totalChapterNum: Int = 0,
    val durChapterIndex: Int = 0,
    val durChapterPos: Int = 0,
)

enum class HomeDashboardSection(val storageValue: String) {
    RecentBook("recent_book"),
    TotalReadBooks("total_read_books"),
    TotalReadTime("total_read_time"),
    DailyGoal("daily_goal"),
    WeeklyReadTime("weekly_read_time");

    companion object {
        fun fromStorage(value: String): Set<HomeDashboardSection> {
            if (value.isBlank()) return emptySet()
            val sections = value
                .split(',')
                .map(String::trim)
                .mapNotNull { stored ->
                    entries.firstOrNull { it.storageValue == stored }
                }
                .toSet()
            return sections.ifEmpty { entries.toSet() }
        }
    }
}

val DEFAULT_HOME_DASHBOARD_SECTIONS: Set<HomeDashboardSection> =
    HomeDashboardSection.entries.toSet()

const val DEFAULT_DAILY_READING_GOAL_MINUTES = 30
const val MAX_DAILY_READING_GOAL_MINUTES = 24 * 60

