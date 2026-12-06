package io.novelia.app.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.EventBus
import io.novelia.app.constant.PageAnim.scrollPageAnim
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.entities.BookProgress
import io.novelia.app.data.entities.readRecord.ReadRecord
import io.novelia.app.data.entities.readRecord.ReadRecordSession
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.NoveliaChapterAssembler
import io.novelia.app.data.novelia.NoveliaChapterTitles
import io.novelia.app.data.novelia.NoveliaChapterTracks
import io.novelia.app.data.novelia.WenkuVolumeBooks
import io.novelia.app.data.novelia.api.toUserMessage
import io.novelia.app.R
import io.novelia.app.data.repository.ReadRecordRepository
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.ContentProcessor
import io.novelia.app.help.book.isImage
import io.novelia.app.help.book.isLocal
import io.novelia.app.help.book.isLocalTxt
import io.novelia.app.help.book.isPdf
import io.novelia.app.help.book.readSimulating
import io.novelia.app.help.book.simulatedTotalChapterNum
import io.novelia.app.help.book.update
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.data.repository.HighlightRuleRepository
import io.novelia.app.feature.reader.core.navigation.ReaderChapterPaginationSnapshot
import io.novelia.app.feature.reader.core.source.ReaderChapterSourceParser
import io.novelia.app.feature.reader.platform.ReaderChapterPaginator
import io.novelia.app.feature.reader.platform.ReaderChapterPaginationResult
import io.novelia.app.feature.reader.platform.ReaderPageDecorationResolver
import io.novelia.app.feature.reader.platform.AndroidReaderHtmlSemanticTextResolver
import io.novelia.app.feature.reader.platform.ReaderAndroidPaginationStyle
import io.novelia.app.ui.book.read.ReaderSettingsSnapshotFactory
import io.novelia.app.ui.book.read.pageestimate.ChapterContentHasher
import io.novelia.app.ui.book.read.pageestimate.ChapterLengthInfo
import io.novelia.app.ui.book.read.pageestimate.LocalPageEstimateCalibrationStore
import io.novelia.app.ui.book.read.pageestimate.LocalPageEstimateMetrics
import io.novelia.app.ui.book.read.pageestimate.PageEstimateConfig
import io.novelia.app.ui.book.read.pageestimate.RoomExactChapterPageCountStore
import io.novelia.app.ui.book.read.pageestimate.WholeBookPageCoordinator
import io.novelia.app.ui.book.read.pageestimate.WholeBookPageState
import io.novelia.app.utils.dpToPx
import io.novelia.app.help.coroutine.Coroutine
import io.novelia.app.help.globalExecutor
import io.novelia.app.model.cache.CACHE_DOWNLOAD_RETRY_LIMIT
import io.novelia.app.model.localBook.TextFile
import io.novelia.app.model.translation.TranslationChapterState
import io.novelia.app.model.translation.TranslationChapterStatus
import io.novelia.app.model.translation.TranslationManager
import io.novelia.app.model.webBook.NoveliaWebBook
import io.novelia.app.service.BaseReadAloudService
import io.novelia.app.service.CacheBookService
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.utils.postEvent
import io.novelia.app.utils.stackTraceStr
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import splitties.init.appCtx
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.max
import kotlin.math.min

/**
 * C4 听书迁移桥：Compose 渲染器当前章的可朗读段落（章内字符位置 + 文本）。
 * 服务层在 [ReadBook.curTextChapter] 缺席（门控开）时回落使用。
 */
data class ComposeReadAloudData(
    val chapterIndex: Int,
    val paragraphs: List<ComposeReadAloudParagraph>,
)

data class ComposeReadAloudParagraph(
    val position: Int,
    val text: String,
    /** 双语辅字段段落（中日/日中对照的次行），朗读语言过滤依据。 */
    val isSecondary: Boolean = false,
)

@Suppress("MemberVisibilityCanBePrivate")

/**
 * 排版环境：视口尺寸 + 排版样式 + 系统栏避让内边距。
 * 全书页码估算的唯一几何来源，由渲染层在视口/样式变化时发布。
 */
data class ReaderPaginationEnvironment(
    val widthPx: Int,
    val heightPx: Int,
    val style: ReaderAndroidPaginationStyle,
    val contentPaddingLeftPx: Int = 0,
    val contentPaddingTopPx: Int = 0,
    val contentPaddingRightPx: Int = 0,
    val contentPaddingBottomPx: Int = 0,
)

object ReadBook : CoroutineScope by MainScope(), KoinComponent {
    @Volatile
    var book: Book? = null
    var callBack: CallBack? = null
    var renderCallBack: ReaderRenderCallback? = null
    var inBookshelf = false

    // 阅读位置三字段用 Compose State 承载：C4 后 Compose 层（NoveliaComposeReaderScreen 的
    // snapshotFlow 位置跟随 / 目录晚到监听）需要感知它们的运行期变化，普通 var 不可追踪、
    // flow 只发初值。属性委托保持 var 语义，全部 60+ 处读写点零改动；非 Compose 读点无感知。
    var chapterSize by mutableIntStateOf(0)
    var simulatedChapterSize = 0
    var durChapterIndex by mutableIntStateOf(0)
    var durChapterPos by mutableIntStateOf(0)
    @Volatile
    var isUiActive = false

    val isCurrentBookReadAloud: Boolean
        get() = BaseReadAloudService.isRun && ReadAloud.bookSession.owns(book?.bookUrl)

    /** 当前阅读会话是否正指向该 bookUrl。 */
    fun isCurrentBook(bookUrl: String): Boolean = book?.bookUrl == bookUrl

    /** 当前阅读会话是否正指向同一本书；不能再按书名+作者判断。 */
    fun isCurrentBook(other: Book): Boolean = isCurrentBook(other.bookUrl)

    /** 仅同书的页面可以切换朗读跟随状态。 */
    var readAloudFollowing: Boolean
        get() = !ReadAloud.bookSession.owns(book?.bookUrl) || ReadAloud.bookSession.state.value.following
        set(value) {
            if (ReadAloud.bookSession.owns(book?.bookUrl)) ReadAloud.bookSession.setFollowing(value)
        }
    /** 当前朗读位置（章 index to 章内字符位置）：脱离提示悬浮条与朗读段落高亮的状态源。 */
    var composeReadAloudPosition by mutableStateOf<Pair<Int, Int>?>(null)
    var isLocalBook = true
    var chapterChanged = false
    var msg: String? = null
    private val readRecordRepository: ReadRecordRepository by inject()
    private var lastReadLength: Long = 0
    private val loadingChapters = arrayListOf<Int>()
    private val readRecord = ReadRecord()
    private val chapterLoadingJobs = ConcurrentHashMap<Int, Coroutine<*>>()
    private val translationObserverJobs = ConcurrentHashMap<Int, Job>()
    private val prevChapterLoadingLock = Mutex()
    private val curChapterLoadingLock = Mutex()
    private val nextChapterLoadingLock = Mutex()
    var readStartTime: Long = System.currentTimeMillis()

    /* 跳转进度前进度记录 */
    var lastBookProgress: BookProgress? = null
    private var internalLinkReturnProgress: BookProgress? = null

