// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.read.sheet

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.data.entities.Book
import io.novelia.app.ui.book.read.MoreActionIds
import io.novelia.app.ui.book.read.ReadBookButtonConfigItem
import io.novelia.app.ui.book.read.ReadBookIntent
import io.novelia.app.ui.book.read.ReadBookUiState
import io.novelia.app.ui.book.read.ReadMenuActionDef
import io.novelia.app.ui.book.read.ReadMenuButtonInfo
import io.novelia.app.ui.book.read.buildMoreActionDefs
import io.novelia.app.ui.book.read.moveReadConfigItem
import io.novelia.app.ui.book.read.moreActionButtonInfos
import io.novelia.app.ui.book.read.normalizeReadButtonConfig
import io.novelia.app.ui.book.read.selectConfiguredReadMenuActions
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.button.ConfirmDismissButtonsRow
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private data class MoreActionConfigEntry(
    val id: String,
    val enabled: Boolean,
    val icon: ImageVector,
    val label: String,
)

@Composable
fun ReaderMoreActionsSheet(
    show: Boolean,
    state: ReadBookUiState,
    onIntent: (ReadBookIntent) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    var editing by remember(show) { mutableStateOf(false) }
    // 离开配置列表回到网格时内容变矮，通知 Mochi Sheet 重新按内容高度停靠。
    var mochiRefitToken by remember(show) { mutableStateOf(0) }
    val config = remember(state.menuConfig.moreActionItems) {
        normalizeReadButtonConfig(state.menuConfig.moreActionItems, MoreActionIds)
    }
    val infos = remember(context) { moreActionButtonInfos(context) }
    val defs = buildMoreActionDefs(context, state, onIntent)
    val title = stringResource(
        if (editing) R.string.more_actions_config else R.string.more_actions,
    )

    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = title,
        mochiRefitKey = mochiRefitToken,
    ) {
        if (editing) {
            MoreActionsConfigContent(
                items = config,
                infos = infos,
                onCancel = {
                    mochiRefitToken++
                    editing = false
                },
                onSave = { items ->
                    onIntent(ReadBookIntent.SaveMoreActionsConfig(items))
                    mochiRefitToken++
                    editing = false
                },
            )
        } else {
            MoreActionsGrid(
                actions = selectConfiguredReadMenuActions(config, defs),
                onIntent = onIntent,
                onDismissRequest = onDismissRequest,
                onEdit = { editing = true },
            )
        }
    }
}

