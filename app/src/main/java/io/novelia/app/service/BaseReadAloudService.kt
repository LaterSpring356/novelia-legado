@file:Suppress("DEPRECATION")

package io.novelia.app.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import androidx.annotation.CallSuper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.lifecycleScope
import androidx.media.AudioFocusRequestCompat
import androidx.media.AudioManagerCompat
import io.novelia.app.R
import io.novelia.app.base.BaseService
import io.novelia.app.constant.AppConst
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.AppPattern
import io.novelia.app.constant.EventBus
import io.novelia.app.constant.IntentAction
import io.novelia.app.constant.NotificationId
import io.novelia.app.constant.PreferKey
import io.novelia.app.constant.Status
import io.novelia.app.data.appDb
import io.novelia.app.data.novelia.NOVELIA_SECONDARY_MARK
import io.novelia.app.data.novelia.NoveliaWebLanguageMode
import io.novelia.app.data.repository.ReadAloudSettingsRepository
import io.novelia.app.domain.gateway.PlaybackCapsuleGateway
import io.novelia.app.domain.model.PlaybackCapsuleSource
import io.novelia.app.domain.model.PlaybackTimer
import io.novelia.app.domain.model.ReadAloudTimerState
import io.novelia.app.ui.config.readConfig.ReadTtsConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import io.novelia.app.help.MediaHelp
import io.novelia.app.help.config.AppConfig
import io.novelia.app.service.readaloud.ReadAloudOverlayWindow
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.help.coroutine.Coroutine
import io.novelia.app.help.glide.ImageLoader
import io.novelia.app.lib.permission.Permissions
import io.novelia.app.lib.permission.PermissionsCompat
import io.novelia.app.model.ReadAloud
import io.novelia.app.model.ReadAloudLanguagePolicy
import io.novelia.app.model.ReadBook
import io.novelia.app.model.TtsReadLanguage
import io.novelia.app.receiver.MediaButtonReceiver
import io.novelia.app.utils.LogUtils
import io.novelia.app.utils.activityPendingIntent
import io.novelia.app.utils.getPrefBoolean
import io.novelia.app.utils.observeEvent
import io.novelia.app.utils.observeSharedPreferences
import io.novelia.app.utils.postEvent
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import splitties.init.appCtx
import org.koin.core.context.GlobalContext
import splitties.systemservices.audioManager
import splitties.systemservices.notificationManager
import splitties.systemservices.powerManager
import splitties.systemservices.telephonyManager
import splitties.systemservices.wifiManager

/**
 * 朗读服务
 */