    var preDownloadTask: Job? = null
    val downloadedChapters = hashSetOf<Int>()
    val downloadFailChapters = hashMapOf<Int, Int>()
    var contentProcessor: ContentProcessor? = null
    val downloadScope = CoroutineScope(SupervisorJob() + IO)
    val preDownloadSemaphore = Semaphore(2)

    val executor = globalExecutor

    private val ioScope = CoroutineScope(SupervisorJob() + IO)

    private var autoSaveJob: Job? = null

    private var currentActiveSession: ReadRecordSession? = null
    //占位
    private var currentReadLength: Long = 10L
    private const val AUTO_SAVE_INTERVAL = 120 * 1000L

    private const val MIN_READ_DURATION = 10 * 1000L

    /**
     * 翻页后等待这么久再真正入队相邻章预下载。连续翻页会取消并重排 [preDownloadTask]，
     * 所以这段等待天然起到防抖作用；它只在预下载任务开头出现一次，不能逐章等待。
     */
    private const val PRE_DOWNLOAD_SETTLE_DELAY_MS = 1_000L

    fun resetData(book: Book) {
        upReadTime()
        commitReadSession()
        isUiActive = false
        ReadBook.book = book
        composeReadAloudData = null
        composeReadAloudDataByChapter.clear()
        composeChapterEndPositions.clear()
        composeReadAloudPosition = ReadAloud.bookSession.state.value.takeIf {
            isCurrentBookReadAloud
        }?.let { it.chapterIndex to it.position }
        val (recordName, recordAuthor) = WenkuVolumeBooks.readRecordIdentity(book)
        val recordKey = WenkuVolumeBooks.readRecordKey(book)
        readRecord.recordKey = recordKey
        readRecord.bookName = recordName
        readRecord.bookAuthor = recordAuthor
        readRecord.readTime = appDb.readRecordDao.getReadTime(recordKey) ?: 0
        chapterSize = appDb.bookChapterDao.getChapterCount(book.bookUrl)
        simulatedChapterSize = if (book.readSimulating()) {
            book.simulatedTotalChapterNum()
        } else {
            chapterSize
        }
        contentProcessor = ContentProcessor.get(book)
        durChapterIndex = book.durChapterIndex
        durChapterPos = book.durChapterPos
        isLocalBook = book.isLocal
        clearReaderLayoutState()
        renderCallBack?.upContent()
        callBack?.upMenuView()
        renderCallBack?.upPageAnim()
        upWebBook(book)
        lastBookProgress = null
        internalLinkReturnProgress = null
        TextFile.clear()
        synchronized(this) {
            loadingChapters.clear()
            downloadedChapters.clear()
            downloadFailChapters.clear()
        }
    }

    fun upData(book: Book) {
        ReadBook.book = book
        chapterSize = appDb.bookChapterDao.getChapterCount(book.bookUrl)
        simulatedChapterSize = if (book.readSimulating()) {
            book.simulatedTotalChapterNum()
        } else {
            chapterSize
        }
        if (durChapterIndex != book.durChapterIndex || durChapterPos != book.durChapterPos) {
            val chapterChanged = durChapterIndex != book.durChapterIndex
            durChapterIndex = book.durChapterIndex
            durChapterPos = book.durChapterPos
            if (chapterChanged) clearReaderLayoutState()
        }

        callBack?.upMenuView()
        upWebBook(book)
        synchronized(this) {
            loadingChapters.clear()
            downloadedChapters.clear()
            downloadFailChapters.clear()
        }
    }

    fun upWebBook(book: Book) {
        if (book.getImageStyle().isNullOrBlank() && (book.isImage || book.isPdf)) {
            book.setImageStyle(Book.imgStyleFull)
        }
    }

    fun upReadBookConfig(book: Book) {
        val oldIndex = ReadBookConfig.styleSelect
        ReadBookConfig.isComic = book.isImage
        if (oldIndex != ReadBookConfig.styleSelect) {
            postEvent(EventBus.UP_CONFIG, arrayListOf(1, 2, 5))
            if (ReadConfig.readBarStyleFollowPage) {
                postEvent(EventBus.UPDATE_READ_ACTION_BAR, true)
            }
        }
    }

    fun setProgress(progress: BookProgress) {
        if (progress.durChapterIndex < chapterSize &&
            (durChapterIndex != progress.durChapterIndex
                    || durChapterPos != progress.durChapterPos)
        ) {
            durChapterIndex = progress.durChapterIndex
            durChapterPos = progress.durChapterPos
            saveRead()
            clearReaderLayoutState()
            renderCallBack?.upContent()
            loadContent(resetPageOffset = true)
        }
    }

    //暂时保存跳转前进度
    fun saveCurrentBookProgress() {
        if (lastBookProgress != null) return //避免进度条连续跳转不能覆盖最初的进度记录
        lastBookProgress = book?.let { BookProgress(it) }
    }

    fun rememberInternalLinkReturnProgress() {
        internalLinkReturnProgress = book?.let {
            BookProgress(it).copy(
                durChapterIndex = durChapterIndex,
                durChapterPos = durChapterPos,
            )
        }
    }

    fun hasInternalLinkReturnProgress(): Boolean = internalLinkReturnProgress != null

    fun restoreInternalLinkReturnProgress() {
        internalLinkReturnProgress?.let {
            internalLinkReturnProgress = null
            setProgress(it)
        }
    }

    fun discardInternalLinkReturnProgress() {
        internalLinkReturnProgress = null
    }

    //恢复跳转前进度
    fun restoreLastBookProgress() {
        lastBookProgress?.let {
            setProgress(it)
            lastBookProgress = null
        }
    }

    fun clearReaderLayoutState() {
        clearExpiredChapterLoadingJob(true)
        clearTranslationObserverJobs()
    }

    private fun clearTranslationObserverJobs() {
        translationObserverJobs.entries.filter { it.key !in durChapterIndex - 1..durChapterIndex + 1 }
            .forEach { (index, job) ->
                job.cancel()
                translationObserverJobs.remove(index)
            }
    }

    fun uploadProgress(toast: Boolean = false, successAction: (() -> Unit)? = null) {
        book?.let {
            launch(IO) {
                it.update()
                successAction?.invoke()
            }
        }
    }

    fun initReadTime() {
        val currentBook = book ?: return
        val recordBook = WenkuVolumeBooks.readRecordBook(currentBook)
        val currentRecordKey = WenkuVolumeBooks.readRecordKey(currentBook)
        val currentBookName = recordBook.name.ifBlank { currentBook.name }
        val currentBookAuthor = recordBook.author.ifBlank { currentBook.author }
        if (currentActiveSession != null &&
            currentActiveSession!!.recordKey != currentRecordKey
        ) {
            commitReadSession()
            readStartTime = System.currentTimeMillis()
        }
        if (recordBook.disableReadRecord) {
            currentActiveSession = null
            readStartTime = System.currentTimeMillis()
            return
        }

        if (currentActiveSession == null) {
            lastReadLength = currentReadLength
            currentActiveSession = ReadRecordSession(
                recordKey = currentRecordKey,
                bookUrl = recordBook.bookUrl,
                bookName = currentBookName,
                bookAuthor = currentBookAuthor,
                startTime = readStartTime,
                endTime = readStartTime,
                words = durChapterIndex.toLong()
            )
        }
    }

