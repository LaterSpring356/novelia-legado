package io.novelia.app.ui.main.novelia.forum.markdown

import org.junit.Assert.assertEquals
import org.junit.Test

class ForumMarkdownUrlTest {

    @Test
    fun `resolves absolute and relative forum urls`() {
        assertEquals(
            "https://example.com/a",
            resolveForumMarkdownUrl("https://example.com/a"),
        )
        assertEquals(
            "https://forum.novelia.cc/forum/1",
            resolveForumMarkdownUrl("/forum/1"),
        )
        assertEquals(
            "https://forum.novelia.cc/p/380",
            resolveForumMarkdownUrl("/p/380"),
        )
        assertEquals(
            "https://forum.novelia.cc/c/novel",
            resolveForumMarkdownUrl("/c/novel"),
        )
        assertEquals(
            "https://cdn.example.com/x.png",
            resolveForumMarkdownUrl("//cdn.example.com/x.png"),
        )
        assertEquals(
            "https://example.com",
            resolveForumMarkdownUrl("example.com"),
        )
        assertEquals("mailto:a@b.com", resolveForumMarkdownUrl("mailto:a@b.com"))
        assertEquals("", resolveForumMarkdownUrl("#section"))
        assertEquals("", resolveForumMarkdownUrl("   "))
    }

    @Test
    fun `recognizes image extensions used by forum posts`() {
        val imageUrl = "https://p.sda1.dev/34/cfa1fb130d83df1183d0ed07eb26217d/image.png"
        assertEquals("![]($imageUrl)", resolveForumMarkdownImages("!$imageUrl"))
        assertEquals("![]($imageUrl)", resolveForumMarkdownImages(imageUrl))
        assertEquals("[图片]($imageUrl)", resolveForumMarkdownImages("[图片]($imageUrl)"))
        assertEquals("![封面]($imageUrl)", resolveForumMarkdownImages("![封面]($imageUrl)"))
    }

    @Test
    fun `joins wrapped bang image urls from forum posts`() {
        val imageUrl = "https://p.sda1.dev/34/cfa1fb130d83df1183d0ed07eb26217d/image.png"
        val wrapped = """
            !https://p.sda1.dev/34
            /cfa1fb130d83df1183d0ed07eb26217d
            /image.png
        """.trimIndent()
        assertEquals("![]($imageUrl)", resolveForumMarkdownImages(wrapped))
    }

    @Test
    fun `does not rewrite private image hosts`() {
        assertEquals(
            "![](http://127.0.0.1/a.png)",
            resolveForumMarkdownImages("![](http://127.0.0.1/a.png)"),
        )
        assertEquals(
            "http://192.168.0.5/a.png",
            resolveForumMarkdownImages("http://192.168.0.5/a.png"),
        )
    }
}
