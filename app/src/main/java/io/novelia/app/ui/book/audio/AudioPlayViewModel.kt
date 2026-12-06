package io.novelia.app.ui.book.audio

import android.app.Application
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jeremyliao.liveeventbus.LiveEventBus
import io.novelia.app.R
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.BookType
import io.novelia.app.constant.EventBus
import io.novelia.app.constant.ReadAloudBgMode
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.domain.gateway.PlaybackCapsuleGateway
import io.novelia.app.help.book.removeType
import io.novelia.app.help.book.simulatedTotalChapterNum
import io.novelia.app.help.config.AppConfig
import io.novelia.app.model.AudioPlay
import io.novelia.app.model.webBook.NoveliaWebBook
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 听书 Compose 屏 ViewModel（上游 b68e0aeb3 行为移植）。
 *
 * fork 适配：bg 模式/封面比例读写走 AppConfig（上游为 AppConfigStore 流式通道）；
 * 编辑书源入口随 L1 裁剪不存在，effect 集无 OpenEditSource；
 * changeTo/addToBookshelf/removeFromBookshelf 保留公开方法供宿主 Activity 直接调用
 */
class AudioPlayViewModel(
    private val application: Application,
    private val coordinator: AudioPlayCoordinator,
    private val playbackCapsuleGateway: PlaybackCapsuleGateway,
) : ViewModel() {

    private val activeSheet = MutableStateFlow<AudioPlaySheet?>(null)
    private val bgMode = MutableStateFlow(AppConfig.audioPlayBgMode)
    private val coverRatio = MutableStateFlow(AppConfig.audioPlayCoverRatio)
    // uiState 的 initialValue 会同步读取歌词缓存，必须先完成缓存字段初始化。
    private var lyricCacheKey: String? = null
    private var lyricCache: ImmutableList<AudioLyricLine> = persistentListOf()

    val uiState = combine(
        coordinator.state,
        bgMode,
        coverRatio,
        activeSheet,
    ) { source, bg, ratio, sheet ->
        toUiState(source, bg, ratio, sheet)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = toUiState(
            coordinator.snapshot(),
            bgMode.value,
            coverRatio.value,
            null,
        ),
    )

    private val _effects = MutableSharedFlow<AudioPlayEffect>(extraBufferCapacity = 8)
    val effects = _effects.asSharedFlow()

    private var initialized = false

    fun init(bookUrl: String, inBookshelf: Boolean) {
        if (initialized) return
        initialized = true
        collectMediaButton()
        AudioPlay.inBookshelf = inBookshelf
        // 兼容通知栏/耳机键等无 bookUrl 的入口：兜底到当前播放的书籍
        val effectiveBookUrl = bookUrl.ifBlank { AudioPlay.book?.bookUrl.orEmpty() }
        viewModelScope.launch {
            val book = effectiveBookUrl.takeIf { it.isNotBlank() }
                ?.let { appDb.bookDao.getBook(it) } ?: return@launch
            initBook(book)
        }
    }

    /** 耳机/媒体键事件（由 MediaButtonReceiver 在听书界面存在时投递） */
    private fun collectMediaButton() {
        viewModelScope.launch {
            eventFlow<Boolean>(EventBus.MEDIA_BUTTON).collect { play ->
                if (play) coordinator.togglePlay()
            }
        }
    }

    private inline fun <reified T> eventFlow(tag: String) = callbackFlow {
        val obs = Observer<T> { trySend(it) }
        LiveEventBus.get<T>(tag).observeForever(obs)
        awaitClose {
            LiveEventBus.get<T>(tag).removeObserver(obs)
        }
    }

    fun onLoadingChanged(loading: Boolean) {
        coordinator.setLoading(loading)
    }

    /** [AudioPlay] 的歌词回调不携带 UI 状态，重新快照即可读取最新歌词。 */
    fun onLyricChanged() {
        coordinator.refresh()
    }

    fun onIntent(intent: AudioPlayIntent) {
        when (intent) {
            is AudioPlayIntent.Init -> init(intent.bookUrl, intent.inBookshelf)
            AudioPlayIntent.Refresh -> coordinator.refresh()
            AudioPlayIntent.TogglePlay -> coordinator.togglePlay()
            AudioPlayIntent.Stop -> coordinator.stop()
            AudioPlayIntent.PreviousChapter -> coordinator.previous()
            AudioPlayIntent.NextChapter -> coordinator.next()
            is AudioPlayIntent.SelectChapter -> coordinator.skipTo(intent.index)
            is AudioPlayIntent.SeekTo -> coordinator.seekTo(intent.positionMs)
            AudioPlayIntent.ChangePlayMode -> coordinator.changePlayMode()
            is AudioPlayIntent.SetSpeed -> coordinator.setSpeed(intent.value)
            is AudioPlayIntent.SetTimer -> coordinator.setTimer(intent.minutes)
            is AudioPlayIntent.SetOpenCredits -> coordinator.setOpenCredits(intent.seconds)
            is AudioPlayIntent.SetCloseCredits -> coordinator.setCloseCredits(intent.seconds)
            is AudioPlayIntent.SetAudioGain -> coordinator.setAudioGain(intent.gainMb)
            AudioPlayIntent.CycleBgMode -> cycleBgMode()
            is AudioPlayIntent.SetCoverRatio -> {
                AppConfig.audioPlayCoverRatio = intent.value
                coverRatio.update { intent.value }
            }
            is AudioPlayIntent.OpenSheet -> activeSheet.value = intent.sheet
            AudioPlayIntent.DismissSheet -> activeSheet.value = null

            AudioPlayIntent.CopyPlayUrl -> effect(AudioPlayEffect.CopyPlayUrl)
            AudioPlayIntent.ToggleWakeLock -> {
                AppConfig.audioPlayUseWakeLock = !AppConfig.audioPlayUseWakeLock
                coordinator.refresh()
            }
            AudioPlayIntent.ToggleMediaControl -> {
                AppConfig.systemMediaControlCompatibilityChange =
                    !AppConfig.systemMediaControlCompatibilityChange
                coordinator.refresh()
            }
            AudioPlayIntent.BackPressed -> effect(AudioPlayEffect.Finish)
        }
    }

    fun addToBookshelf(book: Book, toc: List<BookChapter>) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    book.removeType(BookType.notShelf)
                    if (book.order == 0) {
                        book.order = appDb.bookDao.minOrder - 1
                    }
                    appDb.bookDao.insert(book)
                    appDb.bookChapterDao.insert(*toc.toTypedArray())
                }
                effect(
                    AudioPlayEffect.ShowToast(
                        application.getString(R.string.book_added_to_shelf)
                    )
                )
            } catch (e: Exception) {
                AppLog.put("添加书籍到书架失败", e)
                effect(
                    AudioPlayEffect.ShowToast(
                        application.getString(R.string.book_add_failed)
                    )
                )
            }
        }
    }

    fun removeFromBookshelf(success: (() -> Unit)?) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    AudioPlay.book?.let { appDb.bookDao.delete(it) }
                }
                success?.invoke()
            } catch (e: Exception) {
                AppLog.put("从书架移除书籍失败", e)
            }
        }
    }

    private suspend fun initBook(book: Book) {
        val isSameBook = AudioPlay.book?.bookUrl == book.bookUrl
        if (isSameBook) {
            AudioPlay.upData(book)
        } else {
            AudioPlay.resetData(book)
        }
        playbackCapsuleGateway.prepareAudioBook(book.bookUrl)
        if (book.tocUrl.isEmpty() && !loadBookInfo(book)) {
            return
        }
        if (AudioPlay.chapterSize == 0 && !loadChapterList(book)) {
            return
        }
        coordinator.refresh()
    }

    private suspend fun loadBookInfo(book: Book): Boolean {
        return try {
            NoveliaWebBook.getBookInfo(book)
            true
        } catch (e: Exception) {
            AppLog.put("详情页出错: ${e.localizedMessage}", e, true)
            false
        }
    }

    private suspend fun loadChapterList(book: Book): Boolean {
        return try {
            val oldBook = book.copy()
            val cList = NoveliaWebBook.getChapterList(book)
            if (oldBook.bookUrl == book.bookUrl) {
                appDb.bookDao.update(book)
            } else {
                appDb.bookDao.replace(oldBook, book)
            }
            appDb.bookChapterDao.delByBook(book.bookUrl)
            appDb.bookChapterDao.insert(*cList.toTypedArray())
            AudioPlay.chapterSize = cList.size
            AudioPlay.simulatedChapterSize = book.simulatedTotalChapterNum()
            AudioPlay.upDurChapter()
            true
        } catch (e: Exception) {
            effect(
                AudioPlayEffect.ShowToast(
                    application.getString(R.string.error_load_toc)
                )
            )
            false
        }
    }

    private fun cycleBgMode() {
        val next = when (AppConfig.audioPlayBgMode) {
            ReadAloudBgMode.Solid -> ReadAloudBgMode.Blur
            ReadAloudBgMode.Blur -> ReadAloudBgMode.FlowingLight
            ReadAloudBgMode.FlowingLight -> ReadAloudBgMode.Transparent
            else -> ReadAloudBgMode.Solid
        }
        AppConfig.audioPlayBgMode = next
        bgMode.update { next }
    }

    private fun toUiState(
        source: AudioPlaySourceState,
        bgMode: Int,
        coverRatio: Int,
        sheet: AudioPlaySheet?,
    ): AudioPlayUiState = AudioPlayUiState(
        bookUrl = source.bookUrl,
        bookName = source.bookName,
        author = source.author,
        coverPath = source.coverPath,
        sourceOrigin = source.sourceOrigin,
        chapterIndex = source.chapterIndex,
        chapterTitle = source.chapterTitle,
        chapters = source.chapters,
        lyricLines = lyricLines(source.lyric),
        status = source.status,
        isLoading = source.isLoading,
        position = source.position,
        duration = source.duration,
        speed = source.speed,
        timerMinutes = source.timerMinutes,
        playMode = source.playMode,
        bgMode = bgMode,
        coverRatio = coverRatio,
        wakeLockEnabled = source.wakeLockEnabled,
        mediaControlEnabled = source.mediaControlEnabled,
        canPrevious = source.canPrevious,
        canNext = source.canNext,
        openCredits = source.openCredits,
        closeCredits = source.closeCredits,
        audioGain = source.audioGain,
        activeSheet = sheet,
    )

    private fun effect(value: AudioPlayEffect) {
        _effects.tryEmit(value)
    }

    private fun lyricLines(lyric: String?): ImmutableList<AudioLyricLine> {
        if (lyric == lyricCacheKey) return lyricCache
        return parseAudioLyrics(lyric).also {
            lyricCacheKey = lyric
            lyricCache = it
        }
    }
}

private val lyricTimestampPattern = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")

private fun parseAudioLyrics(lyric: String?): ImmutableList<AudioLyricLine> {
    if (lyric.isNullOrBlank()) return persistentListOf()
    return lyric.lineSequence().flatMap { line ->
        val matches = lyricTimestampPattern.findAll(line).toList()
        val text = line.substring(matches.lastOrNull()?.range?.last?.plus(1) ?: 0).trim()
        matches.asSequence().mapNotNull { match ->
            text.takeIf { it.isNotEmpty() }?.let {
                val minutes = match.groupValues[1].toIntOrNull() ?: return@let null
                val seconds = match.groupValues[2].toIntOrNull() ?: return@let null
                val fraction = match.groupValues[3]
                val millis = when (fraction.length) {
                    0 -> 0
                    1 -> fraction.toInt() * 100
                    2 -> fraction.toInt() * 10
                    else -> fraction.take(3).toInt()
                }
                AudioLyricLine((minutes * 60 + seconds) * 1_000 + millis, it)
            }
        }
    }.sortedBy(AudioLyricLine::timestampMs).toImmutableList()
}
