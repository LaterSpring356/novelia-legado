package io.novelia.app.data.novelia

import io.novelia.app.data.novelia.api.NoveliaForbiddenException
import io.novelia.app.data.novelia.api.NoveliaHttpClient
import io.novelia.app.data.novelia.api.NoveliaHttpException
import io.novelia.app.data.novelia.api.UnauthorizedHandler
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class NoveliaHttpClientTest {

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

    private fun client(
        token: String? = null,
        onUnauthorized: (suspend (String) -> String?)? = null,
    ): NoveliaHttpClient {
        return NoveliaHttpClient(
            baseUrl = server.url("/").toString(),
            tokenProvider = { token },
            unauthorizedHandler = onUnauthorized?.let { handler ->
                UnauthorizedHandler { failed -> handler(failed) }
            },
        )
    }

    @Test
    fun `client encodes query and sends bearer token`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        client(token = "abc").getText("novel", mapOf("query" to "日文 标题"))
        val request = server.takeRequest()
        assertEquals("Bearer abc", request.getHeader("Authorization"))
        assertEquals("日文 标题", request.requestUrl!!.queryParameter("query"))
    }

    @Test
    fun `client sends get request with correct path`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))
        val result = client().getText("wenku", mapOf("page" to "0"))
        assertEquals("ok", result)
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("0", request.requestUrl!!.queryParameter("page"))
    }

    @Test
    fun `client sends post request with body`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("created"))
        val result = client(token = "tok").postText("forum/articles", body = """{"title":"test"}""")
        assertEquals("created", result)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("Bearer tok", request.getHeader("Authorization"))
    }

    @Test
    fun `response post exposes set-cookie values`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Set-Cookie", "refresh-token=refresh-1; Path=/; HttpOnly; Secure")
                .setBody("jwt"),
        )

        val response = client().postTextResponse("auth/login", body = "{}")

        assertEquals("jwt", response.body)
        assertEquals("refresh-1", response.cookies["refresh-token"])
    }

    @Test
    fun `403 does not refresh and surfaces a forbidden error`() = runTest {
        server.enqueue(MockResponse().setResponseCode(403).setBody("""{"error":"forbidden"}"""))
        val refreshed = mutableListOf<String>()
        try {
            client(token = "old", onUnauthorized = { refreshed += it; "new-token" })
                .getText("external/comment/novel/web-1")
            throw AssertionError("expected NoveliaForbiddenException")
        } catch (_: NoveliaForbiddenException) {
            // expected — 403 是权限问题，绝不能落进 401 刷新链
        }
        assertEquals(emptyList<String>(), refreshed)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `401 refreshes exactly once and retries`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"invalid_token"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))
        val refreshed = mutableListOf<String>()
        val result = client(token = "old", onUnauthorized = { refreshed += it; "new-token" })
            .getText("me/favorite")
        assertEquals("""{"ok":true}""", result)
        assertEquals(listOf("old"), refreshed)
        assertEquals("Bearer old", server.takeRequest().getHeader("Authorization"))
        assertEquals("Bearer new-token", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `public request falls back to anonymous after refresh failure`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody("invalid_token"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("public-book"))

        val result = client(token = "expired", onUnauthorized = { null })
            .getText("novel/syosetu/n1", allowAnonymousFallback = true)

        assertEquals("public-book", result)
        assertEquals("Bearer expired", server.takeRequest().getHeader("Authorization"))
        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `authenticated public request falls back to anonymous on 429`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).setBody("busy"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("public-book"))
        var refreshCalls = 0

        val result = client(
            token = "valid-token",
            onUnauthorized = { refreshCalls++; "refreshed" },
        ).getText(
            path = "novel/syosetu/n1",
            allowAnonymousFallback = true,
        )

        assertEquals("public-book", result)
        assertEquals(0, refreshCalls)
        assertEquals("Bearer valid-token", server.takeRequest().getHeader("Authorization"))
        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `public request retries transient 429`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).setBody("busy"))
        server.enqueue(MockResponse().setResponseCode(429).setBody("busy"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("public-book"))

        val result = client().getText(
            path = "novel/syosetu/n1",
            retryTransient = true,
        )

        assertEquals("public-book", result)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `protected request does not fall back to anonymous after refresh failure`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody("invalid_token"))
        var error: NoveliaHttpException? = null

        try {
            client(token = "expired", onUnauthorized = { null }).getText("me/favorite")
        } catch (e: NoveliaHttpException) {
            error = e
        }

        assertEquals(401, error?.statusCode)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `request carries the configured site origin`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        NoveliaHttpClient(
            baseUrl = server.url("/").toString(),
            siteOrigin = "https://forum.novelia.cc",
        ).getText("post")
        val request = server.takeRequest()
        assertEquals("https://forum.novelia.cc/", request.getHeader("Referer"))
        assertEquals("https://forum.novelia.cc", request.getHeader("Origin"))
    }

    @Test
    fun `token invalid body triggers refresh retry`() = runTest {
        server.enqueue(MockResponse().setResponseCode(400).setBody("Token不合法或者过期"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))
        val result = client(
            token = "old",
            onUnauthorized = { "new-token" },
        ).getText("user/favored")
        assertEquals("""{"ok":true}""", result)
        assertEquals("Bearer old", server.takeRequest().getHeader("Authorization"))
        assertEquals("Bearer new-token", server.takeRequest().getHeader("Authorization"))
    }
}