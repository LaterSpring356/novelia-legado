package io.novelia.app.service.readaloud

import io.novelia.app.constant.AppLog
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.readRecord.ReadRecordSession
import io.novelia.app.data.novelia.WenkuVolumeBooks
import io.novelia.app.data.repository.ReadRecordRepository
import io.novelia.app.feature.reader.core.source.ReaderChapterSourceParser
import io.novelia.app.feature.reader.core.source.ReaderTitleSegmentation
import io.novelia.app.feature.reader.host.buildComposeReadAloudParagraphs
import io.novelia.app.feature.reader.platform.ReaderPaginationStyleResolver
import io.novelia.app.ui.book.read.ReaderSettingsSnapshotFactory
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.ContentProcessor
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.globalExecutor
import io.novelia.app.model.ComposeReadAloudData
import io.novelia.app.model.ReadBook
import io.novelia.app.model.cache.CacheDownloadRepository
import io.novelia.app.service.BaseReadAloudService
import io.novelia.app.ui.config.readConfig.ReadConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Playback owns its book and parser coordinates, independently of the visible reader. */
class ReadAloudBookSession : KoinComponent {
    data class Snapshot(
        val book: Book? = null,
        val chapterIndex: Int = -1,
        val position: Int = 0,
        val data: ComposeReadAloudData? = null,
        val rawTitle: String = "",
        val displayTitle: String = "",
        val chapterLength: Int = 0,
        val following: Boolean = true,
        val readerPosition: Pair<Int, Int>? = null,
        val generation: Long = 0,
        val titleMode: Int = 0,
        val titleSegmentation: ReaderTitleSegmentation = ReaderTitleSegmentation(),
        val adaptSpecialStyle: Boolean = false,
    )

    private val _state = MutableStateFlow(Snapshot())
    val state = _state.asStateFlow()
    val book get() = _state.value.book
    val chapterIndex get() = _state.value.chapterIndex
    private val records: ReadRecordRepository by inject()
    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var record: ReadRecordSession? = null
    private var lastSavedAt = 0L

    fun owns(bookUrl: String?): Boolean = bookUrl != null && bookUrl == book?.bookUrl

    @Synchronized
    fun adopt(request: Snapshot) {
        finishReadTime()
        _state.value = request.copy(book = request.book?.copy(), generation = _state.value.generation + 1)
        lastSavedAt = 0L
    }

    @Synchronized
    fun setFollowing(value: Boolean) {
        _state.value = _state.value.copy(following = value)
    }

    @Synchronized
    fun rememberReaderPosition(bookUrl: String, chapter: Int, position: Int) {
        if (owns(bookUrl)) _state.value = _state.value.copy(readerPosition = chapter to position)
    }

    @Synchronized
    fun syncBookSettings(book: Book) {
        if (!owns(book.bookUrl)) return
        val current = state.value
        _state.value = current.copy(book = book.copy(durChapterIndex = current.chapterIndex,
            durChapterPos = current.position))
    }

    @Synchronized
    fun syncReaderData(): Boolean {
        val current = state.value
        if (!owns(ReadBook.book?.bookUrl) || current.chapterIndex != ReadBook.durChapterIndex) return false
        val input = ReadBook.composeReadAloudDataByChapter[current.chapterIndex] ?: return false
        if (input == current.data) return false
        _state.value = current.copy(data = input, rawTitle = ReadBook.composeRawChapterTitle,
            displayTitle = ReadBook.composeChapterTitle,
            chapterLength = ReadBook.composeChapterEndPositions[current.chapterIndex] ?: current.chapterLength)
        return true
    }

    @Synchronized
    fun selectChapter(index: Int) {
        _state.value = _state.value.copy(
            chapterIndex = index, position = 0, data = null, rawTitle = "", displayTitle = "",
            chapterLength = 0, generation = _state.value.generation + 1,
        )
    }

    @Synchronized
    fun seek(position: Int) {
        val current = _state.value
        _state.value = current.copy(
            position = position.coerceIn(0, (current.chapterLength - 1).coerceAtLeast(0)),
            generation = current.generation + 1,
        )
    }

    suspend fun prepareChapter(): Snapshot = withContext(Dispatchers.IO) {
        val request = state.value
        if (request.data != null) return@withContext request
        val book = requireNotNull(request.book) { "没有朗读书籍" }
        val chapter = requireNotNull(appDb.bookChapterDao.getChapter(book.bookUrl, request.chapterIndex)) {
            "朗读章节不存在"
        }
        val raw = BookHelp.getContent(book, chapter)
            ?: CacheDownloadRepository().downloadContentAwait(book, chapter)
        check(raw.isNotBlank() && !raw.startsWith("获取正文失败") && raw != "download canceled") {
            "朗读正文加载失败"
        }
        val processor = ContentProcessor.get(book.name, book.origin)
        val title = ReadBook.noveliaDisplayTitle(book, chapter, processor)
        val processed = processor.getContent(book, chapter, raw, includeTitle = false)
        // Match ComposeReaderEngine's separator-chapter and title-coordinate conventions.
        val nameOnly = processed.textList.isNotEmpty() && processed.textList.all { line ->
            val text = line.replace("　", "").trim()
            text.isEmpty() || title.replace(io.novelia.app.data.novelia.NOVELIA_SECONDARY_MARK, "")
                .lines().any { it.replace("　", "").trim() == text }
        }
        val effective = if (nameOnly) processed.copy(textList = emptyList()) else processed
        val source = ReaderChapterSourceParser.parse(
            chapterIndex = chapter.index, title = title, paragraphs = effective.textList,
            includeTitle = request.titleMode != 2 || chapter.isVolume || effective.textList.isEmpty(),
            adaptSpecialStyle = request.adaptSpecialStyle,
            titleSegmentation = request.titleSegmentation,
            secondaryParagraphIndexes = effective.secondaryParagraphIndexes,
        )
        val data = ComposeReadAloudData(chapter.index, buildComposeReadAloudParagraphs(source))
        currentCoroutineContext().ensureActive()
        synchronized(this@ReadAloudBookSession) {
            if (state.value.generation != request.generation) throw CancellationException("朗读会话已替换")
            _state.value = state.value.copy(
                data = data, rawTitle = chapter.title, displayTitle = title,
                chapterLength = source.semanticContent.length,
            )
            state.value
        }
    }

