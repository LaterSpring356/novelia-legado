// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.widget.components.bottombar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.novelia.app.ui.theme.LegadoTheme

internal object SplitPaneBottomBarDefaults {
    // Match the flat detail action row: 48dp primary action + 10dp top/bottom breathing room.
    val ContentHeight = 68.dp
    val DividerHeight = 0.5.dp
}

/**
 * Shared dock for split-pane bottom chrome. The pane host already ends above the system
 * navigation bar, so adding navigationBarsPadding here would double-count that inset.
 */
@Composable
internal fun SplitPaneBottomBarDock(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = LegadoTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SplitPaneBottomBarDefaults.DividerHeight)
                    .background(LegadoTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SplitPaneBottomBarDefaults.ContentHeight),
                contentAlignment = Alignment.Center,
                content = content,
            )
        }
    }
}
