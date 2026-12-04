package io.novelia.app.ui.config.privateConfig

import android.Manifest
import android.app.Activity
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.help.security.BiometricEnvelopeWriter
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.privacy.findFragmentActivity
import io.novelia.app.utils.SystemUtils
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.flow.collectLatest
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun PrivateConfigRouteScreen(
    onBackClick: () -> Unit,
    viewModel: PrivateConfigViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // 资源串在 composable 作用域内解析：LocalContext.current.getString 不感知配置变化
    val envelopeTitle = stringResource(R.string.private_biometric_enable_title)
    val envelopeSubtitle = stringResource(R.string.private_biometric_enable_subtitle)
    val cancelLabel = stringResource(R.string.cancel)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(viewModel, context) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is PrivateConfigEffect.ShowMessage -> context.toastOnUi(effect.message)

                PrivateConfigEffect.RequestNotificationPermission -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        Toast.makeText(
                            context,
                            R.string.permission_not_required,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                PrivateConfigEffect.RequestBatteryPermission -> {
                    (context as? Activity)?.let(SystemUtils::ignoreBatteryOptimization)
                }

                /**
                 * 密码已过校验，这里发起真实的生物认证产出信封（auth-per-use 密钥连加密都要认证）。
                 * 与上游的差异：本仓不存密码明文，封信封所需密码由用户刚在确认框里输入、
                 * 经 effect 传到这里，即用即弃。
                 */
                is PrivateConfigEffect.LaunchBiometricEnvelope -> {
                    val activity = context.findFragmentActivity()
                    if (activity == null) {
                        Toast.makeText(
                            context,
                            R.string.private_biometric_unavailable,
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        BiometricEnvelopeWriter.launch(
                            activity = activity,
                            title = envelopeTitle,
                            subtitle = envelopeSubtitle,
                            negativeButtonText = cancelLabel,
                            password = effect.password,
                            onSealed = { ciphertext, iv ->
                                viewModel.onIntent(
                                    PrivateConfigIntent.StoreBiometricEnvelope(ciphertext, iv)
                                )
                            },
                            onError = {
                                Toast.makeText(
                                    context,
                                    R.string.private_biometric_unavailable,
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            // 用户主动放弃：开关保持关闭，不需要额外提示
                            onCancel = {},
                        )
                    }
                }
            }
        }
    }

    PrivateConfigScreen(
        state = state,
        onIntent = viewModel::onIntent,
        onBackClick = onBackClick,
    )

    if (state.showEnvelopePasswordDialog) {
        var password by remember { mutableStateOf("") }
        AppAlertDialog(
            show = true,
            onDismissRequest = { viewModel.dismissEnvelopePasswordDialog() },
            title = envelopeTitle,
            text = envelopeSubtitle,
            content = {
                AppTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = stringResource(R.string.private_unlock_password_title),
                    backgroundColor = LegadoTheme.colorScheme.surface,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmText = stringResource(R.string.ok),
            onConfirm = {
                viewModel.onIntent(PrivateConfigIntent.ConfirmEnvelopePassword(password))
            },
            dismissText = stringResource(R.string.cancel),
            onDismiss = { viewModel.dismissEnvelopePasswordDialog() },
        )
    }
}
