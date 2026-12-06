package io.novelia.app.feature.reader.core.transition

import io.novelia.app.constant.PageAnim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderParallaxTransitionTest {

    @Test
    fun `page anim 8 maps to parallax without shifting legacy values`() {
        assertEquals(8, PageAnim.parallaxPageAnim)
        assertEquals(ReaderTransitionMode.PARALLAX, ReaderTransitionMode.fromPageAnim(8))
        assertEquals(ReaderTransitionMode.COVER, ReaderTransitionMode.fromPageAnim(0))
        assertEquals(ReaderTransitionMode.NONE, ReaderTransitionMode.fromPageAnim(5))
    }

    @Test
    fun `next page moves its lower sheet by twenty two percent`() {
        val transforms = ReaderPageTransition(
            direction = ReaderTurnDirection.NEXT,
            offsetPx = -400f,
            pageExtentPx = 800f,
            dragging = true,
        ).transforms(ReaderTransitionMode.PARALLAX)

        assertEquals(-400f, transforms.current.translationX, 0f)
        assertEquals(88f, requireNotNull(transforms.next).translationX, .001f)
        assertTrue(transforms.currentOnTop)
        assertNull(transforms.previous)
    }

    @Test
    fun `previous page moves its lower sheet by twenty two percent`() {
        val transforms = ReaderPageTransition(
            direction = ReaderTurnDirection.PREVIOUS,
            offsetPx = 400f,
            pageExtentPx = 800f,
            dragging = true,
        ).transforms(ReaderTransitionMode.PARALLAX)

        assertEquals(88f, transforms.current.translationX, .001f)
        assertEquals(-400f, requireNotNull(transforms.previous).translationX, 0f)
        assertFalse(transforms.currentOnTop)
        assertNull(transforms.next)
    }

    @Test
    fun `parallax endpoints leave exactly one whole page visible`() {
        val start = ReaderPageTransition(
            direction = ReaderTurnDirection.NEXT,
            pageExtentPx = 800f,
            dragging = true,
        ).transforms(ReaderTransitionMode.PARALLAX)
        assertEquals(176f, requireNotNull(start.next).translationX, .001f)

        val end = ReaderPageTransition(
            direction = ReaderTurnDirection.NEXT,
            offsetPx = -800f,
            pageExtentPx = 800f,
            dragging = true,
        ).transforms(ReaderTransitionMode.PARALLAX)
        assertEquals(-800f, end.current.translationX, 0f)
        assertEquals(0f, requireNotNull(end.next).translationX, 0f)
    }

    @Test
    fun `shadow fades at the visible endpoints`() {
        assertEquals(18f, ReaderParallaxPolicy.shadowWidthDp, 0f)
        assertEquals(0x55000000, ReaderParallaxPolicy.shadowColorArgb)
        assertEquals(0f, ReaderParallaxPolicy.shadowFade(ReaderTurnDirection.NEXT, 1f, 800f, 18f), 0f)
        assertEquals(0f, ReaderParallaxPolicy.shadowFade(ReaderTurnDirection.PREVIOUS, 0f, 800f, 18f), 0f)
        assertEquals(1f, ReaderParallaxPolicy.shadowFade(ReaderTurnDirection.NEXT, .5f, 800f, 18f), 0f)
        assertEquals(.5f, ReaderParallaxPolicy.shadowFade(ReaderTurnDirection.NEXT, .99f, 900f, 18f), .00001f)
        assertEquals(.5f, ReaderParallaxPolicy.shadowFade(ReaderTurnDirection.PREVIOUS, .01f, 900f, 18f), .00001f)
    }

    @Test
    fun `parallax keeps distance scaled turn duration`() {
        val speed = ReaderPageTurnSpeed.MODERATE.baseDurationMillis
        assertEquals(
            speed,
            ReaderPageTransitionPolicy.settleDurationMillis(
                ReaderTransitionMode.PARALLAX, 0f, -800f, 800f, speed,
            ),
        )
        assertEquals(
            speed / 2,
            ReaderPageTransitionPolicy.settleDurationMillis(
                ReaderTransitionMode.PARALLAX, -400f, -800f, 800f, speed,
            ),
        )
    }
}
