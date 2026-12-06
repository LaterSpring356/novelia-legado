package io.novelia.app.ui.book.read.sheet

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.novelia.app.R
import io.novelia.app.ui.book.read.*
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetActionStyle
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetMenuAction
import kotlinx.collections.immutable.persistentListOf
import io.novelia.app.ui.widget.components.text.AppText
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadThemeManagerSheet(
    state: ReadThemeManagerUiState,
    style: ReadBookStyleConfig,
    onIntent: (ReadBookIntent) -> Unit,
    onDismiss: () -> Unit,
) {
    val grid = rememberLazyGridState()
    val flowScroll = rememberScrollState()
    val items = remember(style.themeItems, state.query, state.managing) {
        style.themeItems.filter { state.managing || it.name.contains(state.query, true) }
    }
    val reorder = rememberReorderableLazyGridState(grid) { from, to ->
        onIntent(ReadBookIntent.MoveTheme(from.key as String, to.key as String))
    }
    val listHeight = with(LocalDensity.current) {
        (LocalWindowInfo.current.containerSize.height.toDp() * .45f).coerceAtLeast(100.dp)
    }
    var previousCount by remember { mutableIntStateOf(style.themeItems.size) }
    LaunchedEffect(style.themeItems.size) {
        if (style.themeItems.size > previousCount) {
            withFrameNanos { }
            if (state.flowLayout) flowScroll.animateScrollTo(flowScroll.maxValue)
            else grid.animateScrollToItem((items.size - 1).coerceAtLeast(0))
        }
        previousCount = style.themeItems.size
    }
    AppModalBottomSheet(
        show = true, title = stringResource(R.string.read_theme_manager),
        onDismissRequest = {
            onIntent(ReadBookIntent.ThemeManage(false))
            onDismiss()
        },
        endSheetAction = SheetAction(
            icon = Icons.Default.MoreVert,
            contentDescription = stringResource(R.string.read_theme_manage),
            compact = true,
            menu = persistentListOf<SheetMenuAction>().builder().apply {
                add(SheetMenuAction(
                    id = "manage",
                    label = stringResource(R.string.read_theme_manage),
                    onClick = { onIntent(ReadBookIntent.ThemeManage(!state.managing)) },
                ))
                add(SheetMenuAction(
                    id = "import-new",
                    label = stringResource(R.string.read_theme_import_new),
                    onClick = { onIntent(ReadBookIntent.OpenThemeImport(true)) },
                ))
                add(SheetMenuAction(
                    id = "import-replace",
                    label = stringResource(R.string.read_theme_import_replace),
                    onClick = { onIntent(ReadBookIntent.OpenThemeImport(false)) },
                ))
                (2..6).forEach { count ->
                    add(SheetMenuAction(
                        id = "columns-$count",
                        label = stringResource(R.string.read_theme_columns, count),
                        onClick = { onIntent(ReadBookIntent.ThemeColumns(count)) },
                    ))
                }
            }.build(),
        ),
    ) {
        BackHandler(state.managing && state.deleteIds.isEmpty()) {
            onIntent(ReadBookIntent.ThemeManage(false))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.managing) {
                SmallTonalButton(onClick = { onIntent(ReadBookIntent.ThemeManage(false)) }, icon = Icons.Default.Close,
                    contentDescription = stringResource(R.string.cancel))
                AppText(stringResource(R.string.read_theme_selected, state.selectedIds.size), modifier = Modifier.weight(1f))
            } else {
                OutlinedTextField(
                    value = state.query, onValueChange = { onIntent(ReadBookIntent.ThemeQuery(it)) },
                    singleLine = true, label = { AppText(stringResource(R.string.search)) },
                    modifier = Modifier.weight(1f),
                )
                SmallTonalButton(onClick = { onIntent(ReadBookIntent.AddReadStyleConfig) }, icon = Icons.Default.Add,
                    contentDescription = stringResource(R.string.add))
            }
            SmallTonalButton(onClick = { onIntent(ReadBookIntent.ThemeFlowLayout(!state.flowLayout)) },
                icon = if (state.flowLayout) Icons.Default.GridView else Icons.Default.ViewList,
                contentDescription = stringResource(R.string.read_theme_layout))
            SmallTonalButton(onClick = { onIntent(ReadBookIntent.ToggleDayNight) },
                icon = if (LegadoTheme.isDark) Icons.Default.DarkMode else Icons.Default.LightMode,
                contentDescription = stringResource(R.string.read_theme_day_night))
        }
        Spacer(Modifier.height(8.dp))
        val click: (ReadThemeItem, Boolean) -> Unit = { item, edit ->
            if (state.managing) onIntent(ReadBookIntent.ToggleTheme(item.id)) else {
                val index = style.themeItems.indexOfFirst { it.id == item.id }
                if (index >= 0) {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.StyleSelect(index)))
                    if (edit) onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.BgTextConfig))
                }
            }
        }
        if (state.flowLayout) {
            FlowRow(
                modifier = Modifier.fillMaxWidth().height(listHeight).verticalScroll(flowScroll),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEach { item ->
                    SmallTonalButton(
                        onClick = { click(item, false) }, onLongClick = { click(item, true) },
                        text = item.name.ifBlank { stringResource(R.string.text_bg_style) },
                        icon = if (state.managing && item.preset) Icons.Default.Lock else null,
                        selected = if (state.managing) item.id in state.selectedIds
                            else style.themeItems.getOrNull(style.styleSelect)?.id == item.id,
                        contentColor = Color(item.textColor),
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(state.columns), state = grid,
                modifier = Modifier.fillMaxWidth().height(listHeight),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(items, key = { it.id }, contentType = { "theme" }) { item ->
                    ReorderableItem(reorder, key = item.id, enabled = state.managing && !item.preset) { _ ->
                        ThemePreview(
                            item = item,
                            selected = if (state.managing) item.id in state.selectedIds
                                else style.themeItems.getOrNull(style.styleSelect)?.id == item.id,
                            onClick = { click(item, false) }, onLongClick = { click(item, true) },
                            dragModifier = if (state.managing && !item.preset) Modifier.draggableHandle() else null,
                        )
                    }
                }
            }
        }
        if (state.managing) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SmallTonalButton(onClick = { onIntent(ReadBookIntent.SelectAllThemes) }, text = stringResource(R.string.select_all))
                SmallTonalButton(onClick = { onIntent(ReadBookIntent.InvertThemeSelection) }, text = stringResource(R.string.read_theme_invert))
                SmallTonalButton(onClick = { onIntent(ReadBookIntent.RequestDeleteThemes) }, icon = Icons.Default.Delete,
                    enabled = state.selectedIds.isNotEmpty(), contentDescription = stringResource(R.string.delete))
                SmallTonalButton(onClick = { onIntent(ReadBookIntent.ExportThemes(false)) }, icon = Icons.Default.Upload,
                    enabled = state.selectedIds.isNotEmpty(), contentDescription = stringResource(R.string.export))
                SmallTonalButton(onClick = { onIntent(ReadBookIntent.ExportThemes(true)) }, icon = Icons.Default.Share,
                    enabled = state.selectedIds.isNotEmpty(), contentDescription = stringResource(R.string.share))
                SmallTonalButton(onClick = { onIntent(ReadBookIntent.MoveThemesToEdge(true)) }, icon = Icons.Default.VerticalAlignTop,
                    enabled = state.selectedIds.isNotEmpty(), contentDescription = stringResource(R.string.read_theme_to_top))
                SmallTonalButton(onClick = { onIntent(ReadBookIntent.MoveThemesToEdge(false)) }, icon = Icons.Default.VerticalAlignBottom,
                    enabled = state.selectedIds.isNotEmpty(), contentDescription = stringResource(R.string.read_theme_to_bottom))
            }
        }
    }
    AppAlertDialog(
        show = state.deleteIds.isNotEmpty(), title = stringResource(R.string.delete),
        text = stringResource(R.string.read_theme_delete_confirm, state.deleteIds.size),
        onDismissRequest = { onIntent(ReadBookIntent.CancelDeleteThemes) },
        onDismiss = { onIntent(ReadBookIntent.CancelDeleteThemes) },
        onConfirm = { onIntent(ReadBookIntent.ConfirmDeleteThemes) },
    )
}

@Composable
private fun ThemePreview(
    item: ReadThemeItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    dragModifier: Modifier?,
) {
    NormalCard(
        modifier = Modifier.fillMaxWidth().aspectRatio(44f / 56f),
        containerColor = Color(item.backgroundColor), onClick = onClick, onLongClick = onLongClick,
    ) {
        Box(Modifier.fillMaxSize()) {
            item.backgroundPath?.let {
                AsyncImage(model = it, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize())
            }
            AppText(item.name.ifBlank { stringResource(R.string.text_bg_style) }, color = Color(item.textColor),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(8.dp))
            if (selected) {
                AppText("✓", modifier = Modifier.align(Alignment.BottomCenter)
                    .background(LegadoTheme.colorScheme.surfaceContainer), color = LegadoTheme.colorScheme.primary)
            }
            if (dragModifier != null) {
                SmallTonalButton(onClick = {}, icon = Icons.Default.DragHandle,
                    modifier = dragModifier.align(Alignment.TopEnd),
                    contentDescription = stringResource(R.string.read_theme_reorder))
            } else if (item.preset) {
                AppText("●", modifier = Modifier.align(Alignment.TopEnd).padding(4.dp), color = Color(item.textColor))
            }
        }
    }
}
