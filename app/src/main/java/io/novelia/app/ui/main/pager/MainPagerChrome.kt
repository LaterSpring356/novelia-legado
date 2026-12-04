// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.main.pager

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import io.novelia.app.ui.theme.ComposeEngine
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf

/** 某个主页面贡献给横划顶栏的内容。 */
@Immutable
class MainPagerPageChrome(
    val subtitle: String?,
    val actions: @Composable RowScope.() -> Unit,
    val bottomContent: @Composable ColumnScope.() -> Unit,
)

/** 主页面到顶栏槽位的注册表，键是主壳 pager 的页下标。 */
@Stable
class MainPagerTopBarHost {
    var pages: PersistentMap<Int, MainPagerPageChrome> by mutableStateOf(persistentMapOf())
        private set

    fun update(page: Int, chrome: MainPagerPageChrome) {
        if (pages[page] === chrome) return
        pages = pages.putting(page, chrome)
    }

    fun remove(page: Int) {
        if (!pages.containsKey(page)) return
        pages = pages.removing(page)
    }
}

/** 非空表示横划顶栏接管了主页面顶栏，页面不应再渲染自己的顶栏。 */
val LocalMainPagerTopBarHost = staticCompositionLocalOf<MainPagerTopBarHost?> { null }

/** 主页面列表的纵向滚动状态：内容上滑收起底部页签，下拉时重新展开。 */
@Stable
class MainPagerBottomBarState {
    var hidden by mutableStateOf(false)
        private set

    fun onScroll(delta: Float) {
        when {
            delta < -SCROLL_THRESHOLD_PX -> hidden = true
            delta > SCROLL_THRESHOLD_PX -> hidden = false
        }
    }

    fun reveal() {
        hidden = false
    }

    private companion object {
        const val SCROLL_THRESHOLD_PX = 2f
    }
}

enum class MainShellChromeMode { Normal, OxygenPager }

fun resolveMainShellChromeMode(
    engine: ComposeEngine,
    usePagerTopBar: Boolean,
): MainShellChromeMode = if (engine == ComposeEngine.Oxygen && usePagerTopBar) {
    MainShellChromeMode.OxygenPager
} else {
    MainShellChromeMode.Normal
}

val LocalMainPagerBottomBarState = staticCompositionLocalOf<MainPagerBottomBarState?> { null }

/** 手机无 rail 时二级页签放底部；平板/分栏保留在共享顶栏下方。 */
val LocalMainPagerBottomTabsEnabled = staticCompositionLocalOf { false }

/** 当前页面在主壳 pager 中的下标。 */
val LocalMainPageIndex = staticCompositionLocalOf { 0 }

/** 把本页的副标题、操作区与顶栏下方内容注册给主壳顶栏。 */
@Composable
fun MainPagerPageChromeEffect(
    host: MainPagerTopBarHost,
    pageIndex: Int,
    subtitle: String?,
    actions: @Composable RowScope.() -> Unit,
    bottomContent: @Composable ColumnScope.() -> Unit = {},
) {
    val chrome = MainPagerPageChrome(subtitle, actions, bottomContent)
    SideEffect { host.update(pageIndex, chrome) }
    DisposableEffect(host, pageIndex) {
        onDispose { host.remove(pageIndex) }
    }
}
