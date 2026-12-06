package io.novelia.app.domain.novelia

interface NoveliaAuthRepository {
    /** Username/password login against auth.novelia.cc (returns JWT text). */
    suspend fun login(username: String, password: String): NoveliaSession

    /** Full register with email + OTP (same payload as the website form). */
    suspend fun register(
        username: String,
        password: String,
        email: String,
        otp: String,
    ): NoveliaSession

    /**
     * Request email OTP.
     * [type] is `verify` for register, `reset_password` for password reset.
     */
    suspend fun requestOtp(email: String, type: String, turnstileToken: String? = null)

    suspend fun getAttentionStatus(): NoveliaAttentionStatus

    /** Reset password with email OTP (26-char code on website). */
    suspend fun resetPassword(email: String, password: String, otp: String)

    /**
     * After the official auth portal sets session cookies in WebView,
     * exchange them for an access JWT via `POST auth/refresh?app=n`.
     */
    suspend fun completeWebLogin(cookieHeader: String): NoveliaSession

    suspend fun refresh(refreshToken: String): NoveliaSession

    suspend fun logout()

    /** 认证服务上的处罚记录；论坛服务不提供这些端点。 */
    suspend fun listStrikes(page: Int = 0): NoveliaStrikePage
    suspend fun markStrikesRead(throughId: Long)
}

object NoveliaOtpType {
    const val VERIFY = "verify"
    const val RESET_PASSWORD = "reset_password"
}

data class NoveliaAttentionStatus(
    val hasUnreadStrikes: Boolean = false,
)

