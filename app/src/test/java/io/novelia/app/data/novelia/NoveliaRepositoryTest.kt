package io.novelia.app.data.novelia

import io.novelia.app.data.novelia.api.NoveliaHttpClient
import io.novelia.app.domain.novelia.NoveliaContentKind
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class NoveliaRepositoryTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun discoverRepository(): NoveliaDiscoverRepositoryImpl {
        val httpClient = NoveliaHttpClient(baseUrl = server.url("/").toString())
        return NoveliaDiscoverRepositoryImpl(httpClient)
    }

    @Test
    fun `web item keeps provider stable identity`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"providerId":"syosetu","novelId":"n1234","titleJp":"テスト"}],"pageNumber":0}"""
            )
        )
        val result = discoverRepository().list(NoveliaContentKind.Web, page = 0, pageSize = 20, query = "")
        assertEquals("syosetu:n1234", result.items.single().stableId)
    }

    @Test
    fun `banner uses versioned API path`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))

        discoverRepository().listBanners()

        val request = server.takeRequest()
        assertEquals("/v1/banner/", request.requestUrl!!.encodedPath)
        assertEquals("0", request.requestUrl!!.queryParameter("type"))
    }

    @Test
    fun `rank list sends the official syosetu filters and page`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"providerId":"syosetu","novelId":"r1","titleJp":"Ranked"}],"pageNumber":2}"""
            )
        )

        val result = discoverRepository().listRank(
            providerId = "syosetu",
            typeId = "1",
            page = 2,
            pageSize = 20,
            genre = "恋爱：异世界",
            range = "每周",
            status = "连载",
        )

        val request = server.takeRequest()
        assertEquals("/novel/rank/syosetu", request.requestUrl!!.encodedPath)
        assertEquals("流派", request.requestUrl!!.queryParameter("type"))
        assertEquals("2", request.requestUrl!!.queryParameter("page"))
        assertEquals("恋爱：异世界", request.requestUrl!!.queryParameter("genre"))
        assertEquals("每周", request.requestUrl!!.queryParameter("range"))
        assertEquals("连载", request.requestUrl!!.queryParameter("status"))
        assertEquals("syosetu:r1", result.items.single().stableId)
    }

    @Test
    fun `kakuyomu rank does not send the unsupported page parameter`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"items":[],"pageNumber":0}"""))

        discoverRepository().listRank(
            providerId = "kakuyomu",
            typeId = "1",
            page = 1,
            pageSize = 20,
            genre = "综合",
            range = "总计",
            status = "全部",
        )

        val request = server.takeRequest()
        assertEquals("/novel/rank/kakuyomu", request.requestUrl!!.encodedPath)
        assertNull(request.requestUrl!!.queryParameter("page"))
        assertEquals("综合", request.requestUrl!!.queryParameter("genre"))
    }

    @Test
    fun `web list sends guest-safe filters required by novelia api`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"providerId":"syosetu","novelId":"n1234","titleJp":"テスト"}],"pageNumber":0}"""
            )
        )
        discoverRepository().list(NoveliaContentKind.Web, page = 0, pageSize = 20, query = "")
        val request = server.takeRequest()
        assertEquals("1", request.requestUrl!!.queryParameter("level"))
        assertEquals("0", request.requestUrl!!.queryParameter("type"))
        assertEquals("0", request.requestUrl!!.queryParameter("translate"))
        assertEquals("0", request.requestUrl!!.queryParameter("sort"))
        val providers = request.requestUrl!!.queryParameter("provider").orEmpty()
        assertTrue(providers.contains("syosetu"))
        assertTrue(providers.contains("kakuyomu"))
    }

    @Test
    fun `fresh list response is served from memory cache and manual invalidation bypasses it`() = runTest {
        val body = """{"items":[{"providerId":"syosetu","novelId":"n1234","titleJp":"テスト"}],"pageNumber":0}"""
        server.enqueue(MockResponse().setResponseCode(200).setBody(body))
        server.enqueue(MockResponse().setResponseCode(200).setBody(body))
        val repository = discoverRepository()

        repository.list(NoveliaContentKind.Web, page = 0, pageSize = 20, query = "")
        repository.list(NoveliaContentKind.Web, page = 0, pageSize = 20, query = "")
        assertEquals(1, server.requestCount)

        repository.invalidateListCache(NoveliaContentKind.Web)
        repository.list(NoveliaContentKind.Web, page = 0, pageSize = 20, query = "")
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `concurrent identical list requests share one network call`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBodyDelay(250, TimeUnit.MILLISECONDS)
                .setBody("""{"items":[{"providerId":"syosetu","novelId":"n1234","titleJp":"テスト"}],"pageNumber":0}"""),
        )
        val repository = discoverRepository()

        listOf(
            async { repository.list(NoveliaContentKind.Web, page = 0, pageSize = 20, query = "") },
            async { repository.list(NoveliaContentKind.Web, page = 0, pageSize = 20, query = "") },
        ).awaitAll()

        assertEquals(1, server.requestCount)
    }

    @Test
    fun `wenku item keeps wenku stable identity`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"id":"42","title":"Test"}],"pageNumber":0}"""
            )
        )
        val result = discoverRepository().list(NoveliaContentKind.Wenku, page = 0, pageSize = 24, query = "")
        assertEquals("wenku:42", result.items.single().stableId)
    }

    @Test
    fun `forum list hits post endpoint with website category slug`() = runTest {
        // 分类缓存先于列表请求：列表筛选用 slug，展示分类用 slug 回填。
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                [{"id":100,"slug":"novel","tags":[]},
                 {"id":1,"slug":"announcements","tags":[]},
                 {"id":2,"slug":"feedback","tags":[]}]
                """.trimIndent()
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {"total":1,"items":[{
                  "id":380,
                  "categoryId":100,
                  "title":"详细说明机翻站的功能",
                  "authorId":9376,
                  "authorUsername":"xiaocici",
                  "authorBlocked":false,
                  "status":0,
                  "viewsCount":7307,
                  "commentsCount":22,
                  "commentsLocked":false,
                  "pinOrder":1,
                  "favorited":false,
                  "createdAt":"2025-05-28T16:06:43.211Z",
                  "updatedAt":"2026-07-01T07:00:00.793493Z",
                  "activeAt":"2026-07-01T07:00:00.662Z",
                  "tags":[]
                }]}
                """.trimIndent()
            )
        )
        val repo = NoveliaForumRepositoryImpl(
            forumClient = NoveliaHttpClient(
                baseUrl = server.url("/").toString(),
                siteOrigin = "https://forum.novelia.cc",
            ),
        )
        val result = repo.listArticles(page = 0, category = "novel", force = false)

        assertEquals("/category", server.takeRequest().requestUrl!!.encodedPath)
        val request = server.takeRequest()
        assertEquals("/post", request.requestUrl!!.encodedPath)
        assertEquals("novel", request.requestUrl!!.queryParameter("category"))
        // 新契约是下划线 page_size。
        assertEquals("20", request.requestUrl!!.queryParameter("page_size"))
        assertEquals("详细说明机翻站的功能", result.items.single().title)
        assertEquals("xiaocici", result.items.single().authorName)
        assertEquals(22, result.items.single().commentCount)
        assertEquals("novel", result.items.single().category)
        assertTrue(result.items.single().pinned)
    }
}
