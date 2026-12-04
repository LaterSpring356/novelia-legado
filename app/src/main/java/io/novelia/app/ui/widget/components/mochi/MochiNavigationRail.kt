package io.novelia.app.ui.widget.components.mochi

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.ProvideAppContentColor
import io.novelia.app.ui.widget.components.text.AppText
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.shape.MochiRoundedRectangle

/** A Mochi-styled rail item that preserves the host rail's expanded/collapsed geometry. */
@Composable
internal fun MochiNavigationRailItem(
    expanded: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    label: String? = null,
    icon: @Composable () -> Unit,
) {
    val shape = MochiRoundedRectangle(18.dp)
    val containerColor = if (selected) {
        LegadoTheme.colorScheme.primaryContainer
    } else {
        Color.Transparent
    }
    val contentColor = if (selected) {
        LegadoTheme.colorScheme.onPrimaryContainer
    } else {
        LegadoTheme.colorScheme.onSurfaceVariant
    }
    val interactiveModifier = modifier
        .fillMaxWidth()
        .clip(shape)
        .mochiPressDeform(scale = 0.97f, follow = 0.dp)
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)

    ProvideAppContentColor(contentColor) {
        if (expanded) {
            Row(
                modifier = interactiveModifier
                    .heightIn(min = 56.dp)
                    .background(containerColor, shape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    icon()
                }
                if (!label.isNullOrBlank()) {
                    Spacer(Modifier.width(10.dp))
                    AppText(
                        text = label,
                        color = contentColor,
                        style = LegadoTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            Column(
                modifier = interactiveModifier
                    .heightIn(
                        // Match the host rail's 64dp collapsed baseline, not a second taller row.
                        min = if (label.isNullOrBlank()) 56.dp else 64.dp,
                    )
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 40.dp)
                        .clip(shape)
                        .background(containerColor, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    icon()
                }
                if (!label.isNullOrBlank()) {
                    AppText(
                        text = label,
                        color = contentColor,
                        style = LegadoTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}
