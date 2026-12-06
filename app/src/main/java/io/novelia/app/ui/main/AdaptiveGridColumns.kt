// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main

import kotlin.math.floor

internal const val AdaptiveGridSpacingDp = 8f

/**
 * User configuration is the maximum; the current pane width decides what actually fits.
 */
internal fun constrainGridColumns(
    configuredColumns: Int,
    availableWidthDp: Float,
    minCellWidthDp: Float,
    spacingDp: Float = AdaptiveGridSpacingDp,
): Int {
    val configured = configuredColumns.coerceAtLeast(1)
    val width = availableWidthDp.coerceAtLeast(1f)
    val minimum = minCellWidthDp.coerceAtLeast(1f)
    val spacing = spacingDp.coerceAtLeast(0f)
    val fitting = floor((width + spacing) / (minimum + spacing))
        .toInt()
        .coerceAtLeast(1)
    return configured.coerceAtMost(fitting)
}
