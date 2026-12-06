package io.novelia.app.ui.widget.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme.composeEngine
import io.novelia.app.ui.theme.ThemeResolver
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.PullToRefresh as MiuixPullToRefresh
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState as miuixRememberPullToRefreshState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    topPadding: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    if (composeEngine == ComposeEngine.Oxygen) {
        io.oxygenx.material3.ProvideMaterial3Content {
            io.oxygenx.ui.feedback.PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = modifier,
                canRefresh = { true },
                enabled = enabled,
                indicatorTopPadding = topPadding,
            ) {
                content()
            }
        }
        return
    }
    if (ThemeResolver.isMiuixEngine(composeEngine)) {
        // Let the miuix library handle gesture/animation, but skip the persistent
        // Refreshing state that blocks all scroll events.
        // localIsRefreshing is true only briefly so the indicator shows then hides,
        // while the actual refresh runs independently.
        var localIsRefreshing by remember { mutableStateOf(false) }

        LaunchedEffect(localIsRefreshing) {
            if (localIsRefreshing) {
                delay(300)
                localIsRefreshing = false
            }
        }

        MiuixPullToRefresh(
            isRefreshing = localIsRefreshing,
            onRefresh = {
                localIsRefreshing = true
                onRefresh()
            },
            modifier = modifier,
            contentPadding = PaddingValues(top = topPadding + 16.dp),
            pullToRefreshState = miuixRememberPullToRefreshState(),
            refreshTexts = listOf(
                stringResource(R.string.pull_to_refresh),
                stringResource(R.string.release_to_refresh),
                stringResource(R.string.refreshing),
                stringResource(R.string.refreshing)
            )
        ) {
            content()
        }
    } else {
        val state = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = modifier,
            state = state,
            enabled = enabled,
            indicator = {
                if (enabled) {
                    AppPullToRefreshIndicator(
                        state = state,
                        isRefreshing = isRefreshing,
                        modifier = Modifier
                            .padding(top = topPadding)
                            .align(Alignment.TopCenter),
                    )
                }
            }
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppPullToRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    // Keep one determinate indicator mounted for both states. Replacing or crossfading between
    // Material's determinate and indeterminate variants can briefly render only the outer
    // container; drive the same instance's progress instead so the inner shape never disappears.
    val refreshProgress = if (isRefreshing) {
        val transition = rememberInfiniteTransition(label = "appPullToRefresh")
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "appPullToRefreshProgress",
        )
        progress
    } else {
        0f
    }
    PullToRefreshDefaults.IndicatorBox(
        state = state,
        isRefreshing = isRefreshing,
        modifier = modifier,
    ) {
        ContainedLoadingIndicator(
            progress = {
                if (isRefreshing) refreshProgress else state.distanceFraction
            },
        )
    }
}

