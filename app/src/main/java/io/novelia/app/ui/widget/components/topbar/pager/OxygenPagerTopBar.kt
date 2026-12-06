// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.widget.components.topbar.pager

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import io.novelia.app.ui.main.pager.MainPagerTopBarHost
import io.novelia.app.ui.widget.components.text.AppText
import io.oxygenx.theme.OxygenTheme
import io.oxygenx.ui.navigation.TopAppBarState
import io.oxygenx.ui.navigation.rememberTopAppBarState
import kotlinx.collections.immutable.ImmutableList

@Composable
fun rememberMainPagerTopBarAppBarState(enabled: Boolean): TopAppBarState? =
    if (enabled) rememberTopAppBarState() else null

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainPagerTopBar(
    pagerState: PagerState,
    titles: ImmutableList<String>,
    host: MainPagerTopBarHost,
    appBarState: TopAppBarState?,
    modifier: Modifier = Modifier,
) {
    val currentChrome = host.pages[pagerState.currentPage]
    Column(modifier.windowInsetsPadding(TopAppBarDefaults.windowInsets)) {
        io.oxygenx.material3.ProvideMaterial3Content {
            io.oxygenx.ui.navigation.PagerTopBar(
                pagerState = pagerState,
                title = { page ->
                    AppText(
                        text = titles.getOrElse(page) { "" },
                        style = OxygenTheme.textStyle,
                        color = OxygenTheme.contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                subtitle = { page ->
                    val text = host.pages[page]?.subtitle
                    if (!text.isNullOrBlank()) {
                        AppText(
                            text = text,
                            style = OxygenTheme.textStyle,
                            color = OxygenTheme.contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                hideSubtitleOnCollapse = false,
                state = appBarState,
                actions = { page ->
                    host.pages[page]?.actions?.invoke(this)
                },
            )
        }
        Column(modifier = Modifier.animateContentSize()) {
            currentChrome?.bottomContent?.invoke(this)
        }
    }
}
