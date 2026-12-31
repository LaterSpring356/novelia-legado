package io.novelia.app.ui.book.read.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.data.entities.HttpTTS
import io.novelia.app.model.TtsReadLanguage
import io.novelia.app.ui.book.read.ReadBookIntent
import io.novelia.app.ui.book.read.ReadBookSheet
import io.novelia.app.ui.book.read.ReadBookUiState
import io.novelia.app.ui.book.readaloud.ReadAloudCapsuleSettingsItems
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton
import io.novelia.app.ui.widget.components.filePicker.FilePickerSheet
import io.novelia.app.ui.widget.components.importComponents.BatchImportDialog
import io.novelia.app.ui.widget.components.importComponents.SourceInputDialog
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetMenuAction
import kotlinx.collections.immutable.persistentListOf
import io.novelia.app.ui.widget.components.settingItem.SliderSettingItem
import io.novelia.app.ui.widget.components.settingItem.TinyClickableSettingItem
import io.novelia.app.ui.widget.components.settingItem.TinySwitchSettingItem
import io.novelia.app.utils.GSON

@Composable
fun ReadAloudConfigSheet(
    show: Boolean,
    state: ReadBookUiState,
    onIntent: (ReadBookIntent) -> Unit,
    onDismissRequest: () -> Unit,
) {
    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.aloud_config),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            TinySwitchSettingItem(
                title = stringResource(R.string.ignore_audio_focus_title),
                description = stringResource(R.string.ignore_audio_focus_summary),
                checked = state.readAloudIgnoreAudioFocus,
                onCheckedChange = {
                    onIntent(ReadBookIntent.SetReadAloudIgnoreAudioFocus(it))
                },
            )
            TinySwitchSettingItem(
                title = stringResource(R.string.pause_read_aloud_while_phone_calls_title),
                description = stringResource(R.string.pause_read_aloud_while_phone_calls_summary),
                checked = state.readAloudPauseOnPhoneCall,
                enabled = state.readAloudIgnoreAudioFocus,
                onCheckedChange = {
                    onIntent(ReadBookIntent.SetReadAloudPauseOnPhoneCall(it))
                },
            )
            TinySwitchSettingItem(
                title = stringResource(R.string.read_aloud_wake_lock),
                description = stringResource(R.string.read_aloud_wake_lock_summary),
                checked = state.readAloudWakeLock,
                onCheckedChange = {
                    onIntent(ReadBookIntent.SetReadAloudWakeLock(it))
                },
            )
            ReadAloudCapsuleSettingsItems()
            TinySwitchSettingItem(
                title = stringResource(R.string.pref_media_button_per_next),
                description = stringResource(R.string.pref_media_button_per_next_summary),
                checked = state.readAloudMediaButtonPerNext,
                onCheckedChange = {
                    onIntent(ReadBookIntent.SetReadAloudMediaButtonPerNext(it))
                },
            )
            TinySwitchSettingItem(
                title = stringResource(R.string.read_aloud_by_page),
                description = stringResource(R.string.read_aloud_by_page_summary),
                checked = state.readAloudByPage,
                onCheckedChange = {
                    onIntent(ReadBookIntent.SetReadAloudByPage(it))
                },
            )
            TinySwitchSettingItem(
                title = stringResource(R.string.system_media_control_compatibility_change),
                description = stringResource(R.string.system_media_control_compatibility_change_summary),
                checked = state.readAloudSystemMediaCompat,
                onCheckedChange = {
                    onIntent(ReadBookIntent.SetReadAloudSystemMediaCompat(it))
                },
            )
            TinySwitchSettingItem(
                title = stringResource(R.string.stream_read_aloud_audio),
                description = stringResource(R.string.stream_read_aloud_audio_summary),
                checked = state.readAloudStreamAudio,
                onCheckedChange = {
                    onIntent(ReadBookIntent.SetReadAloudStreamAudio(it))
                },
            )
            val supportsLoudnessBalance = state.supportsReadAloudLoudnessBalance
            TinySwitchSettingItem(
                title = stringResource(R.string.read_aloud_loudness_balance),
                description = if (supportsLoudnessBalance) {
                    stringResource(R.string.read_aloud_loudness_balance_summary)
                } else {
                    stringResource(R.string.read_aloud_loudness_balance_unavailable)
                },
                enabled = supportsLoudnessBalance,
                checked = supportsLoudnessBalance && state.readAloudLoudnessBalance,
                onCheckedChange = {
                    onIntent(ReadBookIntent.SetReadAloudLoudnessBalance(it))
                },
            )
            TinyClickableSettingItem(
                title = stringResource(R.string.tts_read_language),
                description = ttsReadLanguageDescription(state),
                onClick = { onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.TtsReadLanguageConfig)) },
            )
            TinySwitchSettingItem(
                title = stringResource(R.string.read_aloud_detach_reminder),
                description = stringResource(R.string.read_aloud_detach_reminder_summary),
                checked = state.readAloudDetachReminder,
                onCheckedChange = {
                    onIntent(ReadBookIntent.SetReadAloudDetachReminder(it))
                },
            )
            TinyClickableSettingItem(
                title = stringResource(R.string.speak_engine),
                description = state.speakEngineName.ifEmpty {
                    stringResource(R.string.system_tts)
                },
                onClick = { onIntent(ReadBookIntent.SelectSpeakEngine) },
            )
            TinyClickableSettingItem(
                title = stringResource(R.string.sys_tts_config),
                onClick = { onIntent(ReadBookIntent.OpenSystemTtsSettings) },
            )
            TinyClickableSettingItem(
                title = stringResource(R.string.read_aloud_preload),
                onClick = { onIntent(ReadBookIntent.OpenPreDownloadNumPicker) },
            )
            TinyClickableSettingItem(
                title = stringResource(R.string.audio_cache_clean_time),
                onClick = { onIntent(ReadBookIntent.OpenCacheCleanTimePicker) },
            )
            TinyClickableSettingItem(
                title = stringResource(R.string.tts_cache_manage),
                description = stringResource(R.string.tts_cache_manage_summary),
                onClick = { onIntent(ReadBookIntent.OpenTtsCache) },
            )
            TinyClickableSettingItem(
                title = stringResource(R.string.clear_cache),
                onClick = { onIntent(ReadBookIntent.ClearTtsCache) },
            )
        }
    }
}

