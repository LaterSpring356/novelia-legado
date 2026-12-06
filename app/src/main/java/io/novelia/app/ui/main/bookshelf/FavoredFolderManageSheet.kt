package io.novelia.app.ui.main.bookshelf

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.data.novelia.NoveliaFavoredFolderStore
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaFavoredFolder
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.series.MediumPlainButton
import io.novelia.app.ui.widget.components.button.series.SmallPlainButton
import io.novelia.app.ui.widget.components.card.ReorderableSelectionItem
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetActionStyle
import io.novelia.app.utils.toastOnUi
import org.koin.compose.koinInject
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * 云收藏夹管理（复用 GroupManage 壳：列表 + 增改删）。
 * 数据源 = [NoveliaFavoredFolderStore] 当前 kind；不写 book_groups。
 * default 夹不可删；删夹确认：解散后书回到默认收藏夹。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoredFolderManageSheet(
    show: Boolean,
    kind: NoveliaContentKind,
    onDismissRequest: () -> Unit,
    onCreate: (title: String, onDone: () -> Unit) -> Unit,
    onRename: (id: String, title: String, onDone: () -> Unit) -> Unit,
    onDelete: (id: String) -> Unit,
    /** 拖拽结束后的新顺序；null 则不支持排序 */
    onReorder: ((orderedIds: List<String>) -> Unit)? = null,
    folderStore: NoveliaFavoredFolderStore = koinInject(),
    isLoggedIn: Boolean = false,
    initialFavoredId: String? = null,
    /** favoredId → 本夹书数；孤儿不计入。null/空则不展示数量 */
    bookCounts: Map<String, Int> = emptyMap(),
    showBookCount: Boolean = true,
) {
    val context = LocalContext.current
    val folders by folderStore.observeFolders(kind)
        .collectAsStateWithLifecycle(initialValue = folderStore.folders(kind))

    // 拖拽期间本地乐观顺序；onReorder 持久化后 Store 会推回相同顺序
    var localFolders by remember(folders) {
        mutableStateOf<List<NoveliaFavoredFolder>?>(null)
    }
    val displayFolders = localFolders ?: folders

    var editing by remember(show) { mutableStateOf<FolderEditMode?>(null) }
    var titleDraft by remember(editing) {
        mutableStateOf((editing as? FolderEditMode.Rename)?.folder?.title.orEmpty())
    }
    var pendingDelete by remember { mutableStateOf<NoveliaFavoredFolder?>(null) }
    var busy by remember { mutableStateOf(false) }

    // 长按合成夹 tab -> initialFavoredId 自动进入 Rename
    LaunchedEffect(show, initialFavoredId, folders) {
        if (show && initialFavoredId != null) {
            val target = folders.firstOrNull { it.id == initialFavoredId }
            if (target != null && editing == null) {
                editing = FolderEditMode.Rename(target)
                titleDraft = target.title
            }
        }
    }

    fun finishEdit() {
        editing = null
        titleDraft = ""
        busy = false
    }

    fun submitEdit() {
        val title = titleDraft.trim()
        if (title.isEmpty()) {
            context.toastOnUi(R.string.group_name_empty)
            return
        }
        if (title.length > 20) {
            context.toastOnUi(context.getString(R.string.ui_msg_folder_name_max_length, 20))
            return
        }
        busy = true
        when (val mode = editing) {
            is FolderEditMode.Create -> onCreate(title) { finishEdit() }
            is FolderEditMode.Rename -> onRename(mode.folder.id, title) { finishEdit() }
            null -> busy = false
        }
    }

    AppModalBottomSheet(
        show = show,
        onDismissRequest = {
            if (editing != null) finishEdit() else onDismissRequest()
        },
        title = if (editing == null) {
            stringResource(R.string.group_manage)
        } else {
            stringResource(R.string.group_edit)
        },
        startSheetAction = (editing as? FolderEditMode.Rename)
            ?.takeIf { !it.folder.isDefault }
            ?.let { mode ->
                SheetAction(
                    onClick = { pendingDelete = mode.folder },
                    icon = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.bookshelf_delete_folder_title),
                    enabled = !busy,
                    style = SheetActionStyle.PLAIN,
                )
            },
        endSheetAction = if (editing == null) {
            SheetAction(
                onClick = {
                    editing = FolderEditMode.Create
                    titleDraft = ""
                },
                icon = Icons.Default.Add,
                contentDescription = stringResource(R.string.bookshelf_create_folder),
                compact = true,
                style = SheetActionStyle.PLAIN,
            )
        } else {
            SheetAction(
                onClick = ::submitEdit,
                icon = Icons.Default.Check,
                contentDescription = stringResource(R.string.action_save),
                enabled = !busy,
                style = SheetActionStyle.PLAIN,
            )
        },
    ) {
        AnimatedContent(
            targetState = editing,
            transitionSpec = {
                fadeIn() togetherWith fadeOut() using SizeTransform(clip = false)
            },
            label = "FavoredFolderManageState",
        ) { mode ->
            if (mode == null) {
                if (folders.isEmpty()) {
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
                    val listState = rememberLazyListState()
                    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
                        val current = displayFolders
                        val fromIndex = current.indexOfFirst { it.id == from.key }
                        val toIndex = current.indexOfFirst { it.id == to.key }
                        if (fromIndex >= 0 && toIndex >= 0) {
                            localFolders = current.toMutableList().apply {
                                add(toIndex, removeAt(fromIndex))
                            }
                        }
                    }
                    LaunchedEffect(reorderableState.isAnyItemDragging) {
                        if (!reorderableState.isAnyItemDragging) {
                            // 拖拽结束：与 Store 顺序不一致时持久化
                            val pending = localFolders
                            if (pending != null && onReorder != null &&
                                pending.map { it.id } != folders.map { it.id }
                            ) {
                                onReorder(pending.map { it.id })
                            }
                            localFolders = null
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 560.dp),
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(displayFolders, key = { it.id }) { folder ->
                            val subtitle = buildList {
                                if (folder.isDefault) {
                                    add(stringResource(R.string.bookshelf_default_folder))
                                }
                                if (showBookCount) {
                                    add(
                                        stringResource(
                                            R.string.book_count,
                                            bookCounts[folder.id] ?: 0,
                                        )
                                    )
                                }
                            }.takeIf { it.isNotEmpty() }?.joinToString(" · ")
                            ReorderableSelectionItem(
                                state = reorderableState,
                                key = folder.id,
                                title = folder.title.ifBlank { folder.id },
                                subtitle = subtitle,
                                canReorder = onReorder != null,
                                onClickEdit = {
                                    editing = FolderEditMode.Rename(folder)
                                    titleDraft = folder.title
                                },
                                containerColor = LegadoTheme.colorScheme.onSheetContent,
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                ) {
                    AppTextField(
                        value = titleDraft,
                        onValueChange = { if (it.length <= 20) titleDraft = it },
                        label = stringResource(R.string.group_name),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
            }
        }
    }

    DeleteFolderConfirmDialog(
        folder = pendingDelete,
        onDismiss = { pendingDelete = null },
        onConfirm = { folderId ->
            pendingDelete = null
            busy = true
            onDelete(folderId)
        },
    )
}

@Composable
fun DeleteFolderConfirmDialog(
    folder: NoveliaFavoredFolder?,
    onDismiss: () -> Unit,
    onConfirm: (folderId: String) -> Unit,
) {
    AppAlertDialog(
        show = folder != null,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.bookshelf_delete_folder_title),
        text = stringResource(R.string.bookshelf_delete_folder_only_desc),
        onConfirm = {
            val target = folder ?: return@AppAlertDialog
            onConfirm(target.id)
        },
        onDismiss = onDismiss,
    )
}

private sealed interface FolderEditMode {
    data object Create : FolderEditMode
    data class Rename(val folder: NoveliaFavoredFolder) : FolderEditMode
}
