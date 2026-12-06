package io.novelia.app.ui.main.novelia.forum.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoveliaMarkdownSegmentsTest {


    @Test
    fun `decodes html non breaking space entities`() {
        val normalized = normalizeForumMarkdownWhitespaceEntities(
            "前文&nbsp;后文\n&#160;\n&#xA0;",
        )

        assertEquals("前文 后文\n \n ", normalized)
        assertTrue(normalized.indexOf("&nbsp;") < 0)
    }

    @Test
    fun `segments never expose non breaking space entities as text`() {
        val markdown = "## 入站须知\n\n&nbsp;\n\n正文&#160;续文"
        val body = splitNoveliaMarkdownSegments(markdown).single() as NoveliaMarkdownSegment.Body

        assertTrue(body.markdown.indexOf("&nbsp;") < 0)
        assertTrue(body.markdown.indexOf("&#160;") < 0)
        assertTrue(body.markdown.contains("正文 续文"))
    }

    @Test
    fun `parses self-closing star line like website toolbar`() {
        val segments = splitNoveliaMarkdownSegments(
            """
            ::: star 4
            女主依存於男主
            """.trimIndent(),
        )
        assertEquals(2, segments.size)
        assertEquals(NoveliaMarkdownSegment.Star(4f), segments[0])
        assertEquals(NoveliaMarkdownSegment.Body("女主依存於男主"), segments[1])
    }

    @Test
    fun `parses star with explicit close and half value`() {
        val segments = splitNoveliaMarkdownSegments(
            """
            ::: star 3.5
            :::
            正文
            """.trimIndent(),
        )
        assertEquals(2, segments.size)
        assertEquals(NoveliaMarkdownSegment.Star(3.5f), segments[0])
        assertEquals(NoveliaMarkdownSegment.Body("正文"), segments[1])
    }

    @Test
    fun `parses details after star`() {
        val segments = splitNoveliaMarkdownSegments(
            """
            ::: star 5
            ::: details 剧透
            隐藏内容
            :::
            """.trimIndent(),
        )
        assertEquals(2, segments.size)
        assertEquals(NoveliaMarkdownSegment.Star(5f), segments[0])
        val details = segments[1] as NoveliaMarkdownSegment.Details
        assertEquals("剧透", details.title)
        assertEquals("隐藏内容", details.body)
    }

    @Test
    fun `plain comments use the lightweight rendering path`() {
        assertTrue(isNoveliaPlainTextMarkdown("第一行普通评论\n第二行普通评论"))
        assertTrue(isNoveliaPlainTextMarkdown("GPT 工作区无法使用，请稍后重试。"))
    }

    @Test
    fun `markdown constructs stay on the full parser path`() {
        listOf(
            "**加粗**",
            "- 列表",
            "[链接](https://example.com)",
            "https://example.com",
            "!!剧透!!",
            "::: details 更多",
            "| A | B |",
        ).forEach { markdown ->
            assertFalse(markdown, isNoveliaPlainTextMarkdown(markdown))
        }
    }

    @Test
    fun `invalid star info falls back to zero`() {
        val segments = splitNoveliaMarkdownSegments("::: star oops")
        assertTrue(segments.single() is NoveliaMarkdownSegment.Star)
        assertEquals(0f, (segments.single() as NoveliaMarkdownSegment.Star).value)
    }
}
