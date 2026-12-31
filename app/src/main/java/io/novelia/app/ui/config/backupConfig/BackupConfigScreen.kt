package io.novelia.app.ui.config.backupConfig

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.domain.model.RestoreMode
import io.novelia.app.domain.model.RestorePreview
import io.novelia.app.help.storage.BackupRestoreCategoryCatalog
import io.novelia.app.help.storage.ImportOldData
import io.novelia.app.help.storage.RestoreModeResolver
import io.novelia.app.lib.permission.Permissions
import io.novelia.app.lib.permission.PermissionsCompat
import io.novelia.app.ui.theme.adaptiveContentPadding
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.SplicedColumnGroup
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.app.ui.widget.components.checkBox.CheckboxItem
import io.novelia.app.ui.widget.components.filePicker.FilePickerSheet
import io.novelia.app.ui.widget.components.settingItem.ClickableSettingItem
import io.novelia.app.ui.widget.components.settingItem.SwitchSettingItem
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.utils.isContentScheme
import io.novelia.app.utils.longToastOnUi
import io.novelia.app.utils.toastOnUi
import io.novelia.app.utils.takePersistablePermissionSafely
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupConfigScreen(
    onBackClick: () -> Unit,
    viewModel: BackupConfigViewModel = koinViewModel()
) {
    val context by rememberUpdatedState(LocalContext.current)
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()

    var showBackupIgnoreDialog by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var confirmDialogTitle by remember { mutableStateOf("") }
    var confirmDialogText by remember { mutableStateOf("") }
    var onConfirmAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    var showBackupFilePicker by remember { mutableStateOf(false) }

    var showLoadingDialog by remember { mutableStateOf(false) }
    var loadingText by remember { mutableStateOf("") }
    var restorePreview by remember { mutableStateOf<RestorePreview?>(null) }
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var selectedRestoreCategories by remember { mutableStateOf<Set<String>>(emptySet()) }
    var restoreMode by remember { mutableStateOf(RestoreMode.USE_BACKUP) }
    val restoreResult by viewModel.restoreResult.collectAsStateWithLifecycle()

    val selectBackupPathLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            it.takePersistablePermissionSafely(context)
            if (it.isContentScheme()) {
                BackupConfig.backupPath = it.toString()
            } else {
                BackupConfig.backupPath = it.path
            }
        }
    }

    val backupAndSelectLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            it.takePersistablePermissionSafely(context)
            val path = if (it.isContentScheme()) {
                it.toString()
            } else {
                it.path ?: ""
            }
            BackupConfig.backupPath = path
            if (path.isNotEmpty()) {
                startBackup(path, context, viewModel, {
                    showLoadingDialog = false
                    context.toastOnUi(R.string.backup_success)
                }, { error ->
                    showLoadingDialog = false
                    context.longToastOnUi(
                        context.getString(
                            R.string.backup_fail,
                            error
                        )
                    )
                })
            }
        }
    }

    val restoreFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            showLoadingDialog = true
            loadingText = context.getString(R.string.on_restore)
            viewModel.preview(
                uri = uri,
                onSuccess = { preview ->
                    showLoadingDialog = false
                    restoreUri = uri
                    restorePreview = preview
                    restoreMode = RestoreMode.USE_BACKUP
                    selectedRestoreCategories = RestoreModeResolver.selectDefaultRestoreCategories(
                        categories = preview.categories,
                        emptyCategories = preview.emptyCategories,
                        missingCategories = preview.missingCategories,
                        invalidCategories = preview.invalidCategories,
                        ignoredCategories = preview.ignoredCategories,
                        associatedResourceCategoryIds = BackupRestoreCategoryCatalog.associatedResourceCategoryIds,
                        resourceDependencies = BackupRestoreCategoryCatalog.resourceDependenciesByCategory,
                        mode = restoreMode,
                    )
                },
                onError = { error ->
                    showLoadingDialog = false
                    context.longToastOnUi(
                        context.getString(R.string.restore_fail_with_error, error)
                    )
                }
            )
        }
    }

    val importOldLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            ImportOldData.importUri(context, uri)
        }
    }

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.backup_restore),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    TopBarNavigationButton(onClick = onBackClick)
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = adaptiveContentPadding(
                top = paddingValues.calculateTopPadding(),
                bottom = 120.dp
            )
        ) {
            item {
                SplicedColumnGroup(title = stringResource(R.string.backup_restore)) {
                    ClickableSettingItem(
                        title = stringResource(R.string.backup_path),
                        description = BackupConfig.backupPath
                            ?: stringResource(R.string.select_backup_path),
                        onClick = { showBackupFilePicker = true }
                    )

                    ClickableSettingItem(
                        title = stringResource(R.string.backup),
                        description = stringResource(R.string.backup_summary),
                        onClick = {
                            executeBackup(context, viewModel, {
                                showLoadingDialog = false
                            }, { showLoadingDialog = true; loadingText = it })
                        }
                    )

                    ClickableSettingItem(
                        title = stringResource(R.string.restore),
                        description = stringResource(R.string.restore_summary),
                        onClick = {
                            restoreFileLauncher.launch(arrayOf("application/zip"))
                        }
                    )

                    ClickableSettingItem(
                        title = stringResource(R.string.restore_ignore),
                        description = stringResource(R.string.restore_ignore_summary),
                        onClick = { showBackupIgnoreDialog = true }
                    )

                    ClickableSettingItem(
                        title = stringResource(R.string.menu_import_old_version),
                        description = stringResource(R.string.import_old_summary),
                        onClick = {
                            importOldLauncher.launch(arrayOf("*/*"))
                        }
                    )

                    SwitchSettingItem(
                        title = stringResource(R.string.only_latest_backup_t),
                        description = stringResource(R.string.only_latest_backup_s),
                        checked = BackupConfig.onlyLatestBackup,
                        onCheckedChange = { BackupConfig.onlyLatestBackup = it }
                    )
                }
            }
        }
    }

    ConfirmDialog(
        show = showConfirmDialog,
        title = confirmDialogTitle,
        text = confirmDialogText,
        onConfirm = {
            onConfirmAction?.invoke()
            showConfirmDialog = false
        },
        onDismiss = { showConfirmDialog = false }
    )

    FilePickerSheet(
        show = showBackupFilePicker,
        onDismissRequest = { showBackupFilePicker = false },
        onSelectSysDir = {
            showBackupFilePicker = false
            try {
                selectBackupPathLauncher.launch(null)
            } catch (e: Exception) {
            }
        }
    )

    val checkedItems = remember(showBackupIgnoreDialog) {
        val keys = io.novelia.app.help.storage.BackupConfig.ignoreKeys
        val config = io.novelia.app.help.storage.BackupConfig.ignoreConfig

        // 初始化可观察的 List 状态
        mutableStateListOf(*Array(keys.size) { index ->
            config[keys[index]] ?: false
        })
    }

    AppAlertDialog(
        show = showBackupIgnoreDialog,
        onDismissRequest = {
            io.novelia.app.help.storage.BackupConfig.saveIgnoreConfig()
            showBackupIgnoreDialog = false
        },
        title = stringResource(R.string.restore_ignore),
        content = {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                io.novelia.app.help.storage.BackupConfig.ignoreTitle.forEachIndexed { index, title ->
                    CheckboxItem(
                        title = title,
                        checked = checkedItems[index],
                        onCheckedChange = { isChecked ->
                            checkedItems[index] = isChecked
                            io.novelia.app.help.storage.BackupConfig.ignoreConfig[
                                io.novelia.app.help.storage.BackupConfig.ignoreKeys[index]
                            ] = isChecked
                        }
                    )
                }
            }
        },
        confirmText = stringResource(R.string.ok),
        onConfirm = {
            io.novelia.app.help.storage.BackupConfig.saveIgnoreConfig()
            showBackupIgnoreDialog = false
        },
        dismissText = stringResource(R.string.cancel),
        onDismiss = {
            io.novelia.app.help.storage.BackupConfig.saveIgnoreConfig()
            showBackupIgnoreDialog = false
        }
    )


    fun performRestore() {
        val uri = restoreUri ?: return
        showLoadingDialog = true
        loadingText = context.getString(R.string.on_restore)
        viewModel.restore(
            uri = uri,
            selectedCategories = selectedRestoreCategories,
            mode = restoreMode,
            onSuccess = { result ->
                showLoadingDialog = false
                restorePreview = null
                restoreUri = null
                viewModel.onRestoreFinished(result)
            },
            onError = { error ->
                showLoadingDialog = false
                context.longToastOnUi(
                    context.getString(R.string.restore_fail_with_error, error)
                )
            }
        )
    }

    RestorePreviewDialog(
        show = restorePreview != null,
        preview = restorePreview,
        selectedCategories = selectedRestoreCategories,
        mode = restoreMode,
        onSelectedCategoriesChange = { selectedRestoreCategories = it },
        onModeChange = { newMode ->
            restoreMode = newMode
            restorePreview?.let { preview ->
                selectedRestoreCategories = RestoreModeResolver.selectDefaultRestoreCategories(
                    categories = preview.categories,
                    emptyCategories = preview.emptyCategories,
                    missingCategories = preview.missingCategories,
                    invalidCategories = preview.invalidCategories,
                    ignoredCategories = preview.ignoredCategories,
                    associatedResourceCategoryIds = BackupRestoreCategoryCatalog.associatedResourceCategoryIds,
                    resourceDependencies = BackupRestoreCategoryCatalog.resourceDependenciesByCategory,
                    mode = newMode,
                )
            }
        },
        onConfirm = {
            if (restoreMode == RestoreMode.CLEAR_THEN_RESTORE) {
                confirmDialogTitle = context.getString(R.string.restore_clear_confirm_title)
                confirmDialogText = context.getString(R.string.restore_clear_confirm_message)
                onConfirmAction = { performRestore() }
                showConfirmDialog = true
            } else {
                performRestore()
            }
        },
        onDismiss = {
            restorePreview = null
            restoreUri = null
        },
    )

    RestoreResultDialog(
        result = restoreResult,
        onDismiss = { viewModel.clearRestoreResult() },
    )

    AppAlertDialog(
        show = showLoadingDialog,
        onDismissRequest = { showLoadingDialog = false },
        title = loadingText
    )

}

