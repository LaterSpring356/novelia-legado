package io.novelia.app.ui.main

import org.junit.Test
import org.junit.Assert.assertEquals

class MainRouteTest {

    @Test
    fun `forum routes retain target identity`() {
        assertEquals("42", MainRouteNoveliaForumArticle("42").articleId)
        assertEquals("42", MainRouteNoveliaForumEditor(articleId = "42").articleId)
    }
}