    fun upReadTime() {
        val currentLength = currentReadLength
        val currentBook = book ?: return
        val recordBook = WenkuVolumeBooks.readRecordBook(currentBook)
        val currentRecordKey = WenkuVolumeBooks.readRecordKey(currentBook)
        val currentBookName = recordBook.name.ifBlank { currentBook.name }
        val currentBookAuthor = recordBook.author.ifBlank { currentBook.author }
        val endTime = System.currentTimeMillis()

        if (currentActiveSession == null ||
            currentActiveSession!!.recordKey != currentRecordKey
        ) {
            initReadTime()
            return
        }
        if (recordBook.disableReadRecord) {
            currentActiveSession = null
            readStartTime = endTime
            return
        }

        currentActiveSession = currentActiveSession!!.copy(
            endTime = endTime,
            words = durChapterIndex.toLong()
        )

        readStartTime = endTime
        lastReadLength = currentLength
    }

    /** 只同步开关，不替换正在阅读的实例/进度；切换时不把停记区间带入新会话。 */
    fun setReadRecordDisabled(bookUrl: String, disabled: Boolean) {
        ReadAloud.bookSession.setReadRecordDisabled(bookUrl, disabled)
        val currentBook = book ?: return
        if (currentBook.bookUrl != bookUrl && WenkuVolumeBooks.readRecordBook(currentBook).bookUrl != bookUrl) return
        if (currentBook.bookUrl == bookUrl) currentBook.disableReadRecord = disabled
        currentActiveSession = null
        readStartTime = System.currentTimeMillis()
        lastReadLength = currentReadLength
    }

    fun startAutoSaveSession() {
        autoSaveJob?.cancel()
        autoSaveJob = ioScope.launch {
            while (isActive) {
                delay(AUTO_SAVE_INTERVAL)
                commitSessionInternal()
            }
        }
    }

    fun stopAutoSaveSession() {
        autoSaveJob?.cancel()
        autoSaveJob = null
    }

    fun commitReadSession() {
        val sessionToCommit = currentActiveSession ?: return
        currentActiveSession = null
        ioScope.launch {
            saveSessionToDb(sessionToCommit)
        }
    }

    /**
     * 内部提交逻辑（auto-save 专用）：保存后立即创建新 session 保证连续记录
     */
    private suspend fun commitSessionInternal() {
        val sessionToSave = currentActiveSession ?: return
        val sessionDuration = sessionToSave.endTime - sessionToSave.startTime
        if (sessionDuration < MIN_READ_DURATION) {
            return
        }
        try {
            readRecordRepository.saveReadSession(sessionToSave)
        } catch (e: Exception) {
            AppLog.put("保存阅读会话出错: ${sessionToSave.bookName}", e)
            return
        }
        // 保存成功后立即创建新 session，避免 auto-save 空窗期
        if (currentActiveSession !== sessionToSave) return
        currentActiveSession = sessionToSave.copy(
            startTime = sessionToSave.endTime,
            endTime = sessionToSave.endTime,
            words = durChapterIndex.toLong()
        )
    }

    /**
     * 将 session 写入数据库（pause 专用，不重建 session）
     */
    private suspend fun saveSessionToDb(session: ReadRecordSession) {
        val sessionDuration = session.endTime - session.startTime
        if (sessionDuration < MIN_READ_DURATION) return
        try {
            readRecordRepository.saveReadSession(session)
        } catch (e: Exception) {
            AppLog.put("保存阅读会话出错: ${session.bookName}", e)
        }
    }

    fun upMsg(msg: String?) {
        if (ReadBook.msg != msg) {
            ReadBook.msg = msg
            renderCallBack?.upContent()
        }
    }

    fun moveToNextChapter(upContent: Boolean, upContentInPlace: Boolean = true): Boolean {
        if (durChapterIndex < simulatedChapterSize - 1) {
            durChapterPos = 0
            durChapterIndex++
            clearExpiredChapterLoadingJob()
            if (upContent && upContentInPlace) renderCallBack?.upContent()
            loadContent(durChapterIndex, upContent, resetPageOffset = false)
            loadContent(durChapterIndex + 1, upContent, resetPageOffset = false)
            saveRead()
            callBack?.upMenuView()
            curPageChanged()
            return true
        }
        AppLog.putDebug("跳转下一章失败,没有下一章")
        if (book?.let { WenkuVolumeBooks.isVolumeBook(it) } == true) {
            callBack?.onWenkuVolumeEnded()
        }
        return false
    }

    suspend fun moveToNextChapterAwait(
        upContent: Boolean,
        upContentInPlace: Boolean = true
    ): Boolean {
        if (durChapterIndex < simulatedChapterSize - 1) {
            durChapterPos = 0
            durChapterIndex++
            clearExpiredChapterLoadingJob()
            if (upContent && upContentInPlace) renderCallBack?.upContentAwait()
            loadContentAwait(durChapterIndex, upContent, resetPageOffset = false)
            loadContent(durChapterIndex + 1, upContent, resetPageOffset = false)
            saveRead()
            callBack?.upMenuView()
            curPageChanged()
            return true
        }
        AppLog.putDebug("跳转下一章失败,没有下一章")
        if (book?.let { WenkuVolumeBooks.isVolumeBook(it) } == true) {
            callBack?.onWenkuVolumeEnded()
        }
        return false
    }

    fun moveToPrevChapter(
        upContent: Boolean,
        toLast: Boolean = true,
        upContentInPlace: Boolean = true
    ): Boolean {
        if (durChapterIndex <= 0) return false
        durChapterPos = if (toLast) {
            composeChapterEndPositions[durChapterIndex - 1] ?: 0
        } else {
            0
        }
        durChapterIndex--
        clearExpiredChapterLoadingJob()
        if (upContent && upContentInPlace) renderCallBack?.upContent()
        loadContent(durChapterIndex, upContent, resetPageOffset = false)
        loadContent(durChapterIndex - 1, upContent, resetPageOffset = false)
        saveRead()
        callBack?.upMenuView()
        curPageChanged()
        return true
    }
    fun skipToPage(index: Int, success: (() -> Unit)? = null) {
        composePageBoundaries?.getOrNull(index)?.let { durChapterPos = it }
        saveRead(true)
        curPageChanged()
        if (isCurrentBookReadAloud && readAloudFollowing && !BaseReadAloudService.speechDrivingNavigation) {
            readAloud(!BaseReadAloudService.pause)
        }
        success?.invoke()
    }
    fun openChapter(
        index: Int,
        durChapterPos: Int = 0,
        upContent: Boolean = true,
        success: (() -> Unit)? = null
    ) {
        // 实时读取章节数而不是依赖缓存 chapterSize：更新目录后 chapterSize 若未同步，
        // 新增章节的 index 会超出旧值而被下方守卫静默吞掉，表现为「点击新章节无法跳转」。
        val chapterCount = book?.bookUrl?.let { appDb.bookChapterDao.getChapterCount(it) }
            ?: chapterSize
        if (chapterCount != chapterSize) {
            chapterSize = chapterCount
            simulatedChapterSize = book?.takeIf { it.readSimulating() }
                ?.simulatedTotalChapterNum()
                ?: chapterCount
        }
        if (index < chapterCount) {
            clearReaderLayoutState()
            if (upContent) renderCallBack?.upContent()
            durChapterIndex = index
            ReadBook.durChapterPos = durChapterPos
            saveRead()
            // 朗读运行中跳章：通知服务重载新章段落表（旧链经 curPageChanged → readAloud；
            // 新章可能已缓存而不再触发分页/就绪回调，必须在此显式通知）
            if (isCurrentBookReadAloud && readAloudFollowing && !BaseReadAloudService.speechDrivingNavigation) {
                readAloud(!BaseReadAloudService.pause)
            }
            loadContent(resetPageOffset = true) {
                success?.invoke()
            }
        }
    }

