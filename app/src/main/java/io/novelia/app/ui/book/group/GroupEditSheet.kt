package io.novelia.app.ui.book.group

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.data.entities.BookGroup
import io.novelia.app.data.entities.TagGroupRule
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.ConfirmDismissButtonsRow
import io.novelia.app.ui.widget.components.button.series.MediumPlainButton
import io.novelia.app.ui.widget.components.card.GlassCard
import io.novelia.app.ui.widget.components.image.cover.CoilBookCover
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetActionStyle
import io.novelia.app.ui.widget.components.settingItem.CompactDropdownSettingItem
import io.novelia.app.ui.widget.components.settingItem.CompactSwitchSettingItem
import io.novelia.app.utils.FileUtils
import io.novelia.app.utils.MD5Utils
import io.novelia.app.utils.SelectImageContract
import io.novelia.app.utils.externalFiles
import io.novelia.app.utils.launch
import io.novelia.app.utils.toastOnUi
import org.koin.androidx.compose.koinViewModel
import splitties.init.appCtx
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupEditSheet(
    show: Boolean,
    group: BookGroup? = null,
    onDismissRequest: () -> Unit,
    viewModel: GroupViewModel = koinViewModel()
) {
    var coverPath by remember(group) { mutableStateOf(group?.cover) }
    var showDeleteDialog by remember(group) { mutableStateOf(false) }

    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        startSheetAction = if (group != null && (group.groupId > 0 || group.groupId == Long.MIN_VALUE)) {
            SheetAction(
                onClick = { showDeleteDialog = true },
                icon = Icons.Default.Delete,
                contentDescription = stringResource(R.string.delete),
                style = SheetActionStyle.PLAIN,
            )
        } else {
            null
        },
        endSheetAction = SheetAction(
            onClick = {
                if (group != null) {
                    viewModel.clearCover(group) {
                        coverPath = null
                        appCtx.toastOnUi(R.string.cover_reset)
                    }
                } else {
                    coverPath = null
                }
            },
            icon = Icons.Default.Restore,
            contentDescription = stringResource(R.string.reset),
            style = SheetActionStyle.PLAIN,
        ),
    ) {
        if (group != null) {
            AppAlertDialog(
                show = showDeleteDialog,
                onDismissRequest = { showDeleteDialog = false },
                title = stringResource(R.string.delete),
                text = stringResource(
                    if (group.isPrivate) R.string.sure_del_private_group else R.string.sure_del
                ),
                confirmText = stringResource(android.R.string.ok),
                onConfirm = {
                    showDeleteDialog = false
                    viewModel.delGroup(group) { onDismissRequest() }
                },
                dismissText = stringResource(android.R.string.cancel),
                onDismiss = { showDeleteDialog = false },
            )
        }
        GroupEditContent(
            group = group,
            onDismissRequest = onDismissRequest,
            coverPath = coverPath,
            onCoverPathChange = { coverPath = it },
            viewModel = viewModel
        )
    }
}

