// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.novelia.auth

import android.app.Application
import androidx.datastore.preferences.core.edit
import io.novelia.app.data.novelia.api.NoveliaHttpException
import io.novelia.app.data.repository.dataStore
import io.novelia.app.domain.novelia.NoveliaAttentionStatus
import io.novelia.app.domain.novelia.NoveliaAuthRepository
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaStrikePage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.net.SocketException

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class NoveliaTokenRefresherTest {

    private lateinit var app: Application
    private lateinit var sessionStore: NoveliaSessionStore

    @Before
    fun setUp() = runBlocking {
        app = RuntimeEnvironment.getApplication()
        app.dataStore.edit { it.clear() }
        sessionStore = NoveliaSessionStore(app)
    }

    @After
    fun tearDown(): Unit = runBlocking {
        app.dataStore.edit { it.clear() }
    }

    @Test
    fun `network failure preserves session`() = runBlocking {
        sessionStore.saveSession(NoveliaSession("expired", refreshToken = "refresh-token"))
        val refresher = NoveliaTokenRefresher(
            sessionStore = sessionStore,
            authRepository = fakeAuthRepository {
                throw SocketException("Connection reset")
            },
        )

        assertNull(refresher.onUnauthorized("expired"))
        assertEquals("refresh-token", sessionStore.getSession()?.refreshToken)
    }

    @Test
    fun `explicit unauthorized refresh clears session`() = runBlocking {
        sessionStore.saveSession(NoveliaSession("expired", refreshToken = "refresh-token"))
        val refresher = NoveliaTokenRefresher(
            sessionStore = sessionStore,
            authRepository = fakeAuthRepository {
                throw NoveliaHttpException(401, "invalid refresh token")
            },
        )

        assertNull(refresher.onUnauthorized("expired"))
        assertNull(sessionStore.getSession())
    }

    @Test
    fun `server error preserves session`() = runBlocking {
        sessionStore.saveSession(NoveliaSession("expired", refreshToken = "refresh-token"))
        val refresher = NoveliaTokenRefresher(
            sessionStore = sessionStore,
            authRepository = fakeAuthRepository {
                throw NoveliaHttpException(503, "temporarily unavailable")
            },
        )

        assertNull(refresher.onUnauthorized("expired"))
        assertEquals("refresh-token", sessionStore.getSession()?.refreshToken)
    }

    private fun fakeAuthRepository(
        refresh: suspend (String) -> NoveliaSession,
    ): NoveliaAuthRepository = object : NoveliaAuthRepository {
        override suspend fun login(username: String, password: String): NoveliaSession =
            error("unused")

        override suspend fun register(
            username: String,
            password: String,
            email: String,
            otp: String,
        ): NoveliaSession = error("unused")

        override suspend fun requestOtp(email: String, type: String, turnstileToken: String?) =
            error("unused")

        override suspend fun getAttentionStatus(): NoveliaAttentionStatus = error("unused")

        override suspend fun resetPassword(email: String, password: String, otp: String) =
            error("unused")

        override suspend fun completeWebLogin(cookieHeader: String): NoveliaSession =
            error("unused")

        override suspend fun refresh(refreshToken: String): NoveliaSession = refresh(refreshToken)

        override suspend fun logout() = Unit

        override suspend fun listStrikes(page: Int): NoveliaStrikePage = error("unused")

        override suspend fun markStrikesRead(throughId: Long) = Unit
    }
}
