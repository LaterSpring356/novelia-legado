package io.novelia.app.model

import android.content.Context
import android.content.Intent
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.IntentAction
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.HttpTTS
import io.novelia.app.domain.model.ReadAloudTimerState
import io.novelia.app.help.readaloud.playback.PlaybackSpeedLimits
import io.novelia.app.service.BaseReadAloudService
import io.novelia.app.service.HttpReadAloudService
import io.novelia.app.service.TTSReadAloudService
import io.novelia.app.service.readaloud.ReadAloudBookSession
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.utils.LogUtils
import io.novelia.app.utils.StringUtils
import io.novelia.app.utils.startForegroundServiceCompat
import io.novelia.app.utils.toastOnUi
import splitties.init.appCtx
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicLong

object ReadAloud {
    val bookSession = ReadAloudBookSession()
    private val requests = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val requestId = AtomicLong()
    private var startRequested = false
    private var timerForReplacement: ReadAloudTimerState? = null

    fun takeReplacementTimer(): ReadAloudTimerState? = timerForReplacement.also {
        timerForReplacement = null
    }
    @Volatile
    private var selectedAloudClass: Class<*>? = null
    private var aloudClass: Class<*>
        get() = selectedAloudClass ?: TTSReadAloudService::class.java
        set(value) {
            selectedAloudClass = value
        }

    @Volatile
    var httpTTS: HttpTTS? = null

    /**
     * 空闲态（朗读服务未运行）解析出的播放链路；`null` = 尚未解析完成。
     * 链路解析需查 Room 的 HTTP TTS 记录，放到后台协程执行，主线程只读 StateFlow。
     */
    private val idlePlaybackChain = MutableStateFlow<Boolean?>(null)

    /** `true` = ExoPlayer（HTTP TTS）链路，`false` = 系统 TTS 直读，`null` = 尚未解析完成。 */
    val idleExoPlayerChain = idlePlaybackChain.asStateFlow()

    private val chainResolver = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var chainResolveJob: Job? = null
    @Volatile
    private var chainRequestKey: String? = null

    /** HTTP read-aloud uses ExoPlayer; system TTS keeps the engine limit. */
    val maxPlaybackSpeed: Float
        get() {
            val usesExoPlayer = if (BaseReadAloudService.isRun) {
                aloudClass != TTSReadAloudService::class.java
            } else {
                // 解析完成前按 ExoPlayer 上限 8.0× 保守处理，避免虚标 8.5×
                idlePlaybackChain.value ?: true
            }
            return if (usesExoPlayer) PlaybackSpeedLimits.EXOPLAYER_MAX else PlaybackSpeedLimits.SYSTEM_TTS_MAX
        }

    /** 当前朗读服务类（对比语言切换后是否需要换服务实例用）。 */
    val currentClass: Class<*> get() = aloudClass

    /** 当前朗读链路是否持有 ExoPlayer 音频会话（可挂接混响/金属感等会话级 AudioEffect）。 */
    val supportsSessionAudioEffect: Boolean
        get() = currentClass != TTSReadAloudService::class.java

    /**
     * 当前生效引擎：按书语言模式 × 朗读语言偏好解析目标语言槽
     * （中文槽沿用历史 ttsEngine 键，日文槽为新增；书级覆盖优先于全局）。
     */
    val ttsEngine: String?
        get() = effectiveEngine(targetLang())

    /** 朗读语言偏好解析出的目标语言；非对照书为 null。 */
    private val engineBook: Book?
        get() = if (BaseReadAloudService.isAlive || startRequested) bookSession.book else ReadBook.book

    fun targetLang(book: Book? = engineBook): TtsLang? = ReadAloudLanguagePolicy.resolveTarget(
        ReadAloudLanguagePolicy.bookLanguageMode(book),
        TtsReadLanguage.fromWire(ReadConfig.ttsReadLanguage),
    )

    /** 语言槽是否配置了专属引擎（书级或全局）；未配置时切语言会沿用当前引擎。 */
    fun hasDedicatedEngine(lang: TtsLang): Boolean {
        val book = engineBook
        val bookSlot = if (lang == TtsLang.Jp) book?.getTtsEngineJp() else book?.getTtsEngine()
        return !bookSlot.isNullOrBlank() ||
                !(if (lang == TtsLang.Jp) ReadConfig.ttsEngineJp else ReadConfig.ttsEngine).isNullOrBlank()
    }

    /** 语言槽生效引擎：书级 → 全局槽 → 另一语言槽（沿用当前引擎兜底）。 */
    fun effectiveEngine(lang: TtsLang?, book: Book? = engineBook): String? {
        fun slot(lang: TtsLang): String? {
            val bookSlot = (if (lang == TtsLang.Jp) book?.getTtsEngineJp() else book?.getTtsEngine())
                ?.takeIf { it.isNotBlank() }
            val globalSlot = (if (lang == TtsLang.Jp) ReadConfig.ttsEngineJp else ReadConfig.ttsEngine)
                ?.takeIf { it.isNotBlank() }
            return bookSlot ?: globalSlot
        }
        return lang?.let { slot(it) ?: slot(it.other()) } ?: (slot(TtsLang.Zh) ?: slot(TtsLang.Jp))
    }

