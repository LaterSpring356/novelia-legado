package io.novelia.app.ui.book.readaloud.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.model.readaloud.ReadAloudSpeedLimit
import io.novelia.app.ui.book.readaloud.ReadAloudCapsuleSettingsItems
import io.novelia.app.model.TtsLang
import io.novelia.app.ui.widget.components.button.series.MediumPlainButton
import io.novelia.app.ui.widget.components.button.series.MediumTonalButton
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.player.PlayerAdjustmentSlider
import io.novelia.app.ui.widget.components.player.playerBgModeLabel
import io.novelia.app.ui.widget.components.settingItem.TinyClickableSettingItem
import io.novelia.app.ui.widget.components.settingItem.TinySettingItem
import io.novelia.app.ui.widget.components.settingItem.TinySliderSettingItem
import io.novelia.app.ui.widget.components.settingItem.TinySwitchSettingItem
import io.novelia.app.ui.widget.components.text.AppText
import kotlin.math.roundToInt

@Composable
internal fun ReadAloudPlayerSheets(state: ReadAloudPlayerUiState, onIntent: (ReadAloudPlayerIntent) -> Unit) {
    val dismiss = { onIntent(ReadAloudPlayerIntent.DismissSheet) }
    when (state.activeSheet) {
        ReadAloudPlayerSheet.Timer -> TimerSheet(state, onIntent, dismiss)
        ReadAloudPlayerSheet.Speed -> {
            val speedMax = ReadAloudSpeedLimit.sliderMax(state.maxPlaybackSpeed)
            val speedValue = ReadAloudSpeedLimit.clampSliderValue(state.speechRate, state.maxPlaybackSpeed)
            var preview by remember(speedValue, speedMax) { mutableFloatStateOf(speedValue.toFloat()) }
            AppModalBottomSheet(show = true, title = stringResource(R.string.read_aloud_speed), onDismissRequest = dismiss) {
                TinySwitchSettingItem(title = stringResource(R.string.flow_sys), checked = state.followSystem,
                    onCheckedChange = { onIntent(ReadAloudPlayerIntent.FollowSystem(it)) })
                PlayerAdjustmentSlider(
                    title = stringResource(R.string.read_aloud_speed),
                    value = preview.coerceAtMost(speedMax.toFloat()),
                    valueLabel = stringResource(
                        R.string.read_aloud_player_rate,
                        (preview.roundToInt().coerceAtMost(speedMax) + 5) / 10f,
                    ),
                    startLabel = "0.5×",
                    endLabel = stringResource(R.string.read_aloud_player_rate, state.maxPlaybackSpeed),
                    valueRange = 0f..speedMax.toFloat(),
                    steps = (speedMax - 1).coerceAtLeast(0),
                    enabled = !state.followSystem,
                    onValueChange = { preview = it },
                    onValueChangeFinished = {
                        onIntent(
                            ReadAloudPlayerIntent.SetSpeed(
                                preview.roundToInt().coerceAtMost(speedMax)
                            )
                        )
                    },
                )
            }
        }
        ReadAloudPlayerSheet.Engine -> EngineSheet(state, onIntent, dismiss)
        ReadAloudPlayerSheet.Settings -> AppModalBottomSheet(show = true,
            title = stringResource(R.string.aloud_config), onDismissRequest = dismiss) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                TinyClickableSettingItem(title = stringResource(R.string.read_aloud_player_classic),
                    onClick = { onIntent(ReadAloudPlayerIntent.OpenClassicControls) })
                TinyClickableSettingItem(title = stringResource(R.string.read_aloud_player_background),
                    description = playerBgModeLabel(state.bgMode), onClick = { onIntent(ReadAloudPlayerIntent.CycleBackground) })
                TinyClickableSettingItem(title = stringResource(R.string.speak_engine),
                    onClick = { onIntent(ReadAloudPlayerIntent.OpenSheet(ReadAloudPlayerSheet.Engine)) })
                ReadAloudCapsuleSettingsItems()
                AppText(stringResource(R.string.tts_read_language), Modifier.padding(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("follow" to R.string.tts_read_language_follow, "zh" to R.string.read_aloud_player_zh,
                        "jp" to R.string.read_aloud_player_jp).forEach { (value, label) ->
                        MediumPlainButton(text = stringResource(label), selected = state.readLanguage == value,
                            onClick = { onIntent(ReadAloudPlayerIntent.SetLanguage(value)) }, modifier = Modifier.weight(1f))
                    }
                }
                TinySwitchSettingItem(title = stringResource(R.string.ignore_audio_focus_title),
                    checked = state.ignoreAudioFocus, onCheckedChange = { onIntent(ReadAloudPlayerIntent.IgnoreAudioFocus(it)) })
                TinySwitchSettingItem(title = stringResource(R.string.pause_read_aloud_while_phone_calls_title),
                    description = stringResource(R.string.pause_read_aloud_while_phone_calls_summary),
                    checked = state.pauseOnCall, enabled = state.ignoreAudioFocus,
                    onCheckedChange = { onIntent(ReadAloudPlayerIntent.PauseOnCall(it)) })
                TinySwitchSettingItem(title = stringResource(R.string.read_aloud_wake_lock),
                    checked = state.wakeLock, onCheckedChange = { onIntent(ReadAloudPlayerIntent.WakeLock(it)) })
                TinySwitchSettingItem(title = stringResource(R.string.system_media_control_compatibility_change),
                    checked = state.mediaControl, onCheckedChange = { onIntent(ReadAloudPlayerIntent.MediaControl(it)) })
                val supportsLoudnessBalance = state.supportsLoudnessBalance
                TinySwitchSettingItem(
                    title = stringResource(R.string.read_aloud_loudness_balance),
                    description = if (supportsLoudnessBalance) {
                        stringResource(R.string.read_aloud_loudness_balance_summary)
                    } else {
                        stringResource(R.string.read_aloud_loudness_balance_unavailable)
                    },
                    checked = supportsLoudnessBalance && state.readAloudLoudnessBalance,
                    enabled = supportsLoudnessBalance,
                    onCheckedChange = { onIntent(ReadAloudPlayerIntent.LoudnessBalance(it)) },
                )
                TinySwitchSettingItem(title = stringResource(R.string.pref_media_button_per_next),
                    checked = state.mediaButtonPerNext, onCheckedChange = { onIntent(ReadAloudPlayerIntent.MediaButtonPerNext(it)) })
                TinyClickableSettingItem(title = stringResource(R.string.sys_tts_config),
                    onClick = { onIntent(ReadAloudPlayerIntent.OpenSystemSettings) })
                TinyClickableSettingItem(title = stringResource(R.string.voice_effect_title),
                    onClick = { onIntent(ReadAloudPlayerIntent.OpenVoiceEffect) })
                TinyClickableSettingItem(title = stringResource(R.string.cast_hub_title),
                    onClick = { onIntent(ReadAloudPlayerIntent.OpenCastHub) })
                TinyClickableSettingItem(title = stringResource(R.string.tts_cache_manage),
                    onClick = { onIntent(ReadAloudPlayerIntent.OpenCache) })
            }
        }
        null -> Unit
    }
}