@Composable
fun SpeakEngineConfigSheet(
    show: Boolean,
    state: ReadBookUiState,
    onIntent: (ReadBookIntent) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val items = state.ttsEngineItems
    val selectedValue = state.selectedTtsEngine
    var pendingEngineSelection by remember { mutableStateOf<PendingSpeakEngineSelection?>(null) }
    var showImportSheet by remember { mutableStateOf(false) }
    var showUrlInput by remember { mutableStateOf(false) }

    AppAlertDialog(
        show = pendingEngineSelection != null,
        onDismissRequest = { pendingEngineSelection = null },
        title = stringResource(R.string.speak_engine),
        text = stringResource(R.string.speak_engine_apply_scope),
        confirmText = stringResource(R.string.general),
        onConfirm = {
            onIntent(ReadBookIntent.ApplySpeakEngine(pendingEngineSelection?.value))
            pendingEngineSelection = null
        },
        dismissText = stringResource(R.string.book),
        onDismiss = {
            onIntent(ReadBookIntent.ApplySpeakEnginePerBook(pendingEngineSelection?.value))
            pendingEngineSelection = null
        },
    )
    SourceInputDialog(
        show = showUrlInput,
        title = stringResource(R.string.import_on_line),
        onDismissRequest = { showUrlInput = false },
        onConfirm = {
            showUrlInput = false
            onIntent(ReadBookIntent.ImportHttpTtsSource(it))
        },
    )
    FilePickerSheet(
        show = showImportSheet,
        onDismissRequest = { showImportSheet = false },
        title = stringResource(R.string.import_tts),
        onSelectSysFile = {
            showImportSheet = false
            onIntent(ReadBookIntent.ImportHttpTtsFile)
        },
        onManualInput = {
            showImportSheet = false
            showUrlInput = true
        },
        allowExtensions = arrayOf("json", "txt"),
    )
    BatchImportDialog(
        title = stringResource(R.string.import_tts),
        importState = state.httpTtsImportState,
        onDismissRequest = { onIntent(ReadBookIntent.CancelHttpTtsImport) },
        onToggleItem = { onIntent(ReadBookIntent.ToggleHttpTtsImportSelection(it)) },
        onToggleAll = { onIntent(ReadBookIntent.ToggleHttpTtsImportAll(it)) },
        onUpdateItem = { index, httpTTS ->
            onIntent(ReadBookIntent.UpdateHttpTtsImportItem(index, httpTTS))
        },
        onConfirm = { onIntent(ReadBookIntent.SaveImportedHttpTts) },
        itemTitle = { it.name },
        itemSubtitle = { it.url },
    )

    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.speak_engine) + " · " + state.ttsEngineSlotLabel,
        startSheetAction = SheetAction(
            onClick = { onIntent(ReadBookIntent.EditHttpTts()) },
            icon = Icons.Default.Add,
            contentDescription = stringResource(R.string.add),
            compact = true,
        ),
        endSheetAction = SheetAction(
            icon = Icons.Default.MoreVert,
            contentDescription = stringResource(R.string.more_actions),
            compact = true,
            menu = persistentListOf(
                SheetMenuAction(
                    id = "import-tts",
                    label = stringResource(R.string.import_tts),
                    onClick = { showImportSheet = true },
                ),
                SheetMenuAction(
                    id = "export-tts",
                    label = stringResource(R.string.export),
                    onClick = { onIntent(ReadBookIntent.ExportAllHttpTts) },
                ),
                SheetMenuAction(
                    id = "copy-tts-url",
                    label = stringResource(R.string.copy_url),
                    onClick = { onIntent(ReadBookIntent.ExportAllHttpTtsAsUrl) },
                ),
                SheetMenuAction(
                    id = "clear-tts-cache",
                    label = stringResource(R.string.clear_cache),
                    onClick = { onIntent(ReadBookIntent.ClearTtsCache) },
                ),
            ),
        ),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .padding(bottom = 8.dp),
        ) {
            items(items) { item ->
                val httpTtsId = item.value?.toLongOrNull()
                val isSelected = item.value == selectedValue
                TinyClickableSettingItem(
                    title = item.title,
                    description = if (isSelected) {
                        stringResource(R.string.default_version)
                    } else {
                        null
                    },
                    onClick = { pendingEngineSelection = PendingSpeakEngineSelection(item.value) },
                    onLongClick = if (httpTtsId != null && !item.loginUrl.isNullOrBlank()) {
                        { onIntent(ReadBookIntent.OpenHttpTtsLogin(httpTtsId)) }
                    } else null,
                    trailingContent = if (httpTtsId != null) {
                        {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                SmallTonalButton(
                                    onClick = { onIntent(ReadBookIntent.EditHttpTts(httpTtsId)) },
                                    icon = Icons.Default.Edit,
                                    contentDescription = stringResource(R.string.edit),
                                )
                                SmallTonalButton(
                                    onClick = { onIntent(ReadBookIntent.DeleteHttpTts(httpTtsId)) },
                                    icon = Icons.Default.Delete,
                                    contentDescription = stringResource(R.string.delete),
                                )
                            }
                        }
                    } else null,
                )
            }
        }
    }
}

