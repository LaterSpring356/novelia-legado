package io.novelia.app.ui.welcome

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.data.novelia.NoveliaWebLanguageMode
import io.novelia.app.domain.gateway.WelcomeSettingsGateway
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WelcomeViewModel(
    private val settings: WelcomeSettingsGateway,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WelcomeUiState())
    val uiState = _uiState.asStateFlow()
    private val _effects = MutableSharedFlow<WelcomeEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    init {
        load()
    }

    fun onIntent(intent: WelcomeIntent) {
        if (intent == WelcomeIntent.Retry) {
            if (_uiState.value.loadFailed) load()
            return
        }
        val state = _uiState.value
        if (state.loading || state.saving || state.loadFailed) return
        when (intent) {
            WelcomeIntent.Next -> advance()
            WelcomeIntent.Back -> {
                if (state.step > 0) moveTo(state.step - 1)
            }
            is WelcomeIntent.SetThemeMode -> {
                settings.setThemeMode(intent.value)
                _uiState.update { it.copy(themeMode = intent.value) }
            }
            is WelcomeIntent.SetAppTheme -> {
                if (settings.setAppTheme(intent.value)) {
                    _uiState.update { it.copy(appTheme = intent.value) }
                } else {
                    _effects.tryEmit(WelcomeEffect.ShowToast(R.string.transparent_theme_alarm))
                }
            }
            is WelcomeIntent.SetLanguage -> {
                savedState["language"] = intent.value.wire
                _uiState.update { it.copy(language = intent.value) }
            }
            is WelcomeIntent.SetTextSize -> {
                val size = intent.value.coerceIn(5, 50)
                savedState["textSize"] = size
                _uiState.update { it.copy(textSize = size) }
            }
            is WelcomeIntent.SetSecondaryTextSize -> {
                val size = intent.value.coerceIn(5, 50)
                savedState["secondaryTextSize"] = size
                _uiState.update { it.copy(secondaryTextSize = size) }
            }
            is WelcomeIntent.PracticeTurnPage -> _uiState.update {
                it.copy(
                    practicePage = (it.practicePage + intent.delta).coerceIn(1, 3),
                    practiceMenuVisible = false,
                )
            }
            WelcomeIntent.PracticeToggleMenu -> _uiState.update {
                it.copy(practiceMenuVisible = !it.practiceMenuVisible)
            }
            WelcomeIntent.Retry -> Unit
        }
    }

    private fun load() {
        _uiState.update { it.copy(loading = true, loadFailed = false) }
        viewModelScope.launch {
            try {
                val preferences = settings.load()
                _uiState.value = WelcomeUiState(
                    loading = false,
                    step = (savedState.get<Int>("step") ?: preferences.step).coerceIn(0, 2),
                    themeMode = preferences.themeMode,
                    appTheme = preferences.appTheme,
                    language = NoveliaWebLanguageMode.fromWire(
                        savedState.get<String>("language") ?: preferences.language,
                    ),
                    textSize = savedState.get<Int>("textSize") ?: preferences.textSize,
                    secondaryTextSize = savedState.get<Int>("secondaryTextSize")
                        ?: preferences.secondaryTextSize,
                )
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _uiState.update { it.copy(loading = false, loadFailed = true) }
            }
        }
    }

    private fun advance() {
        val state = _uiState.value
        save {
            if (state.step >= 1) {
                settings.saveReadingPreferences(
                    language = state.language.wire,
                    textSize = state.textSize,
                    secondaryTextSize = state.secondaryTextSize,
                )
            }
            if (state.step == 2) {
                settings.complete()
                _effects.tryEmit(WelcomeEffect.Finished)
            } else {
                settings.saveStep(state.step + 1)
                savedState["step"] = state.step + 1
                _uiState.update { it.copy(step = state.step + 1) }
            }
        }
    }

    private fun moveTo(step: Int) {
        save {
            settings.saveStep(step)
            savedState["step"] = step
            _uiState.update { it.copy(step = step) }
        }
    }

    private fun save(block: suspend () -> Unit) {
        _uiState.update { it.copy(saving = true) }
        viewModelScope.launch {
            try {
                block()
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _effects.tryEmit(WelcomeEffect.ShowToast(R.string.welcome_save_failed))
            } finally {
                _uiState.update { it.copy(saving = false) }
            }
        }
    }
}
