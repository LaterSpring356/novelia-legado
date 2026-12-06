package io.novelia.app.ui.widget.components.button

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.LegadoTheme.composeEngine
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.text.AppText
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ToggleChip(
    label: String,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    checkedContentDescription: String? = null,
    uncheckedContentDescription: String? = null,
) {
    val isSelected = selected
    val checkedDescription = checkedContentDescription ?: stringResource(R.string.ui_selected)
    val uncheckedDescription = uncheckedContentDescription ?: stringResource(R.string.ui_not_selected)
    if (composeEngine == ComposeEngine.Oxygen) {
        io.oxygenx.material3.ProvideMaterial3Content {
            io.oxygenx.ui.basic.Chip(
                onClick = onToggle,
                label = { AppText(label) },
                modifier = modifier.semantics {
                    role = Role.Checkbox
                    toggleableState = if (isSelected) ToggleableState.On else ToggleableState.Off
                    stateDescription = if (isSelected) checkedDescription else uncheckedDescription
                },
                selected = selected,
            )
        }
    } else if (composeEngine == ComposeEngine.Mochi) {
        val containerColor = if (isSelected) {
            LegadoTheme.colorScheme.primaryContainer
        } else {
            LegadoTheme.colorScheme.surfaceContainer
        }
        val contentColor = if (isSelected) {
            LegadoTheme.colorScheme.onPrimaryContainer
        } else {
            LegadoTheme.colorScheme.onSurface
        }
        NormalCard(
            modifier = modifier.semantics {
                role = Role.Checkbox
                toggleableState = if (isSelected) ToggleableState.On else ToggleableState.Off
                stateDescription = if (isSelected) checkedDescription else uncheckedDescription
            },
            onClick = onToggle,
            cornerRadius = 20.dp,
            containerColor = containerColor,
            contentColor = contentColor,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                if (isSelected) {
                    AppIcon(
                        imageVector = Icons.Default.Check,
                        contentDescription = checkedDescription,
                        modifier = Modifier.size(18.dp),
                        tint = contentColor,
                    )
                    Spacer(Modifier.width(6.dp))
                }
                AppText(
                    text = label,
                    style = LegadoTheme.typography.labelMediumEmphasized,
                    maxLines = 1,
                    color = contentColor,
                )
            }
        }
    } else if (ThemeResolver.isMiuixEngine(composeEngine)) {
        MiuixIconButton(
            onClick = onToggle,
            modifier = modifier.semantics {
                role = Role.Checkbox
                toggleableState = if (isSelected) {
                    ToggleableState.On
                } else {
                    ToggleableState.Off
                }
                stateDescription = if (isSelected) {
                    checkedDescription
                } else {
                    uncheckedDescription
                }
            },
            backgroundColor = if (selected) {
                MiuixTheme.colorScheme.primaryContainer
            } else {
                MiuixTheme.colorScheme.surfaceContainer
            }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                AnimatedVisibility(visible = selected) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MiuixIcon(
                            imageVector = Icons.Default.Check,
                            contentDescription = checkedDescription,
                            modifier = Modifier.size(18.dp),
                            tint = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                }

                MiuixText(
                    text = label,
                    style = LegadoTheme.typography.labelMediumEmphasized,
                    maxLines = 1,
                    softWrap = false,
                    color = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface
                )
            }
        }
    } else {
        FilterChip(
            selected = selected,
            onClick = onToggle,
            modifier = modifier,
            label = { Text(label) },
            leadingIcon = if (selected) {
                {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = checkedDescription,
                        Modifier.size(FilterChipDefaults.IconSize)
                    )
                }
            } else null
        )
    }
}

