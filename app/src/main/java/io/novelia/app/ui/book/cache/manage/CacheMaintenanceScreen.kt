package io.novelia.app.ui.book.cache.manage

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.theme.adaptiveContentPadding
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.settingItem.SettingItem
import io.novelia.app.ui.widget.components.tabRow.AppTabRow
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CacheMaintenanceScreen(
    state: CacheMaintenanceUiState,
    onIntent: (CacheMaintenanceIntent) -> Unit,
    onBackClick: () -> Unit,
) {
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()
    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.cache_maintenance_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = { TopBarNavigationButton(onClick = onBackClick) },
                bottomContent = {
                    AppTabRow(
                        tabTitles = listOf(
                            stringResource(R.string.cache_maintenance_tab_orphan),
                            stringResource(R.string.cache_maintenance_tab_wordcount),
                        ),
                        selectedTabIndex = state.tab.ordinal,
                        onTabSelected = { index ->
                            onIntent(
                                CacheMaintenanceIntent.SelectTab(CacheMaintenanceTab.entries[index])
                            )
                        },
                        isScrollable = false,
                    )
                },
            )
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = adaptiveContentPadding(
                top = paddingValues.calculateTopPadding() + 8.dp,
                bottom = paddingValues.calculateBottomPadding() + 32.dp,
            ),
        ) {
            item { ActionRows(state, onIntent) }
            if (state.hasScanned && !state.isBusy) {
                item { ResultRows(state.tab, state) }
            }
            when (state.tab) {
                CacheMaintenanceTab.OrphanChapters -> orphanItems(state, onIntent)
                CacheMaintenanceTab.WordCount -> recountItems(state, onIntent)
            }
        }
    }

    val preview = state.recoveryPreview
    AppAlertDialog(
        show = preview != null,
        onDismissRequest = { onIntent(CacheMaintenanceIntent.DismissRecoveryConfirm) },
        title = stringResource(R.string.cache_maintenance_recover_dialog_title),
        content = {
            if (preview != null) {
                Column {
                    preview.items.forEach { item ->
                        val status = when {
                            item.identical -> stringResource(R.string.cache_maintenance_recover_identical)
                            item.conflict -> stringResource(R.string.cache_maintenance_recover_conflict)
                            else -> stringResource(R.string.cache_maintenance_recover_ready)
                        }
                        io.novelia.app.ui.widget.components.text.AppText(
                            text = "${item.chapterTitle ?: item.entryName} · $status",
                            modifier = Modifier.padding(vertical = 3.dp),
                        )
                    }
                }
            }
        },
        confirmText = stringResource(R.string.cache_maintenance_action_recover),
        onConfirm = {
            if (preview?.items?.any { !it.conflict } == true) {
                onIntent(CacheMaintenanceIntent.ConfirmRecoverySelected)
            }
        },
        confirmEnabled = preview?.items?.any { !it.conflict } == true,
        dismissText = stringResource(R.string.cancel),
        onDismiss = { onIntent(CacheMaintenanceIntent.DismissRecoveryConfirm) },
    )

    AppAlertDialog(
        show = state.showDeleteConfirm,
        onDismissRequest = { onIntent(CacheMaintenanceIntent.DismissDeleteConfirm) },
        title = stringResource(R.string.cache_maintenance_confirm_delete_title),
        text = stringResource(R.string.cache_maintenance_confirm_delete_text),
        onConfirm = { onIntent(CacheMaintenanceIntent.ConfirmDelete) },
        onDismiss = { onIntent(CacheMaintenanceIntent.DismissDeleteConfirm) },
    )
}

