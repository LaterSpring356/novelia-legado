// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.main.pager

import io.novelia.app.ui.theme.ComposeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainPagerChromeTest {

    @Test
    fun shellModeIsOnlyOxygenPagerWhenExplicitlyEnabled() {
        assertEquals(
            MainShellChromeMode.OxygenPager,
            resolveMainShellChromeMode(ComposeEngine.Oxygen, usePagerTopBar = true),
        )
        assertEquals(
            MainShellChromeMode.Normal,
            resolveMainShellChromeMode(ComposeEngine.Oxygen, usePagerTopBar = false),
        )
        listOf(
            ComposeEngine.Material,
            ComposeEngine.Miuix,
            ComposeEngine.Mochi,
            ComposeEngine.Coui,
        ).forEach { engine ->
            assertEquals(
                MainShellChromeMode.Normal,
                resolveMainShellChromeMode(engine, usePagerTopBar = true),
            )
        }
    }

    @Test
    fun hostRegistersUpdatesAndRemovesPageChrome() {
        val host = MainPagerTopBarHost()
        val first = MainPagerPageChrome(
            subtitle = "first",
            actions = {},
            bottomContent = {},
        )
        val second = MainPagerPageChrome(
            subtitle = "second",
            actions = {},
            bottomContent = {},
        )

        host.update(2, first)
        assertEquals(first, host.pages[2])

        host.update(2, second)
        assertEquals(second, host.pages[2])

        host.remove(2)
        assertFalse(host.pages.containsKey(2))
    }

    @Test
    fun bottomBarStateCollapsesOnUpwardScrollAndReveals() {
        val state = MainPagerBottomBarState()

        state.onScroll(-3f)
        assertTrue(state.hidden)

        state.onScroll(3f)
        assertFalse(state.hidden)

        state.onScroll(-3f)
        assertTrue(state.hidden)

        state.reveal()
        assertFalse(state.hidden)
    }

    @Test
    fun bottomBarStateIgnoresSubThresholdJitter() {
        val state = MainPagerBottomBarState()

        state.onScroll(-1.5f)
        assertFalse(state.hidden)
        state.onScroll(1.5f)
        assertFalse(state.hidden)
    }
}
