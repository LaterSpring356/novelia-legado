package io.novelia.app.feature.reader.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderBookmarkBadgeTest {
    private fun badge(bookmarked: Boolean = true, scroll: Boolean = false, size: Int = 10) =
        ReaderBookmarkBadge.create(bookmarked, scroll, 600, 100f, 30, 2f, size)

    @Test
    fun topEdgeAnchorsToBodyTopAndPreservesRibbonRatio() {
        assertEquals(ReaderBookmarkBadge(538f, 100f, 20, 40), badge())
        assertEquals(ReaderBookmarkBadge(518f, 100f, 40, 80), badge(size = 20))
    }

    @Test
    fun hiddenWithoutBookmarkInScrollModeOrAtZeroSize() {
        assertNull(badge(bookmarked = false))
        assertNull(badge(scroll = true))
        assertNull(badge(size = 0))
    }

    @Test
    fun nonPositiveSizeDoesNotCreateBadge() {
        assertNull(badge(size = -10))
    }

    @Test fun customImageVersionParticipatesInPageStateEquality() {
        val first = badge()!!.copy(imageSource = "badge.png", imageVersion = "1")
        val second = first.copy(imageVersion = "2")
        assertNotEquals(ReaderPageDecoration(bookmarkBadge = first), ReaderPageDecoration(bookmarkBadge = second))
        assertNotEquals(ReaderPageDecoration(bookmarkBadge = first), ReaderPageDecoration())
    }

    @Test
    fun configurablePositionsAndOffsetsRespectContentAndPageBounds() {
        val topStart = ReaderBookmarkBadge.create(
            hasBookmark = true,
            isScroll = false,
            pageWidthPx = 600,
            contentTopPx = 100f,
            contentRightPaddingPx = 30,
            density = 2f,
            sizeDp = 10,
            position = ReaderBookmarkBadgePosition.TOP_START,
            contentLeftPaddingPx = 20,
        )
        assertEquals(32f, topStart!!.leftPx)
        assertEquals(100f, topStart.topPx)

        val custom = ReaderBookmarkBadge.create(
            hasBookmark = true,
            isScroll = false,
            pageWidthPx = 600,
            contentTopPx = 100f,
            contentRightPaddingPx = 30,
            density = 2f,
            sizeDp = 10,
            position = ReaderBookmarkBadgePosition.CUSTOM,
            contentLeftPaddingPx = 20,
            offsetXDp = 50,
            offsetYDp = -10,
            pageHeightPx = 400,
        )
        assertEquals(120f, custom!!.leftPx)
        assertEquals(80f, custom.topPx)

        val clamped = ReaderBookmarkBadge.create(
            hasBookmark = true,
            isScroll = false,
            pageWidthPx = 600,
            contentTopPx = 100f,
            contentRightPaddingPx = 30,
            density = 2f,
            sizeDp = 10,
            position = ReaderBookmarkBadgePosition.CUSTOM,
            offsetXDp = 1000,
            offsetYDp = 1000,
            pageHeightPx = 400,
        )
        assertEquals(580f, clamped!!.leftPx)
        assertEquals(360f, clamped.topPx)
    }
}
