// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.readaloud.cast

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.data.entities.VoiceEffectPreset
import io.novelia.app.help.readaloud.effect.VoiceEffectStore
import io.novelia.app.model.ReadAloud
import io.novelia.app.ui.config.readConfig.ReadConfig
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

class VoiceEffectViewModel(
    private val application: Application,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VoiceEffectUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<VoiceEffectEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    init {
        refresh()
    }

    fun onIntent(intent: VoiceEffectIntent) {
        when (intent) {
            VoiceEffectIntent.Refresh -> refresh()
            is VoiceEffectIntent.SelectActive -> {
                VoiceEffectStore.selectActive(intent.name)
                ReadAloud.upTtsSpeechRate(application)
                _uiState.update { it.copy(activePresetName = ReadConfig.voiceEffectPreset) }
            }

            VoiceEffectIntent.ShowCreate -> _uiState.update {
                it.copy(isNew = true, editTarget = VoiceEffectPreset(name = ""))
            }

            is VoiceEffectIntent.ShowEdit -> _uiState.update {
                it.copy(isNew = false, editTarget = intent.preset)
            }

            VoiceEffectIntent.DismissEdit -> _uiState.update { it.copy(editTarget = null) }
            is VoiceEffectIntent.Save -> save(intent.preset)
            is VoiceEffectIntent.Toggle -> launchIo {
                VoiceEffectStore.setEnabled(intent.name, intent.enabled)
                ReadAloud.upTtsSpeechRate(application)
                refreshInternal()
            }

            is VoiceEffectIntent.ShowDelete -> _uiState.update { it.copy(deleteTarget = intent.preset) }
            VoiceEffectIntent.DismissDelete -> _uiState.update { it.copy(deleteTarget = null) }
            is VoiceEffectIntent.Delete -> launchIo {
                _uiState.update { it.copy(deleteTarget = null) }
                VoiceEffectStore.delete(intent.name)
                ReadAloud.upTtsSpeechRate(application)
                refreshInternal()
            }

            VoiceEffectIntent.RestoreBuiltins -> launchIo {
                VoiceEffectStore.restoreBuiltins()
                refreshInternal()
                toast(application.getString(R.string.voice_effect_restored))
            }

            VoiceEffectIntent.ShowIoSheet -> _uiState.update { it.copy(showIoSheet = true) }
            VoiceEffectIntent.DismissIoSheet -> _uiState.update { it.copy(showIoSheet = false) }
            VoiceEffectIntent.OpenImporter -> {
                _uiState.update { it.copy(showIoSheet = false) }
                _effects.tryEmit(VoiceEffectEffect.OpenImporter)
            }

            VoiceEffectIntent.RequestExporter -> {
                _uiState.update { it.copy(showIoSheet = false) }
                _effects.tryEmit(VoiceEffectEffect.SaveExporter("voice_effect_presets.json"))
            }

            is VoiceEffectIntent.ImportFrom -> launchIo {
                val count = VoiceEffectStore.importText(intent.text)
                refreshInternal()
                val msg = if (count > 0) {
                    application.getString(R.string.voice_effect_imported, count)
                } else {
                    application.getString(R.string.voice_effect_import_failed)
                }
                toast(msg)
            }

            is VoiceEffectIntent.ExportTo -> launchIo {
                val text = VoiceEffectStore.exportText()
                val ok = runCatching {
                    application.contentResolver.openOutputStream(intent.uri, "wt")
                        ?.use { it.write(text.toByteArray()) }
                }.isSuccess
                if (ok) {
                    toast(application.getString(R.string.voice_effect_exported))
                }
            }
        }
    }

    private fun save(preset: VoiceEffectPreset) {
        val name = preset.name.trim()
        if (name.isEmpty()) {
            toast(application.getString(R.string.voice_effect_name_empty))
            return
        }
        _uiState.update { it.copy(editTarget = null) }
        launchIo {
            VoiceEffectStore.save(preset.copy(name = name))
            if (ReadConfig.voiceEffectPreset == name) {
                ReadAloud.upTtsSpeechRate(application)
            }
            refreshInternal()
            toast(application.getString(R.string.voice_effect_saved))
        }
    }

    private fun refresh() = launchIo {
        refreshInternal()
    }

    private suspend fun refreshInternal() {
        val sessionOk = ReadAloud.supportsSessionAudioEffect
        val rows = VoiceEffectStore.list().map { preset ->
            val dropped = !sessionOk && VoiceEffectStore.needsSessionEffect(preset)
            VoiceEffectRow(preset, summaryOf(preset, dropped), dropped)
        }
        _uiState.update {
            it.copy(
                rows = rows.toImmutableList(),
                activePresetName = ReadConfig.voiceEffectPreset,
            )
        }
    }

    private fun summaryOf(preset: VoiceEffectPreset, dropped: Boolean): String {
        val parts = mutableListOf(
            application.getString(R.string.voice_effect_pitch) + " ×" + formatRate(preset.pitch),
            application.getString(R.string.voice_effect_speed) + " ×" + formatRate(preset.speed),
        )
        if (preset.reverbPreset != VoiceEffectStore.REVERB_NONE) {
            parts += application.getString(reverbRes(preset.reverbPreset))
        }
        if (preset.metal) {
            parts += application.getString(R.string.voice_effect_metal)
        }
        val text = parts.joinToString(" · ")
        return if (dropped) {
            text + " · " + application.getString(R.string.voice_effect_session_dropped_suffix)
        } else {
            text
        }
    }

    private fun reverbRes(preset: Int): Int = when (preset) {
        VoiceEffectStore.REVERB_SMALL_ROOM -> R.string.voice_effect_reverb_small_room
        VoiceEffectStore.REVERB_MEDIUM_ROOM -> R.string.voice_effect_reverb_medium_room
        VoiceEffectStore.REVERB_LARGE_ROOM -> R.string.voice_effect_reverb_large_room
        VoiceEffectStore.REVERB_MEDIUM_HALL -> R.string.voice_effect_reverb_medium_hall
        VoiceEffectStore.REVERB_LARGE_HALL -> R.string.voice_effect_reverb_large_hall
        else -> R.string.voice_effect_reverb_plate
    }

    private fun formatRate(value: Float): String =
        String.format(Locale.getDefault(), "%.2f", value)

    private fun launchIo(block: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { block() }
        }
    }

    private fun toast(message: String) {
        _effects.tryEmit(VoiceEffectEffect.ShowToast(message))
    }
}
