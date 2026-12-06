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

val MainDestination.customIconPath: String
    get() = when (this) {
        MainDestination.Home -> ThemeConfig.navIconHome
        MainDestination.Bookshelf -> ThemeConfig.navIconBookshelf
        MainDestination.Discover -> ThemeConfig.navIconExplore
        MainDestination.Rank -> ThemeConfig.navIconRank
        MainDestination.Forum -> ThemeConfig.navIconForum
        MainDestination.My -> ThemeConfig.navIconMy
    }

