package io.novelia.app.ui.book.readaloud.player

import android.app.Application
import androidx.lifecycle.Observer
import com.jeremyliao.liveeventbus.LiveEventBus
import io.novelia.app.constant.AppPattern
import io.novelia.app.constant.EventBus
import io.novelia.app.constant.Status
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.data.repository.ReadAloudEngineRepository
import io.novelia.app.data.repository.ReadAloudSettingsRepository
import io.novelia.app.model.ReadAloud
import io.novelia.app.model.ReadAloudLanguagePolicy
import io.novelia.app.model.ReadBook
import io.novelia.app.model.TtsLang
import io.novelia.app.model.TtsReadLanguage
import io.novelia.app.service.BaseReadAloudService
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** Adapts the existing playback owner, without giving the player a second engine or reader. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ReadAloudPlayerCoordinator(
    private val application: Application,
    private val books: BookRepository,
    engines: ReadAloudEngineRepository,
    val settings: ReadAloudSettingsRepository,
) {
    val session = ReadAloud.bookSession.state
    val timer = BaseReadAloudService.timerState
    val preferences = settings.preferences
    val engines = engines.engines
    val status = callbackFlow {
        val observer = Observer<Int> { trySend(it) }
        val bus = LiveEventBus.get<Int>(EventBus.ALOUD_STATE)
        bus.observeForever(observer)
        trySend(if (!BaseReadAloudService.isRun) Status.STOP else if (BaseReadAloudService.pause) Status.PAUSE else Status.PLAY)
        awaitClose { bus.removeObserver(observer) }
    }
    val chapters = session.map { it.book?.bookUrl }.distinctUntilChanged().flatMapLatest { url ->
        if (url == null) flowOf(url to persistentListOf()) else books.flowChapters(url).map { list ->
            url to list.map { chapter ->
                io.novelia.app.ui.widget.components.player.PlayerChapterUi(
                    chapter.index, chapter.title, chapter.isVolume, chapter.tocLevel,
                )
            }.toImmutableList()
        }
    }.flowOn(Dispatchers.Default)

    val paragraphs = combine(
        session.map { Triple(it.book?.bookUrl to it.chapterIndex, it.data,
            ReadAloudLanguagePolicy.bookLanguageMode(it.book)) }.distinctUntilChanged(),
        preferences.map { it.readLanguage }.distinctUntilChanged(),
    ) { (key, data, mode), language ->
        key to data?.paragraphs.orEmpty().filter { paragraph ->
            !paragraph.text.matches(AppPattern.notReadAloudRegex) &&
                ReadAloudLanguagePolicy.shouldRead(paragraph.isSecondary, mode, TtsReadLanguage.fromWire(language))
        }.map { ReadAloudPlayerParagraph(it.position, it.text) }.toImmutableList()
    }.flowOn(Dispatchers.Default)

    fun matches(target: ReadAloudPlayerTarget): Boolean {
        val current = session.value
        return current.book?.bookUrl == target.bookUrl && current.generation == target.generation &&
            current.chapterIndex == target.chapterIndex
    }

    fun togglePlay(target: ReadAloudPlayerTarget) {
        if (!matches(target)) return
        if (!BaseReadAloudService.isRun) ReadAloud.play(application, fromReader = false)
        else if (BaseReadAloudService.pause) ReadAloud.resume(application) else ReadAloud.pause(application)
    }

    fun stop(target: ReadAloudPlayerTarget) { if (matches(target)) ReadAloud.stop(application) }
    fun previousParagraph(target: ReadAloudPlayerTarget) { if (matches(target)) ReadAloud.prevParagraph(application) }
    fun nextParagraph(target: ReadAloudPlayerTarget) { if (matches(target)) ReadAloud.nextParagraph(application) }
    fun refreshSpeed() = ReadAloud.upTtsSpeechRate(application)

    suspend fun selectChapter(target: ReadAloudPlayerTarget, index: Int) {
        if (!matches(target)) return
        if (BaseReadAloudService.isRun) ReadAloud.selectChapter(application, index)
        else {
            ReadAloud.bookSession.selectChapter(index)
            ReadAloud.bookSession.prepareChapter()
        }
    }

    fun seek(target: ReadAloudPlayerTarget, position: Int) {
        if (!matches(target)) return
        if (BaseReadAloudService.isRun) ReadAloud.seek(application, position, target.generation)
        else {
            ReadAloud.bookSession.seek(position)
            ReadAloud.bookSession.updateProgress(ReadAloud.bookSession.state.value.position, target.chapterIndex, force = true)
        }
    }

    suspend fun setTimer(target: ReadAloudPlayerTarget, mode: String, value: Int, finishChapter: Boolean) {
        if (!matches(target)) return
        settings.setTimer(mode, value, finishChapter)
        if (mode == "chapter") ReadAloud.setChapterTimer(application, value) else ReadAloud.setTimer(application, value)
    }

    suspend fun setLanguage(value: String) {
        settings.setReadLanguage(TtsReadLanguage.fromWire(value).wire)
        ReadAloud.upReadAloudClass()
    }

    suspend fun setEngine(target: ReadAloudPlayerTarget, slot: TtsLang, perBook: Boolean, value: String?) {
        if (!matches(target)) return
        val updated = books.setTtsEngine(target.bookUrl, slot == TtsLang.Jp, if (perBook) value else null)
        if (!perBook) ReadAloud.setGlobalEngine(slot, value)
        if (updated != null && ReadAloud.bookSession.owns(target.bookUrl)) {
            val current = ReadAloud.bookSession.book ?: return
            val config = (current.readConfig ?: io.novelia.app.data.entities.Book.ReadConfig()).copy()
            if (slot == TtsLang.Jp) config.ttsEngineJp = updated.getTtsEngineJp() else config.ttsEngine = updated.getTtsEngine()
            ReadAloud.bookSession.syncBookSettings(current.copy(readConfig = config))
            ReadBook.book?.takeIf { it.bookUrl == target.bookUrl }?.let {
                if (slot == TtsLang.Jp) it.setTtsEngineJp(config.ttsEngineJp) else it.setTtsEngine(config.ttsEngine)
            }
            ReadAloud.upReadAloudClass()
        }
    }
}
