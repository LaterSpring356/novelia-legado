package io.novelia.app.ui.widget.components
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import io.novelia.app.ui.widget.components.checkBox.AppCheckbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.widget.components.button.series.SmallPlainButton
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.settingItem.SettingItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupManageBottomSheet(
    show: Boolean,
    groups: List<String>,
    onDismissRequest: () -> Unit,
    onUpdateGroup: (oldGroup: String, newGroup: String) -> Unit,
    onDeleteGroup: (group: String) -> Unit,
    state: GroupManageUiState,
    onIntent: (GroupManageIntent) -> Unit,
) {
    var groupToDelete by remember { mutableStateOf<String?>(null) }
    AppAlertDialog(
        show = groupToDelete != null,
        onDismissRequest = { groupToDelete = null },
        title = stringResource(R.string.delete),
        text = stringResource(R.string.sure_del),
        confirmText = stringResource(R.string.ok),
        onConfirm = {
            groupToDelete?.let(onDeleteGroup)
            groupToDelete = null
        },
        dismissText = stringResource(R.string.cancel),
        onDismiss = { groupToDelete = null },
    )
    AppAlertDialog(
        show = show && state.pendingDelete.isNotEmpty(),
        title = stringResource(R.string.delete), text = stringResource(R.string.group_batch_delete_confirm, state.pendingDelete.size),
        onDismissRequest = { onIntent(GroupManageIntent.CancelDelete) },
        onDismiss = { onIntent(GroupManageIntent.CancelDelete) },
        onConfirm = { onIntent(GroupManageIntent.ConfirmDelete) },
    )
    AppModalBottomSheet(
        show = show,
        onDismissRequest = {
            onIntent(GroupManageIntent.ExitSelection)
            groupToDelete = null
            onDismissRequest()
        },
        title = if (state.selecting) stringResource(R.string.read_theme_selected, state.selected.size)
            else stringResource(R.string.group_manage),
        endSheetAction = SheetAction(
            onClick = {
                onIntent(
                    if (state.selecting) GroupManageIntent.ExitSelection
                    else GroupManageIntent.StartSelection()
                )
            },
            icon = if (state.selecting) Icons.Default.Close else Icons.Default.Checklist,
            contentDescription = stringResource(
                if (state.selecting) R.string.cancel else R.string.group_selection_mode
            ),
            compact = true,
        ),
    ) {
        BackHandler(show && state.selecting && state.pendingDelete.isEmpty()) { onIntent(GroupManageIntent.ExitSelection) }
        LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(groups, key = { it }) { group ->
                GroupItem(
                    group = group,
                    selecting = state.selecting,
                    selected = group in state.selected,
                    onToggle = { onIntent(GroupManageIntent.Toggle(group)) },
                    onStartSelection = { onIntent(GroupManageIntent.StartSelection(group)) },
                    onUpdateGroup = onUpdateGroup,
                    onDeleteGroup = { groupToDelete = it }
                )
            }
        }
        if (state.selecting) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallPlainButton(onClick = { onIntent(GroupManageIntent.ToggleAll) },
                    text = stringResource(if (state.selected.containsAll(groups) && groups.isNotEmpty()) R.string.deselect_all else R.string.select_all))
                SmallPlainButton(onClick = { onIntent(GroupManageIntent.RequestDelete) },
                    icon = Icons.Default.Delete, text = stringResource(R.string.delete), enabled = state.selected.isNotEmpty())
            }
        }
    }
}

@Composable
private fun GroupItem(
    group: String,
    selecting: Boolean,
    selected: Boolean,
    onToggle: () -> Unit,
    onStartSelection: () -> Unit,
    onUpdateGroup: (oldGroup: String, newGroup: String) -> Unit,
    onDeleteGroup: (group: String) -> Unit
) {
    var expanded by remember(selecting) { mutableStateOf(false) }
    val state = rememberTextFieldState(initialText = group)

    LaunchedEffect(expanded) {
        if (expanded) {
            state.edit {
                replace(0, length, group)
            }
        }
    }

    SettingItem(
        title = group,
        expanded = expanded && !selecting,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        onExpandChange = if (selecting) null else { { expanded = it } },
        onClick = if (selecting) onToggle else null,
        onLongClick = if (selecting) null else onStartSelection,
        trailingContent = {
            if (selecting) {
                AppCheckbox(checked = selected, onCheckedChange = { onToggle() })
            } else {
            Row {
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = stringResource(id = R.string.edit)
                    )
                }
                IconButton(onClick = { onDeleteGroup(group) }) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(id = R.string.delete)
                    )
                }
            }
            }
        },
        expandContent = {
            AppTextField(
                state = state,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                label = stringResource(R.string.edit),
                contentPadding = PaddingValues(
                    top = 4.dp,
                    bottom = 4.dp,
                    start = 12.dp,
                    end = 12.dp
                ),
                onKeyboardAction = {
                    onUpdateGroup(group, state.text.toString())
                    expanded = false
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                SmallPlainButton(
                    onClick = {
                        onUpdateGroup(group, state.text.toString())
                        expanded = false
                    },
                    icon = Icons.Default.Check,
                    text = stringResource(id = R.string.ok)
                )
            }
        }
    )
}