@Composable
fun ConfirmDialog(
    show: Boolean,
    title: String,
    text: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AppAlertDialog(
        show = show,
        onDismissRequest = onDismiss,
        title = title,
        text = text,
        confirmText = stringResource(R.string.ok),
        onConfirm = onConfirm,
        dismissText = stringResource(R.string.cancel),
        onDismiss = onDismiss
    )
}

private fun startBackup(
    path: String,
    context: Context,
    viewModel: BackupConfigViewModel,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    viewModel.backup(path, onSuccess, onError)
}

private fun executeBackup(
    context: Context,
    viewModel: BackupConfigViewModel,
    hideLoading: () -> Unit,
    showLoading: (String) -> Unit
) {
    val backupPath = BackupConfig.backupPath ?: return
    showLoading(context.getString(R.string.backup))
    if (backupPath.isNotEmpty() && !backupPath.isContentScheme()) {
        PermissionsCompat.Builder()
            .addPermissions(*Permissions.Group.STORAGE)
            .rationale(R.string.tip_perm_request_storage)
            .onGranted {
                startBackup(backupPath, context, viewModel, {
                    hideLoading()
                    context.toastOnUi(R.string.backup_success)
                }, { error ->
                    hideLoading()
                    context.longToastOnUi(context.getString(R.string.backup_fail, error))
                })
            }
            .request()
    } else {
        startBackup(backupPath, context, viewModel, {
            hideLoading()
            context.toastOnUi(R.string.backup_success)
        }, { error ->
            hideLoading()
            context.longToastOnUi(context.getString(R.string.backup_fail, error))
        })
    }
}
