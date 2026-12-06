// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.main.pager

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity

/** 横划顶栏模式下常驻组合、按滚动收起的底部页签条。 */
@Composable
fun MainPagerBottomTabBar(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val navigationBarBottom = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    val collapse = remember { Animatable(if (visible) 0f else 1f) }
    var tabHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(visible) {
        val target = if (visible) 0f else 1f
        if (collapse.value == target) return@LaunchedEffect
        collapse.animateTo(
            targetValue = target,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        )
    }

    val tabHeight = with(density) { tabHeightPx.toDp() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height((navigationBarBottom + tabHeight) * (1f - collapse.value))
            .clipToBounds()
    ) {
        Column(Modifier.wrapContentHeight(Alignment.Top, unbounded = true)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { tabHeightPx = it.height }
            ) {
                content()
            }
        }
    }
}
