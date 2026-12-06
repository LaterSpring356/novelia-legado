package io.novelia.app.ui.main.novelia.forum

import io.novelia.app.domain.novelia.ForumArticle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForumScrollAnchorTest {

    private val items = listOf(
        ForumArticle(id = "a", title = "A"),
        ForumArticle(id = "b", title = "B"),
        ForumArticle(id = "c", title = "C"),
    )

    @Test
    fun `first visible article ignores footer and later lanes`() {
        assertEquals("b", resolveForumFirstVisibleArticleId(items, listOf(4, 2, 1)))
        assertNull(resolveForumFirstVisibleArticleId(items, listOf(3, 4)))
    }

    @Test
    fun `anchor resolves against refreshed items`() {
        assertEquals(1, resolveForumArticleIndex(items, "b"))
        assertNull(resolveForumArticleIndex(items, "removed"))
        assertNull(resolveForumArticleIndex(items, null))
    }
}
