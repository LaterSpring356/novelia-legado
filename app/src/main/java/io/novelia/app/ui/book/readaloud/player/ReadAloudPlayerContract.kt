package io.novelia.app.ui.book.readaloud.player

import androidx.compose.runtime.Stable
import io.novelia.app.constant.Status
import io.novelia.app.domain.model.readaloud.ReadAloudSpeedLimit
import io.novelia.app.model.TtsLang
import io.novelia.app.ui.widget.components.player.PlayerChapterUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Stable
data class ReadAloudPlayerTarget(val bookUrl: String, val generation: Long, val chapterIndex: Int)

@Stable
data class ReadAloudPlayerIdentity(
    val bookUrl: String = "",
    val bookName: String = "",
    val author: String = "",
    val coverPath: String? = null,
    val sourceOrigin: String? = null,
)

@Stable
data class ReadAloudPlayerParagraph(val position: Int, val text: String)

@Stable
data class ReadAloudPlayerEngine(val value: String?, val name: String, val http: Boolean = false)

@Stable
data class ReadAloudPlayerUiState(
    val target: ReadAloudPlayerTarget = ReadAloudPlayerTarget("", 0, -1),
    val bookName: String = "",
    val author: String = "",
    val coverPath: String? = null,
    val sourceOrigin: String? = null,
    val chapterTitle: String = "",
    val chapters: ImmutableList<PlayerChapterUi> = persistentListOf(),
    val paragraphs: ImmutableList<ReadAloudPlayerParagraph> = persistentListOf(),
    val paragraphIndex: Int = -1,
    val position: Int = 0,
    val chapterLength: Int = 0,
    val loading: Boolean = false,
    val error: String? = null,
    val status: Int = Status.STOP,
    val speechRate: Int = 5,
    val followSystem: Boolean = true,
    val maxPlaybackSpeed: Float = ReadAloudSpeedLimit.SYSTEM_TTS_MAX,
    val bgMode: Int = 0,
    val timerMinutes: Int = 0,
    val timerChapters: Int = 0,
    val finishingChapter: Boolean = false,
    val timerMode: String = "minute",
    val timerPreset: Int = 0,
    val finishCurrentChapter: Boolean = false,
    val readLanguage: String = "follow",
    val engineSlot: TtsLang = TtsLang.Zh,
    val perBookEngine: Boolean = true,
    val selectedEngine: String? = null,
    val configuredEngine: String? = null,
    val engines: ImmutableList<ReadAloudPlayerEngine> = persistentListOf(),
    val ignoreAudioFocus: Boolean = false,
    val pauseOnCall: Boolean = false,
    val wakeLock: Boolean = false,
    val mediaControl: Boolean = true,
    val mediaButtonPerNext: Boolean = false,
    val readAloudLoudnessBalance: Boolean = false,
    val activeSheet: ReadAloudPlayerSheet? = null,
)

val ReadAloudPlayerUiState.supportsLoudnessBalance: Boolean
    get() = selectedEngine?.toLongOrNull() != null

sealed interface ReadAloudPlayerSheet {
    data object Speed : ReadAloudPlayerSheet
    data object Timer : ReadAloudPlayerSheet
    data object Engine : ReadAloudPlayerSheet
    data object Settings : ReadAloudPlayerSheet
}

sealed interface ReadAloudPlayerIntent {
    data class TogglePlay(val target: ReadAloudPlayerTarget) : ReadAloudPlayerIntent
    data class Stop(val target: ReadAloudPlayerTarget) : ReadAloudPlayerIntent
    data class PreviousParagraph(val target: ReadAloudPlayerTarget) : ReadAloudPlayerIntent
    data class NextParagraph(val target: ReadAloudPlayerTarget) : ReadAloudPlayerIntent
    data class SelectChapter(val target: ReadAloudPlayerTarget, val index: Int) : ReadAloudPlayerIntent
    data class SeekTo(val target: ReadAloudPlayerTarget, val position: Int) : ReadAloudPlayerIntent
    data class SetSpeed(val value: Int) : ReadAloudPlayerIntent
    data class FollowSystem(val value: Boolean) : ReadAloudPlayerIntent
    data class SetTimer(val target: ReadAloudPlayerTarget, val mode: String, val value: Int, val finishChapter: Boolean) : ReadAloudPlayerIntent
    data class SetLanguage(val value: String) : ReadAloudPlayerIntent
    data class EngineSlot(val value: TtsLang) : ReadAloudPlayerIntent
    data class PerBookEngine(val value: Boolean) : ReadAloudPlayerIntent
    data class SelectEngine(val target: ReadAloudPlayerTarget, val value: String?) : ReadAloudPlayerIntent
    data object CycleBackground : ReadAloudPlayerIntent
    data class OpenSheet(val sheet: ReadAloudPlayerSheet) : ReadAloudPlayerIntent
    data object DismissSheet : ReadAloudPlayerIntent
    data class IgnoreAudioFocus(val value: Boolean) : ReadAloudPlayerIntent
    data class PauseOnCall(val value: Boolean) : ReadAloudPlayerIntent
    data class WakeLock(val value: Boolean) : ReadAloudPlayerIntent
    data class MediaControl(val value: Boolean) : ReadAloudPlayerIntent
    data class MediaButtonPerNext(val value: Boolean) : ReadAloudPlayerIntent
    data class LoudnessBalance(val value: Boolean) : ReadAloudPlayerIntent
    data object OpenCache : ReadAloudPlayerIntent
    data object OpenVoiceEffect : ReadAloudPlayerIntent
    data object OpenCastHub : ReadAloudPlayerIntent
    data object OpenSystemSettings : ReadAloudPlayerIntent
    data object OpenClassicControls : ReadAloudPlayerIntent
}

sealed interface ReadAloudPlayerEffect {
    data class ShowToast(val message: String) : ReadAloudPlayerEffect
    data object OpenCache : ReadAloudPlayerEffect
    data object OpenVoiceEffect : ReadAloudPlayerEffect
    data object OpenCastHub : ReadAloudPlayerEffect
    data object OpenSystemSettings : ReadAloudPlayerEffect
    data class OpenClassicControls(val bookUrl: String) : ReadAloudPlayerEffect
}
