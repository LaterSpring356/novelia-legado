package io.novelia.app.ui.book.info

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookInfoAdaptiveLayoutTest {

    @Test
    fun splitRequiresTabletModeCommentsAndExpandedWidth() {
        assertFalse(shouldUseBookInfoSplitLayout(1280f, isTabletLayout = false, hasComments = true))
        assertFalse(shouldUseBookInfoSplitLayout(1280f, isTabletLayout = true, hasComments = false))
        assertFalse(shouldUseBookInfoSplitLayout(839f, isTabletLayout = true, hasComments = true))
        assertTrue(shouldUseBookInfoSplitLayout(840f, isTabletLayout = true, hasComments = true))
    }

    @Test
    fun outerDetailPaneNeverNestsACommentsSidebar() {
        assertFalse(
            shouldUseBookInfoSplitLayout(
                availableWidthDp = 860f,
                isTabletLayout = true,
                hasComments = true,
                hostedInOuterPane = true,
            ),
        )
        assertTrue(
            shouldUseBookInfoSplitLayout(
                availableWidthDp = 860f,
                isTabletLayout = true,
                hasComments = true,
                hostedInOuterPane = false,
            ),
        )
    }

    @Test
    fun commentsPaneUsesStandardWidthWhenThereIsRoom() {
        assertEquals(360f, resolveBookInfoCommentsPaneWidth(1280f), 0.01f)
        assertEquals(360f, resolveBookInfoCommentsPaneWidth(840f), 0.01f)
        assertEquals(360f, resolveBookInfoCommentsPaneWidth(860f), 0.01f)
    }

    @Test
    fun webBottomBarTracksPrimaryPaneOnlyOnTablets() {
        assertNull(
            resolveBookInfoWebBottomBarWidthDp(
                availableWidthDp = 1280f,
                isTabletLayout = false,
                splitLayout = false,
                commentsPaneWidthDp = 360f,
            )
        )
        assertEquals(
            816f,
            resolveBookInfoWebBottomBarWidthDp(
                availableWidthDp = 816f,
                isTabletLayout = true,
                splitLayout = false,
                commentsPaneWidthDp = 360f,
            )!!,
            0.01f,
        )
        assertEquals(
            408f,
            resolveBookInfoWebBottomBarWidthDp(
                availableWidthDp = 840f,
                isTabletLayout = true,
                splitLayout = true,
                commentsPaneWidthDp = 360f,
            )!!,
            0.01f,
        )
        assertEquals(
            600f,
            resolveBookInfoWebBottomBarWidthDp(
                availableWidthDp = 1280f,
                isTabletLayout = true,
                splitLayout = false,
                commentsPaneWidthDp = 360f,
            )!!,
            0.01f,
        )
        assertEquals(
            848f,
            resolveBookInfoWebBottomBarWidthDp(
                availableWidthDp = 1280f,
                isTabletLayout = true,
                splitLayout = true,
                commentsPaneWidthDp = 360f,
            )!!,
            0.01f,
        )
        assertEquals(
            960f,
            resolveBookInfoWebBottomBarWidthDp(
                availableWidthDp = 1600f,
                isTabletLayout = true,
                splitLayout = true,
                commentsPaneWidthDp = 360f,
            )!!,
            0.01f,
        )
        assertEquals(
            600f,
            resolveBookInfoWebBottomBarWidthDp(
                availableWidthDp = 860f,
                isTabletLayout = true,
                splitLayout = false,
                commentsPaneWidthDp = 360f,
            )!!,
            0.01f,
        )
    }

    @Test
    fun webBottomBarStartsAtTheRenderedPageLeftEdge() {
        assertEquals(
            24f,
            resolveBookInfoWebBottomBarStartPaddingDp(
                availableWidthDp = 1280f,
                isTabletLayout = true,
                splitLayout = true,
                commentsPaneWidthDp = 360f,
            ),
            0.01f,
        )
        assertEquals(
            0f,
            resolveBookInfoWebBottomBarStartPaddingDp(
                availableWidthDp = 816f,
                isTabletLayout = true,
                splitLayout = false,
                commentsPaneWidthDp = 360f,
            ),
            0.01f,
        )
        assertEquals(
            128f,
            resolveBookInfoWebBottomBarStartPaddingDp(
                availableWidthDp = 1600f,
                isTabletLayout = true,
                splitLayout = true,
                commentsPaneWidthDp = 360f,
            ),
            0.01f,
        )
        assertEquals(
            320f,
            resolveBookInfoWebBottomBarStartPaddingDp(
                availableWidthDp = 1600f,
                isTabletLayout = true,
                splitLayout = false,
                commentsPaneWidthDp = 360f,
            ),
            0.01f,
        )
    }

    @Test
    fun outerDetailPaneOffsetsTheGlobalBottomBarStart() {
        assertEquals(
            444f,
            resolveBookInfoWebBottomBarStartPaddingDp(
                availableWidthDp = 860f,
                isTabletLayout = true,
                splitLayout = false,
                commentsPaneWidthDp = 360f,
                paneLeftDp = 420f,
            ),
            0.01f,
        )
    }

    @Test
    fun webBottomContentClearsTheCapsuleAndNavigationBar() {
        assertEquals(
            128f,
            resolveBookInfoWebBottomContentClearanceDp(navigationBarsBottomDp = 0f),
            0.01f,
        )
        assertEquals(
            128f,
            resolveBookInfoWebBottomContentClearanceDp(navigationBarsBottomDp = 24f),
            0.01f,
        )
        assertEquals(
            140f,
            resolveBookInfoWebBottomContentClearanceDp(navigationBarsBottomDp = 48f),
            0.01f,
        )
    }

    @Test
    fun commentsPaneShrinksBeforePrimaryPaneBecomesTooNarrow() {
        assertEquals(336f, resolveBookInfoCommentsPaneWidth(720f), 0.01f)
        assertEquals(280f, resolveBookInfoCommentsPaneWidth(600f), 0.01f)
    }
    @Test
    fun splitPaneBottomBarUsesPaneLocalPresentation() {
        assertEquals(
            BookInfoWebBottomBarPresentation.Docked,
            resolveBookInfoWebBottomBarPresentation(useFloatingBottomBar = false, splitPane = true),
        )
        assertEquals(
            BookInfoWebBottomBarPresentation.Floating,
            resolveBookInfoWebBottomBarPresentation(useFloatingBottomBar = true, splitPane = true),
        )
        assertEquals(
            BookInfoWebBottomBarPresentation.Flat,
            resolveBookInfoWebBottomBarPresentation(useFloatingBottomBar = false, splitPane = false),
        )
        assertEquals(
            BookInfoWebBottomBarPresentation.Floating,
            resolveBookInfoWebBottomBarPresentation(useFloatingBottomBar = true, splitPane = false),
        )
    }

    @Test
    fun splitActionsCompactOnlyInsideNarrowDetailPane() {
        assertTrue(useCompactBookInfoSplitActions(splitPane = true, availableWidthDp = 420f))
        assertFalse(useCompactBookInfoSplitActions(splitPane = true, availableWidthDp = 480f))
        assertFalse(useCompactBookInfoSplitActions(splitPane = false, availableWidthDp = 420f))
    }

}