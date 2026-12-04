package io.novelia.app.ui.main.novelia.forum

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.card.NormalCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import ui.feice.mochi.list.MochiListDefaults

@Composable
internal fun isForumMochi(): Boolean = LegadoTheme.composeEngine == ComposeEngine.Mochi

@Composable
internal fun ForumSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    compact: Boolean = false,
    transparentOnMochi: Boolean = false,
    pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    containerColor: Color? = null,
    contentColor: Color = LegadoTheme.colorScheme.onSurface,
    content: @Composable ColumnScope.() -> Unit,
) {
    val useMochi = isForumMochi()
    val resolvedContainerColor = containerColor ?: when {
        !useMochi && compact -> LegadoTheme.colorScheme.surfaceContainerHigh
        !useMochi -> LegadoTheme.colorScheme.surfaceContainer
        transparentOnMochi -> Color.Transparent
        LegadoTheme.isDark -> MochiListDefaults.colors().container
        else -> Color.White
    }
    NormalCard(
        modifier = modifier,
        onClick = onClick,
        pressFeedbackType = pressFeedbackType,
        containerColor = resolvedContainerColor,
        contentColor = contentColor,
        cornerRadius = if (useMochi) MochiListDefaults.SectionCorner else MiuixCardDefaults.CornerRadius,
        content = content,
    )
}
