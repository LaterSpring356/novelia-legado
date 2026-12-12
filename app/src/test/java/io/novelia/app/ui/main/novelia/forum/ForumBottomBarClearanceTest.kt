// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main.novelia.forum

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForumBottomBarClearanceTest {

    @Test
    fun engineBackdropBehindBarsNeedsClearanceOnPhone() {
        assertTrue(
            needsForumBottomBarClearance(
                isTabletLayout = false,
                pagerBottomTabsVisible = false,
                contentDrawsBehindBars = true,
                useFloatingBottomBar = false,
            ),
        )
    }

    @Test
    fun floatingBottomBarNeedsClearanceOnPhone() {
        assertTrue(
            needsForumBottomBarClearance(
                isTabletLayout = false,
                pagerBottomTabsVisible = false,
                contentDrawsBehindBars = false,
                useFloatingBottomBar = true,
            ),
        )
    }

    @Test
    fun visiblePagerBottomTabsOwnTheirInset() {
        assertFalse(
            needsForumBottomBarClearance(
                isTabletLayout = false,
                pagerBottomTabsVisible = true,
                contentDrawsBehindBars = true,
                useFloatingBottomBar = true,
            ),
        )
    }

    @Test
    fun hiddenOrDisabledPagerBottomTabsStillNeedClearanceOverFloatingBar() {
        assertTrue(
            needsForumBottomBarClearance(
                isTabletLayout = false,
                pagerBottomTabsVisible = false,
                contentDrawsBehindBars = true,
                useFloatingBottomBar = true,
            ),
        )
    }

    @Test
    fun railLayoutDoesNotAddPhoneBottomClearance() {
        assertFalse(
            needsForumBottomBarClearance(
                isTabletLayout = true,
                pagerBottomTabsVisible = false,
                contentDrawsBehindBars = true,
                useFloatingBottomBar = true,
            ),
        )
    }

    @Test
    fun normalBottomBarUsesScaffoldPadding() {
        assertFalse(
            needsForumBottomBarClearance(
                isTabletLayout = false,
                pagerBottomTabsVisible = false,
                contentDrawsBehindBars = false,
                useFloatingBottomBar = false,
            ),
        )
    }
}
