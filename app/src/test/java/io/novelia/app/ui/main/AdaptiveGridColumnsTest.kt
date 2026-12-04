// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main

import org.junit.Assert.assertEquals
import org.junit.Test

class AdaptiveGridColumnsTest {
    @Test
    fun configuredColumnsRemainTheMaximumOnAStablePane() {
        assertEquals(3, constrainGridColumns(7, availableWidthDp = 404f, minCellWidthDp = 128f))
        assertEquals(2, constrainGridColumns(7, availableWidthDp = 344f, minCellWidthDp = 128f))
        assertEquals(7, constrainGridColumns(7, availableWidthDp = 1184f, minCellWidthDp = 128f))
    }

    @Test
    fun constrainedColumnsNeverDropBelowOne() {
        assertEquals(1, constrainGridColumns(7, availableWidthDp = 80f, minCellWidthDp = 128f))
        assertEquals(1, constrainGridColumns(0, availableWidthDp = 404f, minCellWidthDp = 128f))
    }
}
