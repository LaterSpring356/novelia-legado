package io.novelia.app.ui.widget.components.button

import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.LegadoTheme.composeEngine
import io.novelia.app.ui.widget.components.mochi.AppMochiButton
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import ui.feice.mochi.basic.MochiButtonStyle

@Composable
fun PrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    text: String
) {
    when (composeEngine) {
        ComposeEngine.Oxygen -> {
            io.oxygenx.material3.ProvideMaterial3Content {
                io.oxygenx.ui.basic.Button(
                    onClick = onClick,
                    modifier = modifier,
                    enabled = enabled,
                ) {
                    io.novelia.app.ui.widget.components.text.AppText(text)
                }
            }
        }
        ComposeEngine.Miuix -> MiuixButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = MiuixButtonDefaults.buttonColorsPrimary()
        ) {
            MiuixText(text = text, style = LegadoTheme.typography.labelLarge)
        }
        ComposeEngine.Mochi -> AppMochiButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            text = text,
            style = MochiButtonStyle.Filled,
        )
        ComposeEngine.Material, ComposeEngine.Coui -> Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
        ) {
            Text(text = text, style = LegadoTheme.typography.labelLarge)
        }
    }
}

@Composable
fun SecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    text: String
) {
    when (composeEngine) {
        ComposeEngine.Oxygen -> {
            io.oxygenx.material3.ProvideMaterial3Content {
                io.oxygenx.ui.basic.Button(
                    onClick = onClick,
                    modifier = modifier,
                    enabled = enabled,
                    colors = io.oxygenx.ui.basic.ButtonDefaults.secondaryColors(),
                ) {
                    io.novelia.app.ui.widget.components.text.AppText(text)
                }
            }
        }
        ComposeEngine.Miuix -> MiuixButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = MiuixButtonDefaults.buttonColors()
        ) {
            MiuixText(text = text, style = LegadoTheme.typography.labelLarge)
        }
        ComposeEngine.Mochi -> AppMochiButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            text = text,
            style = MochiButtonStyle.Outlined,
        )
        ComposeEngine.Material, ComposeEngine.Coui -> OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
        ) {
            Text(text = text, style = LegadoTheme.typography.labelLarge)
        }
    }
}

