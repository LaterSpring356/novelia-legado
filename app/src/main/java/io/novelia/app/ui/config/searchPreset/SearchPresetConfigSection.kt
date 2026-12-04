package io.novelia.app.ui.config.searchPreset

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.domain.search.SearchQueryPreset
import io.novelia.app.ui.widget.components.SplicedColumnGroup
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.series.SmallPlainButton
import io.novelia.app.ui.widget.components.filePicker.FilePickerSheet
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.settingItem.SettingItem
import io.novelia.app.utils.share
import io.novelia.app.utils.toastOnUi
import org.koin.androidx.compose.koinViewModel

/**
 * Hosts search-preset dialogs / file pickers and exposes list items for embedding
 * inside another settings screen (e.g. tag dictionary).
 */
@Composable
fun rememberSearchPresetConfigHost(
    viewModel: SearchPresetConfigViewModel = koinViewModel(),
): SearchPresetConfigHost {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingExportUri by remember { mutableStateOf<Uri?>(null) }
    val deleting = state.presets.firstOrNull { it.id == state.deletingId }

    val importDoc = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    viewModel.onIntent(SearchPresetConfigIntent.ImportText(stream.reader().readText()))
                }
            }
        },
    )
    val exportDoc = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            pendingExportUri = uri
            if (uri != null) {
                viewModel.onIntent(SearchPresetConfigIntent.Export)
            }
        },
    )

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SearchPresetConfigEffect.ShowMessage -> context.toastOnUi(effect.message)
                is SearchPresetConfigEffect.ExportJson -> {
                    val uri = pendingExportUri
                    if (uri != null) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.writer().use { it.write(effect.json) }
                        }
                        pendingExportUri = null
                        context.toastOnUi(context.getString(R.string.export_complete))
                    }
                }
                is SearchPresetConfigEffect.ShareJson -> {
                    context.share(effect.json, effect.title)
                }
            }
        }
    }

    FilePickerSheet(
        show = state.showImportSheet,
        onDismissRequest = { viewModel.onIntent(SearchPresetConfigIntent.SetImportSheetVisible(false)) },
        title = stringResource(R.string.import_str),
        onSelectSysFile = { types ->
            importDoc.launch(types)
            viewModel.onIntent(SearchPresetConfigIntent.SetImportSheetVisible(false))
        },
        allowExtensions = arrayOf("json", "txt"),
    )

    AppAlertDialog(
        show = deleting != null,
        onDismissRequest = { viewModel.onIntent(SearchPresetConfigIntent.DismissDelete) },
        title = stringResource(R.string.delete),
        text = stringResource(
            R.string.search_query_preset_delete_confirm,
            deleting?.name.orEmpty(),
        ),
        confirmText = stringResource(R.string.ok),
        onConfirm = {
            deleting?.let { viewModel.onIntent(SearchPresetConfigIntent.Delete(it.id)) }
        },
        dismissText = stringResource(R.string.cancel),
        onDismiss = { viewModel.onIntent(SearchPresetConfigIntent.DismissDelete) },
    )

    return SearchPresetConfigHost(
        state = state,
        onIntent = viewModel::onIntent,
        onExportClick = { exportDoc.launch("novelia-search-presets.json") },
    )
}

data class SearchPresetConfigHost(
    val state: SearchPresetConfigUiState,
    val onIntent: (SearchPresetConfigIntent) -> Unit,
    val onExportClick: () -> Unit,
)

fun LazyListScope.searchPresetListItems(
    host: SearchPresetConfigHost,
    onAdd: () -> Unit,
    onEdit: (presetId: String) -> Unit,
) {
    val state = host.state
    val onIntent = host.onIntent
    item {
        SplicedColumnGroup(title = stringResource(R.string.search_query_preset)) {
            if (state.presets.isEmpty()) {
                SettingItem(
                    title = stringResource(R.string.search_query_preset_empty),
                    description = stringResource(R.string.search_query_preset_add),
                    onClick = onAdd,
                )
            } else {
                state.presets.forEach { preset ->
                    SearchPresetRow(
                        preset = preset,
                        onEdit = { onEdit(preset.id) },
                        onShare = { onIntent(SearchPresetConfigIntent.ShareOne(preset.id)) },
                        onDelete = { onIntent(SearchPresetConfigIntent.ConfirmDelete(preset.id)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchPresetRow(
    preset: SearchQueryPreset,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    SettingItem(
        title = preset.name,
        description = preset.queryRaw,
        trailingContent = {
            Box {
                SmallPlainButton(
                    onClick = { showMenu = true },
                    icon = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.menu),
                )
                RoundDropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                ) { dismiss ->
                    RoundDropdownMenuItem(
                        text = stringResource(R.string.edit),
                        onClick = { onEdit(); dismiss() },
                    )
                    RoundDropdownMenuItem(
                        text = stringResource(R.string.share),
                        onClick = { onShare(); dismiss() },
                    )
                    RoundDropdownMenuItem(
                        text = stringResource(R.string.delete),
                        onClick = { onDelete(); dismiss() },
                    )
                }
            }
        },
        onClick = onEdit,
    )
}
