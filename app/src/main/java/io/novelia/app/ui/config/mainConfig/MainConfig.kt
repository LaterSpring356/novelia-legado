package io.novelia.app.ui.config.mainConfig

import io.novelia.app.constant.PreferKey
import io.novelia.app.ui.config.prefDelegate

object MainConfig {
    var showHome by prefDelegate(PreferKey.showHome, false)
    var showDiscovery by prefDelegate(PreferKey.showDiscovery, true)
    var showRank by prefDelegate(PreferKey.showRank, true)
    var showRSS by prefDelegate(PreferKey.showRss, true)
    var showBottomView by prefDelegate(PreferKey.showBottomView, true)
    var useFloatingBottomBar by prefDelegate(PreferKey.useFloatingBottomBar, false)
    var useFloatingBottomBarLiquidGlass by prefDelegate(
        PreferKey.useFloatingBottomBarLiquidGlass,
        false
    )
    var defaultHomePage by prefDelegate(PreferKey.defaultHomePage, "bookshelf")
    var mainNavigationOrder by prefDelegate(
        PreferKey.mainNavigationOrder,
        "home,bookshelf,discover,rank,forum,my",
    )
    var tabletInterface by prefDelegate(PreferKey.tabletInterface, "auto")
    var labelVisibilityMode by prefDelegate(PreferKey.labelVisibilityMode, "auto")
    var swipeAnimation by prefDelegate(PreferKey.swipeAnimation, true)
    var navExtended by prefDelegate("navExtended", false)
    var showStatusBar by prefDelegate(PreferKey.showStatusBar, true)
    var navIconBookshelf by prefDelegate(PreferKey.navIconBookshelf, "")
    var navIconExplore by prefDelegate(PreferKey.navIconExplore, "")
    var navIconRank by prefDelegate(PreferKey.navIconRank, "")
    var navIconRss by prefDelegate(PreferKey.navIconRss, "")
    var navIconMy by prefDelegate(PreferKey.navIconMy, "")
}