    /**
     * 当前页面变化
     */
    private fun curPageChanged(pageChanged: Boolean = false) {
        renderCallBack?.pageChanged()
        // 朗读续播旧链（curTextChapter 判定）死于 C4：跨章续播由
        // onComposeReadAloudDataReady → 服务重建承接，此处仅保留时长/预下载职责
        upReadTime()
        preDownload()
    }

    /**
     * Compose 渲染器（C3/C5）的翻页副作用：对照 [curPageChanged] 的非 View 部分
     * （阅读时长累计 + N±章预下载）。朗读续播依附 View 排版态/听书通道，门控开时
     * 由各自回挂项处理，不经此入口。
     * callBack.pageChanged 仅做 UiState 菜单数据同步（syncFromReadBook）与
     * PageChanged 效果（→ 周期性自动备份），无 View 渲染依赖，门控下安全——
     * C4 前 curPageChanged 的这部分职责由此恢复。
     */
    fun onComposePageTurn() {
        upReadTime()
        preDownload()
        renderCallBack?.pageChanged()
    }

    // ── 朗读跟随/脱离状态机（上游 c3e1f7e9a0 行为重写，backlog 4.6）──

    /**
     * Compose 手动翻页提交后的朗读联动（上游 onComposeManualPageTurn 同名语义）：
     * 脱离判定 + 翻回朗读页自动恢复 + 跟随模式重启朗读。决策逻辑见
     * [ReadAloudFollowPolicy.manualNavAction]。
     */
    fun onComposeManualPageTurn() {
        if (!isCurrentBookReadAloud || BaseReadAloudService.speechDrivingNavigation) return
        when (
            ReadAloudFollowPolicy.manualNavAction(
                isRun = true,
                speechDrivingNavigation = false,
                reminderEnabled = ReadConfig.readAloudDetachReminderEnabled,
                wasFollowing = readAloudFollowing,
                backOnSpeechPage = isBackOnSpeechPage(),
            )
        ) {
            ReadAloudFollowPolicy.NavAction.None -> Unit
            ReadAloudFollowPolicy.NavAction.Detach -> readAloudFollowing = false
            ReadAloudFollowPolicy.NavAction.Restore -> readAloudFollowing = true
            ReadAloudFollowPolicy.NavAction.FollowRestart -> {
                readAloudFollowing = true
                readAloud(play = !BaseReadAloudService.pause)
            }
        }
    }

    /** 回到朗读位置：恢复跟随并跳到朗读所在章节/字符位置，全程不打断当前朗读。 */
    fun backToSpeakingPosition() {
        if (!isCurrentBookReadAloud) return
        val speaking = composeReadAloudPosition ?: return
        readAloudFollowing = true
        if (speaking.first != durChapterIndex) {
            // 跨章跳回属朗读相关页面移动，不算手动脱离（上游 withSpeechNavigation 语义）；
            // openChapter 内部会在朗读运行中通知服务重载新章段落表（锚定回朗读位）
            BaseReadAloudService.withSpeechNavigation {
                openChapter(speaking.first, speaking.second.coerceAtLeast(0), upContent = false)
            }
        } else {
            durChapterPos = speaking.second.coerceAtLeast(0)
        }
    }

    /** 阅读位置是否落在朗读所在页（同章 + 页起点表同页判定）。 */
    private fun isBackOnSpeechPage(): Boolean {
        if (!readAloudFollowing) {
            val speaking = composeReadAloudPosition ?: return false
            if (speaking.first != durChapterIndex) return false
            val boundaries = composePageBoundaries ?: return false
            if (boundaries.isEmpty()) return false
            fun pageIndexOf(pos: Int): Int {
                var index = -1
                for (start in boundaries) {
                    if (start <= pos) index++ else break
                }
                return index
            }
            return pageIndexOf(speaking.second) == pageIndexOf(durChapterPos)
        }
        return false
    }

    /**
     * 朗读
     */
    fun readAloud(play: Boolean = true, startPos: Int = 0) {
        book ?: return
        ReadAloud.play(appCtx, play, startPos = startPos)
    }

    /**
     * Compose 渲染器（C3/C5）的页序号兜底：门控开时 curTextChapter 缺席（View 排版态
     * 不存在），durPageIndex 原会恒 0；引擎在窗口更新时写入页序号，菜单进度条/书签
     * chapterPos 等消费方照常工作。View 路径 curTextChapter 在场时本值被忽略，行为不变。
     */
    var composeDurPageIndex: Int? = null

    /** Compose 渲染器（C4 听书迁移桥）当前章的可朗读段落：章内字符位置 + 文本。 */
    var composeReadAloudData: ComposeReadAloudData? = null

    /**
     * 全章可朗读段落表缓存（引擎分页时写入、重排失效时清除）：脱离模式下语音章独立于
     * 阅读章，服务重建队列（语言切换/章界推进）按语音章取数，不再锚 durChapterIndex。
     */
    val composeReadAloudDataByChapter = java.util.concurrent.ConcurrentHashMap<Int, ComposeReadAloudData>()

    /** Compose 渲染器（C4 听书迁移桥）当前章的页起始章内位置（升序），供 moveToPage 回落。 */
    var composePageBoundaries: List<Int>? = null

    /** Compose 渲染器（C4 桥）当前页状态：页数/页内字符范围/页文本，菜单与书签回落使用。 */
    var composePageState: ComposePageState? = null

    /** Compose 渲染器（C4 桥）当前章主标题：菜单章名回落（curTextChapter 缺席时）。 */
    var composeChapterTitle: String = ""

    /** Compose 渲染器（C4 桥）当前章 URL：菜单/复制链路回落。 */
    var composeChapterUrl: String = ""

    /** Compose 渲染器（C4 桥）当前章「已移除重复标题」标记，菜单开关态回落。 */
    var composeSameTitleRemoved: Boolean = false

    /** Compose 渲染器（C4 桥）当前章命中的替换净化规则数，菜单徽标回落。 */
    var composeEffectiveReplaceCount: Int = 0
    /** 同上规则的列表本体：生效替换规则 Sheet 内容（count 只有数没有表）。 */
    var composeEffectiveReplaceRules: List<io.novelia.app.data.entities.ReplaceRule> = emptyList()

    /** Compose 渲染器（C4 桥）当前章原始标题（DB chapter.title），听书缓存文件名前缀统一用。 */
    var composeRawChapterTitle: String = ""

    /** Compose 渲染器（C4 桥）各章末字符位置（parser 空间），「上一章末尾」定位兜底。 */
    val composeChapterEndPositions = mutableMapOf<Int, Int>()

    /**
     * 引擎当前章朗读段落就绪回调（C4 听书桥）：paginateChapter 写完当前章
     * composeReadAloudData 后触发。BaseReadAloudService 注册——章末续播/跳章重定位/
     * 「内容就绪启动朗读」都靠它重载段落表（旧链 curPageChanged → readAloud 的替代）。
     */
    var onComposeReadAloudDataReady: ((chapterIndex: Int) -> Unit)? = null

