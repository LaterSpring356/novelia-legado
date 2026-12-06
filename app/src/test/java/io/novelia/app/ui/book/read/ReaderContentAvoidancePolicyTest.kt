// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.read

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderContentAvoidancePolicyTest {

    private val insets = ReaderContentAvoidancePolicy.SystemBarInsets(
        statusBarTopPx = 72,
        navigationBarBottomPx = 48,
        cutoutLeftPx = 11,
        cutoutTopPx = 13,
        cutoutRightPx = 17,
        cutoutBottomPx = 19,
    )

    @Test
    fun visibleSystemBarsReserveTheirFullInsets() {
        val padding = ReaderContentAvoidancePolicy.padding(
            insets = insets,
            hideStatusBar = false,
            hideNavigationBar = false,
            paddingDisplayCutouts = false,
            inMultiWindow = false,
        )

        assertEquals(0, padding.left)
        assertEquals(72, padding.top)
        assertEquals(0, padding.right)
        assertEquals(48, padding.bottom)
    }

    @Test
    fun hiddenBarsFollowTheLegacyViewPlaceholderRules() {
        val withoutCutoutPadding = ReaderContentAvoidancePolicy.padding(
            insets = insets,
            hideStatusBar = true,
            hideNavigationBar = true,
            paddingDisplayCutouts = false,
            inMultiWindow = false,
        )
        assertEquals(0, withoutCutoutPadding.top)
        assertEquals(0, withoutCutoutPadding.bottom)

        val multiWindowWithoutCutoutPadding = ReaderContentAvoidancePolicy.padding(
            insets = insets,
            hideStatusBar = false,
            hideNavigationBar = false,
            paddingDisplayCutouts = false,
            inMultiWindow = true,
        )
        assertEquals(0, multiWindowWithoutCutoutPadding.top)
        assertEquals(0, multiWindowWithoutCutoutPadding.bottom)
    }

    @Test
    fun cutoutsFillWhenTheirPaddingOptionIsEnabled() {
        val visibleBars = ReaderContentAvoidancePolicy.padding(
            insets = insets,
            hideStatusBar = false,
            hideNavigationBar = false,
            paddingDisplayCutouts = true,
            inMultiWindow = false,
        )
        assertEquals(11, visibleBars.left)
        assertEquals(72, visibleBars.top)
        assertEquals(17, visibleBars.right)
        assertEquals(67, visibleBars.bottom)

        val hiddenBars = ReaderContentAvoidancePolicy.padding(
            insets = insets,
            hideStatusBar = true,
            hideNavigationBar = true,
            paddingDisplayCutouts = true,
            inMultiWindow = false,
        )
        assertEquals(11, hiddenBars.left)
        assertEquals(13, hiddenBars.top)
        assertEquals(17, hiddenBars.right)
        assertEquals(19, hiddenBars.bottom)
    }
}
