package io.novelia.app.ui.main

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.novelia.app.R
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.domain.novelia.NoveliaAttentionStatus
import io.novelia.app.domain.novelia.NoveliaAuthRepository
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaStrikePage
import io.novelia.app.ui.main.novelia.auth.NoveliaAuthScreen
import io.novelia.app.ui.main.novelia.auth.NoveliaAuthViewModel
import io.novelia.app.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoveliaAuthLandscapeNavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun authScreenRendersInPortrait() {
        renderAuthScreen(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, Configuration.ORIENTATION_PORTRAIT)
    }

    @Test
    fun authScreenRendersInLandscape() {
        renderAuthScreen(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, Configuration.ORIENTATION_LANDSCAPE)
    }

    private fun renderAuthScreen(requestedOrientation: Int, expectedOrientation: Int) {
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.requestedOrientation = requestedOrientation
        }
        composeRule.waitUntil(15_000) {
            var orientation = Configuration.ORIENTATION_UNDEFINED
            composeRule.activityRule.scenario.onActivity { activity ->
                orientation = activity.resources.configuration.orientation
            }
            orientation == expectedOrientation
        }

        val viewModel = NoveliaAuthViewModel(NoOpAuthRepository)
        composeRule.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = "material"),
                ),
            ) {
                NoveliaAuthScreen(
                    onAuthSuccess = {},
                    onBack = {},
                    viewModel = viewModel,
                )
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithText(
            context.getString(R.string.novelia_auth_placeholder_username_or_email)
        ).assertIsDisplayed()
    }

    private object NoOpAuthRepository : NoveliaAuthRepository {
        override suspend fun login(username: String, password: String): NoveliaSession =
            error("unused")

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
