package io.novelia.app.ui.config.tagdict

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.domain.tagdict.TagDictSource
import io.novelia.app.ui.config.searchPreset.SearchPresetConfigIntent
import io.novelia.app.ui.config.searchPreset.rememberSearchPresetConfigHost
import io.novelia.app.ui.config.searchPreset.searchPresetListItems
import io.novelia.app.ui.theme.adaptiveContentPadding
import io.novelia.app.ui.theme.adaptiveHorizontalPadding
import io.novelia.app.ui.widget.components.AdaptiveSwitch
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.SplicedColumnGroup
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.series.SmallPlainButton
import io.novelia.app.ui.widget.components.filePicker.FilePickerSheet
import io.novelia.app.ui.widget.components.importComponents.SourceInputDialog
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.settingItem.InputSettingItem
import io.novelia.app.ui.widget.components.settingItem.SettingItem
import io.novelia.app.ui.widget.components.tabRow.AppTabRow
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.app.utils.toastOnUi
import org.koin.androidx.compose.koinViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAB_DICTIONARY = 0
private const val TAB_PRESETS = 1

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagDictConfigScreen(
    onBackClick: () -> Unit,
    initialTab: Int = TAB_DICTIONARY,
    onNavigateToPresetEdit: (presetId: String?) -> Unit = {},
    viewModel: TagDictConfigViewModel = koinViewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val searchPresetHost = rememberSearchPresetConfigHost()
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    var selectedTab by rememberSaveable(initialTab) {
        mutableIntStateOf(initialTab.coerceIn(TAB_DICTIONARY, TAB_PRESETS))
    }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var pendingExportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportSourceId by rememberSaveable { mutableStateOf<String?>(null) }
    val lastUpdateText = if (state.lastUpdate > 0L) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(state.lastUpdate))
    } else {
        stringResource(R.string.tag_dict_never_updated)
    }
    val summaryText = if (state.count == 0) {
        stringResource(R.string.tag_dict_empty_hint)
    } else {
        stringResource(R.string.tag_dict_summary, state.count.toString(), lastUpdateText)
    }
    val editingSource = state.sources.firstOrNull { it.id == state.editingSourceId }
    val deletingSource = state.sources.firstOrNull { it.id == state.deletingSourceId }

    val importDoc = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let {
                context.contentResolver.openInputStream(it)?.use { stream ->
                    viewModel.onIntent(
                        TagDictConfigIntent.ImportText(stream.reader().readText(), pendingImportSourceId),
                    )
                }
            }
            pendingImportSourceId = null
        }
    )
    val exportDoc = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            pendingExportUri = uri
            if (uri != null) {
                viewModel.onIntent(TagDictConfigIntent.Export)
            }
        }
    )

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is TagDictConfigEffect.ShowMessage -> context.toastOnUi(effect.message)
                is TagDictConfigEffect.ExportJson -> {
                    val uri = pendingExportUri
                    if (uri != null) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.writer().use { it.write(effect.json) }
                        }
                        pendingExportUri = null
                        context.toastOnUi(context.getString(R.string.export_complete))
                    }
                }
            }
        }
    }

    SourceInputDialog(
        show = state.showUrlDialog,
        title = stringResource(R.string.import_on_line),
        onDismissRequest = { viewModel.onIntent(TagDictConfigIntent.SetUrlDialogVisible(false)) },
        onConfirm = { viewModel.onIntent(TagDictConfigIntent.ImportText(it)) },
    )

    FilePickerSheet(
        show = state.showImportSheet,
        onDismissRequest = { viewModel.onIntent(TagDictConfigIntent.SetImportSheetVisible(false)) },
        title = stringResource(R.string.import_str),
        onSelectSysFile = { types ->
            importDoc.launch(types)
            viewModel.onIntent(TagDictConfigIntent.SetImportSheetVisible(false))
        },
        onManualInput = {
            viewModel.onIntent(TagDictConfigIntent.SetImportSheetVisible(false))
            viewModel.onIntent(TagDictConfigIntent.SetUrlDialogVisible(true))
        },
        allowExtensions = arrayOf("json", "txt"),
    )

    TagDictSourceEditDialog(
        source = editingSource,
        onDismiss = { viewModel.onIntent(TagDictConfigIntent.DismissEditSource) },
        onSave = { name, url ->
            viewModel.onIntent(TagDictConfigIntent.SaveSource(editingSource?.id.orEmpty(), name, url))
        },
    )

    AppAlertDialog(
        show = deletingSource != null,
        onDismissRequest = { viewModel.onIntent(TagDictConfigIntent.DismissDeleteSource) },
        title = stringResource(R.string.delete),
        text = stringResource(R.string.tag_dict_delete_confirm, deletingSource?.name.orEmpty()),
        confirmText = stringResource(R.string.ok),
        onConfirm = {
            deletingSource?.let { viewModel.onIntent(TagDictConfigIntent.DeleteSource(it.id)) }
        },
        dismissText = stringResource(R.string.cancel),
        onDismiss = { viewModel.onIntent(TagDictConfigIntent.DismissDeleteSource) },
    )

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.tag_dict_setting),
                scrollBehavior = scrollBehavior,
                navigationIcon = { TopBarNavigationButton(onClick = onBackClick) },
                actions = {
                    if (selectedTab == TAB_PRESETS) {
                        TopBarActionButton(
                            onClick = { onNavigateToPresetEdit(null) },
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.search_query_preset_add),
                        )
                    }
                    Box {
                        TopBarActionButton(
                            onClick = { showOverflowMenu = true },
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.menu),
                        )
                        RoundDropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) { dismiss ->
                            when (selectedTab) {
                                TAB_DICTIONARY -> {
                                    RoundDropdownMenuItem(
                                        text = stringResource(R.string.import_str),
                                        onClick = {
                                            viewModel.onIntent(
                                                TagDictConfigIntent.SetImportSheetVisible(true),
                                            )
                                            dismiss()
                                        },
                                    )
                                    RoundDropdownMenuItem(
                                        text = stringResource(R.string.export),
                                        onClick = {
                                            exportDoc.launch("novelia-tag-dict.json")
                                            dismiss()
                                        },
                                    )
                                    RoundDropdownMenuItem(
                                        text = stringResource(R.string.check_update),
                                        onClick = {
                                            if (state.sourceUrl.isNotBlank() && !state.importing) {
                                                viewModel.onIntent(TagDictConfigIntent.CheckUpdate)
                                            } else if (state.sourceUrl.isBlank()) {
                                                context.toastOnUi(
                                                    context.getString(R.string.tag_dict_source_url_required),
                                                )
                                            }
                                            dismiss()
                                        },
                                    )
                                }
                                else -> {
                                    RoundDropdownMenuItem(
                                        text = stringResource(R.string.import_str),
                                        onClick = {
                                            searchPresetHost.onIntent(
                                                SearchPresetConfigIntent.SetImportSheetVisible(true),
                                            )
                                            dismiss()
                                        },
                                    )
                                    RoundDropdownMenuItem(
                                        text = stringResource(R.string.export),
                                        onClick = {
                                            searchPresetHost.onExportClick()
                                            dismiss()
                                        },
                                    )
                                    RoundDropdownMenuItem(
                                        text = stringResource(R.string.search_query_preset_share_all),
                                        onClick = {
                                            searchPresetHost.onIntent(SearchPresetConfigIntent.ShareAll)
                                            dismiss()
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
                bottomContent = {
                    AppTabRow(
                        tabTitles = listOf(
                            stringResource(R.string.tag_dict_tab),
                            stringResource(R.string.search_query_preset_tab),
                        ),
                        selectedTabIndex = selectedTab,
                        onTabSelected = { selectedTab = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveHorizontalPadding()
                            .padding(bottom = 8.dp),
                    )
                },
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = adaptiveContentPadding(
                top = paddingValues.calculateTopPadding(),
                bottom = 120.dp,
            )
        ) {
            when (selectedTab) {
                TAB_DICTIONARY -> {
                    item {
                        SplicedColumnGroup {
                            SettingItem(
                                title = stringResource(R.string.tag_dict_setting),
                                description = stringResource(R.string.novelia_tag_dict_availability) +
                                    "\n" + stringResource(R.string.novelia_tag_dict_updates),
                            )
                        }
                    }
                    if (state.sources.isNotEmpty()) {
                        item {
                            SplicedColumnGroup(title = stringResource(R.string.tag_dict_sources)) {
                                state.sources.forEach { source ->
                                    TagDictSourceRow(
                                        source = source,
                                        onEnabledChange = { enabled ->
                                            viewModel.onIntent(
                                                TagDictConfigIntent.SetSourceEnabled(source.id, enabled),
                                            )
                                        },
                                        onEdit = {
                                            viewModel.onIntent(TagDictConfigIntent.EditSource(source.id))
                                        },
                                        onDelete = {
                                            viewModel.onIntent(
                                                TagDictConfigIntent.ConfirmDeleteSource(source.id),
                                            )
                                        },
                                        onUpdate = {
                                            if (!state.importing) {
                                                if (source.url.isNotBlank()) {
                                                    viewModel.onIntent(TagDictConfigIntent.UpdateSource(source.id))
                                                } else {
                                                    pendingImportSourceId = source.id
                                                    importDoc.launch(arrayOf("application/json", "text/plain"))
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        SplicedColumnGroup {
                            SettingItem(
                                title = stringResource(R.string.tag_dict_entry_count),
                                description = summaryText,
                            )
                            InputSettingItem(
                                title = stringResource(R.string.tag_dict_source_url),
                                value = state.sourceUrl,
                                defaultValue = "",
                                description = stringResource(R.string.tag_dict_source_url_hint),
                                onConfirm = { viewModel.onIntent(TagDictConfigIntent.SetSourceUrl(it)) },
                            )
                        }
                    }
                }
                TAB_PRESETS -> searchPresetListItems(
                    host = searchPresetHost,
                    onAdd = { onNavigateToPresetEdit(null) },
                    onEdit = { onNavigateToPresetEdit(it) },
                )
            }
        }
    }
}

@Composable
private fun TagDictSourceRow(
    source: TagDictSource,
    onEnabledChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onUpdate: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    SettingItem(
        title = source.name,
        description = stringResource(R.string.tag_dict_source_summary, source.entryCount),
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AdaptiveSwitch(
                    checked = source.enabled,
                    onCheckedChange = onEnabledChange,
                )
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
                            text = stringResource(
                                if (source.url.isBlank()) R.string.novelia_tag_dict_reimport_source
                                else R.string.novelia_tag_dict_update_source,
                            ),
                            onClick = { onUpdate(); dismiss() },
                        )
                        RoundDropdownMenuItem(
                            text = stringResource(R.string.edit),
                            onClick = { onEdit(); dismiss() },
                        )
                        RoundDropdownMenuItem(
                            text = stringResource(R.string.delete),
                            onClick = { onDelete(); dismiss() },
                        )
                    }
                }
            }
        },
        onClick = onEdit,
    )
}

@Composable
private fun TagDictSourceEditDialog(
    source: TagDictSource?,
    onDismiss: () -> Unit,
    onSave: (name: String, url: String) -> Unit,
) {
    val nameState = rememberTextFieldState(initialText = source?.name.orEmpty())
    val urlState = rememberTextFieldState(initialText = source?.url.orEmpty())
    LaunchedEffect(source?.id) {
        nameState.edit { replace(0, length, source?.name.orEmpty()) }
        urlState.edit { replace(0, length, source?.url.orEmpty()) }
    }
    AppAlertDialog(
        show = source != null,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.edit),
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppTextField(
                    state = nameState,
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.tag_dict_source_name),
                )
                AppTextField(
                    state = urlState,
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.tag_dict_source_url),
                )
            }
        },
        confirmText = stringResource(R.string.ok),
        onConfirm = { onSave(nameState.text.toString(), urlState.text.toString()) },
        dismissText = stringResource(R.string.cancel),
        onDismiss = onDismiss,
    )
}
