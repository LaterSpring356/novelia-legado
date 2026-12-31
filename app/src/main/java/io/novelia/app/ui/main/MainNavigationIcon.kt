package io.novelia.app.ui.main

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.theme.LegadoTheme

/**
 * 底部导航图标。悬浮底栏由 MainActivity 在 NavDisplay 之外绘制，故此函数从 MainScreen 移出为
 * 模块内共享；rail 与 M3 底栏也复用它。
 */
@Composable
internal fun NavigationIcon(
    destination: MainDestination,
    selected: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    val customIconPath = destination.resolvedIconPath(
        selected = selected,
        dark = LegadoTheme.isDark,
    )
    if (customIconPath.isNotEmpty()) {
        AsyncImage(
            model = customIconPath,
            contentDescription = null,
            modifier = modifier.size(40.dp)
        )
    } else {
        val icon = AppIcons.mainDestination(destination, selected)
        AppIcon(icon, contentDescription = null, modifier = modifier, tint = tint)
    }
}
