package io.novelia.app.ui.main.novelia.auth

import io.novelia.app.R
import io.novelia.app.domain.novelia.NoveliaAuthRepository
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaStrikePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 规则层走纯函数（NoveliaAuthRules 返回资源 ID）：不触发 splitties appCtx 初始化，
 * 纯 JVM 即可断言"规则与网站一致"；文案与资源 ID 的一致性由资源本身保证。
 */
class NoveliaAuthValidationTest {


    @Test
    fun `register and reset modes are normalized to login while unavailable`() {
        val repository = object : NoveliaAuthRepository {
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
            ) = error("unused")

            override suspend fun getAttentionStatus() =
                io.novelia.app.domain.novelia.NoveliaAttentionStatus()

            override suspend fun resetPassword(email: String, password: String, otp: String) =
                error("unused")

            override suspend fun completeWebLogin(cookieHeader: String): NoveliaSession =
                error("unused")

            override suspend fun refresh(refreshToken: String): NoveliaSession = error("unused")

            override suspend fun logout() = Unit

            override suspend fun listStrikes(page: Int): NoveliaStrikePage = error("unused")

            override suspend fun markStrikesRead(throughId: Long) = Unit
        }
        val viewModel = NoveliaAuthViewModel(repository)

        viewModel.onIntent(
            NoveliaAuthIntent.ChangeMode(NoveliaAuthMode.Register)
        )
        assertEquals(NoveliaAuthMode.Login, viewModel.uiState.value.mode)

        viewModel.onIntent(
            NoveliaAuthIntent.ChangeMode(NoveliaAuthMode.ResetPassword)
        )
        assertEquals(NoveliaAuthMode.Login, viewModel.uiState.value.mode)
    }

    @Test
    fun `username password email otp rules match website`() {
        assertEquals(
            R.string.novelia_auth_error_username_empty,
            NoveliaAuthRules.usernameErrorRes("")
        )
        assertEquals(
            R.string.novelia_auth_error_username_too_short,
            NoveliaAuthRules.usernameErrorRes("a")
        )
        assertNull(NoveliaAuthRules.usernameErrorRes("alice"))
        assertEquals(
            R.string.novelia_auth_error_username_too_long,
            NoveliaAuthRules.usernameErrorRes("a".repeat(17))
        )

        assertEquals(
            R.string.novelia_auth_error_password_too_short,
            NoveliaAuthRules.passwordErrorRes("1234567")
        )
        assertNull(NoveliaAuthRules.passwordErrorRes("12345678"))
        assertEquals(
            R.string.novelia_auth_error_password_too_long,
            NoveliaAuthRules.passwordErrorRes("a".repeat(101))
        )

        assertEquals(
            R.string.novelia_auth_error_email_invalid,
            NoveliaAuthRules.emailErrorRes("a@b")
        )
        assertNull(NoveliaAuthRules.emailErrorRes("a@b.co"))
        assertEquals(
            R.string.novelia_auth_error_email_empty,
            NoveliaAuthRules.emailErrorRes("  ")
        )

        assertEquals(
            R.string.novelia_auth_error_otp_digits,
            NoveliaAuthRules.otpVerifyErrorRes("12345")
        )
        assertNull(NoveliaAuthRules.otpVerifyErrorRes("123456"))

        assertEquals(
            R.string.novelia_auth_error_otp_length,
            NoveliaAuthRules.otpResetErrorRes("short")
        )
        assertNull(NoveliaAuthRules.otpResetErrorRes("a".repeat(26)))
    }
}
