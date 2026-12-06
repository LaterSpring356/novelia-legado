// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.widget.components.topbar

import org.junit.Assert.assertEquals
import org.junit.Test

class TopBarButtonStyleTest {
    @Test
    fun defaultsToTonalForMissingOrUnknownValues() {
        assertEquals(TopBarButtonStyle.Tonal, TopBarButtonStyle.fromStorage(null))
        assertEquals(TopBarButtonStyle.Tonal, TopBarButtonStyle.fromStorage("unknown"))
    }

    @Test
    fun mapsStoredStyleValues() {
        assertEquals(TopBarButtonStyle.Plain, TopBarButtonStyle.fromStorage("plain"))
        assertEquals(TopBarButtonStyle.Tonal, TopBarButtonStyle.fromStorage("tonal"))
        assertEquals(TopBarButtonStyle.Outlined, TopBarButtonStyle.fromStorage("outlined"))
        assertEquals(TopBarButtonStyle.SemiTransparent, TopBarButtonStyle.fromStorage("glass"))
        assertEquals(TopBarButtonStyle.LiquidGlass, TopBarButtonStyle.fromStorage("liquid"))
    }
}