@Composable
fun GroupEditContent(
    group: BookGroup? = null,
    onDismissRequest: () -> Unit,
    coverPath: String?,
    onCoverPathChange: (String?) -> Unit,
    tagGroupRule: TagGroupRule? = null,
    viewModel: GroupViewModel = koinViewModel()
) {
    val context = LocalContext.current
    var groupName by remember(group) { mutableStateOf(group?.groupName ?: "") }
    var enableRefresh by remember(group) { mutableStateOf(group?.enableRefresh ?: true) }
    var isPrivate by remember(group) { mutableStateOf(group?.isPrivate ?: false) }
    var showDisablePrivateDialog by remember(group) { mutableStateOf(false) }
    var selectedSortIndex by remember(group) {
        val sort = group?.bookSort ?: -1
        mutableIntStateOf(if (sort in -1..3) sort else -1)
    }
    var pattern by remember(tagGroupRule) { mutableStateOf(tagGroupRule?.pattern ?: "") }
    var showPattern by remember(tagGroupRule) { mutableStateOf(tagGroupRule != null || pattern.isNotBlank()) }

    val sortOptions = stringArrayResource(R.array.book_sort)
    val sortEntryValues = remember(sortOptions) {
        Array(sortOptions.size) { (it - 1).toString() }
    }
    val canSetPrivate = group == null || group.groupId > 0

    val selectImage = rememberLauncherForActivityResult(SelectImageContract()) { result ->
        result.uri?.let { uri ->
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: return@rememberLauncherForActivityResult
                inputStream.use { input ->
                    val fileName = MD5Utils.md5Encode(input) + ".png"
                    val file =
                        FileUtils.createFileIfNotExist(context.externalFiles, "covers", fileName)
                    FileOutputStream(file).use { output ->
                        context.contentResolver.openInputStream(uri)?.use { it.copyTo(output) }
                    }
                    onCoverPathChange(file.absolutePath)
                }
            } catch (e: Exception) {
                appCtx.toastOnUi(e.localizedMessage)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CoilBookCover(
                name = null,
                author = null,
                sourceOrigin = group?.groupName,
                path = coverPath,
                modifier = Modifier
                    .width(96.dp)
                    .clickable { selectImage.launch() }
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    backgroundColor = LegadoTheme.colorScheme.onSheetContent,
                    label = stringResource(R.string.group_name),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                GlassCard(
                    containerColor = LegadoTheme.colorScheme.onSheetContent,
                ) {
                    CompactDropdownSettingItem(
                        title = stringResource(R.string.sort),
                        selectedValue = selectedSortIndex.toString(),
                        color = LegadoTheme.colorScheme.onSheetContent,
                        displayEntries = sortOptions,
                        entryValues = sortEntryValues,
                        onValueChange = {
                            selectedSortIndex = it.toInt()
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        CompactSwitchSettingItem(
            title = stringResource(R.string.allow_drop_down_refresh),
            checked = enableRefresh,
            onCheckedChange = { enableRefresh = it }
        )

        if (canSetPrivate) {
            Spacer(modifier = Modifier.height(8.dp))

            CompactSwitchSettingItem(
                title = stringResource(R.string.private_group),
                description = stringResource(R.string.private_group_desc),
                checked = isPrivate,
                onCheckedChange = { checked ->
                    if (!checked && group?.isPrivate == true) {
                        showDisablePrivateDialog = true
                    } else {
                        isPrivate = checked
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        CompactSwitchSettingItem(
                title = stringResource(R.string.tag_match_rule),
        description = if (showPattern) {
            stringResource(R.string.ui_msg_group_auto_match_enabled)
        } else {
            stringResource(R.string.ui_msg_group_auto_match_disabled)
        },
            checked = showPattern,
            onCheckedChange = { showPattern = it }
        )

        if (showPattern) {
            Spacer(modifier = Modifier.height(8.dp))

            AppTextField(
                value = pattern,
                onValueChange = { pattern = it },
                backgroundColor = LegadoTheme.colorScheme.onSheetContent,
                label = stringResource(R.string.tag_group_pattern),
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        ConfirmDismissButtonsRow(
            modifier = Modifier.fillMaxWidth(),
            onDismiss = onDismissRequest,
            onConfirm = {
                if (groupName.isEmpty()) {
        appCtx.toastOnUi(R.string.group_name_empty)
                } else {
                    if (group != null) {
                        viewModel.saveGroupWithTagRule(
                            group = group.copy(
                                groupName = groupName,
                                cover = coverPath,
                                bookSort = selectedSortIndex,
                                enableRefresh = enableRefresh,
                                isPrivate = isPrivate
                            ),
                            patternEnabled = showPattern,
                            pattern = pattern.takeIf { it.isNotBlank() },
                            existingRule = tagGroupRule,
                        ) {
                            onDismissRequest()
                        }
                    } else {
                        viewModel.addGroup(
                            groupName,
                            selectedSortIndex,
                            enableRefresh,
                            isPrivate,
                            coverPath,
                            pattern = pattern.takeIf { showPattern && it.isNotBlank() }
                        ) {
                            onDismissRequest()
                        }
                    }
                }
            },
            dismissText = stringResource(R.string.cancel),
            confirmText = stringResource(R.string.ok)
        )
    }

    AppAlertDialog(
        show = showDisablePrivateDialog,
        onDismissRequest = { showDisablePrivateDialog = false },
        title = stringResource(R.string.disable_private_group),
        text = stringResource(R.string.sure_disable_private_group),
        confirmText = stringResource(android.R.string.ok),
        onConfirm = {
            isPrivate = false
            showDisablePrivateDialog = false
        },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = { showDisablePrivateDialog = false }
    )
}