    data class ComposePageState(
        val chapterIndex: Int,
        val pageCount: Int,
        val pageIndex: Int,
        val rangeStart: Int,
        val rangeEnd: Int,
        val pageText: String,
    )

    /**
     * 当前页数
     */
    val durPageIndex: Int
        get() = composeDurPageIndex ?: composePageState?.pageIndex ?: 0

    /**
     * 是否排版到了当前阅读位置
     */
    val isLayoutAvailable inline get() = durPageIndex >= 0

    val isScroll inline get() = pageAnim() == scrollPageAnim

    val contentLoadFinish get() = msg != null || composePageState != null

    /**
     * 加载当前章节和前后一章内容
     * @param resetPageOffset 滚动阅读是否重置滚动位置
     * @param success 当前章节加载完成回调
     */
    fun loadContent(
        resetPageOffset: Boolean,
        success: (() -> Unit)? = null
    ) {
        loadContent(durChapterIndex, resetPageOffset = resetPageOffset) {
            success?.invoke()
        }
        loadContent(durChapterIndex + 1, resetPageOffset = resetPageOffset)
        loadContent(durChapterIndex - 1, resetPageOffset = resetPageOffset)
    }

    fun loadOrUpContent(success: (() -> Unit)? = null) {
        loadContent(durChapterIndex) {
            success?.invoke()
        }
        loadContent(durChapterIndex + 1)
        loadContent(durChapterIndex - 1)
    }

