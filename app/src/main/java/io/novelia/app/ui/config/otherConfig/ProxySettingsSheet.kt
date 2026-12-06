package io.novelia.app.ui.config.otherConfig

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.help.http.AppProxyConfig
import io.novelia.app.help.http.AppProxySettings
import io.novelia.app.help.http.AppProxyType
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.SplicedColumnGroup
import io.novelia.app.ui.widget.components.button.ConfirmDismissButtonsRow
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.settingItem.DropdownListSettingItem
import io.novelia.app.ui.widget.components.settingItem.SwitchSettingItem
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.utils.toastOnUi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProxySettingsSheet(
    show: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val initial = remember(show) { AppProxySettings.current() }
    var enabled by remember(show) { mutableStateOf(initial.enabled) }
    var type by remember(show) { mutableStateOf(initial.type) }
    var host by remember(show) { mutableStateOf(initial.host) }
    var port by remember(show) {
        mutableStateOf(initial.port.takeIf { it > 0 }?.toString().orEmpty())
    }
    var username by remember(show) { mutableStateOf(initial.username) }
    var password by remember(show) { mutableStateOf(initial.password) }

    AppModalBottomSheet(
        show = show,
        title = stringResource(R.string.proxy_settings),
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            SwitchSettingItem(
                title = stringResource(R.string.proxy_enabled),
                description = stringResource(R.string.proxy_scope_note),
                checked = enabled,
                onCheckedChange = { enabled = it },
            )

            if (enabled) {
                Spacer(Modifier.height(12.dp))
                SplicedColumnGroup {
                    DropdownListSettingItem(
                        title = stringResource(R.string.proxy_type),
                        selectedValue = type.value,
                        displayEntries = arrayOf("HTTP", "SOCKS5"),
                        entryValues = arrayOf(AppProxyType.Http.value, AppProxyType.Socks5.value),
                        onValueChange = { type = AppProxyType.fromValue(it) },
                    )
                }

                Spacer(Modifier.height(16.dp))
                AppTextField(
                    value = host,
                    onValueChange = { host = it },
                    modifier = Modifier.fillMaxWidth(),
                    backgroundColor = LegadoTheme.colorScheme.onSheetContent,
                    label = stringResource(R.string.proxy_host),
                )

                Spacer(Modifier.height(12.dp))
                AppTextField(
                    value = port,
                    onValueChange = { value ->
                        port = value.filter(Char::isDigit).take(5)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    backgroundColor = LegadoTheme.colorScheme.onSheetContent,
                    label = stringResource(R.string.proxy_port),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )

                if (type == AppProxyType.Http) {
                    Spacer(Modifier.height(12.dp))
                    AppTextField(
                        value = username,
                        onValueChange = { username = it },
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = LegadoTheme.colorScheme.onSheetContent,
                        label = stringResource(R.string.proxy_username),
                    )

                    Spacer(Modifier.height(12.dp))
                    AppTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = LegadoTheme.colorScheme.onSheetContent,
                        label = stringResource(R.string.proxy_password),
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            ConfirmDismissButtonsRow(
                modifier = Modifier.fillMaxWidth(),
                onDismiss = onDismiss,
                onConfirm = {
                    val parsedPort = port.toIntOrNull()
                    if (enabled && (host.isBlank() || parsedPort == null || parsedPort !in 1..65535)) {
                        context.toastOnUi(R.string.proxy_invalid)
                        return@ConfirmDismissButtonsRow
                    }
                    val keepAuthentication = type == AppProxyType.Http
                    AppProxySettings.update(
                        AppProxyConfig(
                            enabled = enabled,
                            type = type,
                            host = host,
                            port = parsedPort ?: 0,
                            username = if (keepAuthentication) username else "",
                            password = if (keepAuthentication) password else "",
                        )
                    )
                    onDismiss()
                },
                dismissText = stringResource(R.string.cancel),
                confirmText = stringResource(R.string.ok),
            )
        }
    }
}

@Composable
fun proxySettingsSummary(): String {
    val config = AppProxySettings.current()
    return if (config.enabled && config.proxyOrNull() != null) {
        config.displayAddress
    } else {
        stringResource(R.string.proxy_disabled)
    }
}
