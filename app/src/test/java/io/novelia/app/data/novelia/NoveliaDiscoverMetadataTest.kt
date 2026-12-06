package io.novelia.app.data.novelia

import io.novelia.app.data.novelia.api.NoveliaHttpClient
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaSearchFilters
import io.novelia.app.domain.novelia.NoveliaWordCountFilter
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class NoveliaDiscoverMetadataTest {
    private lateinit var server: MockWebServer
    private lateinit var repository: NoveliaDiscoverRepositoryImpl

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        repository = NoveliaDiscoverRepositoryImpl(NoveliaHttpClient(server.url("/").toString()))
    }

    @After
    fun tearDown() = server.shutdown()

    private fun responses(pages: Map<String, String>, failures: Set<String> = emptySet()) {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl!!.encodedPath
                return when {
                    path in failures -> MockResponse().setResponseCode(503).setBody("unavailable")
                    path in pages -> MockResponse().setBody(pages.getValue(path))
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
    }

    @Test
    fun `list banners filters inactive entries and sorts by order`() = runTest {
        responses(mapOf(
            "/v1/banner/" to """[
                {"id":2,"imageUrl":"https://cdn/second","sortOrder":2,"isActive":true,"focalX":1,"focalY":0},
                {"id":1,"imageUrl":"https://cdn/first","sortOrder":1,"isActive":true},
                {"id":3,"imageUrl":"https://cdn/hidden","sortOrder":0,"isActive":false}
            ]""",
        ))

        val banners = repository.listBanners()

        assertEquals(listOf("1", "2"), banners.map { it.id })
        assertEquals(1f, banners[1].focalX)
        assertEquals(0f, banners[1].focalY)
        assertEquals("0", server.takeRequest().requestUrl!!.queryParameter("type"))
    }

    @Test
    fun `wenku search fills tags absent from list response without reordering books`() = runTest {
        responses(mapOf(
            "/wenku" to """{"items":[{"id":"1","title":"A"},{"id":"2","title":"B"}]}""",
            "/wenku/1" to """{"keywords":["奇幻","冒险"]}""",
            "/wenku/2" to """{"keywords":["校园"]}""",
        ))
        val result = repository.list(NoveliaContentKind.Wenku, 0, 24, "test")
        assertEquals(listOf("wenku:1", "wenku:2"), result.items.map { it.stableId })
        assertEquals(listOf(listOf("奇幻", "冒险"), listOf("校园")), result.items.map { it.tags })
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `wenku metadata failure preserves book and other successful tags`() = runTest {
        responses(mapOf(
            "/wenku" to """{"items":[{"id":"1","title":"A"},{"id":"2","title":"B"}]}""",
            "/wenku/2" to """{"keywords":["校园"]}""",
        ), failures = setOf("/wenku/1"))
        val result = repository.list(NoveliaContentKind.Wenku, 0, 24, "test")
        assertEquals(2, result.items.size)
        assertEquals(listOf("校园"), result.items.last().tags)
    }

    @Test
    fun `wenku browse avoids details and search reuses details for translation status`() = runTest {
        responses(mapOf(
            "/wenku" to """{"items":[{"id":"1","title":"A","keywords":["奇幻"]}]}""",
            "/wenku/1" to """{"volumeJp":[{"total":100,"sakura":60,"gpt":20},{"total":200,"sakura":200,"gpt":100}],"volumeZh":["uploaded.epub"]}""",
        ))
        repository.list(NoveliaContentKind.Wenku, 0, 24, "")
        assertEquals(1, server.requestCount)
        val result = repository.list(NoveliaContentKind.Wenku, 0, 24, "test")
        assertEquals(listOf("奇幻"), result.items.single().tags)
        val translation = result.items.single().translation!!
        assertEquals(300, translation.total)
        assertEquals(260, translation.sakura)
        assertEquals(120, translation.gpt)
        assertEquals(null, translation.baidu)
        assertEquals(1, translation.uploadedVolumes)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `web translation counts come from outlines without extra requests`() = runTest {
        responses(mapOf("/novel" to """{"items":[{"providerId":"syosetu","novelId":"1","total":100,"jp":100,"sakura":70,"gpt":0,"youdao":20}]}"""))
        val item = repository.list(NoveliaContentKind.Web, 0, 20, "test").items.single()
        assertEquals(100, item.translation?.total)
        assertEquals(70, item.translation?.sakura)
        assertEquals(0, item.translation?.gpt)
        assertEquals(null, item.translation?.baidu)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `missing translation counts remain unknown`() = runTest {
        responses(mapOf("/novel" to """{"items":[{"providerId":"syosetu","novelId":"1","total":100}]}"""))
        val item = repository.list(NoveliaContentKind.Web, 0, 20, "test").items.single()
        assertEquals(null, item.translation?.sakura)
        assertEquals(null, item.translation?.gpt)
    }

    @Test
    fun `word filter uses characters rather than chapter count and preserves paging`() = runTest {
        responses(mapOf(
            "/novel" to """{"items":[
                {"providerId":"syosetu","novelId":"1","total":9999},
                {"providerId":"syosetu","novelId":"2","total":1},
                {"providerId":"syosetu","novelId":"3","total":1}
            ]}""",
            "/novel/syosetu/1" to """{"totalCharacters":99000}""",
            "/novel/syosetu/2" to """{"totalCharacters":1200000}""",
            "/novel/syosetu/3" to """{}""",
        ))
        val result = repository.list(NoveliaContentKind.Web, 0, 3, "test",
            NoveliaSearchFilters(wordCount = NoveliaWordCountFilter.Above1M))
        assertEquals(listOf("syosetu:2"), result.items.map { it.stableId })
        assertEquals(1_200_000, result.items.single().totalCharacters)
        assertTrue(result.hasMore(3))
        assertEquals(3, result.unfilteredItemCount)
    }

    @Test
    fun `unlimited word filter adds no detail requests`() = runTest {
        responses(mapOf("/novel" to """{"items":[{"providerId":"syosetu","novelId":"1"}]}"""))
        repository.list(NoveliaContentKind.Web, 0, 20, "test")
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `word count fetch failure is retryable rather than silently filtering book out`() = runTest {
        responses(mapOf("/novel" to """{"items":[{"providerId":"syosetu","novelId":"1"}]}"""),
            failures = setOf("/novel/syosetu/1"))
        var failed = false
        try {
            repository.list(NoveliaContentKind.Web, 0, 20, "test",
                NoveliaSearchFilters(wordCount = NoveliaWordCountFilter.Above1M))
        } catch (_: IOException) {
            failed = true
        }
        assertTrue(failed)
    }
}
