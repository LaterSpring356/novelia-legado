package io.novelia.app.data.novelia

import io.novelia.app.data.novelia.WenkuGalleryFocus.Event
import io.novelia.app.data.novelia.WenkuGalleryFocus.OpenTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WenkuGalleryFocusTest {

    @Test
    fun unfocused_tapCover_focusesOnly() {
        val r = WenkuGalleryFocus.reduce(null, Event.TapCover("a1"))
        assertEquals("a1", r.focusedAsin)
        assertNull(r.open)
    }

    @Test
    fun unfocused_readBar_opensResume() {
        val r = WenkuGalleryFocus.reduce(null, Event.ReadBar)
        assertNull(r.focusedAsin)
        assertEquals(OpenTarget.Resume, r.open)
    }

    @Test
    fun focused_tapSameCover_dismissesZoom() {
        val r = WenkuGalleryFocus.reduce("a1", Event.TapCover("a1"))
        assertNull(r.focusedAsin)
        assertNull(r.open)
    }

    @Test
    fun focused_tapOtherCover_switchesFocus() {
        val r = WenkuGalleryFocus.reduce("a1", Event.TapCover("a2"))
        assertEquals("a2", r.focusedAsin)
        assertNull(r.open)
    }

    @Test
    fun focused_readBar_opensFocused() {
        val r = WenkuGalleryFocus.reduce("a1", Event.ReadBar)
        assertEquals("a1", r.focusedAsin)
        assertEquals(OpenTarget.Volume("a1"), r.open)
    }

    @Test
    fun dismiss_clearsFocus() {
        val r = WenkuGalleryFocus.reduce("a1", Event.Dismiss)
        assertNull(r.focusedAsin)
        assertNull(r.open)
    }

    @Test
    fun blankAsin_tapIsNoOp() {
        val r = WenkuGalleryFocus.reduce("a1", Event.TapCover("  "))
        assertEquals("a1", r.focusedAsin)
        assertNull(r.open)
    }
}