private data class PendingSpeakEngineSelection(val value: String?)

/** 朗读语言选择（对照阅读模式：跟随主字段 / 中文 / 日文）。 */
@Composable
fun TtsReadLanguageConfigSheet(
    show: Boolean,
    state: ReadBookUiState,
    onIntent: (ReadBookIntent) -> Unit,
    onDismissRequest: () -> Unit,
) {
    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.tts_read_language),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .padding(bottom = 8.dp),
        ) {
            items(TtsReadLanguage.entries) { language ->
                val isSelected = state.ttsReadLanguage == language
                TinyClickableSettingItem(
                    title = ttsReadLanguageTitle(language, state),
                    description = if (isSelected) {
                        stringResource(R.string.default_version)
                    } else {
                        null
                    },
                    onClick = { onIntent(ReadBookIntent.SetTtsReadLanguage(language)) },
                )
            }
        }
    }
}

@Composable
private fun ttsReadLanguageTitle(
    language: TtsReadLanguage,
    state: ReadBookUiState,
): String = when (language) {
    TtsReadLanguage.Follow ->
        if (state.ttsBookLanguageLabel.isNotEmpty()) {
            stringResource(R.string.tts_read_language_follow_with_book, state.ttsBookLanguageLabel)
        } else {
            stringResource(R.string.tts_read_language_follow)
        }

    TtsReadLanguage.Zh -> stringResource(R.string.read_language_chinese)
    TtsReadLanguage.Jp -> stringResource(R.string.read_language_japanese)
}

@Composable
private fun ttsReadLanguageDescription(state: ReadBookUiState): String =
    when (state.ttsReadLanguage) {
        TtsReadLanguage.Follow ->
            if (state.ttsBookLanguageLabel.isNotEmpty()) {
                stringResource(R.string.tts_read_language_follow_with_book, state.ttsBookLanguageLabel)
            } else {
                stringResource(R.string.tts_read_language_follow)
            }

        TtsReadLanguage.Zh -> stringResource(R.string.read_language_chinese)
        TtsReadLanguage.Jp -> stringResource(R.string.read_language_japanese)
    }

