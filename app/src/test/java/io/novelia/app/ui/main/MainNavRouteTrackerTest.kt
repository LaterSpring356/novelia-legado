package io.novelia.app.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MainNavRouteTrackerTest {

    private val parent = MainRouteBookInfo(
        name = "book",
        author = "author",
        bookUrl = "book-url",
    )

    @Test
    fun `result is retained while parent remains in back stack`() {
        val tracker = MainNavRouteTracker()
        val child = MainRouteHome

        tracker.onBackStackChanged(listOf(parent, child))
        tracker.reportBookPageResult(parent, BookPageResult.InfoEdited)

        assertEquals(
            BookPageResult.InfoEdited,
            tracker.bookPageResults.value[parent],
        )
    }

    @Test
    fun `taking result consumes it once`() {
        val tracker = MainNavRouteTracker()
        tracker.reportBookPageResult(
            parent,
            BookPageResult.ChapterSelected(index = 3, position = 12),
        )

        assertEquals(
            BookPageResult.ChapterSelected(index = 3, position = 12),
            tracker.takeBookPageResult(parent),
        )
        assertNull(tracker.takeBookPageResult(parent))
        assertNull(tracker.bookPageResults.value[parent])
    }

    @Test
    fun `result is removed when parent leaves back stack`() {
        val tracker = MainNavRouteTracker()
        tracker.onBackStackChanged(listOf(MainRouteHome, parent))
        tracker.reportBookPageResult(parent, BookPageResult.RulesChanged)

        tracker.onBackStackChanged(listOf(MainRouteHome))

        assertNull(tracker.bookPageResults.value[parent])
    }

    @Test
    fun `latest result for the same parent wins`() {
        val tracker = MainNavRouteTracker()
        tracker.reportBookPageResult(parent, BookPageResult.InfoEdited)
        tracker.reportBookPageResult(
            parent,
            BookPageResult.TxtTocRuleChosen("chapter-[0-9]+"),
        )

        assertEquals(
            BookPageResult.TxtTocRuleChosen("chapter-[0-9]+"),
            tracker.takeBookPageResult(parent),
        )
    }

    @Test
    fun `current route follows back stack`() {
        val tracker = MainNavRouteTracker()
        tracker.onBackStackChanged(listOf(MainRouteHome))
        assertEquals(MainRouteHome, tracker.currentRoute)

        tracker.onBackStackChanged(listOf(MainRouteHome, parent))
        assertEquals(parent, tracker.currentRoute)
    }
}
