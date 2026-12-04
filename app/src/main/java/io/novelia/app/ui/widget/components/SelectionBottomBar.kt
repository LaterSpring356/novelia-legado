package io.novelia.app.ui.widget.components

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itos.coui.backdrop.CouiBackdrop
import com.itos.coui.effect.CouiFloatingRenderer
import com.itos.coui.floatingtoolbar.CouiFloatingToolbarDefaults
import com.itos.coui.floatingtoolbar.FloatingToolbar
import com.itos.coui.floatingtoolbar.FloatingToolbarItem
import io.novelia.app.R
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.ThemeResolver
import io.novelia.app.ui.widget.components.coui.LocalCouiPageBackdrop
import io.novelia.app.ui.widget.components.coui.rememberCouiCapsuleRenderer
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.text.AppText
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.FloatingToolbar as MiuixFloatingToolbar
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.theme.LocalContentColor

data class SelectionActions(
    val primaryAction: ActionItem,
    val secondaryActions: List<ActionItem> = emptyList(),
    val onClearSelection: (() -> Unit)? = null,
    val onSelectAll: () -> Unit,
    val onSelectInvert: () -> Unit,
)

data class ActionItem(
    val text: String,
    val icon: ImageVector = Icons.Default.ExpandMore,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SelectionBottomBar(
    modifier: Modifier = Modifier,
    onSelectAll: () -> Unit,
    onSelectInvert: () -> Unit,
    primaryAction: ActionItem,
    secondaryActions: List<ActionItem>
) {
    var showMenu by remember { mutableStateOf(false) }
    val moreActionsDescription = stringResource(R.string.more_menu)
    val isMiuix = ThemeResolver.isMiuixEngine(LegadoTheme.composeEngine)
    val isMochi = LegadoTheme.composeEngine == ComposeEngine.Mochi

    // COUI 玻璃会采样自己的 patch 源；多选栏必须由 AppScaffold 的 overlay 槽位放在正文源之外。
    if (LegadoTheme.composeEngine == ComposeEngine.Coui) {
        val backdrop = LocalCouiPageBackdrop.current
        if (backdrop != null && ThemeResolver.isCouiSupported()) {
            val renderer = rememberCouiCapsuleRenderer()
            if (renderer != null) {
                CouiSelectionBottomBar(
                    modifier = modifier,
                    backdrop = backdrop,
                    renderer = renderer,
                    onSelectAll = onSelectAll,
                    onSelectInvert = onSelectInvert,
                    primaryAction = primaryAction,
                    secondaryActions = secondaryActions,
                )
                return
            }
        }
    }

    if (isMochi) {
        MochiListCard(modifier = modifier) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                MochiIconButton(
                    onClick = onSelectAll,
                    size = 44.dp,
                    style = MochiButtonStyle.Text,
                ) {
                    AppIcon(
                        imageVector = Icons.Default.SelectAll,
                        contentDescription = "Select All",
                        tint = LocalContentColor.current,
                    )
                }
                MochiIconButton(
                    onClick = onSelectInvert,
                    size = 44.dp,
                    style = MochiButtonStyle.Text,
                ) {
                    AppIcon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Invert Selection",
                        tint = LocalContentColor.current,
                    )
                }
                MochiIconButton(
                    onClick = primaryAction.onClick,
                    size = 56.dp,
                    style = MochiButtonStyle.Tonal,
                ) {
                    AppIcon(
                        imageVector = primaryAction.icon,
                        contentDescription = primaryAction.text,
                        tint = LocalContentColor.current,
                    )
                }
                if (secondaryActions.isNotEmpty()) {
                    Box {
                        MochiIconButton(
                            onClick = { showMenu = true },
                            size = 44.dp,
                            style = MochiButtonStyle.Text,
                        ) {
                            AppIcon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = moreActionsDescription,
                                tint = LocalContentColor.current,
                            )
                        }
                        RoundDropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            secondaryActions.forEach { action ->
                                RoundDropdownMenuItem(
                                    text = action.text,
                                    leadingIcon = {
                                        AppIcon(
                                            imageVector = action.icon,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        action.onClick()
                                        showMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    } else if (isMiuix) {
        val selectAllDescription = stringResource(R.string.select_all)
        val invertSelectionDescription = stringResource(R.string.invert_selection)
        val moreActionsDescription = stringResource(R.string.more_menu)
        val iconTint = MiuixTheme.colorScheme.onPrimary
        MiuixFloatingToolbar(
            modifier = modifier,
            color = MiuixTheme.colorScheme.primary,
            cornerRadius = 20.dp,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(8.dp)
            ) {
                MiuixIconButton(onClick = onSelectAll) {
                    MiuixIcon(
                        imageVector = Icons.Default.SelectAll,
                        contentDescription = selectAllDescription,
                        tint = iconTint,
                    )
                }
                MiuixIconButton(onClick = onSelectInvert) {
                    MiuixIcon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = invertSelectionDescription,
                        tint = iconTint,
                    )
                }

                MiuixIconButton(onClick = primaryAction.onClick) {
                    MiuixIcon(
                        imageVector = primaryAction.icon,
                        contentDescription = primaryAction.text,
                        tint = iconTint,
                    )
                }

                if (secondaryActions.isNotEmpty()) {
                    Box {
                        MiuixIconButton(onClick = { showMenu = true }) {
                            MiuixIcon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = moreActionsDescription,
                                tint = iconTint,
                            )
                        }
                        RoundDropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            secondaryActions.forEach { action ->
                                RoundDropdownMenuItem(
                                    text = action.text,
                                    onClick = {
                                        action.onClick()
                                        showMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        HorizontalFloatingToolbar(
            modifier = modifier,
            expanded = true,
            leadingContent = {
                IconButton(onClick = onSelectAll) {
                    AppIcon(
                        imageVector = Icons.Default.SelectAll,
                        contentDescription = "Select All"
                    )
                }
                IconButton(onClick = onSelectInvert) {
                    AppIcon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Invert Selection"
                    )
                }
            },
            trailingContent = {
                if (secondaryActions.isNotEmpty()) {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            AppIcon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = moreActionsDescription
                            )
                        }
                        RoundDropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            secondaryActions.forEach { action ->
                                RoundDropdownMenuItem(
                                    text = action.text,
                                    leadingIcon = {
                                        AppIcon(
                                            imageVector = action.icon,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        action.onClick()
                                        showMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            },
            content = {
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
                        TooltipAnchorPosition.Above
                    ),
                    tooltip = { PlainTooltip { AppText(primaryAction.text) } },
                    state = rememberTooltipState(),
                ) {
                    FilledIconButton(
                        modifier = Modifier.width(64.dp),
                        onClick = primaryAction.onClick,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = LegadoTheme.colorScheme.secondaryContainer,
                            contentColor = LegadoTheme.colorScheme.onSecondaryContainer,
                        ),
                    ) {
                        AppIcon(imageVector = primaryAction.icon, contentDescription = null)
                    }
                }
            }
        )
    }
}


@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@Composable
private fun CouiSelectionBottomBar(
    modifier: Modifier,
    backdrop: CouiBackdrop,
    renderer: CouiFloatingRenderer,
    onSelectAll: () -> Unit,
    onSelectInvert: () -> Unit,
    primaryAction: ActionItem,
    secondaryActions: List<ActionItem>,
) {
    var showMenu by remember { mutableStateOf(false) }
    val selectAllDescription = stringResource(R.string.select_all)
    val invertSelectionDescription = stringResource(R.string.invert_selection)
    val moreActionsDescription = stringResource(R.string.more_menu)
    FloatingToolbar(
        modifier = modifier,
        backdrop = backdrop,
        style = CouiFloatingToolbarDefaults.style(),
        renderer = renderer,
    ) {
        FloatingToolbarItem(onClick = onSelectAll) {
            CouiToolbarActionIcon(Icons.Default.SelectAll, selectAllDescription)
        }
        FloatingToolbarItem(onClick = onSelectInvert) {
            CouiToolbarActionIcon(Icons.Default.Refresh, invertSelectionDescription)
        }
        FloatingToolbarItem(onClick = primaryAction.onClick) {
            CouiToolbarActionIcon(primaryAction.icon, primaryAction.text)
        }
        if (secondaryActions.isNotEmpty()) {
            Box {
                FloatingToolbarItem(onClick = { showMenu = true }) {
                    CouiToolbarActionIcon(AppIcons.MoreVert, moreActionsDescription)
                }
                RoundDropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) {
                    secondaryActions.forEach { action ->
                        RoundDropdownMenuItem(
                            text = action.text,
                            leadingIcon = {
                                AppIcon(
                                    imageVector = action.icon,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                action.onClick()
                                showMenu = false
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CouiToolbarActionIcon(icon: ImageVector, contentDescription: String) {
    AppIcon(
        imageVector = icon,
        contentDescription = contentDescription,
        modifier = Modifier.width(CouiFloatingToolbarDefaults.iconSize),
    )
}
