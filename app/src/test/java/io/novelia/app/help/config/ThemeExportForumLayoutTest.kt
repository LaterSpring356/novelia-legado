package io.novelia.app.help.config

import com.google.gson.Gson
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeExportForumLayoutTest {

    private val gson = Gson()

    @Test
    fun oldThemeJsonKeepsForumLayoutDefaults() {
        val data = gson.fromJson("""{"appTheme":"0"}""", ThemeExportData::class.java)

        assertFalse(data.showHome)
        assertTrue(data.forumTabletLayoutEnabled)
        assertEquals("auto", data.forumFeedColumnMode)
        assertEquals(4, data.forumFeedTitleMaxLines)
        assertTrue(data.forumDetailTwoPaneEnabled)
        assertEquals(840, data.forumDetailTwoPaneMinWidth)
        assertEquals(360, data.forumDetailCommentPaneWidth)
        assertEquals(960, data.forumDetailArticleMaxWidth)
    }

    @Test
    fun forumLayoutFieldsRoundTripThroughThemeJson() {
        val original = ThemeExportData(
            forumTabletLayoutEnabled = false,
            forumFeedColumnMode = "3",
            forumFeedTitleMaxLines = 6,
            forumDetailTwoPaneEnabled = false,
            forumDetailTwoPaneMinWidth = 1000,
            forumDetailCommentPaneWidth = 400,
            forumDetailArticleMaxWidth = 1080,
        )

        val restored = gson.fromJson(gson.toJson(original), ThemeExportData::class.java)

        assertEquals(original.forumTabletLayoutEnabled, restored.forumTabletLayoutEnabled)
        assertEquals(original.forumFeedColumnMode, restored.forumFeedColumnMode)
        assertEquals(original.forumFeedTitleMaxLines, restored.forumFeedTitleMaxLines)
        assertEquals(original.forumDetailTwoPaneEnabled, restored.forumDetailTwoPaneEnabled)
        assertEquals(original.forumDetailTwoPaneMinWidth, restored.forumDetailTwoPaneMinWidth)
        assertEquals(original.forumDetailCommentPaneWidth, restored.forumDetailCommentPaneWidth)
        assertEquals(original.forumDetailArticleMaxWidth, restored.forumDetailArticleMaxWidth)
    }
}