private fun androidx.compose.foundation.lazy.LazyListScope.orphanItems(
    state: CacheMaintenanceUiState,
    onIntent: (CacheMaintenanceIntent) -> Unit,
) {
    if (state.orphanGroups.isEmpty() && state.hasScanned) {
        item {
            SettingItem(
                title = stringResource(R.string.cache_maintenance_orphan_empty),
                onClick = null,
            )
        }
    }
    items(state.orphanGroups, key = { it.bookUrl }) { group ->
        SettingItem(
            title = group.bookName,
            description = stringResource(
                R.string.cache_maintenance_orphan_desc,
                group.entryNames.size,
                formatBytes(group.bytes),
            ),
            modifier = Modifier.semantics { role = Role.Checkbox },
            trailingContent = {
                Checkbox(
                    checked = group.bookUrl in state.selectedOrphanBookUrls,
                    onCheckedChange = null,
                )
            },
            onClick = {
                if (!state.isBusy) {
                    onIntent(CacheMaintenanceIntent.ToggleOrphanBook(group.bookUrl))
                }
            },
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.recountItems(
    state: CacheMaintenanceUiState,
    onIntent: (CacheMaintenanceIntent) -> Unit,
) {
    if (state.recountTargets.isEmpty() && state.hasScanned) {
        item {
            SettingItem(
                title = stringResource(R.string.cache_maintenance_wordcount_empty),
                onClick = null,
            )
        }
    }
    items(state.recountTargets, key = { it.bookUrl }) { target ->
        SettingItem(
            title = target.bookName,
            description = if (target.unsolvedChapters == 0) {
                stringResource(
                    R.string.cache_maintenance_recount_desc,
                    target.recountableChapters,
                )
            } else {
                stringResource(
                    R.string.cache_maintenance_recount_blocked,
                    target.unsolvedChapters,
                )
            },
            modifier = Modifier.semantics { role = Role.Checkbox },
            trailingContent = {
                Checkbox(
                    checked = target.bookUrl in state.selectedRecountBookUrls,
                    onCheckedChange = null,
                )
            },
            onClick = {
                if (!state.isBusy) {
                    onIntent(CacheMaintenanceIntent.ToggleRecountBook(target.bookUrl))
                }
            },
        )
    }
}

@Composable
private fun ActionRows(
    state: CacheMaintenanceUiState,
    onIntent: (CacheMaintenanceIntent) -> Unit,
) {
    val busyKind = state.busyKind
    when {
        busyKind != null -> SettingItem(
            title = when (busyKind) {
                CacheMaintenanceBusyKind.Scan -> stringResource(
                    R.string.cache_maintenance_action_scanning,
                    state.scannedBooks,
                    state.totalBooks,
                )
                CacheMaintenanceBusyKind.Delete ->
                    stringResource(R.string.cache_maintenance_action_deleting)
                CacheMaintenanceBusyKind.Recover ->
                    stringResource(R.string.cache_maintenance_action_recovering)
                CacheMaintenanceBusyKind.Recount -> stringResource(
                    R.string.cache_maintenance_action_recounting,
                    state.scannedBooks,
                    state.totalBooks,
                )
            },
            onClick = { onIntent(CacheMaintenanceIntent.Cancel) },
        )

        state.tab == CacheMaintenanceTab.OrphanChapters -> {
            SettingItem(
                title = stringResource(R.string.cache_maintenance_action_scan),
                onClick = { onIntent(CacheMaintenanceIntent.Scan) },
            )
            if (state.orphanGroups.isNotEmpty()) {
                SettingItem(
                    title = stringResource(R.string.cache_maintenance_action_select_all),
                    onClick = { onIntent(CacheMaintenanceIntent.ToggleAllOrphanBooks) },
                )
            }
            if (state.selectedOrphanBookUrls.size == 1) {
                SettingItem(
                    title = stringResource(R.string.cache_maintenance_action_recover_preview),
                    onClick = { onIntent(CacheMaintenanceIntent.PreviewRecoverySelected) },
                )
            }
            if (state.selectedOrphanBookUrls.isNotEmpty()) {
                SettingItem(
                    title = stringResource(R.string.cache_maintenance_action_delete),
                    onClick = { onIntent(CacheMaintenanceIntent.RequestDelete) },
                )
            }
        }

        else -> {
            SettingItem(
                title = stringResource(R.string.cache_maintenance_action_scan),
                onClick = { onIntent(CacheMaintenanceIntent.Scan) },
            )
            if (state.recountTargets.isNotEmpty()) {
                SettingItem(
                    title = stringResource(R.string.cache_maintenance_action_select_all),
                    onClick = { onIntent(CacheMaintenanceIntent.ToggleAllRecountBooks) },
                )
            }
            if (state.selectedRecountBookUrls.isNotEmpty()) {
                SettingItem(
                    title = stringResource(R.string.cache_maintenance_action_recount),
                    onClick = { onIntent(CacheMaintenanceIntent.RecountSelected) },
                )
            }
        }
    }
}

@Composable
private fun ResultRows(tab: CacheMaintenanceTab, state: CacheMaintenanceUiState) {
    when (tab) {
        CacheMaintenanceTab.OrphanChapters -> {
            state.lastRecovery?.let { recovered ->
                SettingItem(
                    title = stringResource(
                        R.string.cache_maintenance_result_recover,
                        recovered.restoredEntries,
                        recovered.skippedConflicts,
                        recovered.failedEntries,
                    ),
                    onClick = null,
                )
            }
            state.lastDeletion?.let { deleted ->
                SettingItem(
                    title = stringResource(
                        R.string.cache_maintenance_result_delete,
                        deleted.deletedEntries,
                        formatBytes(deleted.freedBytes),
                    ),
                    onClick = null,
                )
                if (deleted.skippedBooks > 0) {
                    SettingItem(
                        title = stringResource(
                            R.string.cache_maintenance_result_delete_skipped,
                            deleted.skippedBooks,
                        ),
                        onClick = null,
                    )
                }
            }
        }
        CacheMaintenanceTab.WordCount -> state.lastRecount?.let { recount ->
            SettingItem(
                title = stringResource(
                    R.string.cache_maintenance_result_recount,
                    recount.updatedChapters,
                    recount.updatedBooks,
                ),
                onClick = null,
            )
            if (recount.skippedChapters > 0) {
                SettingItem(
                    title = stringResource(
                        R.string.cache_maintenance_result_recount_skipped,
                        recount.skippedChapters,
                    ),
                    onClick = null,
                )
            }
        }
    }
}

internal fun formatBytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) {
        String.format(Locale.getDefault(), "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.getDefault(), "%.1f MB", mb)
    }
}
