package io.novelia.app.ui.main.novelia.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.data.novelia.api.toUserMessage
import io.novelia.app.R
import io.novelia.app.domain.novelia.NoveliaAuthRepository
import io.novelia.app.domain.novelia.NoveliaOtpType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import splitties.init.appCtx

class NoveliaAuthViewModel(
    private val authRepository: NoveliaAuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NoveliaAuthUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<NoveliaAuthEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    private var otpCooldownJob: Job? = null

    fun onIntent(intent: NoveliaAuthIntent) {
        when (intent) {
            is NoveliaAuthIntent.ChangeMode -> _uiState.update {
                // Registration and password recovery are temporarily unavailable until the
                // native client can satisfy the auth service's Cloudflare challenge.
                it.copy(mode = NoveliaAuthMode.Login, error = null, otp = "")
            }
            is NoveliaAuthIntent.UsernameChanged -> _uiState.update {
                it.copy(username = intent.value, error = null)
            }
            is NoveliaAuthIntent.PasswordChanged -> _uiState.update {
                it.copy(password = intent.value, error = null)
            }
            is NoveliaAuthIntent.EmailChanged -> _uiState.update {
                it.copy(email = intent.value, error = null)
            }
            is NoveliaAuthIntent.OtpChanged -> _uiState.update {
                it.copy(otp = intent.value, error = null)
            }
            NoveliaAuthIntent.TogglePasswordVisible -> _uiState.update {
                it.copy(passwordVisible = !it.passwordVisible)
            }
            NoveliaAuthIntent.RequestOtp -> requestOtp()
            NoveliaAuthIntent.Submit -> submit()
        }
    }

    private fun submit() {
        val state = _uiState.value
        val validationError = when (state.mode) {
            NoveliaAuthMode.Login -> validateLogin(state)
            NoveliaAuthMode.Register -> validateRegister(state)
            NoveliaAuthMode.ResetPassword -> validateReset(state)
        }
        if (validationError != null) {
            _uiState.update { it.copy(error = validationError) }
            return
        }
        _uiState.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                when (state.mode) {
                    NoveliaAuthMode.Login -> {
                        authRepository.login(state.username.trim(), state.password)
                        _effects.tryEmit(NoveliaAuthEffect.ShowToast(appCtx.getString(R.string.novelia_auth_toast_login_success)))
                        _effects.tryEmit(NoveliaAuthEffect.AuthSuccess)
                    }
                    NoveliaAuthMode.Register -> {
                        authRepository.register(
                            username = state.username.trim(),
                            password = state.password,
                            email = state.email.trim(),
                            otp = state.otp.trim(),
                        )
                        _effects.tryEmit(NoveliaAuthEffect.ShowToast(appCtx.getString(R.string.novelia_auth_toast_register_success)))
                        _effects.tryEmit(NoveliaAuthEffect.AuthSuccess)
                    }
                    NoveliaAuthMode.ResetPassword -> {
                        authRepository.resetPassword(
                            email = state.email.trim(),
                            password = state.password,
                            otp = state.otp.trim(),
                        )
                        _effects.tryEmit(NoveliaAuthEffect.ShowToast(appCtx.getString(R.string.novelia_auth_toast_reset_success)))
                        _uiState.update {
                            it.copy(
                                mode = NoveliaAuthMode.Login,
                                otp = "",
                                password = "",
                            )
                        }
                    }
                }
                _uiState.update { it.copy(loading = false) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        error = e.toUserMessage(R.string.novelia_auth_error_operation_failed),
                    )
                }
            }
        }
    }

    private fun requestOtp() {
        val state = _uiState.value
        if (state.otpCooldownSec > 0 || state.otpSending || state.loading) return
        val emailError = validateEmail(state.email)
        if (emailError != null) {
            _uiState.update { it.copy(error = emailError) }
            return
        }
        val type = when (state.mode) {
            NoveliaAuthMode.Register -> NoveliaOtpType.VERIFY
            NoveliaAuthMode.ResetPassword -> NoveliaOtpType.RESET_PASSWORD
            NoveliaAuthMode.Login -> return
        }
        _uiState.update { it.copy(otpSending = true, error = null) }
        viewModelScope.launch {
            try {
                authRepository.requestOtp(state.email.trim(), type)
                _effects.tryEmit(NoveliaAuthEffect.ShowToast(appCtx.getString(R.string.novelia_auth_toast_otp_sent)))
                startOtpCooldown()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(error = e.toUserMessage(R.string.novelia_auth_error_otp_send_failed))
                }
                startOtpCooldown()
            } finally {
                _uiState.update { it.copy(otpSending = false) }
            }
        }
    }

    private fun startOtpCooldown() {
        otpCooldownJob?.cancel()
        otpCooldownJob = viewModelScope.launch {
            for (sec in OTP_COOLDOWN_SEC downTo 1) {
                _uiState.update { it.copy(otpCooldownSec = sec) }
                delay(1_000)
            }
            _uiState.update { it.copy(otpCooldownSec = 0) }
        }
    }

    companion object {
        private const val OTP_COOLDOWN_SEC = 60

        fun validateLogin(state: NoveliaAuthUiState): String? {
            if (state.username.isBlank()) {
                return appCtx.getString(R.string.novelia_auth_error_username_empty)
            }
            return validatePassword(state.password)
        }

        fun validateRegister(state: NoveliaAuthUiState): String? {
            validateUsername(state.username)?.let { return it }
            validatePassword(state.password)?.let { return it }
            validateEmail(state.email)?.let { return it }
            return validateOtpVerify(state.otp)
        }

        fun validateReset(state: NoveliaAuthUiState): String? {
            validateEmail(state.email)?.let { return it }
            validateOtpReset(state.otp)?.let { return it }
            return validatePassword(state.password)
        }

        // 规则层（NoveliaAuthRules）只判形状、返回资源 ID；这里负责文案解析。
        private fun res(error: Int?): String? = error?.let { appCtx.getString(it) }

        fun validateUsername(value: String): String? =
            res(NoveliaAuthRules.usernameErrorRes(value))

        fun validatePassword(value: String): String? =
            res(NoveliaAuthRules.passwordErrorRes(value))

        fun validateEmail(value: String): String? =
            res(NoveliaAuthRules.emailErrorRes(value))

        fun validateOtpVerify(value: String): String? =
            res(NoveliaAuthRules.otpVerifyErrorRes(value))

        fun validateOtpReset(value: String): String? =
            res(NoveliaAuthRules.otpResetErrorRes(value))
    }
}

