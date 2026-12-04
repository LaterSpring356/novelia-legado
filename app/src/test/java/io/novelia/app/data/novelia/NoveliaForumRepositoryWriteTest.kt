package io.novelia.app.data.novelia

import io.novelia.app.data.novelia.api.NoveliaHttpClient
import io.novelia.app.data.novelia.forum.NoveliaForumWriteDisabledException
import io.novelia.app.data.novelia.forum.NoveliaForumWriteGuard
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * Contract tests against MockWebServer only — never hits forum.novelia.cc.
 * [NoveliaForumWriteGuard] is toggled only inside tests.
 */
class NoveliaForumRepositoryWriteTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: NoveliaForumRepositoryImpl
    private val json = Json { ignoreUnknownKeys = true }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        repository = NoveliaForumRepositoryImpl(
            forumClient = NoveliaHttpClient(
                baseUrl = server.url("/").toString(),
                siteOrigin = "https://forum.novelia.cc",
                tokenProvider = { "test-token" },
            ),
        )
        // Isolate each test; enable only for positive-path cases.
        NoveliaForumWriteGuard.enabled = false
    }

    @After
    fun tearDown() {
        NoveliaForumWriteGuard.enabled = false
        server.shutdown()
    }

    @Test
    fun `write guard blocks create without network call`() = runTest {
        NoveliaForumWriteGuard.enabled = false
        try {
            repository.createArticle("novel", "t", "b")
            throw AssertionError("expected NoveliaForumWriteDisabledException")
        } catch (_: NoveliaForumWriteDisabledException) {
            // expected — hard gate before any HTTP
        }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `createArticle resolves slug to numeric categoryId and sends empty tagIds`() = runTest {
        NoveliaForumWriteGuard.enabled = true
        enqueueCategories()
        server.enqueue(MockResponse().setBody("""{"id":1021}"""))

        val id = repository.createArticle("novel", "标题", "正文")

        assertEquals("1021", id)
        val categoriesRequest = server.takeRequest()
        assertEquals("GET", categoriesRequest.method)
        assertEquals("/category", categoriesRequest.path)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/post", request.path)
        assertEquals("Bearer test-token", request.getHeader("Authorization"))
        val body = json.parseToJsonElement(request.body.readUtf8()).jsonObject
        // 列表筛选用 slug，写入 body 用数字 id。
        assertEquals(100, body["categoryId"]!!.jsonPrimitive.int)
        assertEquals("标题", body["title"]!!.jsonPrimitive.content)
        assertEquals("正文", body["content"]!!.jsonPrimitive.content)
        assertEquals(0, body["tagIds"]!!.jsonArray.size)
    }

    @Test
    fun `updateArticle patches post with categoryId`() = runTest {
        NoveliaForumWriteGuard.enabled = true
        enqueueCategories()
        server.enqueue(MockResponse().setBody("{}"))

        repository.updateArticle("1021", "新标题", "新正文", "feedback")

        server.takeRequest()
        val request = server.takeRequest()
        assertEquals("PATCH", request.method)
        assertEquals("/post/1021", request.path)
        val body = json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals(2, body["categoryId"]!!.jsonPrimitive.int)
        assertEquals("新标题", body["title"]!!.jsonPrimitive.content)
        assertEquals("新正文", body["content"]!!.jsonPrimitive.content)
    }

    @Test
    fun `deleteArticle deletes post by numeric id`() = runTest {
        NoveliaForumWriteGuard.enabled = true
        server.enqueue(MockResponse().setBody("{}"))

        repository.deleteArticle("1021")

        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/post/1021", request.path)
    }

    @Test
    fun `createComment posts to post comment path and omits rootId at top level`() = runTest {
        NoveliaForumWriteGuard.enabled = true
        server.enqueue(MockResponse().setBody(""))

        val id = repository.createComment("1021", "顶层评论", parentId = null)

        assertEquals("", id)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/post/1021/comment", request.path)
        val raw = request.body.readUtf8()
        assertFalse(raw.contains("rootId"))
        assertFalse(raw.contains("parent"))
        val body = json.parseToJsonElement(raw).jsonObject
        assertEquals("顶层评论", body["content"]!!.jsonPrimitive.content)
    }

    @Test
    fun `createComment blank parent is omitted and reply carries rootId`() = runTest {
        NoveliaForumWriteGuard.enabled = true
        server.enqueue(MockResponse().setBody(""))
        repository.createComment("1021", "顶层评论", parentId = "")
        assertFalse(server.takeRequest().body.readUtf8().contains("rootId"))

        server.enqueue(MockResponse().setBody(""))
        repository.createComment("1021", "回复", parentId = "380")
        val body = json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals("380", body["rootId"]!!.jsonPrimitive.content)
    }

    @Test
    fun `updateComment patches comment path with content only`() = runTest {
        NoveliaForumWriteGuard.enabled = true
        server.enqueue(MockResponse().setBody("{}"))

        repository.updateComment("303357", "改后的内容")

        val request = server.takeRequest()
        assertEquals("PATCH", request.method)
        assertEquals("/comment/303357", request.path)
        val body = json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("改后的内容", body["content"]!!.jsonPrimitive.content)
    }

    @Test
    fun `deleteComment deletes by comment id`() = runTest {
        NoveliaForumWriteGuard.enabled = true
        server.enqueue(MockResponse().setBody("{}"))

        repository.deleteComment("303357")

        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/comment/303357", request.path)
    }

    @Test
    fun `category cache falls back when GET category fails`() = runTest {
        NoveliaForumWriteGuard.enabled = true
        server.enqueue(MockResponse().setResponseCode(500).setBody("boom"))
        server.enqueue(MockResponse().setBody("""{"id":9}"""))

        repository.createArticle("novel", "t", "b")

        server.takeRequest()
        val body = json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals(100, body["categoryId"]!!.jsonPrimitive.int)
    }

    // ---- 书评外部评论桥（forum 域） ----

    @Test
    fun `listCommentsBySite hits external bridge with page_size and maps fields`() = runTest {
        server.enqueue(MockResponse().setBody(EXTERNAL_COMMENTS))

        val page = repository.listCommentsBySite("web-syosetu-n1234", page = 0)

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/external/comment/novel/web-syosetu-n1234", request.requestUrl!!.encodedPath)
        // app 内部 0 起算；新契约 1 起算（page=0 → HTTP 400「page 必须为正整数」）。
        assertEquals("1", request.requestUrl!!.queryParameter("page"))
        // 新契约是下划线 page_size（旧接口是 pageSize）。
        assertEquals("10", request.requestUrl!!.queryParameter("page_size"))
        assertNull(request.requestUrl!!.queryParameter("pageSize"))
        assertNull(request.requestUrl!!.queryParameter("site"))

        assertEquals(22, page.total)
        assertEquals(0, page.pageNumber)
        val top = page.items.single()
        assertEquals("204770", top.id)
        assertEquals("mishell", top.authorName)
        assertEquals("94563", top.authorId)
        assertEquals(1788475840770L, top.createdAt)
        assertNull(top.parentId)
        assertEquals(1, top.replyCount)
        assertEquals(1, top.replies.size)
        assertEquals("204770", top.replies.single().rootId)
        assertEquals(2, top.replies.single().status)
    }

    @Test
    fun `listReplies hits the reply paging endpoint`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"total":25,"items":[{"id":1,"postId":380,"rootId":380,"content":"r","authorId":7,
                   "authorUsername":"bob","status":0,"createdAt":"2026-09-03T22:50:40.77Z","replyCount":0}]}""",
            ),
        )

        val page = repository.listReplies("380", "380", page = 1)

        val request = server.takeRequest()
        assertEquals("/post/380/comment/380/reply", request.requestUrl!!.encodedPath)
        // 0 起算的 1 → 契约的 2。
        assertEquals("2", request.requestUrl!!.queryParameter("page"))
        assertEquals("20", request.requestUrl!!.queryParameter("page_size"))
        assertEquals(25, page.total)
        assertEquals("380", page.items.single().rootId)
    }

    @Test
    fun `listComments maps post comments and reply envelope`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"total":3454,"items":[{"id":303357,"postId":380,"rootId":null,"content":"hi",
                   "authorId":110603,"authorUsername":"k777!","authorBlocked":false,"status":0,
                   "createdAt":"2026-10-10T04:38:08.828566Z","updatedAt":"2026-10-10T04:38:08.828566Z",
                   "replyCount":2,"replies":{"total":2,"items":[
                     {"id":9,"postId":380,"rootId":303357,"content":"re","authorId":1,"authorUsername":"x",
                      "status":1,"createdAt":"2026-10-10T04:38:08.828566Z","replyCount":0}
                   ]}}]}""",
            ),
        )

        val page = repository.listComments("380", page = 0)

        val request = server.takeRequest()
        assertEquals("/post/380/comment", request.requestUrl!!.encodedPath)
        assertEquals("1", request.requestUrl!!.queryParameter("page"))
        assertEquals("10", request.requestUrl!!.queryParameter("page_size"))
        assertEquals(3454, page.total)
        val top = page.items.single()
        assertEquals("303357", top.id)
        assertEquals("380", top.articleId)
        assertEquals(2, top.replyCount)
        assertEquals(1, top.replies.size)
        assertEquals(1, top.replies.single().status)
    }

    @Test
    fun `createCommentBySite posts content to external bridge and omits rootId at top level`() = runTest {
        NoveliaForumWriteGuard.enabled = true
        server.enqueue(MockResponse().setBody(""))

        val id = repository.createCommentBySite(
            site = "web-syosetu-n1234",
            body = "web评论",
            parentId = null,
        )

        assertEquals("", id)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/external/comment/novel/web-syosetu-n1234", request.path)
        val raw = request.body.readUtf8()
        assertFalse(raw.contains("rootId"))
        assertFalse(raw.contains("site"))
        val body = json.parseToJsonElement(raw).jsonObject
        assertEquals("web评论", body["content"]!!.jsonPrimitive.content)
    }

    @Test
    fun `createCommentBySite reply sends rootId`() = runTest {
        NoveliaForumWriteGuard.enabled = true
        server.enqueue(MockResponse().setBody(""))

        repository.createCommentBySite(
            site = "wenku-672cdd23dcc937185eb694cf",
            body = "回复",
            parentId = "204770",
        )

        val body = json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals("204770", body["rootId"]!!.jsonPrimitive.content)
    }

    @Test
    fun `updateCommentBySite patches external comment without siteKey`() = runTest {
        NoveliaForumWriteGuard.enabled = true
        server.enqueue(MockResponse().setBody("{}"))

        repository.updateCommentBySite("204770", "改后的书评")

        val request = server.takeRequest()
        assertEquals("PATCH", request.method)
        assertEquals("/external/comment/novel/204770", request.path)
        val body = json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("改后的书评", body["content"]!!.jsonPrimitive.content)
    }

    @Test
    fun `deleteCommentBySite deletes external comment`() = runTest {
        NoveliaForumWriteGuard.enabled = true
        server.enqueue(MockResponse().setBody("{}"))

        repository.deleteCommentBySite("204770")

        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/external/comment/novel/204770", request.path)
    }

    @Test
    fun `listArticles sends slug category and reads total`() = runTest {
        enqueueCategories()
        server.enqueue(
            MockResponse().setBody(
                """{"total":1101,"items":[{"id":380,"categoryId":100,"title":"标题","authorId":20517,
                   "authorUsername":"paul1210","authorBlocked":false,"status":0,"viewsCount":25566,
                   "commentsCount":4720,"commentsLocked":true,"pinOrder":null,"favorited":false,
                   "createdAt":"2025-02-16T19:31:28.672Z","updatedAt":"2025-03-20T16:59:24.515Z",
                   "activeAt":"2026-10-10T04:38:08.83171Z","tags":[{"id":1,"name":"书单","color":0}]}]}""",
            ),
        )

        val page = repository.listArticles(page = 0, category = "novel", force = false)

        server.takeRequest()
        val request = server.takeRequest()
        assertEquals("/post", request.requestUrl!!.encodedPath)
        assertEquals("1", request.requestUrl!!.queryParameter("page"))
        assertEquals("novel", request.requestUrl!!.queryParameter("category"))
        assertEquals("20", request.requestUrl!!.queryParameter("page_size"))
        assertEquals(1101, page.total)
        val article = page.items.single()
        assertEquals("380", article.id)
        assertEquals("novel", article.category)
        assertEquals(4720, article.commentCount)
        assertEquals(25566, article.viewCount)
        // pinOrder 为 null 视为未置顶；锁定来自 commentsLocked。
        assertFalse(article.pinned)
        assertEquals(true, article.locked)
        assertEquals(1739734288672L, article.createdAt)
    }

    @Test
    fun `json special characters are escaped in create bodies`() = runTest {
        NoveliaForumWriteGuard.enabled = true
        enqueueCategories()
        server.enqueue(MockResponse().setBody("""{"id":"a-esc"}"""))

        repository.createArticle(
            category = "novel",
            title = """引号"与\反斜杠""",
            body = "换行\n与\t制表",
        )

        server.takeRequest()
        val body = json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals("""引号"与\反斜杠""", body["title"]!!.jsonPrimitive.content)
        assertEquals("换行\n与\t制表", body["content"]!!.jsonPrimitive.content)
    }

    private fun enqueueCategories() {
        server.enqueue(
            MockResponse().setBody(
                """[{"id":100,"slug":"novel","tags":[{"id":1,"name":"书单","color":0,"sortOrder":0}]},
                    {"id":1,"slug":"announcements","tags":[]},
                    {"id":2,"slug":"feedback","tags":[]}]""",
            ),
        )
    }

    private companion object {
        val EXTERNAL_COMMENTS = """
            {"total":22,"items":[
              {"id":204770,"subjectKey":"web-syosetu-n1234","rootId":null,"content":"hi",
               "authorId":94563,"authorUsername":"mishell","authorBlocked":false,"status":0,
               "createdAt":"2026-09-03T22:50:40.77Z","updatedAt":"2026-09-03T22:50:40.77Z",
               "replyCount":1,"replies":{"total":1,"items":[
                 {"id":296078,"rootId":204770,"content":"re","authorId":7,"authorUsername":"bob",
                  "status":2,"createdAt":"2026-09-03T23:02:30.611Z","replyCount":0}
               ]}}
            ]}
        """.trimIndent()
    }
}
