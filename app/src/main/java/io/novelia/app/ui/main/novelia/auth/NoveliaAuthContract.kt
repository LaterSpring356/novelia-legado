package io.novelia.app.ui.main.novelia.auth

import androidx.compose.runtime.Stable
import io.novelia.app.R

enum class NoveliaAuthMode {
    Login,
    Register,
    ResetPassword,
}

@Stable
data class NoveliaAuthUiState(
    val mode: NoveliaAuthMode = NoveliaAuthMode.Login,
    val username: String = "",
    val password: String = "",
    val email: String = "",
    val otp: String = "",
    val passwordVisible: Boolean = false,
    val loading: Boolean = false,
    val otpSending: Boolean = false,
    val otpCooldownSec: Int = 0,
    val error: String? = null,
)

sealed interface NoveliaAuthIntent {
    data class ChangeMode(val mode: NoveliaAuthMode) : NoveliaAuthIntent
    data class UsernameChanged(val value: String) : NoveliaAuthIntent
    data class PasswordChanged(val value: String) : NoveliaAuthIntent
    data class EmailChanged(val value: String) : NoveliaAuthIntent
    data class OtpChanged(val value: String) : NoveliaAuthIntent
    data object TogglePasswordVisible : NoveliaAuthIntent
    data object RequestOtp : NoveliaAuthIntent
    data object Submit : NoveliaAuthIntent
}

sealed interface NoveliaAuthEffect {
    data object AuthSuccess : NoveliaAuthEffect
    data class ShowToast(val message: String) : NoveliaAuthEffect
}

/**
 * 注册/登录校验规则的纯函数层。
 *
 * 原实现直接 appCtx.getString，纯 JVM 单测触发 splitties 未初始化检查；
 * 规则只判形状、返回资源 ID，文案解析收在 ViewModel/Composable 调用地。
 */
object NoveliaAuthRules {
    fun usernameErrorRes(value: String): Int? = when {
        value.isBlank() -> R.string.novelia_auth_error_username_empty
        value.length < 2 -> R.string.novelia_auth_error_username_too_short
        value.length > 16 -> R.string.novelia_auth_error_username_too_long
        else -> null
    }

    fun passwordErrorRes(value: String): Int? = when {
        value.isBlank() -> R.string.novelia_auth_error_password_empty
        value.length < 8 -> R.string.novelia_auth_error_password_too_short
        value.length > 100 -> R.string.novelia_auth_error_password_too_long
        else -> null
    }

    fun emailErrorRes(value: String): Int? = when {
        value.isBlank() -> R.string.novelia_auth_error_email_empty
        !EMAIL_REGEX.matches(value.trim()) -> R.string.novelia_auth_error_email_invalid
        else -> null
    }

    fun otpVerifyErrorRes(value: String): Int? = when {
        value.isBlank() -> R.string.novelia_auth_error_otp_empty
        !value.matches(Regex("""^\d{6}$""")) -> R.string.novelia_auth_error_otp_digits
        else -> null
    }

    fun otpResetErrorRes(value: String): Int? = when {
        value.isBlank() -> R.string.novelia_auth_error_otp_empty
        value.length != 26 -> R.string.novelia_auth_error_otp_length
        else -> null
    }

    val EMAIL_REGEX: Regex = Regex(
        "[a-z0-9!#\$%&'*+/=?^_`{|}~-]+(?:\\.[a-z0-9!#\$%&'*+/=?^_`{|}~-]+)*@" +
            "(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.)+[a-z0-9](?:[a-z0-9-]*[a-z0-9])?",
        RegexOption.IGNORE_CASE,
    )
}