@Composable
private fun TimerSheet(state: ReadAloudPlayerUiState, onIntent: (ReadAloudPlayerIntent) -> Unit, onDismiss: () -> Unit) {
    var mode by remember { mutableStateOf(when {
        state.timerChapters > 0 -> "chapter"
        state.timerMinutes > 0 || state.finishingChapter -> "minute"
        else -> state.timerMode
    }) }
    var minutes by remember { mutableFloatStateOf((state.timerMinutes.takeIf { it > 0 }
        ?: state.timerPreset.takeIf { state.timerMode == "minute" } ?: 0).toFloat()) }
    var chapters by remember { mutableFloatStateOf((state.timerChapters.takeIf { it > 0 }
        ?: state.timerPreset.takeIf { state.timerMode == "chapter" } ?: 0).toFloat()) }
    var finish by remember { mutableStateOf(state.finishCurrentChapter) }
    AppModalBottomSheet(show = true, title = stringResource(R.string.set_timer), onDismissRequest = onDismiss) {
        timerLabel(state)?.let { AppText(it, Modifier.padding(8.dp)) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MediumTonalButton(text = stringResource(R.string.read_aloud_player_by_minutes), selected = mode == "minute",
                onClick = { mode = "minute" }, modifier = Modifier.weight(1f))
            MediumTonalButton(text = stringResource(R.string.read_aloud_player_by_chapters), selected = mode == "chapter",
                onClick = { mode = "chapter" }, modifier = Modifier.weight(1f))
        }
        TinySliderSettingItem(title = stringResource(if (mode == "chapter") R.string.read_aloud_player_by_chapters else R.string.read_aloud_player_by_minutes),
            description = if (mode == "chapter") stringResource(R.string.read_aloud_timer_chapters, chapters.roundToInt())
                else stringResource(R.string.timer_m, minutes.roundToInt()),
            value = if (mode == "chapter") chapters else minutes,
            valueRange = if (mode == "chapter") 0f..50f else 0f..180f,
            steps = if (mode == "chapter") 49 else 179,
            onValueChange = { if (mode == "chapter") chapters = it else minutes = it })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            (if (mode == "chapter") listOf(1, 2, 3, 5) else listOf(15, 30, 45, 60)).forEach { value ->
                MediumPlainButton(text = value.toString(), onClick = { if (mode == "chapter") chapters = value.toFloat() else minutes = value.toFloat() })
            }
        }
        if (mode == "minute") TinySwitchSettingItem(title = stringResource(R.string.read_aloud_player_finish_chapter),
            checked = finish, onCheckedChange = { finish = it })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MediumPlainButton(text = stringResource(R.string.read_aloud_player_cancel_timer), modifier = Modifier.weight(1f),
                onClick = { onIntent(ReadAloudPlayerIntent.SetTimer(state.target, mode, 0, finish)); onDismiss() })
            MediumTonalButton(text = stringResource(R.string.confirm), modifier = Modifier.weight(1f),
                onClick = { onIntent(ReadAloudPlayerIntent.SetTimer(state.target, mode,
                    if (mode == "chapter") chapters.roundToInt() else minutes.roundToInt(), finish)); onDismiss() })
        }
    }
}