    /** 写全局语言槽引擎。 */
    fun setGlobalEngine(lang: TtsLang, value: String?) {
        if (lang == TtsLang.Jp) ReadConfig.ttsEngineJp = value else ReadConfig.ttsEngine = value
    }

    /** 写书级语言槽引擎覆盖。 */
    fun setBookEngine(lang: TtsLang, value: String?) {
        ReadBook.book?.let {
            if (lang == TtsLang.Jp) it.setTtsEngineJp(value) else it.setTtsEngine(value)
            bookSession.syncBookSettings(it)
        }
    }

    /** 清除所有槽位（全局 + 书级）上等于 [value] 的引擎引用。 */
    fun clearEngineRefs(value: String) {
        if (ReadConfig.ttsEngine == value) ReadConfig.ttsEngine = null
        if (ReadConfig.ttsEngineJp == value) ReadConfig.ttsEngineJp = null
        ReadBook.book?.let { book ->
            if (book.getTtsEngine() == value) book.setTtsEngine(null)
            if (book.getTtsEngineJp() == value) book.setTtsEngineJp(null)
        }
        bookSession.book?.let { book ->
            if (book.getTtsEngine() == value) book.setTtsEngine(null)
            if (book.getTtsEngineJp() == value) book.setTtsEngineJp(null)
        }
    }

    /**
     * 在后台解析一次空闲态播放链路；同一组输入只解析一次，可在主线程安全调用。
     * 朗读服务运行期间不解析：此时链路由已启动的服务类决定。
     */
    fun requestIdlePlaybackChainResolution(force: Boolean = false) {
        if (BaseReadAloudService.isRun) return
        val engine = ttsEngine
        val bookUrl = engineBook?.bookUrl.orEmpty()
        val key = "$bookUrl|$engine"
        if (!force && chainRequestKey == key && idlePlaybackChain.value != null) return
        chainRequestKey = key
        chainResolveJob?.cancel()
        chainResolveJob = chainResolver.launch {
            val resolved = resolveReadAloudClass(engine)
            if (chainRequestKey != key) return@launch
            selectedAloudClass = resolved
            publishIdleChainIfIdle()
        }
    }

    private fun publishIdleChainIfIdle() {
        if (!BaseReadAloudService.isRun) {
            idlePlaybackChain.value = aloudClass != TTSReadAloudService::class.java
        }
    }

    /** 解析朗读服务类；附带刷新 [httpTTS]（在线源按数值 id 解析）。 */
    fun resolveReadAloudClass(engineOverride: String? = ttsEngine): Class<*> {
        val engine = engineOverride
        httpTTS = null
        if (engine.isNullOrBlank()) {
            return TTSReadAloudService::class.java
        }
        if (StringUtils.isNumeric(engine)) {
            httpTTS = appDb.httpTTSDao.get(engine.toLong())
            if (httpTTS != null) {
                return HttpReadAloudService::class.java
            }
        }
        return TTSReadAloudService::class.java
    }

    fun upReadAloudClass() {
        if (BaseReadAloudService.isRun) {
            play(appCtx, play = !BaseReadAloudService.pause, fromReader = false, replaceService = true)
        } else if (!BaseReadAloudService.isAlive) {
            chainRequestKey = null
            requestIdlePlaybackChainResolution(force = true)
        }
    }

    fun play(
        context: Context,
        play: Boolean = true,
        pageIndex: Int = ReadBook.durPageIndex,
        startPos: Int = 0,
        fromReader: Boolean = true,
        replaceService: Boolean = false,
    ) {
        val request = if (fromReader) {
            ReadAloudBookSession.captureReader(if (startPos > 0) startPos else ReadBook.durChapterPos)
        } else bookSession.state.value
        val book = request?.book ?: return
        val id = requestId.incrementAndGet()
        val application = context.applicationContext
        requests.launch {
            if (id != requestId.get()) return@launch
            if ((BaseReadAloudService.isAlive || startRequested) &&
                (replaceService || !BaseReadAloudService.isRun || !bookSession.owns(book.bookUrl))) {
                timerForReplacement = if (replaceService && bookSession.owns(book.bookUrl)) {
                    timerForReplacement ?: BaseReadAloudService.timerState.value
                } else null
                stopRunning(application)
                val stopped = withTimeoutOrNull(5_000L) {
                    while (BaseReadAloudService.isAlive) delay(20)
                    true
                }
                if (stopped == null) {
                    timerForReplacement = null
                    application.toastOnUi("旧朗读服务尚未退出，请稍后重试")
                    return@launch
                }
            }
            if (id != requestId.get()) return@launch
            bookSession.adopt(request)
            if (!BaseReadAloudService.isAlive) {
                startRequested = true
                val engine = ttsEngine
                val resolved = withContext(Dispatchers.IO) { resolveReadAloudClass(engine) }
                if (id != requestId.get()) return@launch
                aloudClass = resolved
                idlePlaybackChain.value = resolved != TTSReadAloudService::class.java
            }
            startPlayback(application, play, pageIndex, id)
        }
    }