    @Synchronized
    fun updateProgress(position: Int, chapter: Int, force: Boolean = false) {
        val current = state.value
        if (chapter != current.chapterIndex) return
        val book = current.book ?: return
        val now = System.currentTimeMillis()
        val updated = book.copy(
            durChapterIndex = chapter, durChapterPos = position.coerceAtLeast(0),
            durChapterTitle = current.displayTitle, durChapterTime = now,
        )
        _state.value = current.copy(book = updated, position = updated.durChapterPos)
        // A detached visible reader owns its reading position; do not overwrite it with audio.
        if (owns(ReadBook.book?.bookUrl) && ReadBook.isUiActive) return
        if (!force && now - lastSavedAt < 1000L) return
        lastSavedAt = now
        globalExecutor.execute {
            runCatching {
                appDb.bookDao.upReadAloudProgress(updated.bookUrl, chapter, updated.durChapterPos,
                    updated.durChapterTitle, now)
                WenkuVolumeBooks.mirrorReadAloudProgressToParent(updated)
            }.onFailure { AppLog.put("保存朗读进度失败", it) }
        }
    }

    /** 服务停止后会话仍保留最终位置；回到同书且跟随时优先消费较新的语音游标。 */
    fun latestFollowingPosition(bookUrl: String, readerChapterTime: Long): Pair<Int, Int>? {
        val current = state.value
        return chooseReadAloudResumePosition(
            ownsSession = owns(bookUrl),
            following = current.following,
            sessionChapterTime = current.book?.durChapterTime ?: 0L,
            readerChapterTime = readerChapterTime,
            position = current.chapterIndex to current.position,
        )
    }

    @Synchronized
    fun upReadTime() {
        val book = book ?: return
        if (!BaseReadAloudService.isPlay()) {
            record = record?.copy(endTime = System.currentTimeMillis())
            return
        }
        if (owns(ReadBook.book?.bookUrl) && ReadBook.isUiActive) {
            finishReadTime()
            ReadBook.upReadTime()
            return
        }
        val identity = WenkuVolumeBooks.readRecordBook(book)
        val recordKey = WenkuVolumeBooks.readRecordKey(book)
        if (identity.disableReadRecord) {
            record = null
            return
        }
        val now = System.currentTimeMillis()
        val previous = record ?: ReadRecordSession(
            recordKey = recordKey,
            bookUrl = identity.bookUrl,
            bookName = identity.name,
            bookAuthor = identity.author,
            startTime = now,
            endTime = now,
            words = chapterIndex.toLong(),
        )
        record = previous.copy(endTime = now, words = chapterIndex.toLong())
        if (now - previous.startTime >= 120_000L) finishReadTime()
    }

    @Synchronized
    fun finishReadTime() {
        val previous = record ?: return
        record = null
        if (previous.endTime - previous.startTime < 10_000L) return
        persistenceScope.launch {
            runCatching { records.saveReadSession(previous) }
                .onFailure { AppLog.put("保存朗读时长失败", it) }
        }
    }

    /** B6: toggling recording must not backfill the disabled interval. */
    @Synchronized
    fun setReadRecordDisabled(bookUrl: String, disabled: Boolean) {
        val current = book ?: return
        if (current.bookUrl != bookUrl && WenkuVolumeBooks.readRecordBook(current).bookUrl != bookUrl) return
        if (current.bookUrl == bookUrl) _state.value = state.value.copy(book = current.copy(disableReadRecord = disabled))
        record = null
    }

    companion object {
        fun captureReader(position: Int): Snapshot? {
            val book = ReadBook.book?.copy() ?: return null
            val index = ReadBook.durChapterIndex
            val data = ReadBook.composeReadAloudDataByChapter[index]
                ?: ReadBook.composeReadAloudData?.takeIf { it.chapterIndex == index }
            val settings = ReaderSettingsSnapshotFactory.create(book)
            return Snapshot(book = book, chapterIndex = index, position = position,
                data = data, rawTitle = ReadBook.composeRawChapterTitle,
                readerPosition = index to ReadBook.durChapterPos,
                displayTitle = ReadBook.composeChapterTitle,
                chapterLength = ReadBook.composeChapterEndPositions[index] ?: 0,
                titleMode = settings.bookConfig.titleMode,
                titleSegmentation = ReaderPaginationStyleResolver.create(settings).titleSegmentation,
                adaptSpecialStyle = settings.adaptSpecialStyle)
        }
    }
}

internal fun chooseReadAloudResumePosition(
    ownsSession: Boolean,
    following: Boolean,
    sessionChapterTime: Long,
    readerChapterTime: Long,
    position: Pair<Int, Int>,
): Pair<Int, Int>? = position.takeIf {
    ownsSession && following && sessionChapterTime > readerChapterTime
}
