package io.novelia.app.ui.book.readaloud.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.model.ReadAloud
import io.novelia.app.domain.model.readaloud.ReadAloudSpeedLimit
import io.novelia.app.help.readaloud.playback.PlaybackSpeedLimits
import io.novelia.app.model.TtsLang
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.ui.widget.components.player.PlayerChapterUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch

class ReadAloudPlayerViewModel(private val coordinator: ReadAloudPlayerCoordinator) : ViewModel() {
    private val _uiState = MutableStateFlow(ReadAloudPlayerUiState())
    val uiState = _uiState.asStateFlow()
    // The Activity shell must not collect character-by-character playback progress.
    val identity = uiState.map { ReadAloudPlayerIdentity(it.target.bookUrl, it.bookName,
        it.author, it.coverPath, it.sourceOrigin) }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReadAloudPlayerIdentity())
    private val _effects = MutableSharedFlow<ReadAloudPlayerEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()
    private var selectionJob: Job? = null
    private var chapterSnapshot: Pair<String?, ImmutableList<PlayerChapterUi>>? = null
    private var paragraphSnapshot: Pair<Pair<String?, Int>, ImmutableList<ReadAloudPlayerParagraph>>? = null

    init {
        viewModelScope.launch {
            coordinator.session.collect { source ->
                _uiState.update { current ->
                    val changedBook = current.target.bookUrl != source.book?.bookUrl.orEmpty()
                    val changedChapter = changedBook || current.target.chapterIndex != source.chapterIndex
                    val slot = if (changedBook) ReadAloud.targetLang(source.book) ?: TtsLang.Zh else current.engineSlot
                    val paragraphs = paragraphSnapshot?.takeIf {
                        it.first == (source.book?.bookUrl to source.chapterIndex)
                    }?.second ?: if (changedChapter) persistentListOf() else current.paragraphs
                    current.copy(
                        target = ReadAloudPlayerTarget(source.book?.bookUrl.orEmpty(), source.generation, source.chapterIndex),
                        bookName = source.book?.name.orEmpty(), author = source.book?.author.orEmpty(),
                        coverPath = source.book?.getDisplayCover(), sourceOrigin = source.book?.origin,
                        chapterTitle = source.displayTitle, position = source.position, chapterLength = source.chapterLength,
                        loading = source.book != null && source.data == null, error = null,
                        paragraphs = paragraphs,
                        chapters = chapterSnapshot?.takeIf { it.first == source.book?.bookUrl }?.second
                            ?: if (changedBook) persistentListOf() else current.chapters,
                        paragraphIndex = paragraphIndexAt(paragraphs, source.position),
                        engineSlot = slot, selectedEngine = ReadAloud.effectiveEngine(slot, source.book),
                        configuredEngine = configuredEngine(slot, current.perBookEngine),
                        activeSheet = if (changedBook) null else current.activeSheet,
                    )
                }
            }
        }
        viewModelScope.launch { coordinator.chapters.collect { (url, list) ->
            chapterSnapshot = url to list
            _uiState.update { if (it.target.bookUrl == url.orEmpty()) it.copy(chapters = list) else it }
        } }
        viewModelScope.launch { coordinator.paragraphs.collect { (key, list) ->
            paragraphSnapshot = key to list
            _uiState.update { if (it.target.bookUrl == key.first.orEmpty() && it.target.chapterIndex == key.second)
                it.copy(paragraphs = list, paragraphIndex = paragraphIndexAt(list, it.position)) else it }
        } }
        viewModelScope.launch { coordinator.status.collect { status -> _uiState.update { it.copy(status = status) } } }
        viewModelScope.launch { coordinator.timer.collect { timer ->
            _uiState.update { it.copy(timerMinutes = timer.minutes, timerChapters = timer.chapters,
                finishingChapter = timer.finishChapterIndex != null) }
        } }
        viewModelScope.launch { coordinator.preferences.collect { prefs ->
            _uiState.update {
                val selectedEngine = ReadAloud.effectiveEngine(it.engineSlot, coordinator.session.value.book)
                it.copy(
                    speechRate = prefs.ttsSpeechRate,
                    followSystem = prefs.ttsFollowSys,
                    maxPlaybackSpeed = maxPlaybackSpeedFor(selectedEngine, it.engines),
                    bgMode = prefs.playerBgMode,
                    timerMode = prefs.timerMode,
                timerPreset = if (prefs.timerMode == "chapter") prefs.timerChapters else prefs.ttsTimer,
                    finishCurrentChapter = prefs.finishCurrentChapter,
                    readLanguage = prefs.readLanguage,
                    ignoreAudioFocus = prefs.ignoreAudioFocus,
                    pauseOnCall = prefs.pauseReadAloudWhilePhoneCalls,
                    wakeLock = prefs.readAloudWakeLock,
                    mediaControl = prefs.systemMediaControlCompatibilityChange,
                    mediaButtonPerNext = prefs.mediaButtonPerNext,
                    readAloudLoudnessBalance = prefs.readAloudLoudnessBalance,
                    selectedEngine = selectedEngine,
                    configuredEngine = configuredEngine(it.engineSlot, it.perBookEngine),
                )
            }
        } }
        launchAction { coordinator.engines.collect { list ->
            _uiState.update {
                val engines = list.map { engine ->
                    ReadAloudPlayerEngine(engine.value, engine.name, engine.http)
                }.toImmutableList()
                it.copy(
                    engines = engines,
                    maxPlaybackSpeed = maxPlaybackSpeedFor(it.selectedEngine, engines),
                )
            }
        } }
    }

    fun onIntent(intent: ReadAloudPlayerIntent) {
        when (intent) {
            is ReadAloudPlayerIntent.TogglePlay -> {
                selectionJob?.cancel()
                coordinator.togglePlay(intent.target)
            }
            is ReadAloudPlayerIntent.Stop -> {
                selectionJob?.cancel()
                coordinator.stop(intent.target)
            }
            is ReadAloudPlayerIntent.PreviousParagraph -> coordinator.previousParagraph(intent.target)
            is ReadAloudPlayerIntent.NextParagraph -> coordinator.nextParagraph(intent.target)
            is ReadAloudPlayerIntent.SeekTo -> coordinator.seek(intent.target, intent.position)
            is ReadAloudPlayerIntent.SelectChapter -> {
                if (_uiState.value.chapters.none { it.index == intent.index }) return
                selectionJob?.cancel()
                selectionJob = launchAction { coordinator.selectChapter(intent.target, intent.index) }
            }
            is ReadAloudPlayerIntent.SetSpeed -> launchAction {
                val max = _uiState.value.maxPlaybackSpeed
                val value = ReadAloudSpeedLimit.clampSliderValue(intent.value, max)
                coordinator.settings.setTtsSpeechRate(value)
                _uiState.update { it.copy(speechRate = value) }
                coordinator.refreshSpeed()
            }
            is ReadAloudPlayerIntent.FollowSystem -> launchAction {
                coordinator.settings.setTtsFollowSys(intent.value)
                coordinator.refreshSpeed()
            }
            is ReadAloudPlayerIntent.SetTimer -> launchAction { coordinator.setTimer(intent.target, intent.mode, intent.value, intent.finishChapter) }
            is ReadAloudPlayerIntent.SetLanguage -> launchAction { coordinator.setLanguage(intent.value) }
            is ReadAloudPlayerIntent.EngineSlot -> _uiState.update {
                val selected = ReadAloud.effectiveEngine(intent.value, coordinator.session.value.book)
                it.copy(
                    engineSlot = intent.value,
                    selectedEngine = selected,
                    configuredEngine = configuredEngine(intent.value, it.perBookEngine),
                    maxPlaybackSpeed = maxPlaybackSpeedFor(selected, it.engines),
                )
            }
            is ReadAloudPlayerIntent.PerBookEngine -> _uiState.update { it.copy(perBookEngine = intent.value,
                configuredEngine = configuredEngine(it.engineSlot, intent.value)) }
            is ReadAloudPlayerIntent.SelectEngine -> {
                val state = _uiState.value
                launchAction {
                    coordinator.setEngine(intent.target, state.engineSlot, state.perBookEngine, intent.value)
                    _uiState.update {
                        it.copy(
                            selectedEngine = intent.value,
                            maxPlaybackSpeed = maxPlaybackSpeedFor(intent.value, it.engines),
                        )
                    }
                }
            }
            ReadAloudPlayerIntent.CycleBackground -> launchAction { coordinator.settings.setPlayerBgMode((_uiState.value.bgMode + 1) % 4) }
            is ReadAloudPlayerIntent.OpenSheet -> _uiState.update { it.copy(activeSheet = intent.sheet) }
            ReadAloudPlayerIntent.DismissSheet -> _uiState.update { it.copy(activeSheet = null) }
            is ReadAloudPlayerIntent.IgnoreAudioFocus -> launchAction { coordinator.settings.setIgnoreAudioFocus(intent.value) }
            is ReadAloudPlayerIntent.PauseOnCall -> launchAction { coordinator.settings.setPauseReadAloudWhilePhoneCalls(intent.value) }
            is ReadAloudPlayerIntent.WakeLock -> launchAction {
                coordinator.settings.setReadAloudWakeLock(intent.value)
                ReadAloud.upReadAloudClass()
            }
            is ReadAloudPlayerIntent.MediaControl -> launchAction {
                coordinator.settings.setSystemMediaControlCompatibilityChange(intent.value)
                ReadAloud.upReadAloudClass()
            }
            is ReadAloudPlayerIntent.MediaButtonPerNext -> launchAction { coordinator.settings.setMediaButtonPerNext(intent.value) }
            is ReadAloudPlayerIntent.LoudnessBalance -> launchAction {
                coordinator.settings.setReadAloudLoudnessBalance(intent.value)
            }
            ReadAloudPlayerIntent.OpenCache -> _effects.tryEmit(ReadAloudPlayerEffect.OpenCache)
            ReadAloudPlayerIntent.OpenVoiceEffect -> _effects.tryEmit(ReadAloudPlayerEffect.OpenVoiceEffect)
            ReadAloudPlayerIntent.OpenCastHub -> _effects.tryEmit(ReadAloudPlayerEffect.OpenCastHub)
            ReadAloudPlayerIntent.OpenSystemSettings -> _effects.tryEmit(ReadAloudPlayerEffect.OpenSystemSettings)
            ReadAloudPlayerIntent.OpenClassicControls -> _uiState.value.target.bookUrl.takeIf { it.isNotBlank() }?.let {
                _uiState.update { state -> state.copy(activeSheet = null) }
                _effects.tryEmit(ReadAloudPlayerEffect.OpenClassicControls(it))
            }
        }
    }

    private fun launchAction(block: suspend () -> Unit): Job = viewModelScope.launch {
        try { block() } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) {
            val message = error.localizedMessage ?: error.javaClass.simpleName
            _uiState.update { it.copy(loading = false, error = message) }
            _effects.tryEmit(ReadAloudPlayerEffect.ShowToast(message))
        }
    }

    private fun configuredEngine(slot: TtsLang, perBook: Boolean): String? =
        if (perBook) coordinator.session.value.book?.let {
            if (slot == TtsLang.Jp) it.getTtsEngineJp() else it.getTtsEngine()
        } else if (slot == TtsLang.Jp) ReadConfig.ttsEngineJp else ReadConfig.ttsEngine

    private fun maxPlaybackSpeedFor(
        selectedEngine: String?,
        engines: List<ReadAloudPlayerEngine>,
    ): Float = if (engines.firstOrNull { it.value == selectedEngine }?.http == true) {
        PlaybackSpeedLimits.EXOPLAYER_MAX
    } else {
        ReadAloudSpeedLimit.SYSTEM_TTS_MAX
    }
}

internal fun paragraphIndexAt(list: List<ReadAloudPlayerParagraph>, position: Int): Int {
    val index = list.binarySearchBy(position) { it.position }
    return if (index >= 0) index else (-index - 2).coerceAtLeast(-1)
}
