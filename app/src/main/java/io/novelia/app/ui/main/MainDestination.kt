package io.novelia.app.ui.main

import androidx.annotation.StringRes
import io.novelia.app.R
import io.novelia.app.ui.config.themeConfig.ThemeConfig

sealed class MainDestination(
    val route: String,
    @StringRes val labelId: Int
) {
    object Home : MainDestination(
        route = "home",
        labelId = R.string.home
    )

    object Bookshelf : MainDestination(
        route = "bookshelf",
        labelId = R.string.bookshelf
    )

    object Discover : MainDestination(
        route = "discover",
        labelId = R.string.discovery
    )

    object Rank : MainDestination(
        route = "rank",
        labelId = R.string.rank
    )

    object Forum : MainDestination(
        route = "forum",
        labelId = R.string.forum
    )

    object My : MainDestination(
        route = "my",
        labelId = R.string.my
    )

    companion object {
        val mainDestinations by lazy { listOf(Home, Bookshelf, Discover, Rank, Forum, My) }

        fun migrateRoute(raw: String?): String = when (raw) {
            "explore" -> Discover.route
            Home.route, Bookshelf.route, Discover.route, Rank.route, Forum.route, My.route -> raw
            else -> Bookshelf.route
        }

        fun ordered(raw: String): List<MainDestination> {
            val byRoute = mainDestinations.associateBy { it.route }
            val routes = raw.split(',').map(String::trim).mapNotNull {
                when (it) { "explore" -> "discover"; "rss" -> "forum"; else -> it }
            }
            val ordered = routes.distinct().mapNotNull(byRoute::get).toMutableList()
            mainDestinations.filterNot(ordered::contains).forEach { missing ->
                val canonicalIndex = mainDestinations.indexOf(missing)
                val insertionIndex = ordered.indexOfFirst {
                    mainDestinations.indexOf(it) > canonicalIndex
                }.takeIf { it >= 0 } ?: ordered.size
                ordered.add(insertionIndex, missing)
            }
            return ordered
        }

        fun visible(
            showHome: Boolean,
            showDiscover: Boolean,
            showForum: Boolean,
            showRank: Boolean = true,
        ): List<MainDestination> {
            return mainDestinations.filter {
                when (it) {
                    Home -> showHome
                    Discover -> showDiscover
                    Rank -> showRank
                    Forum -> showForum
                    else -> true
                }
            }
        }
    }
}

/**
 * 解析导航图标路径。
 * 未选中：夜间未选中 → 日间未选中；
 * 选中：夜间选中 → 夜间未选中 → 日间选中 → 日间未选中。
 */
internal fun resolveNavIconPath(
    dayUnselected: String,
    daySelected: String,
    nightUnselected: String,
    nightSelected: String,
    selected: Boolean,
    dark: Boolean,
): String {
    if (!dark) {
        return if (selected) daySelected.ifEmpty { dayUnselected } else dayUnselected
    }
    if (!selected) return nightUnselected.ifEmpty { dayUnselected }
    return nightSelected
        .ifEmpty { nightUnselected }
        .ifEmpty { daySelected }
        .ifEmpty { dayUnselected }
}

fun MainDestination.resolvedIconPath(
    selected: Boolean,
    dark: Boolean,
): String = when (this) {
    MainDestination.Home -> resolveNavIconPath(
        dayUnselected = ThemeConfig.navIconHome,
        daySelected = ThemeConfig.navIconHomeSelected,
        nightUnselected = ThemeConfig.navIconHomeNight,
        nightSelected = ThemeConfig.navIconHomeNightSelected,
        selected = selected,
        dark = dark,
    )
    MainDestination.Bookshelf -> resolveNavIconPath(
        dayUnselected = ThemeConfig.navIconBookshelf,
        daySelected = ThemeConfig.navIconBookshelfSelected,
        nightUnselected = ThemeConfig.navIconBookshelfNight,
        nightSelected = ThemeConfig.navIconBookshelfNightSelected,
        selected = selected,
        dark = dark,
    )
    MainDestination.Discover -> resolveNavIconPath(
        dayUnselected = ThemeConfig.navIconExplore,
        daySelected = ThemeConfig.navIconExploreSelected,
        nightUnselected = ThemeConfig.navIconExploreNight,
        nightSelected = ThemeConfig.navIconExploreNightSelected,
        selected = selected,
        dark = dark,
    )
    MainDestination.Rank -> resolveNavIconPath(
        dayUnselected = ThemeConfig.navIconRank,
        daySelected = "",
        nightUnselected = ThemeConfig.navIconRankNight,
        nightSelected = "",
        selected = selected,
        dark = dark,
    )
    MainDestination.Forum -> resolveNavIconPath(
        dayUnselected = ThemeConfig.navIconForum,
        daySelected = "",
        nightUnselected = ThemeConfig.navIconForumNight,
        nightSelected = "",
        selected = selected,
        dark = dark,
    )
    MainDestination.My -> resolveNavIconPath(
        dayUnselected = ThemeConfig.navIconMy,
        daySelected = ThemeConfig.navIconMySelected,
        nightUnselected = ThemeConfig.navIconMyNight,
        nightSelected = ThemeConfig.navIconMyNightSelected,
        selected = selected,
        dark = dark,
    )
}

val MainDestination.customIconPath: String
    get() = resolvedIconPath(selected = false, dark = false)