abstract class BaseReadAloudService : BaseService(),
    AudioManager.OnAudioFocusChangeListener {

    /** 应用外悬浮窗胶囊宿主（上游 db8e715d8a）；随服务生命周期创建销毁。 */
    private var capsuleOverlayWindow: ReadAloudOverlayWindow? = null

    companion object {
        @JvmStatic
        @Volatile
        var isRun = false
            private set

        @Volatile
        var isAlive = false
            private set

        @JvmStatic
        @Volatile
        var pause = true
            private set

        @Volatile
        private var stopRequested = false

        /** 让停止意图在服务异步销毁前即可被阅读器观察到，避免重排正文时重新启动朗读。 */
        @JvmStatic
        @Synchronized
        fun requestStop(): Boolean {
            if (!isRun || stopRequested) return false
            stopRequested = true
            isRun = false
            pause = true
            return true
        }

        @JvmStatic
        var timeMinute: Int = 0
            private set

        private val _timerState = MutableStateFlow(ReadAloudTimerState())
        val timerState = _timerState.asStateFlow()

        /** 朗读正在朗读的章节（onStart/onRangeStart 进度快照源，悬浮条/高亮判定用）。 */
        @JvmStatic
        @Volatile
        var currentChapterIndex: Int = -1
            private set

        /** 正在朗读的精确章内字符位置（onRangeStart 段内偏移上报）。 */
        @JvmStatic
        @Volatile
        var currentProgress: Int = 0
            private set

        /**
         * 朗读服务自身驱动页面移动（翻页跟随、按页朗读、换章、语言切换重建）时为 true；
         * 供 [io.novelia.app.model.ReadBook] 区分「朗读驱动翻页」与「用户手动导航」，
         * 避免朗读推进被误判为手动脱离。
         */
        @JvmStatic
        @Volatile
        var speechDrivingNavigation: Boolean = false
            private set

        /** 在朗读驱动的页面移动/同步外侧调用，期间 [speechDrivingNavigation] 为 true。 */
        @JvmStatic
        fun <T> withSpeechNavigation(block: () -> T): T {
            speechDrivingNavigation = true
            return try {
                block()
            } finally {
                speechDrivingNavigation = false
            }
        }

        /** 语音章原始标题的伴生投影：媒体胶囊快照（无服务实例上下文）读用。 */
        @Volatile
        var currentSpeechChapterTitle: String = ""

        internal fun updateProgressSnapshot(chapterIndex: Int, progress: Int) {
            currentChapterIndex = chapterIndex
            currentProgress = progress.coerceAtLeast(0)
        }

        /** 独立章节准备超时；失败后允许新播放请求接管。 */
        internal const val PENDING_CHAPTER_TIMEOUT_MS = 30_000L

        fun isPlay(): Boolean {
            return isRun && !pause
        }

        private const val TAG = "BaseReadAloudService"

    }

    private val useWakeLock = ReadConfig.readAloudWakeLock
    private val wakeLock by lazy {
        powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "legado:ReadAloudService")
            .apply {
                this.setReferenceCounted(false)
            }
    }
    private val wifiLock by lazy {
        @Suppress("DEPRECATION")
        wifiManager?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "legado:AudioPlayService")
            ?.apply {
                setReferenceCounted(false)
            }
    }
    private val mFocusRequest: AudioFocusRequestCompat by lazy {
        MediaHelp.buildAudioFocusRequestCompat(this)
    }
    private val mediaSessionCompat: MediaSessionCompat by lazy {
        MediaSessionCompat(this, "readAloud")
    }
    private val phoneStateListener by lazy {
        ReadAloudPhoneStateListener()
    }
    internal var contentList = emptyList<String>()
    internal var nowSpeak: Int = 0
    internal var readAloudNumber: Int = 0
    internal var pageIndex = 0
    private var needResumeOnAudioFocusGain = false
    private var needResumeOnCallStateIdle = false
    private var registeredPhoneStateListener = false
    private var dsJob: Job? = null
    private var chapterQuota = 0
    private var finishChapterIndex: Int? = null
    private var completedGeneration = -1L
    private var upNotificationJob: Coroutine<*>? = null
    private var cover: Bitmap =
        BitmapFactory.decodeResource(appCtx.resources, R.drawable.ic_launcher)
    var pageChanged = false
    private var toLast = false
    var paragraphStartPos = 0

    /** 独立准备的起点，超时后暂停；恢复时仍使用会话自己的书籍和游标。 */
    private var prepareStartedAt: Long = 0
    private var prepareJob: Job? = null
    private var prepareGeneration = 0L
    private var playWhenPrepared = true
    protected val isPreparing get() = prepareJob?.isActive == true
    private var playbackGeneration = -1L
    protected val isPlaybackCurrent get() = playbackGeneration == bookSession.state.value.generation
    protected val bookSession get() = ReadAloud.bookSession

    protected fun followsReader(): Boolean =
        ReadBook.isUiActive && bookSession.owns(ReadBook.book?.bookUrl) && bookSession.state.value.following
    /** 当前朗读章的原始标题（DB chapter.title）：Compose 门控下音频缓存文件名前缀。 */
    internal var readAloudChapterTitle: String = ""
    /** contentList 对应段落的章内起始位置（parser 空间）：朗读游标写 durChapterPos 用。 */
    internal var composeParagraphPositions: List<Int> = emptyList()
    /** composeParagraphPositions 所属章：换章窗口期旧回调不得写新章 durChapterPos（A7）。 */
    internal var composeReadAloudChapter: Int = -1

    private val broadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY == intent.action) {
                pauseReadAloud()
            }
        }
    }

    @SuppressLint("WakelockTimeout")
    override fun onCreate() {
        super.onCreate()
        isAlive = true
        ReadAloud.onServiceCreated()
        stopRequested = false
        isRun = true
        pause = false
        // 胶囊状态投影（上游 db8e715d8a）：服务存活即会话可用
        GlobalContext.get().get<PlaybackCapsuleGateway>()
            .setSessionAvailable(PlaybackCapsuleSource.ReadAloud, true)
        // Reader-start adopts following=true; engine replacement retains the session's follow mode.
        capsuleOverlayWindow = ReadAloudOverlayWindow(this, PlaybackCapsuleSource.ReadAloud)
        observeLiveBus()
        initMediaSession()
        initBroadcastReceiver()
        initPhoneStateListener()
        upMediaSessionPlaybackState(PlaybackStateCompat.STATE_PLAYING)
        val replacementTimer = ReadAloud.takeReplacementTimer()
        if (replacementTimer != null) {
            timeMinute = replacementTimer.minutes
            chapterQuota = replacementTimer.chapters
            finishChapterIndex = replacementTimer.finishChapterIndex
            doDs()
        } else if (ReadTtsConfig.readAloudTimerMode == "chapter") {
            setTimerChapters(ReadTtsConfig.readAloudTimerChapters)
        } else setTimer(ReadConfig.ttsTimer)
        execute {
            ImageLoader
                .loadBitmap(this@BaseReadAloudService, bookSession.book?.getDisplayCover())
                .submit()
                .get()
        }.onSuccess {
            if (it.width > 16 && it.height > 16) {
                cover = it
                upMediaMetadata()
                upReadAloudNotification()
            }
        }
        // 阅读器同书同章的内容确实变化时才同步；普通重新分页不重启语音。
        ReadBook.onComposeReadAloudDataReady = { chapterIndex ->
            lifecycleScope.launch(Main) {
                if (isRun && chapterIndex == bookSession.chapterIndex && !isPreparing && bookSession.syncReaderData()) {
                    ReadAloud.play(this@BaseReadAloudService, play = !pause, fromReader = false)
                }
            }
        }
    }

    fun observeLiveBus() {
        observeEvent<Bundle>(EventBus.READ_ALOUD_PLAY) {
            val play = it.getBoolean("play")
            val pageIndex = it.getInt("pageIndex")
            val startPos = it.getInt("startPos")
            ReadAloud.play(this, play, pageIndex, startPos)
        }
        observeSharedPreferences { _, key ->
            when (key) {
                PreferKey.ignoreAudioFocus,
                PreferKey.pauseReadAloudWhilePhoneCalls -> {
                    initPhoneStateListener()
                }

                ReadAloudSettingsRepository.KEY_MEDIA_BUTTON_PER_NEXT -> {
                    upMediaSessionPlaybackState(
                        if (pause) PlaybackStateCompat.STATE_PAUSED
                        else PlaybackStateCompat.STATE_PLAYING
                    )
                    upReadAloudNotification()
                }
            }
        }
    }

    override fun onDestroy() {
        dsJob?.cancel()
        timeMinute = 0
        chapterQuota = 0
        finishChapterIndex = null
        publishTimer()
        prepareGeneration++
        prepareJob?.cancel()
        onPlaybackStateReplaced()
        bookSession.upReadTime()
        if (isPlaybackCurrent) bookSession.updateProgress(currentProgress, currentChapterIndex, force = true)
        bookSession.finishReadTime()
        GlobalContext.get().get<PlaybackCapsuleGateway>()
            .setSessionAvailable(PlaybackCapsuleSource.ReadAloud, false)
        capsuleOverlayWindow?.close()
        capsuleOverlayWindow = null
        if (bookSession.owns(ReadBook.book?.bookUrl)) ReadBook.composeReadAloudPosition = null
        updateProgressSnapshot(-1, 0)
        super.onDestroy()
        if (useWakeLock) {
            wakeLock.release()
            wifiLock?.release()
        }
        isRun = false
        pause = true
        abandonFocus()
        unregisterReceiver(broadcastReceiver)
        postEvent(EventBus.ALOUD_STATE, Status.STOP)
        notificationManager.cancel(NotificationId.ReadAloudService)
        upMediaSessionPlaybackState(PlaybackStateCompat.STATE_STOPPED)
        mediaSessionCompat.release()
        ReadBook.onComposeReadAloudDataReady = null
        composeReadAloudChapter = -1
        unregisterPhoneStateListener(phoneStateListener)
        upNotificationJob?.invokeOnCompletion {
            notificationManager.cancel(NotificationId.ReadAloudService)
        }
        isAlive = false
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != IntentAction.play && intent?.hasExtra("sessionGeneration") == true &&
            intent.getLongExtra("sessionGeneration", -1) != bookSession.state.value.generation) {
            return super.onStartCommand(intent, flags, startId)
        }
        when (intent?.action) {
            IntentAction.play -> {
                startForegroundNotification()
                if (intent.hasExtra("requestId") && !ReadAloud.acceptsRequest(intent.getLongExtra("requestId", -1))) {
                    if (intent.getLongExtra("sessionGeneration", -1) == bookSession.state.value.generation) {
                        stopReadAloudService()
                    }
                    return super.onStartCommand(intent, flags, startId)
                }
                if (intent.hasExtra("sessionGeneration") && intent.getLongExtra("sessionGeneration", -1) !=
                    bookSession.state.value.generation) return super.onStartCommand(intent, flags, startId)
                if (intent.hasExtra("chapterIndex")) {
                    switchChapter(intent.getIntExtra("chapterIndex", -1), intent.getBooleanExtra("play", true))
                } else newReadAloud(intent.getBooleanExtra("play", true))
            }

            IntentAction.pause -> pauseReadAloud()
            IntentAction.resume -> resumeReadAloud()
            IntentAction.upTtsSpeechRate -> upSpeechRate(true)
            IntentAction.upTtsReadLanguage -> onTtsReadLanguageChanged()
            IntentAction.prevParagraph -> prevP()
            IntentAction.nextParagraph -> nextP()
            IntentAction.prev -> prevChapter()
            IntentAction.next -> nextChapter()
            IntentAction.addTimer -> addTimer()
            IntentAction.setTimer -> setTimer(intent.getIntExtra("minute", 0))
            IntentAction.setTimerChapters -> setTimerChapters(intent.getIntExtra("chapters", 0))
            IntentAction.seekReadAloud -> {
                val play = !pause
                if (isPlaybackCurrent) bookSession.updateProgress(currentProgress, currentChapterIndex, force = true)
                bookSession.seek(intent.getIntExtra("position", 0))
                newReadAloud(play)
            }
            IntentAction.stop -> stopReadAloudService()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun stopReadAloudService() {
        requestStop()
        stopSelf()
    }

    private fun newReadAloud(play: Boolean) {
        val generation = ++prepareGeneration
        playWhenPrepared = play
        pause = !play
        playbackGeneration = -1L
        prepareJob?.cancel()
        playStop()
        onPlaybackStateReplaced()
        contentList = emptyList()
        composeParagraphPositions = emptyList()
        pageChanged = true
        prepareStartedAt = SystemClock.elapsedRealtime()
        prepareJob = lifecycleScope.launch(Main) {
            try {
                val prepared = withTimeout(PENDING_CHAPTER_TIMEOUT_MS) { bookSession.prepareChapter() }
                if (!isRun || generation != prepareGeneration ||
                    prepared.generation != bookSession.state.value.generation) return@launch
                prepareJob = null
                newReadAloudFromCompose(prepared)
            } catch (error: CancellationException) {
                if (generation == prepareGeneration && isRun &&
                    SystemClock.elapsedRealtime() - prepareStartedAt >= PENDING_CHAPTER_TIMEOUT_MS) {
                    pauseReadAloud()
                    toastOnUi("准备朗读章节超时，请重试")
                }
                throw error
            } catch (error: Exception) {
                if (generation == prepareGeneration && isRun) {
                    AppLog.put("启动朗读出错\n${error.localizedMessage}", error, true)
                    pauseReadAloud()
                }
            }
        }
    }

    protected fun preparePlayback() {
        if (prepareJob?.isActive == true || !isRun) return
        newReadAloud(!pause)
    }

    /**
     * Reader and background playback use the same parser-coordinate paragraph contract.
     * Preparation is bounded by PENDING_CHAPTER_TIMEOUT_MS and never switches the reader book.
     */
    private fun newReadAloudFromCompose(
        prepared: io.novelia.app.service.readaloud.ReadAloudBookSession.Snapshot,
    ) {
        val ra = prepared.data ?: return
        // 音频缓存文件名前缀用语音章原始标题（脱离中语音章 ≠ 阅读章，不能读桥字段）
        readAloudChapterTitle = prepared.rawTitle
        currentSpeechChapterTitle = readAloudChapterTitle
        composeReadAloudChapter = ra.chapterIndex
        playbackGeneration = prepared.generation
        // 全标点/空白段落与双语朗读语言过滤段落，与播放循环的 skip 规则一致，不进队列；
        // kept 与段落位置并行，朗读游标/翻页跟随以位置表（绝对坐标）为准，过滤不伤同步
        val languageMode = ReadAloudLanguagePolicy.bookLanguageMode(prepared.book)
        val languagePref = TtsReadLanguage.fromWire(ReadConfig.ttsReadLanguage)
        val kept = ra.paragraphs.filter { paragraph ->
            !paragraph.text.matches(AppPattern.notReadAloudRegex) &&
                    ReadAloudLanguagePolicy.shouldRead(paragraph.isSecondary, languageMode, languagePref)
        }
        if (kept.isEmpty()) {
            // 整章无可读段落（分隔章/全图章/整章被朗读语言过滤）：空队列交由章界推进。
            // 不能静默 return——TTS 语音停在哪章不动，Http 更会永久挂起（A5）
            AppLog.putDebug("朗读章节无可读段落，跳至下一章: " + ra.chapterIndex)
            composeParagraphPositions = emptyList()
            contentList = emptyList()
            nowSpeak = 0
            paragraphStartPos = 0
            onPlaybackStateReplaced()
            lifecycleScope.launch(Main) {
                if (prepared.generation == bookSession.state.value.generation && isRun) {
                    if (playWhenPrepared) completeCurrentChapter() else {
                        pageChanged = true
                        pauseReadAloud()
                    }
                }
            }
            return
        }
        composeParagraphPositions = kept.map { it.position }
        contentList = kept.map { it.text }
        // Explicit requests and retries retain their own cursor, not the visible reader's cursor.
        val consumeToLast = toLast
        toLast = false
        readAloudNumber = when {
            consumeToLast -> composeParagraphPositions.lastOrNull() ?: 0
            else -> prepared.position
        }.coerceAtLeast(0)
        updateProgressSnapshot(ra.chapterIndex, readAloudNumber)
        bookSession.updateProgress(readAloudNumber, ra.chapterIndex)
        // 章首起播先读章标题（对齐 View getNeedReadAloud 含标题的行为，清偿验收手册
        // 降级项「段落表不含章节标题」）：标题插在队首，位置表以正文首页起始（0）占位——
        // 朗读游标写回只到章内正文坐标，标题期间的 durChapterPos 保持章首即可。
        // 标题文本取语音章显示标题（脱离中语音章 ≠ 阅读章，桥字段是阅读章的）
        if (readAloudNumber <= 0) {
            val titleText = speakTitleText(
                prepared.displayTitle,
                languageMode,
                languagePref,
            )
            if (titleText.isNotBlank()) {
                composeParagraphPositions = listOf(0) + composeParagraphPositions
                contentList = listOf(titleText) + contentList
            }
        }
        // 定位到包含游标的段落（position 单调递增），段内偏移进 paragraphStartPos
        nowSpeak = kept.indexOfLast { it.position <= readAloudNumber }.coerceAtLeast(0)
        paragraphStartPos =
            (readAloudNumber - kept[nowSpeak].position).coerceAtLeast(0)
        // 游标落在被跳过段落区间（语言过滤/全标点段/语言切换重建）时，indexOfLast 停在
        // 更早的保留段、段内偏移超出段长——顺延到下一保留段起播，位置坐标系不变
        while (nowSpeak < contentList.lastIndex &&
            paragraphStartPos >= contentList[nowSpeak].length
        ) {
            nowSpeak++
            paragraphStartPos = 0
            composeParagraphPositions.getOrNull(nowSpeak)?.let { readAloudNumber = it }
        }
        if (nowSpeak in contentList.indices && paragraphStartPos >= contentList[nowSpeak].length) {
            // 剩余部分全为被过滤段落：置空队列走 play 的 nextChapter 路径
            nowSpeak = contentList.size
            paragraphStartPos = 0
        }
        onPlaybackStateReplaced()
        lifecycleScope.launch(Main) {
            if (prepared.generation != bookSession.state.value.generation || !isRun) return@launch
            syncReaderToPlayback()
            upMediaMetadata()
            if (playWhenPrepared) play() else {
                pageChanged = true
                pauseReadAloud()
            }
        }
    }

    /** 章标题按朗读语言过滤主辅行，标记字符不送引擎。 */
    private fun speakTitleText(
        title: String,
        languageMode: NoveliaWebLanguageMode?,
        languagePref: TtsReadLanguage,
    ): String {
        if (!title.contains(NOVELIA_SECONDARY_MARK) && !title.contains('\n')) return title
        return title.split('\n')
            .filter {
                ReadAloudLanguagePolicy.shouldRead(
                    it.startsWith(NOVELIA_SECONDARY_MARK),
                    languageMode,
                    languagePref,
                )
            }
            .joinToString(" ") { it.replace(NOVELIA_SECONDARY_MARK, "").trim() }
            .trim()
    }

    /**
     * Compose 门控下用朗读游标更新 durChapterPos（parser 空间）：R1 后该字段是
     * Compose State，写入即驱动画布翻页跟随与进度持久化（位置权威在本服务）。
     * [index] 为 contentList 下标——过 composesParagraphPositions 对齐（含被过滤段落）。
     * 脱离模式（用户翻页脱离跟随）不写 durChapterPos：页面留在用户位置，朗读只推进
     * 内部游标（companion currentProgress），恢复跟随（悬浮条/翻回朗读页）后续写自然恢复。
     */
    protected fun upComposeReadAloudPosFor(index: Int, offsetInParagraph: Int = 0) {
        val position = composeParagraphPositions.getOrNull(index) ?: return
        if (!isRun || !isPlaybackCurrent || composeReadAloudChapter != bookSession.chapterIndex) return
        updateProgressSnapshot(composeReadAloudChapter, position + offsetInParagraph)
        bookSession.updateProgress(currentProgress, composeReadAloudChapter)
        if (!followsReader()) return
        // 换章窗口期（durChapterIndex 已切、朗读段落表还是旧章）：旧回调不得写新章游标
        if (composeReadAloudChapter != ReadBook.durChapterIndex) return
        ReadBook.durChapterPos = (position + offsetInParagraph).coerceAtLeast(0)
    }

    private fun syncReaderToPlayback() {
        if (!followsReader()) return
        val current = bookSession.state.value
        ReadBook.composeReadAloudPosition = current.chapterIndex to current.position
        withSpeechNavigation {
            if (ReadBook.durChapterIndex != current.chapterIndex) {
                ReadBook.openChapter(current.chapterIndex, current.position)
            } else ReadBook.durChapterPos = current.position
        }
    }

    @SuppressLint("WakelockTimeout")
    open fun play() {
        if (stopRequested) return
        if (useWakeLock) {
            wakeLock.acquire()
            wifiLock?.acquire()
        }
        isRun = true
        pause = false
        // 后台听书计入阅读时长（上游 abd7723ee）：会话锚定 + 周期落库，
        // 离开阅读界面听书不再丢时长
        bookSession.upReadTime()
        needResumeOnAudioFocusGain = false
        needResumeOnCallStateIdle = false
        upReadAloudNotification()
        postEvent(EventBus.ALOUD_STATE, Status.PLAY)
    }

    /**
     * newReadAloud 整体替换本章播放状态(队列/游标/段落)后回调,
     * 引擎实现用它作废旧章节发言的迟到回调
     */
    protected open fun onPlaybackStateReplaced() {}

    /**
     * 朗读语言切换生效：按新偏好重建本章朗读队列（kept 过滤在 newReadAloud 内），
     * 以当前朗读游标（durChapterPos）重新对齐续读。暂停中同样重建，恢复时即用新队列。
     * 服务未运行时仅落存储，下次朗读自然生效。
     * 脱离/跨书时仍使用会话保留的语音章段落，不依赖可见阅读器缓存。
     */
    protected open fun onTtsReadLanguageChanged() {
        if (!isRun) return
        withSpeechNavigation { newReadAloud(play = !pause) }
    }

    abstract fun playStop()

    @CallSuper
    open fun pauseReadAloud(abandonFocus: Boolean = true) {
        playWhenPrepared = false
        bookSession.upReadTime()
        if (isPlaybackCurrent) bookSession.updateProgress(currentProgress, currentChapterIndex, force = true)
        bookSession.finishReadTime()
        if (useWakeLock) {
            wakeLock.release()
            wifiLock?.release()
        }
        pause = true
        if (abandonFocus) {
            abandonFocus()
        }
        upReadAloudNotification()
        upMediaSessionPlaybackState(PlaybackStateCompat.STATE_PAUSED)
        postEvent(EventBus.ALOUD_STATE, Status.PAUSE)
        doDs()
    }

    @SuppressLint("WakelockTimeout")
    @CallSuper
    open fun resumeReadAloud() {
        resumeReadAloudInternal()
    }

    private fun resumeReadAloudInternal() {
        playWhenPrepared = true
        pause = false
        bookSession.upReadTime()
        needResumeOnAudioFocusGain = false
        needResumeOnCallStateIdle = false
        upReadAloudNotification()
        upMediaSessionPlaybackState(PlaybackStateCompat.STATE_PLAYING)
        postEvent(EventBus.ALOUD_STATE, Status.PLAY)
    }

    abstract fun upSpeechRate(reset: Boolean = false)

    fun upTtsProgress(progress: Int) {
        if (!isRun || !isPlaybackCurrent) return
        val chapter = if (currentChapterIndex >= 0) currentChapterIndex else bookSession.chapterIndex
        updateProgressSnapshot(chapter, progress)
        bookSession.updateProgress(progress, chapter)
        if (!pause) bookSession.upReadTime()
        // 朗读位置状态源（脱离提示悬浮条 + 朗读段落高亮判定）
        if (bookSession.owns(ReadBook.book?.bookUrl)) {
            ReadBook.composeReadAloudPosition = chapter to progress.coerceAtLeast(0)
        }
        postEvent(EventBus.TTS_PROGRESS, progress)
    }

    private fun prevP() {
        val wasPlaying = !pause
        if (nowSpeak > 0) {
            playStop()
            do {
                nowSpeak--
                paragraphStartPos = 0
            } while (contentList[nowSpeak].matches(AppPattern.notReadAloudRegex))
            // 绝对位置表重算：length+1 累加在有过滤段/内联图/独立图段时单调漂移（A6）
            composeParagraphPositions.getOrNull(nowSpeak)?.let { readAloudNumber = it }
            upTtsProgress(readAloudNumber + 1)
            upMediaMetadata(showContent = true)
            if (wasPlaying) play() else pauseReadAloud()
        } else {
            toLast = true
            switchChapter(bookSession.chapterIndex - 1, !pause)
        }
    }

    private fun nextP() {
        val wasPlaying = !pause
        if (nowSpeak < contentList.size - 1) {
            playStop()
            paragraphStartPos = 0
            nowSpeak++
            composeParagraphPositions.getOrNull(nowSpeak)?.let { readAloudNumber = it }
            upTtsProgress(readAloudNumber + 1)
            upMediaMetadata(showContent = true)
            if (wasPlaying) play() else pauseReadAloud()
        } else {
            switchChapter(bookSession.chapterIndex + 1, wasPlaying)
        }
    }

    private fun setTimer(minute: Int) {
        chapterQuota = 0
        finishChapterIndex = null
        timeMinute = PlaybackTimer.normalize(minute)
        doDs()
    }

    private fun setTimerChapters(chapters: Int) {
        timeMinute = 0
        finishChapterIndex = null
        chapterQuota = PlaybackTimer.normalizeChapters(chapters)
        doDs()
    }

    private fun publishTimer() {
        _timerState.value = ReadAloudTimerState(timeMinute, chapterQuota, finishChapterIndex)
        postEvent(EventBus.READ_ALOUD_DS, timeMinute)
    }

    private fun addTimer() {
        setTimer(PlaybackTimer.addIncrement(timeMinute))
    }

    /**
     * 定时
     */
    @Synchronized
    private fun doDs() {
        // 无定时不起循环：旧实现 timeMinute=0 也每 60s 空转并重建通知，
        // 减成负数后 ==0 永不命中（上游 a5abae6e2）
        dsJob?.cancel()
        dsJob = null
        publishTimer()
        upReadAloudNotification()
        if (timeMinute <= PlaybackTimer.MIN_MINUTES) return
        dsJob = lifecycleScope.launch {
            while (isActive) {
                delay(60000)
                if (!pause) {
                    timeMinute = PlaybackTimer.normalize(timeMinute - 1)
                    if (timeMinute == PlaybackTimer.MIN_MINUTES) {
                        if (ReadTtsConfig.finishCurrentChapterAfterTimer) {
                            finishChapterIndex = bookSession.chapterIndex
                        } else {
                            stopReadAloudService()
                        }
                        publishTimer()
                        if (isRun) upReadAloudNotification()
                        break
                    }
                }
                publishTimer()
                upReadAloudNotification()
            }
        }
    }

    /**
     * 请求音频焦点
     * @return 音频焦点
     */
    fun requestFocus(): Boolean {
        if (ReadConfig.ignoreAudioFocus) {
            return true
        }
        val requestFocus = MediaHelp.requestFocus(mFocusRequest)
        if (!requestFocus) {
            pauseReadAloud(false)
        toastOnUi(R.string.audio_focus_not_acquired)
        }
        return requestFocus
    }

    /**
     * 放弃音频焦点
     */
    private fun abandonFocus() {
        AudioManagerCompat.abandonAudioFocusRequest(audioManager, mFocusRequest)
    }

    /**
     * 更新媒体状态
     */
    private fun upMediaSessionPlaybackState(state: Int) {
        val mediaSessionActions = readAloudMediaSessionActions(ReadConfig.mediaButtonPerNext)
        val playbackState = PlaybackStateCompat.Builder()
            .setActions(mediaSessionActions.playbackActions)
            .setState(state, nowSpeak.toLong(), 1f)
        mediaSessionActions.customActions.forEach {
            playbackState.addCustomAction(it.mediaAction, getString(it.labelRes), it.iconRes)
        }
        mediaSessionCompat.setPlaybackState(playbackState.build())
    }

    /**
     * 更新媒体元数据, 用于车机蓝牙显示
     * @param showContent 是否显示当前朗读内容作为歌词
     */
    internal fun upMediaMetadata(showContent: Boolean = false) {
        val currentContent = if (showContent && nowSpeak in contentList.indices) {
            contentList[nowSpeak]
        } else {
            null
        }
        val metadata = MediaMetadataCompat.Builder()
            .putBitmap(MediaMetadataCompat.METADATA_KEY_ART, cover)
            .putText(MediaMetadataCompat.METADATA_KEY_TITLE, bookSession.book?.name ?: "")
            .putText(
                MediaMetadataCompat.METADATA_KEY_ARTIST,
                bookSession.state.value.displayTitle
            )
            .putText(MediaMetadataCompat.METADATA_KEY_ALBUM, bookSession.book?.author ?: "")
            .putText(MediaMetadataCompat.METADATA_KEY_DISPLAY_SUBTITLE, currentContent ?: "")
            .build()
        mediaSessionCompat.setMetadata(metadata)
    }

    /**
     * 初始化MediaSession, 注册多媒体按钮
     */
    /**
     * 初始化MediaSession, 注册多媒体按钮
     */
    @SuppressLint("UnspecifiedImmutableFlag")
    private fun initMediaSession() {
        if (ReadConfig.systemMediaControlCompatibilityChange) {
            mediaSessionCompat.setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    resumeReadAloud()
                }

                override fun onPause() {
                    pauseReadAloud()
                }

                override fun onSkipToNext() {
                    if (ReadConfig.mediaButtonPerNext) {
                        nextChapter()
                    } else {
                        nextP()
                    }
                }

                override fun onSkipToPrevious() {
                    if (ReadConfig.mediaButtonPerNext) {
                        prevChapter()
                    } else {
                        prevP()
                    }
                }

                override fun onFastForward() {
                    if (!ReadConfig.mediaButtonPerNext) nextP()
                }

                override fun onRewind() {
                    if (!ReadConfig.mediaButtonPerNext) prevP()
                }

                override fun onStop() {
                    stopReadAloudService()
                }

                override fun onCustomAction(action: String, extras: Bundle?) {
                    when (action) {
                        ACTION_PREV_SENTENCE -> onRewind()
                        ACTION_NEXT_SENTENCE -> onFastForward()
                        "ACTION_ADD_TIMER" -> addTimer()
                    }
                }

                override fun onMediaButtonEvent(mediaButtonEvent: Intent): Boolean {
                    return MediaButtonReceiver.handleIntent(
                        this@BaseReadAloudService, mediaButtonEvent
                    )
                }
            })
        } else {
            mediaSessionCompat.setCallback(object : MediaSessionCompat.Callback() {
                override fun onMediaButtonEvent(mediaButtonEvent: Intent): Boolean {
                    return MediaButtonReceiver.handleIntent(
                        this@BaseReadAloudService, mediaButtonEvent
                    )
                }
            })
        }
    }

    /**
     * 注册多媒体按钮监听
     */
    private fun initBroadcastReceiver() {
        val intentFilter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        registerReceiver(broadcastReceiver, intentFilter)
    }

    /**
     * 音频焦点变化
     */
    override fun onAudioFocusChange(focusChange: Int) {
        if (ReadConfig.ignoreAudioFocus) {
            AppLog.put("忽略音频焦点处理(TTS)")
            return
        }
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (needResumeOnAudioFocusGain) {
                    AppLog.put("音频焦点获得,继续朗读")
                    resumeReadAloud()
                } else {
                    AppLog.put("音频焦点获得")
                }
            }

            AudioManager.AUDIOFOCUS_LOSS -> {
                AppLog.put("音频焦点丢失,暂停朗读")
                pauseReadAloud()
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                AppLog.put("音频焦点暂时丢失并会很快再次获得,暂停朗读")
                if (!pause) {
                    needResumeOnAudioFocusGain = true
                    pauseReadAloud(false)
                }
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                // 短暂丢失焦点，这种情况是被其他应用申请了短暂的焦点希望其他声音能压低音量（或者关闭声音）凸显这个声音（比如短信提示音），
                AppLog.put("音频焦点短暂丢失,不做处理")
            }
        }
    }

    private fun upReadAloudNotification() {
        upNotificationJob = execute {
            try {
                val notification = createNotification()
                notificationManager.notify(NotificationId.ReadAloudService, notification.build())
            } catch (e: Exception) {
                AppLog.put("创建朗读通知出错,${e.localizedMessage}", e, true)
            }
        }
    }

    private fun choiceMediaStyle(): androidx.media.app.NotificationCompat.MediaStyle {
        val mediaStyle = androidx.media.app.NotificationCompat.MediaStyle()
            .setShowActionsInCompactView(1, 2, 4)
        if (ReadConfig.systemMediaControlCompatibilityChange) {
            //fix #4090 android 14 can not show play control in lock screen
            mediaStyle.setMediaSession(mediaSessionCompat.sessionToken)
        }
        return mediaStyle
    }

    private fun createNotification(): NotificationCompat.Builder {
        var nTitle: String = when {
            pause -> getString(R.string.read_aloud_pause)
            chapterQuota > 0 -> getString(R.string.read_aloud_timer_chapters, chapterQuota)
            finishChapterIndex != null -> getString(R.string.read_aloud_timer_finishing)
            timeMinute > 0 -> getString(
                R.string.read_aloud_timer,
                timeMinute
            )

            else -> getString(R.string.read_aloud_t)
        }
        nTitle += ": ${bookSession.book?.name}"
        // C4 下 curTextChapter 恒 null：回落语音章原始标题（脱离中语音章 ≠ 阅读章，
        // 不能用 composeChapterTitle 桥字段——那是阅读章的）
        var nSubtitle = bookSession.state.value.displayTitle.ifBlank { readAloudChapterTitle }
        if (nSubtitle.isBlank())
            nSubtitle = getString(R.string.read_aloud_s)
        val builder = NotificationCompat
            .Builder(this, AppConst.channelIdReadAloud)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setSmallIcon(R.drawable.ic_volume_up)
            .setSubText(getString(R.string.read_aloud))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentTitle(nTitle)
            .setContentText(nSubtitle)
            .setContentIntent(
                activityPendingIntent(
                    io.novelia.app.ui.main.MainIntent.createReadAloudPlayerIntent(this)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    "activity"
                )
            )
            .setVibrate(null)
            .setSound(null)
            .setLights(0, 0, 0)
        builder.setLargeIcon(cover)
        // 按钮定义：上一句/上一章、播放、停止、下一句/下一章、定时
        val previousSkip = readAloudSkipAction(
            forward = false,
            navigateByChapter = ReadConfig.mediaButtonPerNext,
        )
        val nextSkip = readAloudSkipAction(
            forward = true,
            navigateByChapter = ReadConfig.mediaButtonPerNext,
        )
        builder.addAction(
            previousSkip.iconRes,
            getString(previousSkip.labelRes),
            aloudServicePendingIntent(previousSkip.intentAction)
        )
        if (pause) {
            builder.addAction(
                R.drawable.ic_play,
                getString(R.string.resume),
                aloudServicePendingIntent(IntentAction.resume)
            )
        } else {
            builder.addAction(
                R.drawable.ic_pause,
                getString(R.string.pause),
                aloudServicePendingIntent(IntentAction.pause)
            )
        }
        builder.addAction(
            R.drawable.ic_stop_black_24dp,
            getString(R.string.stop),
            aloudServicePendingIntent(IntentAction.stop)
        )
        builder.addAction(
            nextSkip.iconRes,
            getString(nextSkip.labelRes),
            aloudServicePendingIntent(nextSkip.intentAction)
        )
        builder.addAction(
            R.drawable.ic_time_add_24dp,
            getString(R.string.set_timer),
            aloudServicePendingIntent(IntentAction.addTimer)
        )
        builder.setStyle(choiceMediaStyle())
        return builder
    }

    /**
     * 更新通知
     */
    override fun startForegroundNotification() {
        try {
            val notification = createNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NotificationId.ReadAloudService,
                    notification.build(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(NotificationId.ReadAloudService, notification.build())
            }
        } catch (e: Exception) {
            AppLog.put("创建朗读通知出错,${e.localizedMessage}", e, true)
            //创建通知出错不结束服务就会崩溃,服务必须绑定通知
            stopReadAloudService()
        }
    }

    abstract fun aloudServicePendingIntent(actionStr: String): PendingIntent?

    open fun prevChapter() {
        toLast = false
        switchChapter(bookSession.chapterIndex - 1, !pause)
    }

    open fun nextChapter() {
        bookSession.upReadTime()
        AppLog.putDebug("朗读结束跳转下一章并朗读")
        switchChapter(bookSession.chapterIndex + 1, !pause)
    }

    /** Only engine completion consumes a quota; repeated/late callbacks are ignored. */
    protected fun completeCurrentChapter() {
        val snapshot = bookSession.state.value
        if (!isRun || pause || !isPlaybackCurrent || completedGeneration == snapshot.generation) return
        completedGeneration = snapshot.generation
        if (chapterQuota > 0) chapterQuota--
        val stopAtEnd = finishChapterIndex == snapshot.chapterIndex ||
            (_timerState.value.chapters > 0 && chapterQuota == 0)
        if (stopAtEnd) {
            requestStop()
            val end = (snapshot.chapterLength - 1).coerceAtLeast(0)
            updateProgressSnapshot(snapshot.chapterIndex, end)
            bookSession.updateProgress(end, snapshot.chapterIndex, force = true)
            if (followsReader() && ReadBook.durChapterIndex == snapshot.chapterIndex) {
                withSpeechNavigation { ReadBook.durChapterPos = end }
            }
            finishChapterIndex = null
            publishTimer()
            playStop()
            onPlaybackStateReplaced()
            stopSelf()
        } else {
            publishTimer()
            nextChapter()
        }
    }

    private fun switchChapter(index: Int, play: Boolean) {
        if (index < 0 || !isRun) return
        if (index != bookSession.chapterIndex) finishChapterIndex = null
        publishTimer()
        if (isPlaybackCurrent) bookSession.updateProgress(currentProgress, currentChapterIndex, force = true)
        val generation = ++prepareGeneration
        prepareJob?.cancel()
        playbackGeneration = -1L
        playStop()
        onPlaybackStateReplaced()
        playWhenPrepared = play
        val snapshot = bookSession.state.value
        prepareJob = lifecycleScope.launch(Main) {
            val exists = kotlinx.coroutines.withContext(IO) {
                appDb.bookChapterDao.getChapter(snapshot.book?.bookUrl.orEmpty(), index) != null
            }
            if (generation != prepareGeneration || !isRun ||
                snapshot.generation != bookSession.state.value.generation) return@launch
            if (!exists) {
                stopReadAloudService()
            } else {
                bookSession.selectChapter(index)
                contentList = emptyList()
                // Do not cancel the job whose continuation is starting the next preparation.
                prepareJob = null
                newReadAloud(playWhenPrepared)
            }
        }
    }

    private fun initPhoneStateListener() {
        val needRegister = ReadConfig.ignoreAudioFocus && ReadConfig.pauseReadAloudWhilePhoneCalls
        if (needRegister && registeredPhoneStateListener) {
            return
        }
        if (needRegister) {
            registerPhoneStateListener(phoneStateListener)
        } else {
            unregisterPhoneStateListener(phoneStateListener)
        }
    }

    private fun unregisterPhoneStateListener(l: PhoneStateListener) {
        if (registeredPhoneStateListener) {
            withReadPhoneStatePermission {
                telephonyManager.listen(l, PhoneStateListener.LISTEN_NONE)
                registeredPhoneStateListener = false
            }
        }
    }

    private fun registerPhoneStateListener(l: PhoneStateListener) {
        withReadPhoneStatePermission {
            telephonyManager.listen(l, PhoneStateListener.LISTEN_CALL_STATE)
            registeredPhoneStateListener = true
        }
    }

    private fun withReadPhoneStatePermission(block: () -> Unit) {
        try {
            block.invoke()
        } catch (_: SecurityException) {
            PermissionsCompat.Builder()
                .addPermissions(Permissions.READ_PHONE_STATE)
                .rationale(R.string.read_aloud_read_phone_state_permission_rationale)
                .onGranted {
                    try {
                        block.invoke()
                    } catch (_: SecurityException) {
                        LogUtils.d(TAG, "Grant read phone state permission fail.")
                    }
                }
                .request()
        }
    }

    @Suppress("OVERRIDE_DEPRECATION")
    inner class ReadAloudPhoneStateListener : PhoneStateListener() {
        override fun onCallStateChanged(state: Int, phoneNumber: String?) {
            super.onCallStateChanged(state, phoneNumber)
            when (state) {
                TelephonyManager.CALL_STATE_IDLE -> {
                    if (needResumeOnCallStateIdle) {
                        AppLog.put("来电结束,继续朗读")
                        resumeReadAloud()
                    } else {
                        AppLog.put("来电结束")
                    }
                }

                TelephonyManager.CALL_STATE_RINGING -> {
                    if (!pause) {
                        AppLog.put("来电响铃,暂停朗读")
                        needResumeOnCallStateIdle = true
                        pauseReadAloud()
                    } else {
                        AppLog.put("来电响铃")
                    }
                }

                TelephonyManager.CALL_STATE_OFFHOOK -> {
                    AppLog.put("来电接听,不做处理")
                }
            }
        }
    }

}

