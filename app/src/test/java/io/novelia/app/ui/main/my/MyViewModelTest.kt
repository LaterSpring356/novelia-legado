package io.novelia.app.ui.main.my

import android.app.Application
import io.novelia.app.domain.novelia.NoveliaAuthRepository
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaStrikePage
import io.novelia.app.domain.novelia.NoveliaUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MyViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `session read does not block construction and still updates account state`() = runTest(dispatcher) {
        val session = NoveliaSession(
            accessToken = "token",
            user = NoveliaUser(username = "alice"),
        )
        val sessions = MutableStateFlow<NoveliaSession?>(null)
        val gateway = object : NoveliaSessionGateway {
            override suspend fun getSession(): NoveliaSession? = error("unused")

            override fun observeSession() = sessions
        }
        val viewModel = MyViewModel(
            application = RuntimeEnvironment.getApplication(),
            sessionGateway = gateway,
            authRepository = NoOpAuthRepository,
        )

        assertFalse(viewModel.uiState.value.isNoveliaSignedIn)

        sessions.value = session
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isNoveliaSignedIn)
        assertEquals("alice", viewModel.uiState.value.noveliaUsername)
    }

    private object NoOpAuthRepository : NoveliaAuthRepository {
        override suspend fun login(username: String, password: String) = error("unused")
        override suspend fun register(username: String, password: String, email: String, otp: String) = error("unused")
        override suspend fun requestOtp(email: String, type: String, turnstileToken: String?) = error("unused")
        override suspend fun getAttentionStatus() = error("unused")
        override suspend fun resetPassword(email: String, password: String, otp: String) = error("unused")
        override suspend fun completeWebLogin(cookieHeader: String) = error("unused")
        override suspend fun refresh(refreshToken: String) = error("unused")
        override suspend fun logout() = error("unused")
        override suspend fun listStrikes(page: Int): NoveliaStrikePage = error("unused")
        override suspend fun markStrikesRead(throughId: Long) = error("unused")
    }
}
