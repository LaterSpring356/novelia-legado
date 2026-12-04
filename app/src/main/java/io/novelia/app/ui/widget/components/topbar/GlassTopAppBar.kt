package io.novelia.app.ui.widget.components.topbar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.MiuixBlurredTopBar
import io.novelia.app.ui.theme.LocalHazeState
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.theme.responsiveHazeEffect
import io.novelia.app.ui.widget.components.coui.AppCouiTopBar
import io.novelia.app.ui.widget.components.mochi.AppMochiTitleBar
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GlassTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val hazeState = LocalHazeState.current
    val composeEngine = LegadoTheme.composeEngine
    val resolvedNavigationIcon: @Composable () -> Unit = navigationIcon ?: {}
    if (composeEngine == ComposeEngine.Oxygen) {
        io.oxygenx.material3.ProvideMaterial3Content {
            io.oxygenx.ui.navigation.TopAppBar(
                title = {
                    io.novelia.app.ui.widget.components.text.AppText(
                        text = title,
                        style = io.oxygenx.theme.OxygenTheme.textStyle,
                        color = io.oxygenx.theme.OxygenTheme.contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                modifier = modifier.windowInsetsPadding(TopAppBarDefaults.windowInsets),
                navigationIcon = navigationIcon,
                actions = actions,
            )
        }
        return
    }
    if (composeEngine == ComposeEngine.Coui && ThemeResolver.isCouiSupported()) {
        AppCouiTopBar(
            title = title,
            modifier = modifier,
            navigationIcon = resolvedNavigationIcon,
            actions = actions,
        )
        return
    }
    if (composeEngine == ComposeEngine.Mochi) {
        AppMochiTitleBar(
            title = title,
            modifier = modifier,
            navigationIcon = resolvedNavigationIcon,
            actions = actions,
        )
        return
    }
    if (composeEngine == ComposeEngine.Miuix) {
        val contentModifier = Modifier.windowInsetsPadding(appTopBarWindowInsets())
        MiuixNativeTopBar(
            title = title,
            modifier = modifier,
            contentModifier = contentModifier,
            navigationIcon = resolvedNavigationIcon,
            actions = actions,
        ) {
            MiuixBlurredTopBar(
                modifier.background(GlassTopAppBarDefaults.getMiuixAppBarColor())
            ) {
                MiuixTopAppBar(
                    modifier = contentModifier,
                    title = title,
                    navigationIcon = resolvedNavigationIcon,
                    actions = actions,
                    color = Color.Transparent,
                    defaultWindowInsetsPadding = false,
                )
            }
        }
        return
    }
    val isMiuix = composeEngine == ComposeEngine.Miuix

    val containerColor = if (!isMiuix) {
        GlassTopAppBarDefaults.containerColor()
    } else {
        GlassTopAppBarDefaults.getMiuixAppBarColor()
    }

    val finalModifier = if (hazeState != null) {
        modifier
            .background(color = containerColor)
            .responsiveHazeEffect(state = hazeState)
    } else {
        modifier.background(color = containerColor)
    }

    Column(modifier = finalModifier) {
        if (isMiuix) {
            // 固定状态栏空间（不随可见性动画），与 Material3 TopAppBar 对齐，
            // 避免从隐藏状态栏的页面返回时内容被推下去。
            MiuixTopAppBar(
                modifier = Modifier.windowInsetsPadding(
                    TopAppBarDefaults.windowInsets
                ),
                title = title,
                navigationIcon = resolvedNavigationIcon,
                actions = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        actions()
                    }
                },
                color = Color.Transparent,
                defaultWindowInsetsPadding = false,
                navigationIconPadding = 0.dp,
                actionIconPadding = 0.dp,
            )
        } else {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = resolvedNavigationIcon,
                actions = {
                    Box(modifier = Modifier.padding(end = 12.dp)) {
                        TopBarActionsRow { actions() }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                ),
                windowInsets = appTopBarWindowInsets(),
            )
        }
    }
}