    /**
     * 加载章节内容
     * @param index 章节序号
     * @param upContent 是否更新视图
     * @param resetPageOffset 滚动阅读是否重置滚动位置
     * @param success 加载完成回调
     */
    fun loadContent(
        index: Int,
        upContent: Boolean = true,
        resetPageOffset: Boolean = false,
        success: (() -> Unit)? = null
    ) {
        Coroutine.async {
            val book = book!!
            val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, index) ?: run {
                if (index == durChapterIndex) {
        upMsg(appCtx.getString(R.string.ui_msg_chapter_missing))
                }
                return@async
            }
            if (addLoading(index)) {
                val content = if (book.getTranslationMode()) {
                    TranslationManager.getCachedTranslation(book, chapter)
                        ?: run {
                            TranslationManager.startTranslation(book, chapter)?.let { taskFlow ->
                                startTranslationObserver(taskFlow, book, chapter)
                            }
                            BookHelp.getContent(book, chapter)
                        }
                } else {
                    BookHelp.getContent(book, chapter)
                }
                content?.let {
                    contentLoadFinish(
                        book,
                        chapter,
                        it,
                        upContent,
                        resetPageOffset,
                        success = success
                    )
                } ?: download(
                    downloadScope,
                    chapter,
                    resetPageOffset
                )
            }
        }.onError {
            removeLoading(index)
            if (index == durChapterIndex) {
                upMsg(
                    appCtx.getString(
                        R.string.novelia_error_load_book_content,
                        it.toUserMessage(R.string.novelia_error_check_network),
                    ),
                )
            }
            AppLog.put("加载正文出错\n${it.localizedMessage}", it)
        }
    }

    suspend fun loadContentAwait(
        index: Int,
        upContent: Boolean = true,
        resetPageOffset: Boolean = false,
        success: (() -> Unit)? = null
    ) = withContext(IO) {
        if (addLoading(index)) {
            try {
                val book = book!!
                val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, index)!!
                val content = if (book.getTranslationMode()) {
                    TranslationManager.getCachedTranslation(book, chapter)
                        ?: run {
                            TranslationManager.startTranslation(book, chapter)?.let { taskFlow ->
                                startTranslationObserver(taskFlow, book, chapter)
                            }
                            BookHelp.getContent(book, chapter) ?: downloadAwait(chapter)
                        }
                } else {
                    BookHelp.getContent(book, chapter) ?: downloadAwait(chapter)
                }
                contentLoadFinishAwait(book, chapter, content, upContent, resetPageOffset)
                success?.invoke()
            } catch (e: Exception) {
                AppLog.put("加载正文出错\n${e.localizedMessage}")
            } finally {
                removeLoading(index)
            }
        }
    }

    /**
     * 下载正文
     */
    private suspend fun downloadIndex(index: Int) {
        if (index < 0) return
        if (index > chapterSize - 1) {
            upToc()
            return
        }
        val book = book ?: return
        val chapter = appDb.bookChapterDao.getChapter(book.bookUrl, index) ?: return
        if (BookHelp.hasContent(book, chapter)) {
            downloadedChapters.add(chapter.index)
        } else {
            if (addLoading(index)) {
                download(downloadScope, chapter, false, preDownloadSemaphore)
            }
        }
    }

    /**
     * 下载正文
     */
    private fun download(
        scope: CoroutineScope,
        chapter: BookChapter,
        resetPageOffset: Boolean,
        semaphore: Semaphore? = null,
        success: (() -> Unit)? = null
    ) {
        val book = book ?: return removeLoading(chapter.index)
        if (NoveliaWebBook.isNoveliaBook(book)) {
            val started =
                CacheBook.getOrCreate(book).download(scope, chapter, semaphore)
            if (!started) {
                removeLoading(chapter.index)
            }
        } else {
            val msg = if (book.isLocal) "无内容" else "不支持的书籍类型"
            contentLoadFinish(
                book,
                chapter,
                "加载正文失败\n$msg",
                resetPageOffset = resetPageOffset,
                success = success
            )
        }
    }

    private suspend fun downloadAwait(chapter: BookChapter): String {
        val book = book!!
        if (NoveliaWebBook.isNoveliaBook(book)) {
            return CacheBook.getOrCreate(book).downloadAwait(chapter)
        } else {
            val msg = if (book.isLocal) "无内容" else "不支持的书籍类型"
            return "加载正文失败\n$msg"
        }
    }

    /**
     * Start observing a translation task for real-time UI updates.
     * Collects mixedContent updates and calls contentLoadFinish to refresh the page.
     * The observer stops automatically when translation completes or fails.
     */
    private fun startTranslationObserver(taskFlow: MutableStateFlow<TranslationChapterState>, book: Book, chapter: BookChapter) {
        val chapterIndex = chapter.index
        translationObserverJobs[chapterIndex]?.cancel()

        val job = launch {
            taskFlow.collect { state ->
                when (state.status) {
                    TranslationChapterStatus.Translating -> {
                        state.mixedContent?.let { mixed ->
                            contentLoadFinish(book, chapter, mixed, upContent = true, resetPageOffset = false)
                        }
                    }
                    else -> {
                        // no-op
                    }
                }
            }
            // Clean up when coroutine finishes
            translationObserverJobs.remove(chapterIndex)
        }
        translationObserverJobs[chapterIndex] = job
    }

    @Synchronized
    private fun addLoading(index: Int): Boolean {
        if (loadingChapters.contains(index)) return false
        loadingChapters.add(index)
        return true
    }

    @Synchronized
    fun removeLoading(index: Int) {
        loadingChapters.remove(index)
    }

    /**
     * 内容加载完成
     */
    @Synchronized
    fun contentLoadFinish(
        book: Book,
        chapter: BookChapter,
        content: String,
        upContent: Boolean = true,
        resetPageOffset: Boolean,
        canceled: Boolean = false,
        success: (() -> Unit)? = null
    ) {
        removeLoading(chapter.index)
        if (canceled || chapter.index !in durChapterIndex - 1..durChapterIndex + 1) {
            return
        }
        if (chapter.index == durChapterIndex) {
            if (upContent) {
                renderCallBack?.upContent(relativePosition = 0, resetPageOffset = false)
            }
            renderCallBack?.contentLoadFinish()
        }
        success?.invoke()
    }
    suspend fun contentLoadFinishAwait(
        book: Book,
        chapter: BookChapter,
        content: String,
        upContent: Boolean = true,
        resetPageOffset: Boolean
    ) {
        contentLoadFinish(
            book = book,
            chapter = chapter,
            content = content,
            upContent = upContent,
            resetPageOffset = resetPageOffset,
        )
    }
    @Synchronized
    fun upToc() {
        val book = book ?: return
        if (!NoveliaWebBook.isNoveliaBook(book)) return
        if (!book.canUpdate) return
        if (System.currentTimeMillis() - book.lastCheckTime < 600000) return
        book.lastCheckTime = System.currentTimeMillis()
        Coroutine.async(this) { NoveliaWebBook.getChapterList(book) }.onSuccess(IO) { cList ->
            if (book.bookUrl == ReadBook.book?.bookUrl
                && cList.size > chapterSize
            ) {
                appDb.bookChapterDao.delByBook(book.bookUrl)
                appDb.bookChapterDao.insert(*cList.toTypedArray())
                saveRead()
                chapterSize = cList.size
                simulatedChapterSize = book.simulatedTotalChapterNum()
                loadContent(durChapterIndex + 1)
            }
        }
    }

    fun pageAnim(): Int {
        return book?.getPageAnim() ?: ReadBookConfig.pageAnim
    }

    fun setCharset(charset: String) {
        book?.let {
            it.charset = charset
            callBack?.loadChapterList(it)
        }
        saveRead()
    }

    fun saveRead(pageChanged: Boolean = false) {
        val book = book ?: return
        val chapterIndex = durChapterIndex
        val chapterPosition = durChapterPos
        if (isUiActive) ReadAloud.bookSession.rememberReaderPosition(book.bookUrl, chapterIndex, chapterPosition)
        executor.execute {
            kotlin.runCatching {
                book.lastCheckCount = 0
                book.durChapterTime = System.currentTimeMillis()
                val chapterChanged = book.durChapterIndex != chapterIndex
                book.durChapterIndex = chapterIndex
                book.durChapterPos = chapterPosition
                if (!pageChanged || chapterChanged) {
                    appDb.bookChapterDao.getChapter(book.bookUrl, chapterIndex)?.let {
                        val processor = ContentProcessor.get(book.name, book.origin)
                        book.durChapterTitle = NoveliaChapterTitles
                            .primaryLine(noveliaDisplayTitle(book, it, processor))
                            .ifBlank {
                                it.getDisplayTitle(
                                    processor.getTitleReplaceRules(),
                                    book.getUseReplaceRule(),
                                )
                            }
                    }
                }
                book.update()
                if (WenkuVolumeBooks.isVolumeBook(book)) {
                    WenkuVolumeBooks.mirrorProgressToParent(book)
                }
            }.onFailure {
                AppLog.put("保存书籍阅读进度信息出错\n$it", it)
            }
        }
    }

    /**
     * 预下载
     */
    private fun preDownload() {
        if (book?.isLocal == true) return
        executor.execute {
            if (ReadConfig.preDownloadNum < 2) {
                return@execute
            }
            preDownloadTask?.cancel()
            preDownloadTask = launch(IO) {
                // 翻页安定期：只在本任务开头等一次，逐章再等会让 N 章预下载拖成 N 秒。
                delay(PRE_DOWNLOAD_SETTLE_DELAY_MS)
                //预下载
                launch {
                    val maxChapterIndex =
                        min(durChapterIndex + ReadConfig.preDownloadNum, chapterSize)
                    for (i in durChapterIndex.plus(2)..maxChapterIndex) {
                        if (downloadedChapters.contains(i)) continue
                        if ((downloadFailChapters[i] ?: 0) >= CACHE_DOWNLOAD_RETRY_LIMIT) continue
                        downloadIndex(i)
                    }
                }
                launch {
                    val minChapterIndex = durChapterIndex - min(5, ReadConfig.preDownloadNum)
                    for (i in durChapterIndex.minus(2) downTo minChapterIndex) {
                        if (downloadedChapters.contains(i)) continue
                        if ((downloadFailChapters[i] ?: 0) >= CACHE_DOWNLOAD_RETRY_LIMIT) continue
                        downloadIndex(i)
                    }
                }
            }
        }
    }

    fun cancelPreDownloadTask() {
        if (contentLoadFinish) {
            preDownloadTask?.cancel()
            downloadScope.coroutineContext.cancelChildren()
        }
    }

    /**
     * [previousBookUrl] 是换源或目录规则改写 URL 前的副本标识。
     * 目录规则也可能直接修改阅读器已持有的 Book 实例，因此同时兼容对象同一性。
     */
    fun onChapterListUpdated(newBook: Book, previousBookUrl: String = newBook.bookUrl) {
        if (isCurrentBook(previousBookUrl) || book === newBook) {
            book = newBook
            chapterSize = newBook.totalChapterNum
            simulatedChapterSize = newBook.simulatedTotalChapterNum()
            if (simulatedChapterSize > 0 && durChapterIndex > simulatedChapterSize - 1) {
                durChapterIndex = simulatedChapterSize - 1
            }
            if (callBack == null) {
                clearReaderLayoutState()
            } else {
                loadContent(true)
            }
        }
    }

    private fun clearExpiredChapterLoadingJob(clearAll: Boolean = false) {
        val iterator = chapterLoadingJobs.iterator()
        while (iterator.hasNext()) {
            val (index, job) = iterator.next()
            if (clearAll || index !in durChapterIndex - 1..durChapterIndex + 1) {
                job.cancel()
                iterator.remove()
            }
        }
    }

    fun registerRender(cb: ReaderRenderCallback) {
        renderCallBack = cb
    }

    fun unregisterRender(cb: ReaderRenderCallback) {
        if (renderCallBack === cb) {
            renderCallBack = null
        }
    }

    /**
     * 注册业务状态回调
     */
    fun register(cb: CallBack) {
        callBack?.notifyBookChanged()
        callBack = cb
    }

    /**
     * 取消注册回调
     */
    fun unregister(cb: CallBack) {
        if (callBack === cb) {
            callBack = null
        }
        msg = null
        preDownloadTask?.cancel()
        downloadScope.coroutineContext.cancelChildren()
        coroutineContext.cancelChildren()
        clearExpiredChapterLoadingJob(true)
        // Move expensive cleanup off the main thread
        CoroutineScope(SupervisorJob() + IO).launch {
            ImageProvider.clear()
            if (!CacheBookService.isRun) {
                CacheBook.close()
            }
        }
    }

    fun noveliaDisplayTitle(
        book: Book,
        chapter: BookChapter,
        contentProcessor: ContentProcessor = ContentProcessor.get(book.name, book.origin),
    ): String {
        if (book.origin != NoveliaBookMirror.ORIGIN_WEB) {
            return chapter.getDisplayTitle(
                contentProcessor.getTitleReplaceRules(),
                book.getUseReplaceRule(),
            )
        }
        val settings = book.getNoveliaWebReaderSettings()
        val zhFallback = NoveliaChapterTitles.rawZh(chapter)
        val tracks = BookHelp.getNoveliaTracks(book, chapter)
            ?: NoveliaChapterTracks(
                titleJp = NoveliaChapterTitles.rawJp(chapter),
                titleZh = zhFallback,
            )
        val raw = NoveliaChapterAssembler.displayTitle(
            tracks = tracks.copy(
                titleJp = tracks.titleJp
                    ?: NoveliaChapterTitles.rawJp(chapter),
                titleZh = tracks.titleZh ?: zhFallback,
            ),
            language = settings.language,
            fallbackJp = NoveliaChapterTitles.rawJp(chapter),
            fallbackZh = zhFallback,
            engines = settings.effectiveEngines,
        )
        return if (raw.isBlank()) {
            chapter.getDisplayTitle(
                contentProcessor.getTitleReplaceRules(),
                book.getUseReplaceRule(),
            )
        } else {
            raw
        }
    }

    // region 全书页码（上游 pageestimate 移植）

    @Volatile
    private var readerPaginationEnvironment: ReaderPaginationEnvironment? = null
    val paginationEnvironment: ReaderPaginationEnvironment? get() = readerPaginationEnvironment

    /** 已排版窗口章节的分页快照（章号 → 快照）：全书页码「逐章精确」的输入。 */
    private var readerPaginationSnapshots = emptyMap<Int, ReaderChapterPaginationSnapshot>()

    /** 全书页码修订号：协调器状态变化后 ++，Compose 层据此重算页脚 chrome。 */
    var wholeBookPageRevision by mutableIntStateOf(0)
        private set

    private val wholeBookPageCoordinator = WholeBookPageCoordinator(
        scope = this,
        calibrationStore = LocalPageEstimateCalibrationStore,
        exactPageCountStore = RoomExactChapterPageCountStore,
        metrics = LocalPageEstimateMetrics,
        onStateChanged = { launch { wholeBookPageRevision++ } },
    )

    val wholeBookPageGeneration: Long get() = wholeBookPageCoordinator.generation

    fun publishReaderPaginationEnvironment(
        widthPx: Int,
        heightPx: Int,
        style: ReaderAndroidPaginationStyle,
        contentPaddingLeftPx: Int = 0,
        contentPaddingTopPx: Int = 0,
        contentPaddingRightPx: Int = 0,
        contentPaddingBottomPx: Int = 0,
    ) {
        readerPaginationEnvironment = ReaderPaginationEnvironment(
            widthPx = widthPx,
            heightPx = heightPx,
            style = style,
            contentPaddingLeftPx = contentPaddingLeftPx,
            contentPaddingTopPx = contentPaddingTopPx,
            contentPaddingRightPx = contentPaddingRightPx,
            contentPaddingBottomPx = contentPaddingBottomPx,
        )
    }

    /**
     * 阅读器发布窗口内已成型的章分页快照；协调器据此把「读过的章」标成精确。
     * 调用方须已跳过流式半成品章与纯占位页（否则 pageCount=1 会污染估算）。
     */
    fun publishReaderPagination(snapshots: List<ReaderChapterPaginationSnapshot>) {
        if (snapshots.isEmpty()) return
        readerPaginationSnapshots = readerPaginationSnapshots + snapshots.associateBy { it.chapterIndex }
        snapshots.forEach { snapshot ->
            wholeBookPageCoordinator.correctChapter(
                chapterIndex = snapshot.chapterIndex,
                realPageCount = snapshot.pageCount,
                layoutGeneration = snapshot.generation,
            )
        }
    }

    fun readerPagination(chapterIndex: Int = durChapterIndex): ReaderChapterPaginationSnapshot? =
        readerPaginationSnapshots[chapterIndex]

    fun clearReaderPagination() {
        readerPaginationSnapshots = emptyMap()
    }

    fun getWholeBookPageState(chapterIndex: Int, localPageIndex: Int): WholeBookPageState? =
        wholeBookPageCoordinator.getState(chapterIndex, localPageIndex)

    /**
     * 按当前排版环境重建全书页码索引（先估算，再按已读章校正）。
     * 未选中「全书页码」类页眉/页脚槽位时直接清空，不做任何后台工作。
     */
    fun requestWholeBookPageEstimate() {
        val book = book ?: return
        if (!FullBookPaginator.isNeeded()) {
            FullBookPaginator.stop()
            wholeBookPageCoordinator.clear()
            return
        }
        if (book.isImage || book.isPdf) {
            FullBookPaginator.stop()
            wholeBookPageCoordinator.clear()
            return
        }
        val environment = readerPaginationEnvironment ?: return
        val style = environment.style
        val columns = style.columnCount(environment.widthPx, environment.heightPx)
        val contentWidth = environment.widthPx / columns - style.paddingLeftPx - style.paddingRightPx -
            environment.contentPaddingLeftPx - environment.contentPaddingRightPx
        val settings = ReaderSettingsSnapshotFactory.create(book)
        val contentHeight = (environment.heightPx - style.paddingTopPx - style.paddingBottomPx -
            environment.contentPaddingTopPx -
            ReaderPageDecorationResolver.headerExtentPx(settings) -
            ReaderPageDecorationResolver.footerExtentPx(
                settings,
                environment.contentPaddingBottomPx,
            )).toInt()
        if (contentWidth <= 0 || contentHeight <= 0) return
        val processor = contentProcessor ?: ContentProcessor.get(book)

        val config = PageEstimateConfig(
            // Canvas 与旧 View 的行/页边界不同：绝不复用 View 引擎的精确页数。
            textEngineVersion = 14,
            titleLayoutKey = "${style.titleSegmentation}|${style.titleLineSpacingSub}",
            readerType = pageAnim(),
            textSizePx = style.bodyPaint.textSize,
            textHeightPx = style.bodyTextHeightPx,
            lineSpacingPx = style.bodyTextHeightPx * style.lineSpacingExtra,
            paragraphSpacingPx = style.bodyTextHeightPx * style.paragraphSpacing / 10f,
            titleTextSizePx = style.titlePaint.textSize,
            titleTextHeightPx = style.titleTextHeightPx,
            titleLineSpacingPx = style.titleTextHeightPx * style.titleLineSpacingExtra,
            titleTopSpacingPx = style.titleTopSpacingPx,
            titleBottomSpacingPx = style.titleBottomSpacingPx,
            endPaddingPx = 20.dpToPx().toFloat(),
            contentWidthPx = contentWidth,
            // 估算统计「翻屏次数」：双栏时两栏都计入容量。
            contentHeightPx = contentHeight * columns,
            fontKey = "${style.bodyStyle.fontPath}|${style.bodyStyle.fontWeight}|" +
                "${style.bodyStyle.fontFamily}|${style.bodyStyle.italic}",
            titleFontKey = "${style.titleStyle.fontPath}|${style.titleStyle.fontWeight}|" +
                "${style.titleStyle.fontFamily}|${style.titleStyle.italic}",
            letterSpacing = ReadBookConfig.letterSpacing,
            paragraphIndent = ReadBookConfig.paragraphIndent,
            titleMode = ReadBookConfig.titleMode,
            doublePage = columns == 2,
            useZhLayout = ReadBookConfig.useZhLayout,
            textFullJustify = ReadBookConfig.textFullJustify,
            imageLayoutKey = book.getImageStyle().orEmpty(),
            contentKey = buildString {
                append(book.config.useReplaceRule)
                append('|').append(book.config.delTag)
                append('|').append(book.config.translationMode)
                append('|').append(ReadConfig.chineseConverterType)
            },
        )
        val bookUrl = book.bookUrl
        val showChapterTitle = ReadBookConfig.titleMode != 2
        val wholeBookAverageChapterLength = book.wordCount.toContentLength()
            ?.div(chapterSize.coerceAtLeast(1))
        val layoutGeneration = wholeBookPageCoordinator.requestEstimate(
            config = config,
            bookId = bookUrl,
            fallbackContentLength = wholeBookAverageChapterLength,
        ) {
            val chapters = appDb.bookChapterDao.getChapterList(bookUrl)
            chapters.map { chapter ->
                val cachedContent = if (book.isLocalTxt) {
                    null
                } else {
                    BookHelp.getCachedContentInfo(book, chapter)
                }
                ChapterLengthInfo(
                    chapterIndex = chapter.index,
                    chapterId = chapter.url,
                    titleLength = chapter.title.length,
                    includeTitle = showChapterTitle || chapter.isVolume,
                    contentLength = if (chapter.isVolume) {
                        0
                    } else {
                        chapter.wordCount.toContentLength()
                            ?: cachedContent?.contentLength
                    },
                    contentHash = if (book.isLocalTxt) {
                        ChapterContentHasher.fromLocalOffsets(chapter.start, chapter.end)
                    } else {
                        cachedContent?.let {
                            ChapterContentHasher.fromLengthAndPrefix(it.contentLength, it.prefix)
                        }
                    },
                )
            }
        }
        FullBookPaginator.startIfNeeded(layoutGeneration)
    }

    /** 页眉/页脚槽位变化后重新判定「是否还需要全书页码」：需要就起、不需要就停。 */
    fun updateWholeBookPageDemand() {
        // 槽位换了，页脚 chrome 必须立刻重画一次（否则要等下一次翻页才看到新槽位）。
        wholeBookPageRevision++
        if (!FullBookPaginator.isNeeded()) {
            FullBookPaginator.stop()
            wholeBookPageCoordinator.clear()
            return
        }
        if (wholeBookPageCoordinator.hasEstimate()) {
            FullBookPaginator.startIfNeeded(wholeBookPageCoordinator.generation)
        } else {
            requestWholeBookPageEstimate()
        }
    }

    /** 静默分页本地书整本并回填协调器（对照上游 paginateLocalBookPages）。 */
    suspend fun paginateLocalBookPages(layoutGeneration: Long) {
        val book = book?.takeIf { it.isLocal && !it.isImage && !it.isPdf } ?: return
        if (!wholeBookPageCoordinator.awaitInitialized(layoutGeneration)) return
        val chapters = withContext(IO) { appDb.bookChapterDao.getChapterList(book.bookUrl) }
        val processor = ContentProcessor.get(book)
        val highlightRules = HighlightRuleRepository().loadEnabled(ReadBookConfig.durConfig.name)
        val settings = ReaderSettingsSnapshotFactory.create(book)
        for (chapter in chapters) {
            ensureActive()
            if (wholeBookPageCoordinator.isChapterExact(chapter.index, layoutGeneration)) continue
            val content = withContext(IO) { BookHelp.getContent(book, chapter) } ?: continue
            val displayTitle = chapter.getDisplayTitle(
                processor.getTitleReplaceRules(),
                book.getUseReplaceRule(),
            )
            val processed = processor.getContent(book, chapter, content, includeTitle = false)
            wholeBookPageCoordinator.updateChapterContent(
                chapterIndex = chapter.index,
                actualLength = processed.textList
                    .sumOf { it.length.toLong() }
                    .coerceAtMost(Int.MAX_VALUE.toLong())
                    .toInt(),
                contentHash = ChapterContentHasher.fromContent(content),
                layoutGeneration = layoutGeneration,
            )
            val source = ReaderChapterSourceParser.parse(
                chapterIndex = chapter.index,
                title = displayTitle,
                paragraphs = processed.textList,
                includeTitle = settings.bookConfig.titleMode != 2 || chapter.isVolume ||
                    processed.textList.isEmpty(),
                adaptSpecialStyle = settings.adaptSpecialStyle,
                htmlSemanticTextResolver = AndroidReaderHtmlSemanticTextResolver,
                secondaryParagraphIndexes = processed.secondaryParagraphIndexes,
            )
            val environment = readerPaginationEnvironment ?: return
            when (val result = ReaderChapterPaginator.paginate(
                book = book,
                chapter = chapter,
                displayTitle = displayTitle,
                content = processed,
                source = source,
                revision = layoutGeneration + chapter.index,
                viewportWidthPx = environment.widthPx,
                viewportHeightPx = environment.heightPx,
                contentPaddingLeftPx = environment.contentPaddingLeftPx,
                contentPaddingTopPx = environment.contentPaddingTopPx,
                contentPaddingRightPx = environment.contentPaddingRightPx,
                contentPaddingBottomPx = environment.contentPaddingBottomPx,
                paginationStyle = environment.style,
                settings = settings,
                highlightRules = highlightRules,
            )) {
                is ReaderChapterPaginationResult.Success -> wholeBookPageCoordinator.correctChapter(
                    chapterIndex = chapter.index,
                    realPageCount = result.pages.size.coerceAtLeast(1),
                    layoutGeneration = layoutGeneration,
                )
                is ReaderChapterPaginationResult.Unsupported -> Unit
            }
        }
    }

    /** 「12.3万」这类字数文案 → 字符数（对照上游 ReadBook.toContentLength）。 */
    private fun String?.toContentLength(): Int? {
        val value = this?.replace(",", "")?.trim() ?: return null
        val match = Regex("""(\d+(?:\.\d+)?)\s*([万千百]?)""").find(value) ?: return null
        val multiplier = when (match.groupValues[2]) {
            "万" -> 10_000f
            "千" -> 1_000f
            "百" -> 100f
            else -> 1f
        }
        return (match.groupValues[1].toFloatOrNull()?.times(multiplier))
            ?.toInt()
            ?.takeIf { it > 0 }
    }

    // endregion

    /** Compose/Canvas 渲染指令子集；由 UI 渲染控制器注册，不经过 ViewModel。 */
    interface ReaderRenderCallback {
        fun upContent(
            relativePosition: Int = 0,
            resetPageOffset: Boolean = true,
            success: (() -> Unit)? = null
        )

        suspend fun upContentAwait(
            relativePosition: Int = 0,
            resetPageOffset: Boolean = true,
            success: (() -> Unit)? = null
        )

        fun pageChanged()

        fun contentLoadFinish()

        fun upPageAnim(upRecorder: Boolean = false)

        fun cancelSelect()
    }

    /** 业务/UI 状态回调子集；由 ReadBookViewModel 注册。 */
    interface CallBack {
        fun upMenuView()

        fun loadChapterList(book: Book)

        fun notifyBookChanged()

        fun sureNewProgress(progress: BookProgress)

        /** 文库卷末：是否打开下一卷 */
        fun onWenkuVolumeEnded() {}
    }

}


