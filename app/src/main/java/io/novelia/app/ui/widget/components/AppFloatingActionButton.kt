package io.novelia.app.ui.widget.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.widget.components.coui.AppCouiExtendedFloatingActionButton
import io.novelia.app.ui.widget.components.coui.AppCouiFloatingActionButton
import io.novelia.app.ui.widget.components.text.AppText
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.FloatingActionButton as MiuixFloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppFloatingActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tooltipText: String? = null,
    icon: ImageVector? = null,
    containerColor: Color = LegadoTheme.colorScheme.primaryContainer,
    contentColor: Color = LegadoTheme.colorScheme.onPrimaryContainer,
    content: (@Composable () -> Unit)? = null
) {
    val composeEngine = LegadoTheme.composeEngine
    val isMiuix = ThemeResolver.isMiuixEngine(composeEngine)
    val isCoui = composeEngine == ComposeEngine.Coui && ThemeResolver.isCouiSupported()
    val fabContent: @Composable () -> Unit = {
        if (icon != null) {
            if (isMiuix){
                MiuixIcon(
                    imageVector = icon,
                    contentDescription = tooltipText,
                    tint = containerColor
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = tooltipText
                )
            }

        } else {
            content?.invoke()
        }
    }

    if (composeEngine == ComposeEngine.Oxygen) {
        io.oxygenx.material3.ProvideMaterial3Content {
            if (icon != null) {
                val defaults = io.oxygenx.ui.basic.FabDefaults.colors()
                io.oxygenx.ui.basic.FloatingActionButton(
                    onClick = onClick,
                    icon = icon,
                    contentDescription = tooltipText,
                    modifier = modifier,
                    colors = defaults.copy(
                        containerColor = containerColor,
                        contentColor = contentColor,
                    ),
                )
            } else {
                // OxygenX FAB accepts a vector icon only; retain arbitrary custom content on M3.
                FloatingActionButton(
                    onClick = onClick,
                    modifier = modifier,
                    containerColor = containerColor,
                    contentColor = contentColor,
                    content = fabContent,
                )
            }
        }
    } else if (isCoui) {
        AppCouiFloatingActionButton(
            onClick = onClick,
            modifier = modifier,
            containerColor = LegadoTheme.colorScheme.primary,
            content = fabContent,
        )
    } else if (isMiuix) {
        MiuixFloatingActionButton(
            onClick = onClick,
            modifier = modifier,
            content = fabContent,
            containerColor = LegadoTheme.colorScheme.surfaceContainer
        )
    } else {
        if (tooltipText != null) {
            TooltipBox(
                positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                    TooltipAnchorPosition.Above
                ),
                tooltip = { PlainTooltip { AppText(tooltipText) } },
                state = rememberTooltipState(),
            ) {
                FloatingActionButton(
                    onClick = onClick,
                    modifier = modifier,
                    containerColor = containerColor,
                    contentColor = contentColor,
                    content = fabContent
                )
            }
        } else {
            FloatingActionButton(
                onClick = onClick,
                modifier = modifier,
                containerColor = containerColor,
                contentColor = contentColor,
                content = fabContent
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppExtendedFloatingActionButton(
    onClick: () -> Unit,
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    containerColor: Color = LegadoTheme.colorScheme.primaryContainer,
    contentColor: Color = LegadoTheme.colorScheme.onPrimaryContainer,
) {
    val composeEngine = LegadoTheme.composeEngine
    val isMiuix = ThemeResolver.isMiuixEngine(composeEngine)
    val isCoui = composeEngine == ComposeEngine.Coui && ThemeResolver.isCouiSupported()
    if (isCoui) {
        AppCouiExtendedFloatingActionButton(
            onClick = onClick,
            icon = icon,
            text = text,
            modifier = modifier,
            containerColor = LegadoTheme.colorScheme.primary,
        )
    } else if (isMiuix) {
        MiuixFloatingActionButton(
            onClick = onClick,
            modifier = modifier,
            containerColor = LegadoTheme.colorScheme.surfaceContainer,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuixIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = LegadoTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                MiuixText(text = text)
            }
        }
    } else {
        ExtendedFloatingActionButton(
            onClick = onClick,
            modifier = modifier,
            icon = { Icon(imageVector = icon, contentDescription = null) },
            text = { AppText(text = text) },
            containerColor = containerColor,
            contentColor = contentColor,
        )
    }
}

@Composable
fun AnimatedFabSlot(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn() + scaleIn(initialScale = 0.8f),
        exit = fadeOut() + scaleOut(targetScale = 0.8f),
    ) {
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppSmallCircleFab(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val isMiuix = ThemeResolver.isMiuixEngine(LegadoTheme.composeEngine)
    val containerColor = if (isMiuix) {
        LegadoTheme.colorScheme.surfaceContainer
    } else {
        LegadoTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isMiuix) {
        LegadoTheme.colorScheme.onSurface
    } else {
        LegadoTheme.colorScheme.onPrimaryContainer
    }
    if (onLongClick == null && !isMiuix) {
        SmallFloatingActionButton(
            onClick = onClick,
            modifier = modifier,
            containerColor = containerColor,
            contentColor = contentColor,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
            )
        }
    } else if (onLongClick == null) {
        MiuixFloatingActionButton(
            onClick = onClick,
            modifier = modifier
                .size(40.dp)
                .clip(CircleShape),
            containerColor = containerColor,
        ) {
            MiuixIcon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
        }
    } else {
        Surface(
            modifier = modifier
                .size(40.dp)
                .clip(CircleShape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
            shadowElevation = 6.dp,
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (isMiuix) {
                    MiuixIcon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

data class FabMenuItem(
    val icon: ImageVector,
    val label: String,
    val action: () -> Unit
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AppFloatingActionButtonMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<FabMenuItem>,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    focusRequester: FocusRequester = remember { FocusRequester() }
) {
    val isMiuix = ThemeResolver.isMiuixEngine(LegadoTheme.composeEngine)

    if (isMiuix) {
        Column(
            modifier = modifier.padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items.forEachIndexed { index, (icon, label, action) ->
                AnimatedVisibility(
                    visible = expanded,
                    enter = fadeIn(tween(delayMillis = index * 40)) +
                            scaleIn(tween(delayMillis = index * 40), initialScale = 0.8f),
                    exit = fadeOut(tween(80)) + scaleOut(tween(80), targetScale = 0.8f)
                ) {
                    Button(
                        onClick = {
                            action()
                            onExpandedChange(false)
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiuixIcon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            MiuixText(
                                text = label,
                                style = MiuixTheme.textStyles.subtitle
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn() + scaleIn(initialScale = 0.8f),
                exit = fadeOut() + scaleOut(targetScale = 0.8f)
            ) {
                MiuixFloatingActionButton(
                    onClick = { onExpandedChange(!expanded) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        MiuixIcon(
                            imageVector = if (expanded) Icons.Filled.Close
                            else Icons.AutoMirrored.Filled.MenuOpen,
                            contentDescription = "Menu",
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.menu), color = Color.White)
                    }
                }
            }
        }
    } else {
        FloatingActionButtonMenu(
            modifier = modifier,
            expanded = expanded,
            button = {
                ToggleFloatingActionButton(
                    modifier = Modifier
                        .animateFloatingActionButton(
                            visible = visible,
                            alignment = Alignment.BottomEnd,
                        )
                        .focusRequester(focusRequester),
                    checked = expanded,
                    onCheckedChange = { onExpandedChange(!expanded) },
                ) {
                    val imageVector by remember {
                        derivedStateOf {
                            if (checkedProgress > 0.5f) Icons.Filled.Close
                            else Icons.AutoMirrored.Filled.MenuOpen
                        }
                    }
                    Icon(
                        imageVector = imageVector,
                        contentDescription = "Menu",
                        modifier = Modifier.animateIcon({ checkedProgress }),
                    )
                }
            }
        ) {
            items.forEach { (icon, label, action) ->
                FloatingActionButtonMenuItem(
                    onClick = {
                        action()
                        onExpandedChange(false)
                    },
                    icon = { Icon(icon, contentDescription = null) },
                    text = { Text(text = label) }
                )
            }
        }
    }
}

