package io.novelia.app.ui.main.novelia.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton

/**
 * Grouped markdown toolbar. Shared by forum post editor and comment composer.
 *
 * @param embedded softer strip for nesting inside an editor card (no heavy fill).
 */
@Composable
fun MarkdownPaletteBar(
    profile: PaletteProfile,
    onAction: (actionId: String) -> Unit,
    modifier: Modifier = Modifier,
    embedded: Boolean = false,
) {
    val groups = remember(profile) { MarkdownPaletteCatalog.groupsFor(profile) }
    val colors = LegadoTheme.colorScheme
    val shape = RoundedCornerShape(if (embedded) 14.dp else 16.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (embedded) 44.dp else 48.dp)
            .clip(shape)
            .then(
                if (embedded) {
                    Modifier.background(colors.surfaceContainerLow)
                } else {
                    Modifier
                        .background(colors.surfaceContainerHigh)
                        .border(1.dp, colors.outlineVariant.copy(alpha = 0.45f), shape)
                },
            )
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        groups.forEachIndexed { index, group ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .width(1.dp)
                        .fillMaxHeight(0.55f)
                        .clip(CircleShape)
                        .background(colors.outlineVariant.copy(alpha = 0.55f)),
                )
            }
            group.forEach { action ->
                SmallTonalButton(
                    onClick = { onAction(action.id) },
                    icon = iconFor(action.id),
                    contentDescription = stringResource(action.labelRes),
                    contentColor = colors.onSurfaceVariant,
                )
            }
        }
    }
}

private fun iconFor(actionId: String): ImageVector = when (actionId) {
    PaletteActionIds.Bold -> Icons.Default.FormatBold
    PaletteActionIds.Italic -> Icons.Default.FormatItalic
    PaletteActionIds.Strikethrough -> Icons.Default.FormatStrikethrough
    PaletteActionIds.Link -> Icons.Default.Link
    PaletteActionIds.Spoiler -> Icons.Default.VisibilityOff
    PaletteActionIds.Details -> Icons.Default.UnfoldMore
    PaletteActionIds.InlineCode -> Icons.Default.Code
    PaletteActionIds.CodeBlock -> Icons.Default.DataObject
    PaletteActionIds.Quote -> Icons.Default.FormatQuote
    PaletteActionIds.UnorderedList -> Icons.AutoMirrored.Filled.FormatListBulleted
    PaletteActionIds.OrderedList -> Icons.Default.FormatListNumbered
    PaletteActionIds.TaskList -> Icons.Outlined.CheckBox
    PaletteActionIds.HorizontalRule -> Icons.Default.HorizontalRule
    PaletteActionIds.Heading -> Icons.Default.Title
    PaletteActionIds.Table -> Icons.Default.TableChart
    PaletteActionIds.Image -> Icons.Default.Image
    else -> Icons.Default.Code
}