@Composable
fun HttpTtsEditSheet(
    show: Boolean,
    httpTTS: HttpTTS?,
    onIntent: (ReadBookIntent) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val tts = httpTTS ?: return
    val clipboardManager = LocalClipboardManager.current
    var name by remember(httpTTS) { mutableStateOf(tts.name) }
    var url by remember(httpTTS) { mutableStateOf(tts.url) }
    var contentType by remember(httpTTS) { mutableStateOf(tts.contentType ?: "") }
    var concurrentRate by remember(httpTTS) { mutableStateOf(tts.concurrentRate ?: "0") }
    var header by remember(httpTTS) { mutableStateOf(tts.header ?: "") }
    var loginUrl by remember(httpTTS) { mutableStateOf(tts.loginUrl ?: "") }
    var loginUi by remember(httpTTS) { mutableStateOf(tts.loginUi ?: "") }
    var loginCheckJs by remember(httpTTS) { mutableStateOf(tts.loginCheckJs ?: "") }
    var jsLib by remember(httpTTS) { mutableStateOf(tts.jsLib ?: "") }

    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.speak_engine),
        startSheetAction = SheetAction(
            icon = Icons.Default.MoreVert,
            contentDescription = stringResource(R.string.more_actions),
            compact = true,
            menu = persistentListOf(
                SheetMenuAction(
                    id = "copy-tts",
                    label = stringResource(R.string.copy_text),
                    onClick = {
                        val json = GSON.toJson(
                            tts.copy(
                                name = name, url = url, contentType = contentType,
                                concurrentRate = concurrentRate, header = header,
                                loginUrl = loginUrl, loginUi = loginUi,
                                loginCheckJs = loginCheckJs, jsLib = jsLib,
                            )
                        )
                        clipboardManager.setText(AnnotatedString(json))
                    },
                ),
                SheetMenuAction(
                    id = "paste-tts",
                    label = stringResource(R.string.paste_source),
                    onClick = {
                        clipboardManager.getText()?.text?.let { text ->
                            HttpTTS.fromJson(text).getOrNull()?.let { imported ->
                                name = imported.name
                                url = imported.url
                                contentType = imported.contentType ?: ""
                                concurrentRate = imported.concurrentRate ?: "0"
                                header = imported.header ?: ""
                                loginUrl = imported.loginUrl ?: ""
                                loginUi = imported.loginUi ?: ""
                                loginCheckJs = imported.loginCheckJs ?: ""
                                jsLib = imported.jsLib ?: ""
                            }
                        }
                    },
                ),
            ),
        ),
        endSheetAction = SheetAction(
            onClick = {
                onIntent(
                    ReadBookIntent.SaveHttpTts(
                        tts.copy(
                            name = name, url = url,
                            contentType = contentType.ifBlank { null },
                            concurrentRate = concurrentRate,
                            header = header.ifBlank { null },
                            loginUrl = loginUrl.ifBlank { null },
                            loginUi = loginUi.ifBlank { null },
                            loginCheckJs = loginCheckJs.ifBlank { null },
                            jsLib = jsLib.ifBlank { null },
                        )
                    )
                )
            },
            icon = Icons.Default.Save,
            contentDescription = stringResource(R.string.action_save),
            compact = true,
        ),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                AppTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.name),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                AppTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = "URL",
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                AppTextField(
                    value = contentType,
                    onValueChange = { contentType = it },
                    label = "Content-Type",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                AppTextField(
                    value = concurrentRate,
                    onValueChange = { concurrentRate = it },
                    label = stringResource(R.string.concurrent_rate),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                AppTextField(
                    value = header,
                    onValueChange = { header = it },
                    label = stringResource(R.string.source_http_header),
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                AppTextField(
                    value = loginUrl,
                    onValueChange = { loginUrl = it },
                    label = stringResource(R.string.login_url),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                AppTextField(
                    value = loginUi,
                    onValueChange = { loginUi = it },
                    label = stringResource(R.string.login_ui),
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                AppTextField(
                    value = loginCheckJs,
                    onValueChange = { loginCheckJs = it },
                    label = stringResource(R.string.login_check_js),
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                AppTextField(
                    value = jsLib,
                    onValueChange = { jsLib = it },
                    label = "jsLib",
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
fun ReadAloudNumberConfigSheet(
    show: Boolean,
    title: String,
    description: String,
    value: Int,
    defaultValue: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Int) -> Unit,
    onDismissRequest: () -> Unit,
) {
    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = title,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            SliderSettingItem(
                title = title,
                description = description,
                value = value.toFloat(),
                defaultValue = defaultValue.toFloat(),
                valueRange = valueRange,
                onValueChange = { onValueChange(it.toInt()) },
            )
        }
    }
}

