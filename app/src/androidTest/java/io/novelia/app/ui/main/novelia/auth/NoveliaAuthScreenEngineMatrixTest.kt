// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main.novelia.auth

import android.graphics.Bitmap
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.R
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.domain.novelia.NoveliaAttentionStatus
import io.novelia.app.domain.novelia.NoveliaAuthRepository
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaStrikePage
import io.novelia.app.ui.theme.AppTheme
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.ThemeResolver
import com.itos.coui.theme.CouiTheme
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import splitties.init.injectAsAppCtx

@RunWith(Parameterized::class)
class NoveliaAuthScreenEngineMatrixTest(
    private val configuredEngine: String,
) {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        ApplicationProvider.getApplicationContext<android.app.Application>()
            .injectAsAppCtx()
    }

    @Test
    fun loginRendersDispatchesAndCapturesWithConfiguredEngine() {
        val repository = RecordingAuthRepository()
        val viewModel = NoveliaAuthViewModel(repository)
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = configuredEngine),
                ),
            ) {
                NoveliaAuthScreen(
                    onAuthSuccess = {},
                    onBack = {},
                    viewModel = viewModel,
                )
            }
        }

        val resolvedEngine = ThemeResolver.resolveComposeEngine(configuredEngine)
        val expectedEngine = when (configuredEngine) {
            "miuix" -> ComposeEngine.Miuix
            "mochi" -> ComposeEngine.Mochi
            "coui" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ComposeEngine.Coui
            } else {
                ComposeEngine.Material
            }
            else -> ComposeEngine.Material
        }
        assertEquals(expectedEngine, resolvedEngine)

        compose.waitUntil(10_000) {
            compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size >= 2
        }
        compose.onNodeWithTag("auth_username").assertExists()
        compose.onNodeWithTag("auth_password").assertExists()
        capture("login-${configuredEngine}-${engineFileSuffix(resolvedEngine)}")

        compose.onNodeWithTag("auth_submit")
            .performScrollTo()
            .performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("auth_error"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("auth_error").assertExists()
        assertNull(repository.loginAttempt.get())
        capture("login-error-${configuredEngine}-${engineFileSuffix(resolvedEngine)}")

        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("reader")
        compose.onAllNodes(hasSetTextAction()).onLast().performTextInput("password123")
        compose.onNodeWithTag("auth_password_visibility")
            .assertExists()
            .performClick()
        capture("login-filled-${configuredEngine}-${engineFileSuffix(resolvedEngine)}")
        compose.onAllNodes(hasSetTextAction()).onLast().performImeAction()

        compose.waitUntil(5_000) { repository.loginAttempt.get() != null }
        assertEquals("reader" to "password123", repository.loginAttempt.get())
    }

    @Test
    fun couiAccentUsesTheResolvedAppThemePrimary() {
        val resolvedEngine = ThemeResolver.resolveComposeEngine(configuredEngine)
        if (resolvedEngine != ComposeEngine.Coui) return

        var appPrimary: Color? = null
        var couiAccent: Color? = null
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = configuredEngine),
                ),
            ) {
                val primary = LegadoTheme.colorScheme.primary
                val accent = CouiTheme.colorScheme.accent
                SideEffect {
                    appPrimary = primary
                    couiAccent = accent
                }
                Box(Modifier.fillMaxSize())
            }
        }
        compose.waitForIdle()

        assertEquals(appPrimary, couiAccent)
    }

    @Test
    fun allAuthModesRenderWithEngineSpecificActions() {
        var state by mutableStateOf(NoveliaAuthUiState())
        val intents = mutableListOf<NoveliaAuthIntent>()
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = configuredEngine),
                ),
            ) {
                NoveliaAuthScreenContent(
                    state = state,
                    onIntent = { intents += it },
                    onBack = {},
                )
            }
        }

        val resolvedEngine = ThemeResolver.resolveComposeEngine(configuredEngine)
        waitForTag("auth_username")
        capture("login-content-${configuredEngine}-${engineFileSuffix(resolvedEngine)}")

        compose.runOnIdle {
            state = NoveliaAuthUiState(
                mode = NoveliaAuthMode.Register,
                username = "reader",
                password = "password123",
                email = "reader@example.com",
                otp = "123456",
            )
        }
        waitForTag("auth_otp")
        compose.onNodeWithText(
            ApplicationProvider.getApplicationContext<android.app.Application>()
                .getString(R.string.novelia_auth_spam_hint),
        ).assertExists()
        compose.onNodeWithTag("auth_request_otp").performClick()
        compose.runOnIdle {
            assertTrue(intents.contains(NoveliaAuthIntent.RequestOtp))
        }
        capture("register-${configuredEngine}-${engineFileSuffix(resolvedEngine)}")

        intents.clear()
        compose.runOnIdle {
            state = NoveliaAuthUiState(
                mode = NoveliaAuthMode.ResetPassword,
                password = "password123",
                email = "reader@example.com",
                otp = "abcdefghijklmnopqrstuvwxyz",
            )
        }
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("auth_username"))
                .fetchSemanticsNodes().isEmpty()
        }
        waitForTag("auth_otp")
        compose.onNodeWithTag("auth_request_otp").performClick()
        compose.onNodeWithTag("auth_submit").performScrollTo().performClick()
        compose.runOnIdle {
            assertTrue(intents.contains(NoveliaAuthIntent.RequestOtp))
            assertTrue(intents.contains(NoveliaAuthIntent.Submit))
        }
        capture("reset-${configuredEngine}-${engineFileSuffix(resolvedEngine)}")

        compose.runOnIdle { state = state.copy(loading = true) }
        compose.waitUntil(5_000) {
            compose.onAllNodes(
                androidx.compose.ui.test.hasText(
                    ApplicationProvider.getApplicationContext<android.app.Application>()
                        .getString(R.string.novelia_auth_submitting),
                ),
            ).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForTag(tag: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag(tag))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(tag).assertExists()
    }

    private fun engineFileSuffix(engine: ComposeEngine): String =
        "${engine.name.lowercase()}-api${Build.VERSION.SDK_INT}"

    private fun capture(fileName: String) {
        val bitmap: Bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val directory = InstrumentationRegistry.getInstrumentation().targetContext
            .getExternalFilesDir("auth-engine-evidence")
            ?.apply { mkdirs() }
            ?: error("external evidence directory unavailable")
        FileOutputStream(File(directory, "$fileName.png")).use { output ->
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun engines(): List<Array<String>> = listOf(
            arrayOf("material"),
            arrayOf("miuix"),
            arrayOf("mochi"),
            arrayOf("coui"),
        )
    }

    private class RecordingAuthRepository : NoveliaAuthRepository {
        val loginAttempt = AtomicReference<Pair<String, String>?>(null)

        override suspend fun login(username: String, password: String): NoveliaSession {
            loginAttempt.set(username to password)
            return NoveliaSession(accessToken = "test-token")
        }

        override suspend fun register(
            username: String,
            password: String,
            email: String,
            otp: String,
        ): NoveliaSession = error("unused")

        override suspend fun requestOtp(
            email: String,
            type: String,
            turnstileToken: String?,
        ) = Unit

        override suspend fun getAttentionStatus() = NoveliaAttentionStatus()

        override suspend fun resetPassword(email: String, password: String, otp: String) = Unit

        override suspend fun completeWebLogin(cookieHeader: String): NoveliaSession =
            error("unused")

        override suspend fun refresh(refreshToken: String): NoveliaSession = error("unused")

        override suspend fun logout() = Unit

        override suspend fun listStrikes(page: Int): NoveliaStrikePage = error("unused")

        override suspend fun markStrikesRead(throughId: Long) = Unit
    }
}
