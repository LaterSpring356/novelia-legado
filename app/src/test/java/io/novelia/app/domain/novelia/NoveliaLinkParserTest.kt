package io.novelia.app.domain.novelia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoveliaLinkParserTest {
    @Test
    fun parsesSupportedWebUrlsAndApiAliases() {
        assertEquals(NoveliaLink.Forum("42", "https://forum.novelia.cc/p/42"),
            NoveliaLinkParser.parse("https://n.novelia.cc/forum/42?from=comment#reply"))
        assertEquals(NoveliaLink.WebNovel("p", "7", "https://n.novelia.cc/novel/p/7"),
            NoveliaLinkParser.parse("/api/novel/p/7/"))
        assertEquals(NoveliaLink.Wenku("9", "https://n.novelia.cc/wenku/9"),
            NoveliaLinkParser.parse("https://n.novelia.cc/wenku/9"))
        assertEquals(NoveliaLink.Forum("42", "https://forum.novelia.cc/p/42"),
            NoveliaLinkParser.parse("https://www.novelia.cc/api/article/42"))
        assertEquals(NoveliaLink.Forum("42", "https://forum.novelia.cc/p/42"),
            NoveliaLinkParser.parse("http://mirror.novelia.cc/forum/article/42"))
        assertEquals(NoveliaLink.WebNovel("p", "7", "https://n.novelia.cc/novel/p/7"),
            NoveliaLinkParser.parse("https://novelia.cc/novel/p/7"))
        val articleId = "507f1f77bcf86cd799439011"
        assertEquals(NoveliaLink.Forum(articleId, "https://forum.novelia.cc/p/$articleId"),
            NoveliaLinkParser.parse("https://novelia-mirror.example/forum/$articleId"))
        assertEquals(NoveliaLink.WebNovel("kakuyomu", "n123", "https://n.novelia.cc/novel/kakuyomu/n123"),
            NoveliaLinkParser.parse("https://novelia-mirror.example/novel/kakuyomu/n123"))
    }

    @Test
    fun parsesForumPostAndCategoryLinks() {
        assertEquals(NoveliaLink.Forum("380", "https://forum.novelia.cc/p/380"),
            NoveliaLinkParser.parse("https://forum.novelia.cc/p/380"))
        assertEquals(NoveliaLink.ForumCategory("novel", "https://forum.novelia.cc/c/novel"),
            NoveliaLinkParser.parse("https://forum.novelia.cc/c/novel"))
        assertEquals(NoveliaLink.Forum("380", "https://forum.novelia.cc/p/380"),
            NoveliaLinkParser.parse("/p/380"))
        assertEquals(NoveliaLink.ForumCategory("novel", "https://forum.novelia.cc/c/novel"),
            NoveliaLinkParser.parse("/api/c/novel/"))
        assertEquals(NoveliaLink.Forum("380", "https://forum.novelia.cc/p/380"),
            NoveliaLinkParser.parse("https://forum.novelia.cc/api/p/380"))
    }

    @Test
    fun rejectsUnknownHostsAndPaths() {
        assertNull(NoveliaLinkParser.parse("https://example.com/forum/42"))
        assertNull(NoveliaLinkParser.parse("https://example.com/forum/507f1f77bcf86cd799439011/edit"))
        assertNull(NoveliaLinkParser.parse("https://mirror.example/forum/42"))
        assertNull(NoveliaLinkParser.parse("https://n.novelia.cc/forum/42/edit"))
        assertNull(NoveliaLinkParser.parse("https://notnovelia.cc/forum/42"))
        assertNull(NoveliaLinkParser.parse("https://n.novelia.cc:8443/forum/42"))
    }

    @Test
    fun rejectsMalformedForumPostAndCategoryLinks() {
        assertNull(NoveliaLinkParser.parse("https://forum.novelia.cc/p/abc"))
        assertNull(NoveliaLinkParser.parse("https://forum.novelia.cc/c/../x"))
        assertNull(NoveliaLinkParser.parse("https://forum.novelia.cc/c/novel/inner"))
        assertNull(NoveliaLinkParser.parse("https://mirror.example/forum/42"))
    }
}
