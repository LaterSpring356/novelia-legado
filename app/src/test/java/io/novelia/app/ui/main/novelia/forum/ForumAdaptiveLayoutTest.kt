package io.novelia.app.ui.main.novelia.forum

import io.novelia.app.ui.config.forumConfig.ForumFeedColumnMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForumAdaptiveLayoutTest {

    @Test
    fun autoColumnsFollowAvailableContentWidth() {
        assertEquals(1, columns(599f, ForumFeedColumnMode.Auto))
        assertEquals(2, columns(600f, ForumFeedColumnMode.Auto))
        assertEquals(2, columns(1199f, ForumFeedColumnMode.Auto))
        assertEquals(3, columns(1200f, ForumFeedColumnMode.Auto))
    }

    @Test
    fun nonTabletOrDisabledLayoutAlwaysUsesOneColumn() {
        assertEquals(
            1,
            forumFeedColumnCount(
                availableWidthDp = 1600f,
                isTabletLayout = false,
                layoutEnabled = true,
                mode = ForumFeedColumnMode.FixedThree,
            ),
        )
        assertEquals(
            1,
            forumFeedColumnCount(
                availableWidthDp = 1600f,
                isTabletLayout = true,
                layoutEnabled = false,
                mode = ForumFeedColumnMode.FixedThree,
            ),
        )
    }

    @Test
    fun fixedColumnsDegradeWhenCardsWouldBecomeTooNarrow() {
        assertEquals(1, columns(560f, ForumFeedColumnMode.FixedTwo))
        assertEquals(2, columns(590f, ForumFeedColumnMode.FixedTwo))
        assertEquals(2, columns(860f, ForumFeedColumnMode.FixedThree))
        assertEquals(3, columns(900f, ForumFeedColumnMode.FixedThree))
    }

    @Test
    fun splitLayoutHonorsSwitchAndMinimumWidth() {
        assertFalse(split(839f, minWidthDp = 840))
        assertTrue(split(840f, minWidthDp = 840))
        assertTrue(split(720f, minWidthDp = 720))
        assertFalse(
            shouldUseForumSplitLayout(
                windowWidthDp = 1000f,
                isTabletLayout = false,
                layoutEnabled = true,
                splitEnabled = true,
                minWidthDp = 840,
            ),
        )
        assertFalse(
            shouldUseForumSplitLayout(
                windowWidthDp = 1000f,
                isTabletLayout = true,
                layoutEnabled = true,
                splitEnabled = false,
                minWidthDp = 840,
            ),
        )
    }

    @Test
    fun commentPaneShrinksBeforeArticleBecomesUnreadable() {
        assertEquals(400f, resolveCommentPaneWidth(1200f, 400), 0.01f)
        assertEquals(336f, resolveCommentPaneWidth(720f, 400), 0.01f)
    }

    @Test
    fun articleReadableWidthIsCappedByPreferenceAndPane() {
        assertEquals(960f, resolveArticleMaxWidth(1200f, 960), 0.01f)
        assertEquals(720f, resolveArticleMaxWidth(720f, 960), 0.01f)
        assertEquals(1080f, resolveArticleMaxWidth(1400f, 1200), 0.01f)
    }

    private fun columns(widthDp: Float, mode: ForumFeedColumnMode): Int =
        forumFeedColumnCount(
            availableWidthDp = widthDp,
            isTabletLayout = true,
            layoutEnabled = true,
            mode = mode,
        )

    private fun split(widthDp: Float, minWidthDp: Int): Boolean =
        shouldUseForumSplitLayout(
            windowWidthDp = widthDp,
            isTabletLayout = true,
            layoutEnabled = true,
            splitEnabled = true,
            minWidthDp = minWidthDp,
        )
}