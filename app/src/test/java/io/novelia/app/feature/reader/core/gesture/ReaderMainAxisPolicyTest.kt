package io.novelia.app.feature.reader.core.gesture

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderMainAxisPolicyTest {

    @Test
    fun `horizontal paging claims only a horizontal dominant drag`() {
        assertTrue(ReaderMainAxisPolicy.isHorizontalDominant(-20f, 12f))
        assertFalse(ReaderMainAxisPolicy.isHorizontalDominant(12f, -20f))
    }

    @Test
    fun `scroll claims a diagonal drag once its vertical component passes slop`() {
        val slop = 24f
        assertTrue(ReaderMainAxisPolicy.isVerticalScroll(-30f, slop))
        assertTrue(ReaderMainAxisPolicy.isVerticalScroll(24f, slop))
        assertTrue(ReaderMainAxisPolicy.isVerticalScroll(-16f, 16f))
        assertTrue(ReaderMainAxisPolicy.isVerticalScroll(100f, slop))
        assertFalse(ReaderMainAxisPolicy.isVerticalScroll(5f, slop))
        assertFalse(ReaderMainAxisPolicy.isVerticalScroll(0f, slop))
        assertFalse(ReaderMainAxisPolicy.isVerticalScroll(-23f, slop))
    }

    @Test
    fun `equal horizontal axes remain unclaimed`() {
        assertFalse(ReaderMainAxisPolicy.isHorizontalDominant(16f, -16f))
    }
}
