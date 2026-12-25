// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.novelia

import android.app.Application
import androidx.datastore.preferences.core.edit
import io.novelia.app.data.novelia.auth.NoveliaSessionStore
import io.novelia.app.data.repository.dataStore
import io.novelia.app.domain.novelia.NoveliaSession
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class NoveliaAuthRepositoryImplTest {

    private lateinit var app: Application
    private lateinit var server: MockWebServer
    private lateinit var sessionStore: NoveliaSessionStore
    private lateinit var repository: NoveliaAuthRepositoryImpl

    @Before
    fun setUp() = runBlocking {
        app = RuntimeEnvironment.getApplication()
        app.dataStore.edit { it.clear() }
        server = MockWebServer()
        server.start()
        sessionStore = NoveliaSessionStore(app)
        repository = NoveliaAuthRepositoryImpl(
            sessionStore = sessionStore,
            authBaseUrl = server.url("/").toString(),
            okHttpClient = OkHttpClient(),
        )
    }

    @After
    fun tearDown(): Unit = runBlocking {
        server.shutdown()
        app.dataStore.edit { it.clear() }
    }

    @Test
    fun `login persists refresh cookie with access token`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader(REFRESH_COOKIE_HEADER, "refresh-token=refresh-login; Path=/; HttpOnly; Secure")
                .setBody(token("alice")),
        )

        val session = repository.login("alice", "password123")

        assertEquals("refresh-login", session.refreshToken)
        assertEquals("refresh-login", sessionStore.getSession()?.refreshToken)
        assertEquals("/auth/login", server.takeRequest().path)
    }

    @Test
    fun `refresh sends cookie and persists rotated refresh token`() = runBlocking {
        sessionStore.saveSession(NoveliaSession(accessToken = "old-access", refreshToken = "refresh-old"))
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader(REFRESH_COOKIE_HEADER, "refresh-token=refresh-new; Path=/; HttpOnly; Secure")
                .setBody(token("alice")),
        )

        val session = repository.refresh("refresh-old")

        assertEquals("refresh-new", session.refreshToken)
        assertEquals("refresh-new", sessionStore.getSession()?.refreshToken)
        val request = server.takeRequest()
        assertEquals("/auth/refresh?app=n", request.path)
        assertEquals("refresh-token=refresh-old", request.getHeader("Cookie"))
        assertEquals("", request.body.readUtf8())
        assertNull(request.getHeader("Authorization"))
    }

    @Test
    fun `web login keeps incoming refresh cookie when response does not rotate it`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(token("alice")))

        val session = repository.completeWebLogin(
            "theme=dark; refresh-token=refresh-web; session=ignored",
        )

        assertEquals("refresh-web", session.refreshToken)
        assertEquals("/auth/refresh?app=n", server.takeRequest().path)
    }

    private fun token(username: String): String {
        val header = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"alg":"HS256"}""".toByteArray())
        val payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(
                """{"sub":"$username","role":"member","exp":2700000000}""".toByteArray(),
            )
        return "$header.$payload.sig"
    }

    private companion object {
        const val REFRESH_COOKIE_HEADER = "Set-Cookie"
    }
}
