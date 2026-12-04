package io.novelia.app.ui.book.info

import io.novelia.app.ui.main.resolveMultiPaneEnabled
import io.novelia.app.ui.main.resolveUseRail
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabletInterfaceModeTest {

    @Test
    fun tabletInterfaceModesResolveConsistently() {
        assertFalse(resolveUseRail("always", 400f, 800f))
        assertTrue(resolveUseRail("always", 600f, 800f))
        assertTrue(resolveUseRail("auto", 600f, 800f))
        assertFalse(resolveUseRail("auto", 599f, 800f))
        assertFalse(resolveUseRail("landscape", 800f, 1000f))
        assertTrue(resolveUseRail("landscape", 1000f, 800f))
        assertFalse(resolveUseRail("landscape", 800f, 1000f))
        assertFalse(resolveUseRail("off", 1000f, 800f))
        assertFalse(resolveUseRail("always", 500f, 800f, navigationRailWidth = 220f))
        assertTrue(resolveUseRail("always", 600f, 800f, navigationRailWidth = 220f))
    }

    @Test
    fun multiPaneModesUseCurrentWindowBreakpoints() {
        assertTrue(resolveMultiPaneEnabled("auto", 840f, 800f))
        assertFalse(resolveMultiPaneEnabled("auto", 839f, 800f))
        assertTrue(resolveMultiPaneEnabled("landscape", 840f, 800f))
        assertFalse(resolveMultiPaneEnabled("landscape", 840f, 1000f))
        assertTrue(resolveMultiPaneEnabled("always", 744f, 800f))
        assertFalse(resolveMultiPaneEnabled("always", 743f, 800f))
        assertFalse(resolveMultiPaneEnabled("off", 1600f, 1000f))
    }
}
