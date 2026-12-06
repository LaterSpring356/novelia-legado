package io.novelia.app.feature.reader.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderTipRowLayoutTest {

    @Test
    fun footerBottomPaddingUsesLargerInset() {
        assertEquals(24f, ReaderTipRowLayout.footerBottomPadding(6f, 24f), 0f)
        assertEquals(30f, ReaderTipRowLayout.footerBottomPadding(30f, 24f), 0f)
        assertEquals(0f, ReaderTipRowLayout.footerBottomPadding(-2f, -1f), 0f)
    }

    @Test
    fun `row extent includes full font padding instead of nominal text size`() {
        assertEquals(
            34f,
            ReaderTipRowLayout.extent(
                paddingTopPx = 4f,
                fontTopPx = -20f,
                fontBottomPx = 6f,
                paddingBottomPx = 3f,
                dividerExtentPx = 1f,
            ),
            0f,
        )
    }

    @Test
    fun `header and footer baselines keep font top and bottom inside padding`() {
        assertEquals(24f, ReaderTipRowLayout.headerBaseline(4f, -20f), 0f)
        assertEquals(91f, ReaderTipRowLayout.footerBaseline(100f, 3f, 6f), 0f)
    }
}
