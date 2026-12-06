package io.novelia.app.ui.widget.components.settingItem

import android.os.Build
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.LocalAppUiConfiguration
import io.novelia.app.ui.theme.LocalHasMiuixPopupHost
import io.novelia.app.ui.theme.LocalMiuixBarBackdrop
import io.novelia.app.ui.widget.components.SplicedColumnDivider
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.OverlaySpinnerPreference

@Composable
fun DropdownListSettingItem(
    title: String,
    selectedValue: String,
    displayEntries: Array<String>,
    entryValues: Array<String>,
    description: String? = null,
    imageVector: ImageVector? = null,
    onValueChange: (String) -> Unit
) {
    val composeEngine = LegadoTheme.composeEngine
    SplicedColumnDivider()

    when (composeEngine) {
        ComposeEngine.Miuix -> {
        val selectedIndex = entryValues.indexOf(selectedValue).coerceAtLeast(0)
        val spinnerItems = displayEntries.map { display ->
            DropdownItem(title = display)
        }

        val startAction: (@Composable () -> Unit)? = imageVector?.let { icon ->
            {
                Icon(
                    imageVector = icon,
                    contentDescription = null
                )
            }
        }
        val onSelectedIndexChange: (Int) -> Unit = { index ->
            onValueChange(entryValues[index])
        }
        val useGlass = LocalHasMiuixPopupHost.current &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            LocalAppUiConfiguration.current.theme.useHyperOs4Components
        if (useGlass) {
            GlassDropdownPreference(
                title = title,
                summary = description,
                items = displayEntries.toList(),
                selectedIndex = selectedIndex,
                backdrop = LocalMiuixBarBackdrop.current,
                startAction = startAction,
                onSelectedIndexChange = onSelectedIndexChange,
            )
        } else {
            OverlaySpinnerPreference(
                title = title,
                summary = description,
                items = spinnerItems,
                selectedIndex = selectedIndex,
                startAction = startAction,
                onSelectedIndexChange = onSelectedIndexChange,
            )
        }
        }
        ComposeEngine.Material, ComposeEngine.Mochi, ComposeEngine.Coui, ComposeEngine.Oxygen -> {

        val currentEntry =
            displayEntries.getOrNull(entryValues.indexOf(selectedValue)) ?: selectedValue

        SettingItem(
            title = title,
            description = description,
            option = currentEntry,
            imageVector = imageVector,
            onClick = { },
            dropdownMenu = { onDismiss ->
                displayEntries.forEachIndexed { index, display ->
                    RoundDropdownMenuItem(
                        text = display,
                        onClick = {
                            onDismiss()
                            onValueChange(entryValues[index])
                        },
                        trailingIcon = if (selectedValue == entryValues[index]) {
                            {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else null
                    )
                }
            }
        )
        }
    }
}