    private fun startPlayback(context: Context, play: Boolean, pageIndex: Int, id: Long) {
        val intent = Intent(context, aloudClass)
        intent.action = IntentAction.play
        intent.putExtra("play", play)
        intent.putExtra("pageIndex", pageIndex)
        intent.putExtra("requestId", id)
        intent.putExtra("sessionGeneration", bookSession.state.value.generation)
        LogUtils.d("ReadAloud", intent.toString())
        startServiceIntent(context, intent, "启动朗读服务")
    }

    fun playByEventBus(
        play: Boolean = true,
        pageIndex: Int = ReadBook.durPageIndex,
        startPos: Int = 0
    ) {
        play(appCtx, play, pageIndex, startPos)
    }

    fun acceptsRequest(id: Long): Boolean = id == requestId.get()

    fun onServiceCreated() { startRequested = false }

    fun selectChapter(context: Context, index: Int) {
        if (!BaseReadAloudService.isRun) return
        startServiceIntent(context, Intent(context, aloudClass).apply {
            action = IntentAction.play
            putExtra("chapterIndex", index)
            putExtra("play", !BaseReadAloudService.pause)
            putExtra("sessionGeneration", bookSession.state.value.generation)
        }, "切换朗读章节")
    }

    /** Parser-coordinate seek; never captures or navigates the visible reader. */
    fun seek(context: Context, position: Int, generation: Long) {
        if (!BaseReadAloudService.isRun || generation != bookSession.state.value.generation) return
        startServiceIntent(context, Intent(context, aloudClass).apply {
            action = IntentAction.seekReadAloud
            putExtra("position", position)
            putExtra("sessionGeneration", generation)
        }, "定位朗读")
    }

    fun pause(context: Context) {
        if (BaseReadAloudService.isRun) {
            val intent = Intent(context, aloudClass)
            intent.action = IntentAction.pause
            startServiceIntent(context, intent, "暂停朗读")
        }
    }

    fun resume(context: Context) {
        if (BaseReadAloudService.isRun) {
            val intent = Intent(context, aloudClass)
            intent.action = IntentAction.resume
            startServiceIntent(context, intent, "恢复朗读")
        }
    }

    fun stop(context: Context) {
        requestId.incrementAndGet()
        timerForReplacement = null
        stopRunning(context)
    }

    private fun stopRunning(context: Context) {
        if (BaseReadAloudService.isRun || BaseReadAloudService.isAlive || startRequested) {
            BaseReadAloudService.requestStop()
            // 停止已运行的服务绝不能再发前台启动请求（上游 bfa55b6a24）：
            // 上次 start 尚在 pending 时，stop 动作可能让服务在调用 startForeground()
            // 之前就被 finish，Android 12+ 直接崩溃（ForegroundServiceDidNotStartInTime）。
            context.stopService(Intent(context, aloudClass))
            startRequested = false
        }
    }

    fun prevParagraph(context: Context) {
        if (BaseReadAloudService.isRun) {
            val intent = Intent(context, aloudClass)
            intent.action = IntentAction.prevParagraph
            startServiceIntent(context, intent, "上一段")
        }
    }

    fun nextParagraph(context: Context) {
        if (BaseReadAloudService.isRun) {
            val intent = Intent(context, aloudClass)
            intent.action = IntentAction.nextParagraph
            startServiceIntent(context, intent, "下一段")
        }
    }

    fun upTtsSpeechRate(context: Context) {
        if (BaseReadAloudService.isRun) {
            val intent = Intent(context, aloudClass)
            intent.action = IntentAction.upTtsSpeechRate
            startServiceIntent(context, intent, "更新语速")
        }
    }

    fun setTimer(context: Context, minute: Int) {
        io.novelia.app.ui.config.readConfig.ReadTtsConfig.readAloudTimerMode = "minute"
        if (BaseReadAloudService.isRun) {
            val intent = Intent(context, aloudClass)
            intent.action = IntentAction.setTimer
            intent.putExtra("minute", minute)
            startServiceIntent(context, intent, "设置朗读定时")
        }
    }

    fun setChapterTimer(context: Context, chapters: Int) {
        if (!BaseReadAloudService.isRun) return
        startServiceIntent(context, Intent(context, aloudClass).apply {
            action = IntentAction.setTimerChapters
            putExtra("chapters", chapters)
        }, "设置朗读章节定时")
    }

    private fun startServiceIntent(context: Context, intent: Intent, label: String) {
        if (BaseReadAloudService.isRun && !intent.hasExtra("sessionGeneration")) {
            intent.putExtra("sessionGeneration", bookSession.state.value.generation)
        }
        try {
            if (BaseReadAloudService.isRun) {
                context.startService(intent)
            } else {
                context.startForegroundServiceCompat(intent)
            }
        } catch (e: Exception) {
            startRequested = false
            val msg = "${label}出错\n${e.localizedMessage}"
            AppLog.put(msg, e)
            context.toastOnUi(msg)
        }
    }

}

