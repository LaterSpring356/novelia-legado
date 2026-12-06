package io.novelia.app.ui.main.bookshelf

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.data.novelia.NoveliaFavoredFolderStore
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaFavoredFolder
import io.novelia.app.domain.novelia.NoveliaShelfIds
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.button.series.MediumPlainButton
import io.novelia.app.ui.widget.components.card.SelectionItemCard
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetActionStyle
import kotlinx.collections.immutable.persistentListOf
import io.novelia.app.utils.toastOnUi
import org.koin.compose.koinInject

/**
 * 选云收藏夹（仅真实夹，无「全部」）。
 * 默认高亮：当前夹 → default → 列表首项。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoredFolderPickerSheet(
    show: Boolean,
    kind: NoveliaContentKind,
    currentFavoredId: String? = null,
    title: String = stringResource(R.string.bookshelf_select_favored),
    onDismissRequest: () -> Unit,
    onConfirm: (favoredId: String) -> Unit,
    folderStore: NoveliaFavoredFolderStore = koinInject(),
    isLoggedIn: Boolean = false,
    onCreate: ((title: String, onCreated: (favoredId: String?) -> Unit) -> Unit)? = null,
    onDelete: ((id: String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val folders by folderStore.observeFolders(kind)
        .collectAsStateWithLifecycle(initialValue = folderStore.folders(kind))

    var selectedId by remember(show, kind, currentFavoredId) {
        mutableStateOf(resolveDefaultFavoredId(folders, currentFavoredId))
    }
    var creating by remember(show) { mutableStateOf(false) }
    var createDraft by remember(creating) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<NoveliaFavoredFolder?>(null) }

    LaunchedEffect(show, folders, currentFavoredId) {
        if (show) {
            selectedId = resolveDefaultFavoredId(folders, currentFavoredId)
        }
    }

    val selectedFolder = folders.firstOrNull { it.id == selectedId }
    val canCreate = !creating && isLoggedIn && onCreate != null
    val showDelete = !creating && onDelete != null
    val canDelete = selectedFolder != null && !selectedFolder.isDefault

    fun submitCreate() {
        val name = createDraft.trim()
        if (name.isEmpty()) {
            context.toastOnUi(R.string.bookshelf_folder_name_empty)
            return
        }
        if (name.length > 20) {
            context.toastOnUi(R.string.bookshelf_folder_limit)
            return
        }
        if (onCreate != null) {
            busy = true
            onCreate(name) { newId ->
                busy = false
                if (!newId.isNullOrBlank()) {
                    creating = false
                    createDraft = ""
                    selectedId = newId
                }
            }
        } else {
            creating = false
        }
    }

    AppModalBottomSheet(
        show = show,
        onDismissRequest = {
            if (creating) { creating = false; createDraft = "" } else onDismissRequest()
        },
        title = if (creating) stringResource(R.string.bookshelf_create_folder) else title,
        startSheetAction = if (canCreate) {
            SheetAction(
                onClick = { creating = true; createDraft = "" },
                icon = Icons.Default.Add,
                enabled = !busy,
                contentDescription = stringResource(R.string.add),
                style = SheetActionStyle.PLAIN,
            )
        } else {
            null
        },
        endSheetActions = if (creating) {
            persistentListOf(
                SheetAction(
                    onClick = ::submitCreate,
                    icon = Icons.Default.Check,
                    contentDescription = stringResource(R.string.action_save),
                    enabled = !busy,
                    style = SheetActionStyle.PLAIN,
                )
            )
        } else {
            persistentListOf<SheetAction>().builder().apply {
                if (showDelete) {
                    add(SheetAction(
                        onClick = { pendingDelete = selectedFolder },
                        icon = Icons.Default.Delete,
                        enabled = !busy && canDelete,
                        contentDescription = stringResource(R.string.delete),
                        style = SheetActionStyle.PLAIN,
                    ))
                }
                add(SheetAction(
                    onClick = { selectedId?.let(onConfirm) },
                    icon = Icons.Default.Check,
                    contentDescription = stringResource(R.string.confirm),
                    enabled = selectedId != null && folders.isNotEmpty(),
                    style = SheetActionStyle.PLAIN,
                ))
            }.build()
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (creating) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppTextField(
                        value = createDraft,
                        onValueChange = { if (it.length <= 20) createDraft = it },
                        label = stringResource(R.string.bookshelf_folder_name),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
            } else if (folders.isEmpty()) {
                EmptyMessage(
                    message = if (isLoggedIn) {
                        stringResource(R.string.bookshelf_no_folders_hint)
                    } else {
                        stringResource(R.string.bookshelf_cloud_login_hint)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 560.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(folders, key = { it.id }) { folder ->
                        val isSelected = selectedId == folder.id
                        SelectionItemCard(
                            title = folderDisplayTitle(folder),
                            isSelected = isSelected,
                            onToggleSelection = { selectedId = folder.id },
                            containerColor = LegadoTheme.colorScheme.surfaceContainerLow,
                        )
                    }
                }
            }
        }
    }

    if (onDelete != null) {
        DeleteFolderConfirmDialog(
            folder = pendingDelete,
            onDismiss = { pendingDelete = null },
            onConfirm = { folderId ->
                pendingDelete = null
                onDelete(folderId)
            },
        )
    }
}

fun resolveDefaultFavoredId(
    folders: List<NoveliaFavoredFolder>,
    currentFavoredId: String?,
): String? {
    if (folders.isEmpty()) return null
    currentFavoredId?.takeIf { id -> folders.any { it.id == id } }?.let { return it }
    folders.firstOrNull { it.id == NoveliaShelfIds.DEFAULT_FOLDER }?.let { return it.id }
    return folders.first().id
}

private fun folderDisplayTitle(folder: NoveliaFavoredFolder): String =
    folder.title.ifBlank { folder.id }
