package io.novelia.app.data.novelia

import io.novelia.app.data.novelia.api.NoveliaHttpClient
import io.novelia.app.data.novelia.api.WebNovelChapterDto
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NoveliaContentRepositoryTest {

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

    private fun repository(token: String? = null): NoveliaContentRepositoryImpl {
        return NoveliaContentRepositoryImpl(
            NoveliaHttpClient(
                baseUrl = server.url("/").toString(),
                tokenProvider = { token },
            ),
        )
    }

    @Test
    fun `get web novel detail maps toc volumes and chapters`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "titleJp":"JP",
                  "titleZh":"中文名",
                  "authors":[{"name":"作者A"}],
                  "introductionZh":"简介",
                  "keywords":["奇幻"],
                  "type":"连载中",
                  "toc":[
                    {"titleJp":"卷1","titleZh":"卷一"},
                    {"titleJp":"章1","titleZh":"第一章","chapterId":"1","createAt":1}
                  ]
                }
                """.trimIndent(),
            ),
        )
        val detail = repository().getWebNovelDetail("syosetu", "n1")
        assertEquals("中文名", detail.displayTitle)
        assertEquals(listOf("作者A"), detail.authors)
        assertEquals(2, detail.toc.size)
        assertTrue(detail.toc[0].isVolume)
        assertEquals("1", detail.toc[1].chapterId)

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/novel/syosetu/n1", request.path)
    }

    @Test
    fun `get web novel detail retries anonymously with stale token`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody("invalid_token"))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "titleJp":"Public title",
                  "authors":[{"name":"Author"}],
                  "type":"连载中",
                  "toc":[{"titleJp":"Chapter","chapterId":"1"}]
                }
                """.trimIndent(),
            ),
        )

        val detail = repository(token = "expired").getWebNovelDetail("syosetu", "n1")

        assertEquals("Public title", detail.displayTitle)
        assertEquals("Bearer expired", server.takeRequest().getHeader("Authorization"))
        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `get web novel detail drops auth on transient 429`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).setBody("busy"))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "titleJp":"Retried title",
                  "authors":[{"name":"Author"}],
                  "type":"连载中",
                  "toc":[{"titleJp":"Chapter","chapterId":"1"}]
                }
                """.trimIndent(),
            ),
        )

        val detail = repository(token = "valid-token").getWebNovelDetail("syosetu", "n1")

        assertEquals("Retried title", detail.displayTitle)
        assertEquals("Bearer valid-token", server.takeRequest().getHeader("Authorization"))
        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `get web chapter prefers sakura then gpt then jp paragraphs`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "paragraphs":["日文1","日文2"],
                  "gptParagraphs":["GPT1","GPT2"],
                  "sakuraParagraphs":["樱1","樱2"]
                }
                """.trimIndent(),
            ),
        )
        val content = repository().getWebChapterContent("syosetu", "n1", "1")
        assertEquals("樱1\n樱2", content)

        val request = server.takeRequest()
        assertEquals("/novel/syosetu/n1/chapter/1", request.path)
    }

    @Test
    fun `pickParagraphs falls back to japanese`() {
        val dto = WebNovelChapterDto(paragraphs = listOf("a", "b"))
        assertEquals(listOf("a", "b"), NoveliaContentRepositoryImpl.pickParagraphs(dto))
    }

    @Test
    fun `get wenku detail maps volumes`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "title":"文库日文",
                  "titleZh":"文库中文",
                  "authors":["甲","乙"],
                  "introduction":"简介",
                  "cover":"https://example.com/c.jpg",
                  "keywords":["奇幻"],
                  "volumes":[{"asin":"B01","title":"第一卷"}]
                }
                """.trimIndent(),
            ),
        )
        val detail = repository().getWenkuDetail("abc")
        assertEquals("文库中文", detail.displayTitle)
        assertEquals(1, detail.volumes.size)
        assertEquals("B01", detail.volumes.single().asin)
        assertEquals("/wenku/abc", server.takeRequest().path)
    }
}