@Composable
private fun MoreActionsGrid(
    actions: List<ReadMenuActionDef>,
    onIntent: (ReadBookIntent) -> Unit,
    onDismissRequest: () -> Unit,
    onEdit: () -> Unit,
) {
    val configureAction = ReadMenuActionDef(
        id = "configure_more_actions",
        icon = Icons.Default.Settings,
        label = stringResource(R.string.more_actions_config),
        onClick = onEdit,
    )
    val tiles = actions + configureAction
    val pages = tiles.chunked(8).ifEmpty { listOf(emptyList()) }
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val pagerHeight = if (tiles.size > 4) 216.dp else 108.dp

    HorizontalPager(
        state = pagerState,
        modifier = Modifier
            .fillMaxWidth()
            .height(pagerHeight)
            .testTag("more_actions_pager"),
    ) { page ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            pages[page].chunked(4).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    rowItems.forEach { action ->
                        MoreActionTile(
                            action = action,
                            onIntent = onIntent,
                            onDismissRequest = onDismissRequest,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(4 - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreActionTile(
    action: ReadMenuActionDef,
    onIntent: (ReadBookIntent) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var imageStyleExpanded by remember(action.id) { mutableStateOf(false) }
    val isConfigure = action.id == "configure_more_actions"
    val isImageStyle = action.id == "image_style"
    val containerColor = if (action.isActive) {
        LegadoTheme.colorScheme.secondaryContainer
    } else {
        LegadoTheme.colorScheme.surfaceContainerLow
    }
    val iconTint = if (action.isActive) {
        LegadoTheme.colorScheme.primary
    } else {
        LegadoTheme.colorScheme.onSurfaceVariant
    }

    Box(modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(
                    role = Role.Button,
                    onClick = {
                        when {
                            isConfigure -> action.onClick()
                            isImageStyle -> imageStyleExpanded = true
                            else -> {
                                onDismissRequest()
                                action.onClick()
                            }
                        }
                    },
                )
                .semantics {
                    contentDescription = action.label
                    if (action.isActive) selected = true
                }
                .padding(4.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(containerColor),
            ) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = action.label,
                style = LegadoTheme.typography.labelSmall,
                color = LegadoTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (isImageStyle) {
            val options = listOf(
                R.string.btn_default_s to Book.imgStyleDefault,
                R.string.image_style_full to Book.imgStyleFull,
                R.string.image_style_text to Book.imgStyleText,
                R.string.image_style_single to Book.imgStyleSingle,
            )
            RoundDropdownMenu(
                expanded = imageStyleExpanded,
                onDismissRequest = { imageStyleExpanded = false },
            ) { dismiss ->
                options.forEach { (labelRes, style) ->
                    RoundDropdownMenuItem(
                        text = stringResource(labelRes),
                        onClick = {
                            dismiss()
                            imageStyleExpanded = false
                            onDismissRequest()
                            onIntent(ReadBookIntent.MenuImageStyle(style))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreActionsConfigContent(
    items: List<ReadBookButtonConfigItem>,
    infos: List<ReadMenuButtonInfo>,
    onCancel: () -> Unit,
    onSave: (List<ReadBookButtonConfigItem>) -> Unit,
) {
    val infoMap = remember(infos) { infos.associateBy { it.id } }
    var entries by remember(items, infoMap) {
        mutableStateOf(buildMoreActionEntries(items, infoMap))
    }
    val listState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        entries = moveReadConfigItem(entries, from.index, to.index)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
    ) {
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f, fill = false),
        ) {
            items(entries, key = { it.id }) { entry ->
                ReorderableItem(reorderableState, key = entry.id) { isDragging ->
                    val elevation by animateDpAsState(if (isDragging) 4.dp else 0.dp)
                    NormalCard(
                        modifier = Modifier.testTag("more_actions_item_${entry.id}"),
                        elevation = elevation,
                        cornerRadius = 12.dp,
                        containerColor = LegadoTheme.colorScheme.surfaceContainerLow,
                    ) {
                        MoreActionConfigItem(
                            entry = entry,
                            onToggleEnabled = {
                                entries = entries.toggleMoreAction(entry.id)
                            },
                            dragHandleModifier = Modifier
                                .draggableHandle()
                                .testTag("more_actions_drag_${entry.id}"),
                        )
                    }
                }
            }
        }

        ConfirmDismissButtonsRow(
            onDismiss = onCancel,
            onConfirm = {
                onSave(entries.map { ReadBookButtonConfigItem(it.id, it.enabled) })
            },
            dismissText = stringResource(R.string.cancel),
            confirmText = stringResource(R.string.action_save),
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun MoreActionConfigItem(
    entry: MoreActionConfigEntry,
    onToggleEnabled: () -> Unit,
    dragHandleModifier: Modifier = Modifier,
) {
    val alpha = if (entry.enabled) 1f else 0.38f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                imageVector = entry.icon,
                contentDescription = entry.label,
                tint = LegadoTheme.colorScheme.onSurface.copy(alpha = alpha),
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = entry.label,
            style = LegadoTheme.typography.bodyLarge,
            color = LegadoTheme.colorScheme.onSurface.copy(alpha = alpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        )
        IconButton(
            onClick = onToggleEnabled,
            modifier = Modifier
                .size(36.dp)
                .testTag("more_actions_toggle_${entry.id}"),
        ) {
            Icon(
                imageVector = if (entry.enabled) {
                    Icons.Default.Visibility
                } else {
                    Icons.Default.VisibilityOff
                },
                contentDescription = null,
                tint = if (entry.enabled) {
                    LegadoTheme.colorScheme.onSurface
                } else {
                    LegadoTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(
            modifier = dragHandleModifier.size(36.dp),
            onClick = {},
        ) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun buildMoreActionEntries(
    items: List<ReadBookButtonConfigItem>,
    infoMap: Map<String, ReadMenuButtonInfo>,
): List<MoreActionConfigEntry> = items.mapNotNull { item ->
    infoMap[item.id]?.let { info ->
        MoreActionConfigEntry(
            id = item.id,
            enabled = item.enabled,
            icon = info.icon,
            label = info.label,
        )
    }
}

private fun List<MoreActionConfigEntry>.toggleMoreAction(id: String): List<MoreActionConfigEntry> {
    val index = indexOfFirst { it.id == id }
    if (index < 0) return this
    return toMutableList().apply {
        set(index, this[index].copy(enabled = !this[index].enabled))
    }
}
