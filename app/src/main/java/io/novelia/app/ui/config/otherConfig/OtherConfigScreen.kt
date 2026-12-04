package io.novelia.app.ui.config.otherConfig

import android.Manifest
import android.app.Activity
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.ui.config.bookshelfConfig.BookshelfConfig
import io.novelia.app.ui.theme.adaptiveContentPadding
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.SplicedColumnGroup
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.filePicker.FilePickerSheet
import io.novelia.app.ui.widget.components.settingItem.ClickableSettingItem
import io.novelia.app.ui.widget.components.settingItem.DropdownListSettingItem
import io.novelia.app.ui.widget.components.settingItem.InputSettingItem
import io.novelia.app.ui.widget.components.settingItem.SwitchSettingItem
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.app.utils.restart
import io.novelia.app.utils.SystemUtils
import io.novelia.app.utils.takePersistablePermissionSafely
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtherConfigScreen(
    onBackClick: () -> Unit,
    viewModel: OtherConfigViewModel = koinViewModel()
) {
    val context = LocalContext.current
    val readAloudPreferences by viewModel.readAloudPreferences.collectAsStateWithLifecycle()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->

    }

    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()

    var showClearWebViewDialog by remember { mutableStateOf(false) }
    var showDirectLinkUploadSheet by remember { mutableStateOf(false) }
    var showOfflineFavoriteDialog by remember { mutableStateOf(false) }
    var showProxySettingsSheet by remember { mutableStateOf(false) }

    var showFilePicker by remember { mutableStateOf(false) }
    val selectDocTree = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            it.takePersistablePermissionSafely(context)
            viewModel.updateLocalBookDir(it.toString())
        }
    }

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.other_setting),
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
                SplicedColumnGroup {
                DropdownListSettingItem(
                    title = stringResource(R.string.language),
                    selectedValue = OtherConfig.language,
                    displayEntries = stringArrayResource(R.array.language),
                    entryValues = stringArrayResource(R.array.language_value),
                    onValueChange = { newValue ->
                        OtherConfig.language = newValue
                        context.restart()
                    }
                )

            }

            SplicedColumnGroup(title = stringResource(R.string.main_activity)) {

                SwitchSettingItem(
                    title = stringResource(R.string.pt_auto_refresh),
                    description = stringResource(R.string.ps_auto_refresh),
                    checked = OtherConfig.autoRefresh,
                    onCheckedChange = { OtherConfig.autoRefresh = it }
                )

                SwitchSettingItem(
                    title = stringResource(R.string.sync_cloud_shelf_on_launch),
                    description = stringResource(R.string.sync_cloud_shelf_on_launch_summary),
                    checked = BookshelfConfig.syncCloudShelfOnLaunch,
                    onCheckedChange = { BookshelfConfig.syncCloudShelfOnLaunch = it }
                )

                SwitchSettingItem(
                    title = stringResource(R.string.allow_offline_novelia_favorites),
                    description = stringResource(R.string.allow_offline_novelia_favorites_summary),
                    checked = BookshelfConfig.allowOfflineNoveliaFavorites,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            showOfflineFavoriteDialog = true
                        } else {
                            BookshelfConfig.allowOfflineNoveliaFavorites = false
                        }
                    }
                )

                SwitchSettingItem(
                    title = stringResource(R.string.pt_default_read),
                    description = stringResource(R.string.ps_default_read),
                    checked = OtherConfig.defaultToRead,
                    onCheckedChange = { OtherConfig.defaultToRead = it }
                )
            }

            SplicedColumnGroup(title = stringResource(R.string.privacy)) {

                ClickableSettingItem(
                    title = stringResource(R.string.notification_permission),
                    description = stringResource(R.string.notification_permission_rationale),
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            Toast.makeText(context, R.string.permission_not_required, Toast.LENGTH_SHORT).show()
                        }
                    }
                )

                ClickableSettingItem(
                    title = stringResource(R.string.background_permission),
                    description = stringResource(R.string.ignore_battery_permission_rationale),
                    onClick = {
                        // 上游 140569b91cb0 给这一行接了真实动作；本仓此前 onClick 是空的，
                        // 用户点"后台运行权限"没有任何反应。复用私密配置页同一条系统设置跳转。
                        (context as? Activity)?.let(SystemUtils::ignoreBatteryOptimization)
                    }
                )

            }

            SplicedColumnGroup(title = stringResource(R.string.read)) {

                // 暂时废弃：书籍保存目录仅服务于已停用的本地书链路，条目隐藏
                // （showFilePicker / selectDocTree / FilePickerSheet 仍保留在文件内，恢复时放回本条目即可）

                SwitchSettingItem(
                    title = stringResource(R.string.anti_alias),
                    description = stringResource(R.string.pref_anti_alias_summary),
                    checked = OtherConfig.antiAlias,
                    onCheckedChange = { OtherConfig.antiAlias = it }
                )

                SwitchSettingItem(
                    title = stringResource(R.string.replace_enable_default_t),
                    description = stringResource(R.string.replace_enable_default_s),
                    checked = OtherConfig.replaceEnableDefault,
                    onCheckedChange = { OtherConfig.replaceEnableDefault = it }
                )

                SwitchSettingItem(
                    title = stringResource(R.string.media_button_on_exit_title),
                    description = stringResource(R.string.media_button_on_exit_summary),
                    checked = readAloudPreferences.mediaButtonOnExit,
                    onCheckedChange = { viewModel.setMediaButtonOnExit(it) }
                )

                SwitchSettingItem(
                    title = stringResource(R.string.read_aloud_by_media_button_title),
                    description = stringResource(R.string.read_aloud_by_media_button_summary),
                    checked = readAloudPreferences.readAloudByMediaButton,
                    onCheckedChange = { viewModel.setReadAloudByMediaButton(it) }
                )

                SwitchSettingItem(
                    title = stringResource(R.string.ignore_audio_focus_title),
                    description = stringResource(R.string.ignore_audio_focus_summary),
                    checked = readAloudPreferences.ignoreAudioFocus,
                    onCheckedChange = { viewModel.setIgnoreAudioFocus(it) }
                )

                SwitchSettingItem(
                    title = stringResource(R.string.read_aloud_detach_reminder),
                    description = stringResource(R.string.read_aloud_detach_reminder_summary),
                    checked = readAloudPreferences.readAloudDetachReminderEnabled,
                    onCheckedChange = { viewModel.setReadAloudDetachReminder(it) }
                )

                SwitchSettingItem(
                    title = stringResource(R.string.auto_clear_expired),
                    description = stringResource(R.string.auto_clear_expired_summary),
                    checked = OtherConfig.autoClearExpired,
                    onCheckedChange = { OtherConfig.autoClearExpired = it }
                )

                SwitchSettingItem(
                    title = stringResource(R.string.show_add_to_shelf_alert_title),
                    description = stringResource(R.string.show_add_to_shelf_alert_summary),
                    checked = OtherConfig.showAddToShelfAlert,
                    onCheckedChange = { OtherConfig.showAddToShelfAlert = it }
                )

            }

                SplicedColumnGroup(title = stringResource(R.string.other_setting)) {

                ClickableSettingItem(
                    title = stringResource(R.string.proxy_settings),
                    description = proxySettingsSummary(),
                    onClick = { showProxySettingsSheet = true }
                )

                ClickableSettingItem(
                    title = stringResource(R.string.direct_link_upload_rule),
                    description = stringResource(R.string.direct_link_upload_rule_summary),
                    onClick = { showDirectLinkUploadSheet = true }
                )

                ClickableSettingItem(
                    title = stringResource(R.string.clear_webview_data),
                    description = stringResource(R.string.clear_webview_data_summary),
                    onClick = { showClearWebViewDialog = true }
                )

                SwitchSettingItem(
                    title = stringResource(R.string.add_to_text_context_menu_t),
                    description = stringResource(R.string.add_to_text_context_menu_s),
                    checked = OtherConfig.processText,
                    onCheckedChange = { viewModel.setProcessTextEnable(it) }
                )

                SwitchSettingItem(
                    title = stringResource(R.string.record_log),
                    description = stringResource(R.string.record_debug_log),
                    checked = OtherConfig.recordLog,
                    onCheckedChange = { OtherConfig.recordLog = it }
                )

                SwitchSettingItem(
                    title = stringResource(R.string.record_heap_dump_t),
                    description = stringResource(R.string.record_heap_dump_s),
                    checked = OtherConfig.recordHeapDump,
                    onCheckedChange = { OtherConfig.recordHeapDump = it }
                )
                }
            }
        }

        FilePickerSheet(
            show = showFilePicker,
            onDismissRequest = { showFilePicker = false },
            onSelectSysDir = {
                showFilePicker = false
                try {
                    selectDocTree.launch(null)
                } catch (e: Exception) {

                }
            }
        )

        DirectLinkUploadBottomSheet(
            show = showDirectLinkUploadSheet,
            viewModel = viewModel,
            onDismiss = { showDirectLinkUploadSheet = false }
        )

        ProxySettingsSheet(
            show = showProxySettingsSheet,
            onDismiss = { showProxySettingsSheet = false }
        )

        AppAlertDialog(
            show = showClearWebViewDialog,
            onDismissRequest = { showClearWebViewDialog = false },
            title = stringResource(R.string.clear_webview_data),
            text = stringResource(R.string.sure_del),
            onConfirm = {
                viewModel.clearWebViewData(context)
                showClearWebViewDialog = false
            },
            onDismiss = { showClearWebViewDialog = false }
        )

        AppAlertDialog(
            show = showOfflineFavoriteDialog,
            onDismissRequest = { showOfflineFavoriteDialog = false },
            title = stringResource(R.string.allow_offline_novelia_favorites_confirm_title),
            text = stringResource(R.string.allow_offline_novelia_favorites_confirm_message),
            confirmText = stringResource(R.string.enable),
            onConfirm = {
                BookshelfConfig.allowOfflineNoveliaFavorites = true
                showOfflineFavoriteDialog = false
            },
            onDismiss = { showOfflineFavoriteDialog = false }
        )
    }

}

