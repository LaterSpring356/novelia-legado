package io.novelia.app.help.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import io.novelia.app.domain.model.PrivateBiometricStatus

/**
 * 系统生物验证弹框的宿主封装。（上游 7b1e90e02a）
 *
 * 只做两件事：探测设备能力，以及在拿到 CryptoObject 的前提下发起验证并把解出的密码交回去。
 * 校验与解锁仍然由 PrivateAccessGateway 用密码完成，生物路径不会绕过密码。
 *
 * 之所以只接受 BIOMETRIC_STRONG：官方明确「允许锁屏凭据回退时不能传 CryptoObject」，
 * 而锁屏凭据回退在本设计里由应用内密码承担，不需要 DEVICE_CREDENTIAL。
 *
 * 与上游的差异：上游从 AppConfigStore 同步读信封；本仓没有同步设置快照基建，
 * 信封由调用方从 PrivateAccessGateway.biometricEnvelopeSnapshot() 取内存快照传入。
 * 密钥被作废时的清盘同样经 [onEnvelopeInvalidated] 回给调用方落盘，
 * 本组件不持有任何存储。
 */
object BiometricUnlockLauncher {

    fun detectStatus(context: Context): PrivateBiometricStatus {
        if (!PrivatePasswordCipher.isBiometricCryptoSupported()) {
            return PrivateBiometricStatus.UnsupportedSystem
        }
        val manager = BiometricManager.from(context)
        return when (manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)) {
            BiometricManager.BIOMETRIC_SUCCESS -> PrivateBiometricStatus.Available
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> PrivateBiometricStatus.NotEnrolled
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> PrivateBiometricStatus.NoHardware
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> PrivateBiometricStatus.Unavailable
            else -> PrivateBiometricStatus.Unavailable
        }
    }

    /**
     * 发起验证。
     *
     * @param ciphertext/iv 生物信封（Keystore 加密的密码）；缺任一视为未开启快捷，走 [onFallback]
     * @param onPassword 生物验证成功且信封解出密码（正常路径）
     * @param onFallback 需要改用应用内密码：设备不可用、信封缺失或用户点了"使用密码"
     * @param onEnvelopeInvalidated 密钥被指纹变更永久作废：信封已解不开，
     *                              调用方应清掉信封与开关（落盘）再走密码回退
     * @param onCancel   用户主动取消验证（返回键、点弹框外部、系统取消）；默认与 [onFallback]
     *                   一致，只有"启动验证"这类必须闭环的场景才需要区分并另行处理
     * @param onError    真正的错误（次数锁定等），调用方应提示用户
     */
    fun launch(
        activity: FragmentActivity,
        title: CharSequence,
        subtitle: CharSequence?,
        negativeButtonText: CharSequence,
        ciphertext: String?,
        iv: String?,
        onPassword: (String) -> Unit,
        onFallback: () -> Unit,
        onEnvelopeInvalidated: () -> Unit = onFallback,
        onCancel: () -> Unit = onFallback,
        onError: (String) -> Unit,
    ) {
        if (ciphertext.isNullOrBlank() || iv.isNullOrBlank()) {
            onFallback()
            return
        }
        val cipher = when (val result = PrivatePasswordCipher.createDecryptCipher(iv)) {
            is PrivatePasswordCipher.DecryptResult.Ready -> result.cipher

            PrivatePasswordCipher.DecryptResult.KeyInvalidated -> {
                // 密钥被"新增/变更指纹"永久作废：信封已经解不开，重建密钥也救不回来。
                // 不清掉的话开关会一直显示"已开启"，而每次解锁都在这里静默回退。
                onEnvelopeInvalidated()
                return
            }

            PrivatePasswordCipher.DecryptResult.Unavailable -> {
                onFallback()
                return
            }
        }

        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val cryptoCipher = result.cryptoObject?.cipher
                    val password = cryptoCipher?.let {
                        PrivatePasswordCipher.decryptPassword(it, ciphertext)
                    }
                    if (password.isNullOrEmpty()) onFallback() else onPassword(password)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    when (errorCode) {
                        // 点了"使用密码"：这是换一条凭据，不是放弃验证
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON -> onFallback()

                        // 用户按返回/取消：这是放弃与否的明确表态
                        BiometricPrompt.ERROR_USER_CANCELED -> onCancel()

                        // 系统取消（旋转、切后台、熄屏…）：不是用户放弃。
                        // 当成拒绝会让"转个屏就退出应用"这种荒唐行为出现在启动门槛上
                        BiometricPrompt.ERROR_CANCELED -> onFallback()

                        else -> onError(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    // 单次识别失败，系统弹框自己会提示重试，无需额外处理
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButtonText(negativeButtonText)
            .build()

        runCatching { prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher)) }
            .onFailure { onFallback() }
    }
}