@Composable
private fun EngineSheet(state: ReadAloudPlayerUiState, onIntent: (ReadAloudPlayerIntent) -> Unit, onDismiss: () -> Unit) {
    AppModalBottomSheet(show = true, title = stringResource(R.string.read_aloud_player_engine), onDismissRequest = onDismiss) {
        TinySwitchSettingItem(title = stringResource(R.string.read_aloud_player_book_engine), checked = state.perBookEngine,
            onCheckedChange = { onIntent(ReadAloudPlayerIntent.PerBookEngine(it)) })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TtsLang.entries.forEach { slot ->
                MediumTonalButton(text = stringResource(if (slot == TtsLang.Jp) R.string.read_aloud_player_jp else R.string.read_aloud_player_zh),
                    modifier = Modifier.weight(1f), selected = state.engineSlot == slot,
                    onClick = { onIntent(ReadAloudPlayerIntent.EngineSlot(slot)) })
            }
        }
        AppText(stringResource(R.string.read_aloud_player_engine_note), Modifier.padding(12.dp))
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
            item {
                EngineItem(stringResource(R.string.read_aloud_player_inherit_engine), state.configuredEngine == null) {
                    onIntent(ReadAloudPlayerIntent.SelectEngine(state.target, null))
                }
            }
            items(state.engines, key = { it.value.orEmpty() }, contentType = { "engine" }) { engine ->
                EngineItem(engine.name, state.configuredEngine == engine.value,
                    description = stringResource(if (engine.http) R.string.read_aloud_player_http_engines else R.string.system_tts)) {
                    onIntent(ReadAloudPlayerIntent.SelectEngine(state.target, engine.value))
                }
            }
        }
    }
}

@Composable
private fun EngineItem(name: String, selected: Boolean, description: String? = null, onClick: () -> Unit) {
    TinySettingItem(title = name, description = description, onClick = onClick,
        trailingContent = { if (selected) Icon(Icons.Default.Check, stringResource(R.string.read_aloud_player_selected)) })
}
