package io.novelia.app.ui.widget.components.tabRow

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.core.snap
import androidx.compose.foundation.focusable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.text.AppText
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiSegmentedControl

@Composable
fun CardTabRow(
    tabTitles: List<String>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LegadoTheme.composeEngine == ComposeEngine.Coui && ThemeResolver.isCouiSupported()) {
        AppCouiTabRow(
            titles = tabTitles,
            selectedTabIndex = selectedTabIndex,
            onTabSelected = onTabSelected,
            modifier = modifier,
            scrollable = false,
        )
        return
    }

    if (LegadoTheme.composeEngine == ComposeEngine.Mochi && tabTitles.isNotEmpty()) {
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val lastIndex = tabTitles.lastIndex
        val visualIndex = if (rtl) lastIndex - selectedTabIndex else selectedTabIndex
        val titles = remember(tabTitles, rtl) {
            (if (rtl) tabTitles.asReversed() else tabTitles).toImmutableList()
        }
        MochiSegmentedControl(
            selectedIndex = visualIndex,
            onSelect = { onTabSelected(if (rtl) lastIndex - it else it) },
            items = titles,
            modifier = modifier
                .fillMaxWidth()
                .selectableGroup()
                .onKeyEvent { event ->
                    val next = when (event.key) {
                        Key.DirectionLeft -> visualIndex - 1
                        Key.DirectionRight -> visualIndex + 1
                        Key.MoveHome -> if (rtl) lastIndex else 0
                        Key.MoveEnd -> if (rtl) 0 else lastIndex
                        else -> return@onKeyEvent false
                    }.coerceIn(0, lastIndex)
                    if (event.type == KeyEventType.KeyDown && next != visualIndex) {
                        onTabSelected(if (rtl) lastIndex - next else next)
                    }
                    true
                }
                .focusable(),
        )
        return
    }

    var lastSelectedTabIndex by remember { mutableIntStateOf(selectedTabIndex) }
    val isSelectionChanged = selectedTabIndex != lastSelectedTabIndex

    SideEffect {
        lastSelectedTabIndex = selectedTabIndex
    }

    val animSpec = if (isSelectionChanged) tween<Color>(durationMillis = 200) else snap()

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tabTitles.forEachIndexed { index, title ->
            val selected = selectedTabIndex == index
            val containerColor by animateColorAsState(
                targetValue = if (selected) {
                    LegadoTheme.colorScheme.secondaryContainer
                } else {
                    LegadoTheme.colorScheme.surfaceContainerLow
                },
                animationSpec = animSpec,
                label = "tabColor",
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) {
                    LegadoTheme.colorScheme.onSecondaryContainer
                } else {
                    LegadoTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = animSpec,
                label = "tabContentColor",
            )

            NormalCard(
                onClick = { onTabSelected(index) },
                modifier = Modifier.weight(1f),
                containerColor = containerColor,
                contentColor = contentColor,
                cornerRadius = 12.dp
            ) {
                AppText(
                    text = title,
                    style = LegadoTheme.typography.labelMediumEmphasized,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = contentColor,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                        .align(Alignment.CenterHorizontally),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

