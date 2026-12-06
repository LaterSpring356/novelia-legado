package io.novelia.app.data.novelia

import io.novelia.app.data.novelia.api.NoveliaApiConfig
import io.novelia.app.data.novelia.api.NoveliaHttpClient
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaShelfIds
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NoveliaShelfRepositoryTest {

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

    private fun repository(): NoveliaShelfRepositoryImpl {
        return NoveliaShelfRepositoryImpl(
            NoveliaHttpClient(baseUrl = server.url("/").toString()),
        )
    }

    @Test
    fun `list folders maps favoredWeb and favoredWenku`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "favoredWeb":[{"id":"default","title":"默认收藏夹"},{"id":"abc","title":"追更"}],
                  "favoredWenku":[{"id":"default","title":"默认收藏夹"}]
                }
                """.trimIndent(),
            ),
        )
        val lists = repository().listFolders()
        assertEquals(2, lists.web.size)
        assertEquals("abc", lists.web[1].id)
        assertEquals("追更", lists.web[1].title)
        assertEquals(NoveliaContentKind.Web, lists.web[1].kind)
        assertEquals(1, lists.wenku.size)
        assertEquals(NoveliaContentKind.Wenku, lists.wenku.single().kind)

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/user/favored", request.path)
    }

    @Test
    fun `create rename delete folder hit kind collection paths`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("folder-1"))
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        val repo = repository()

        val id = repo.createFolder(NoveliaContentKind.Web, "新夹")
        assertEquals("folder-1", id)
        val create = server.takeRequest()
        assertEquals("POST", create.method)
        assertEquals("/user/favored-web", create.path)
        assertTrue(create.body.readUtf8().contains("新夹"))

        repo.renameFolder(NoveliaContentKind.Wenku, "x1", "改名")
        val rename = server.takeRequest()
        assertEquals("PUT", rename.method)
        assertEquals("/user/favored-wenku/x1", rename.path)

        repo.deleteFolder(NoveliaContentKind.Web, "x1")
        val delete = server.takeRequest()
        assertEquals("DELETE", delete.method)
        assertEquals("/user/favored-web/x1", delete.path)
    }

    @Test
    fun `parseCreatedFolderId strips json quotes`() {
        assertEquals("id1", NoveliaShelfRepositoryImpl.parseCreatedFolderId("\"id1\""))
        assertEquals("id1", NoveliaShelfRepositoryImpl.parseCreatedFolderId(" id1 "))
    }

    @Test
    fun `list web uses flattened all folder and guest-required filters`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"providerId":"syosetu","novelId":"n1","titleJp":"A","favored":"g1"}],"pageNumber":1}"""
            )
        )
        val page = repository().listWeb(page = 0, pageSize = 30, query = "")
        assertEquals("syosetu:n1", page.items.single().stableId)
        assertEquals("g1", page.items.single().favoredId)

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertTrue(request.path!!.startsWith("/user/favored-web/${NoveliaShelfIds.ALL_FOLDERS}"))
        assertEquals("update", request.requestUrl!!.queryParameter("sort"))
        assertEquals("0", request.requestUrl!!.queryParameter("level"))
        assertTrue(
            request.requestUrl!!.queryParameter("provider")!!
                .contains("syosetu"),
        )
        assertTrue(
            request.requestUrl!!.queryParameter("provider")!!
                .contains(NoveliaApiConfig.DefaultWebProviders.split(",").first()),
        )
    }

    @Test
    fun `list wenku parses favored field`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"items":[{"id":"w1","title":"T","favored":"default"}],"pageNumber":0}"""
            )
        )
        val page = repository().listWenku(page = 0, pageSize = 20)
        assertEquals("wenku:w1", page.items.single().stableId)
        assertEquals("default", page.items.single().favoredId)
        assertNull(
            repository().let {
                // second call without favored
                server.enqueue(
                    MockResponse().setResponseCode(200).setBody(
                        """{"items":[{"id":"w2","title":"T2"}],"pageNumber":0}"""
                    )
                )
                it.listWenku(0, 20).items.single().favoredId
            },
        )
    }

    @Test
    fun `add web puts into default folder`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        repository().addWeb(providerId = "syosetu", novelId = "n123")
        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals(
            "/user/favored-web/${NoveliaShelfIds.DEFAULT_FOLDER}/syosetu/n123",
            request.path,
        )
    }

    @Test
    fun `add web puts into explicit folder`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        repository().addWeb(providerId = "syosetu", novelId = "n123", favoredId = "custom")
        assertEquals(
            "/user/favored-web/custom/syosetu/n123",
            server.takeRequest().path,
        )
    }

    @Test
    fun `remove web deletes favored novel`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        repository().removeWeb(providerId = "pixiv", novelId = "99")
        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals(
            "/user/favored-web/${NoveliaShelfIds.DEFAULT_FOLDER}/pixiv/99",
            request.path,
        )
    }

    @Test
    fun `add and remove wenku hit favored-wenku paths`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        val repo = repository()
        repo.addWenku("abc123")
        repo.removeWenku("abc123")

        val add = server.takeRequest()
        assertEquals("PUT", add.method)
        assertEquals(
            "/user/favored-wenku/${NoveliaShelfIds.DEFAULT_FOLDER}/abc123",
            add.path,
        )
        val remove = server.takeRequest()
        assertEquals("DELETE", remove.method)
        assertEquals(
            "/user/favored-wenku/${NoveliaShelfIds.DEFAULT_FOLDER}/abc123",
            remove.path,
        )
    }

    @Test
    fun `update web read history sends json string chapter id`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        repository().updateWebReadHistory("syosetu", "n1", "chapter-2")
        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/user/read-history/syosetu/n1", request.path)
        assertEquals("\"chapter-2\"", request.body.readUtf8())
    }

    @Test
    fun `list web read history hits page query and parses lastReadAt`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "items":[
                    {"providerId":"syosetu","novelId":"n1","titleJp":"JP1","titleZh":"ZH1","lastReadAt":1700000000},
                    {"providerId":"kakuyomu","novelId":"k2","titleJp":"JP2"}
                  ],
                  "pageNumber":0
                }
                """.trimIndent(),
            ),
        )
        val page = repository().listWebReadHistory(page = 0, pageSize = 50)
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/user/read-history", request.requestUrl!!.encodedPath)
        assertEquals("0", request.requestUrl!!.queryParameter("page"))
        assertEquals("50", request.requestUrl!!.queryParameter("pageSize"))

        assertEquals(2, page.items.size)
        val first = page.items[0]
        assertEquals("syosetu", first.providerId)
        assertEquals("n1", first.novelId)
        assertEquals("JP1", first.titleJp)
        assertEquals("ZH1", first.titleZh)
        assertEquals(1700000000L, first.lastReadAt)
        assertNull(page.items[1].lastReadAt)
        assertNull(page.items[1].titleZh)
    }

    @Test
    fun `read history pause state uses official get put and delete endpoints`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("true"))
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))

        val repo = repository()
        assertTrue(repo.isWebReadHistoryPaused())
        repo.setWebReadHistoryPaused(true)
        repo.setWebReadHistoryPaused(false)

        val get = server.takeRequest()
        assertEquals("GET", get.method)
        assertEquals("/user/read-history/paused", get.path)
        val pause = server.takeRequest()
        assertEquals("PUT", pause.method)
        assertEquals("/user/read-history/paused", pause.path)
        val resume = server.takeRequest()
        assertEquals("DELETE", resume.method)
        assertEquals("/user/read-history/paused", resume.path)
    }

    @Test
    fun `clear web read history uses official collection endpoint`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))

        repository().clearWebReadHistory()

        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/user/read-history", request.path)
    }

    @Test
    fun `delete web read history uses provider and novel identity`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))

        repository().deleteWebReadHistory("syosetu", "n1")

        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/user/read-history/syosetu/n1", request.path)
    }
}

class NoveliaBookMirrorTest {

    @Test
    fun `web book url round-trips provider and novel id`() {
        val url = NoveliaBookMirror.webBookUrl("syosetu", "n1234")
        assertEquals("syosetu" to "n1234", NoveliaBookMirror.parseWebBookUrl(url))
        assertTrue(NoveliaBookMirror.isCloudOrigin(NoveliaBookMirror.ORIGIN_WEB))
    }

    @Test
    fun `wenku book url round-trips novel id`() {
        val url = NoveliaBookMirror.wenkuBookUrl("675c4807")
        assertEquals("675c4807", NoveliaBookMirror.parseWenkuBookUrl(url))
    }
}
