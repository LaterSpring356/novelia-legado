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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    private var aloudClass: Class<*> = getReadAloudClass()
    var httpTTS: HttpTTS? = null

    /** HTTP read-aloud uses ExoPlayer; system TTS keeps the engine limit. */
    val maxPlaybackSpeed: Float
        get() = if (httpTTS != null) PlaybackSpeedLimits.EXOPLAYER_MAX else PlaybackSpeedLimits.SYSTEM_TTS_MAX

    /** 当前朗读服务类（对比语言切换后是否需要换服务实例用）。 */
    val currentClass: Class<*> get() = aloudClass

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

    private fun getReadAloudClass(): Class<*> = resolveReadAloudClass()

    /** 解析朗读服务类；附带刷新 [httpTTS]（在线源按数值 id 解析）。 */
    fun resolveReadAloudClass(): Class<*> {
        val ttsEngine = ttsEngine
        httpTTS = null
        if (ttsEngine.isNullOrBlank()) {
            return TTSReadAloudService::class.java
        }
        if (StringUtils.isNumeric(ttsEngine)) {
            httpTTS = appDb.httpTTSDao.get(ttsEngine.toLong())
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
            aloudClass = resolveReadAloudClass()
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
            if (!BaseReadAloudService.isAlive) aloudClass = resolveReadAloudClassForSession()
            startPlayback(application, play, pageIndex, id)
        }
    }

    private fun resolveReadAloudClassForSession(): Class<*> {
        startRequested = true
        return resolveReadAloudClass()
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

