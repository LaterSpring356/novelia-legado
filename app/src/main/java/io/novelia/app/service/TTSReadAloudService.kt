package io.novelia.app.service

import android.app.PendingIntent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.lifecycleScope
import io.novelia.app.R
import io.novelia.app.constant.AppConst
import io.novelia.app.constant.AppLog
import io.novelia.app.feature.reader.core.readaloud.isBlankReadAloudUnit
import io.novelia.app.help.MediaHelp
import io.novelia.app.help.config.AppConfig
import io.novelia.app.help.coroutine.Coroutine
import io.novelia.app.lib.dialogs.SelectItem
import io.novelia.app.help.readaloud.effect.VoiceEffectAudio
import io.novelia.app.help.readaloud.effect.VoiceEffectStore
import io.novelia.app.help.readaloud.playback.PlaybackSpeedLimits
import io.novelia.app.model.ReadAloud
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.utils.GSON
import io.novelia.app.utils.LogUtils
import io.novelia.app.utils.fromJsonObject
import io.novelia.app.utils.servicePendingIntent
import io.novelia.app.utils.toastOnUi

/**
 * 本地朗读
 */
class TTSReadAloudService : BaseReadAloudService(), TextToSpeech.OnInitListener {

    private var textToSpeech: TextToSpeech? = null
    private var ttsInitFinish = false
    private var initEngine: String? = null
    private var activeEngine = ""
    private var appliedSpeechRate = 1f
    private val currentSpeechRate: Float
        get() = if (ReadConfig.ttsFollowSys) 1f else (ReadConfig.ttsSpeechRate + 5) / 10f
    private val ttsCallbackHandler = Handler(Looper.getMainLooper())
    private val ttsUtteranceListener = TTSUtteranceListener()
    private var speakJob: Coroutine<*>? = null

    /** 引擎已经排入、尚未回调收尾的句子（包含正在播放的一句）。 */
    private val speechWindow = SystemTtsSpeechWindow(SPEECH_WINDOW_DEPTH)

    /** 引擎已经报完、但朗读游标还没走到的句子；预取时可能领先于游标。 */
    private val completedAhead = mutableSetOf<Int>()

    /** utteranceId → 该句送入引擎时的段内起点，用于还原进度和半句续念。 */
    private val cueProgress = mutableMapOf<String, SpeechCueProgress>()

    /** 播放会话号: 每次真正发声、停止、暂停、清理或整体换章时递增, 用于拒收旧会话的回调 */
    @Volatile
    private var speakSession = 0
    private val TAG = "TTSReadAloudService"

    override fun onCreate() {
        super.onCreate()
        initTts()
    }

    override fun onDestroy() {
        super.onDestroy()
        clearTTS()
    }

    @Synchronized
    private fun initTts() {
        ttsInitFinish = false
        val engine = GSON.fromJsonObject<SelectItem<String>>(ReadAloud.ttsEngine).getOrNull()?.value
        initEngine = ReadAloud.ttsEngine
        activeEngine = engine.orEmpty()
        appliedSpeechRate = currentSpeechRate
        LogUtils.d(TAG, "initTts engine:$engine")
        textToSpeech = if (engine.isNullOrBlank()) {
            TextToSpeech(this, this)
        } else {
            TextToSpeech(this, this, engine)
        }
    }

    @Synchronized
    fun clearTTS() {
        speakSession++
        speakJob?.cancel()
        resetSpeechTracking()
        textToSpeech?.runCatching {
            stop()
            shutdown()
        }
        textToSpeech = null
        ttsInitFinish = false
        activeEngine = ""
        appliedSpeechRate = 1f
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            textToSpeech?.let {
                it.setOnUtteranceProgressListener(ttsUtteranceListener)
                ttsInitFinish = true
                // 上游 140569b91cb0：setSpeechRate 必须在引擎初始化成功之后才生效，
                // 在 initTts 里同步调用会被引擎忽略，表现为冷启动用系统默认语速。
                upSpeechRate()
                if (!pause) play()
            }
        } else {
            toastOnUi(R.string.tts_init_failed)
        }
    }

    @Synchronized
    override fun play() {
        playInternal(continuesCurrentSpeech = false)
    }

    /**
     * 起播、恢复、跳段使用 FLUSH；上一句自然收尾后的逐句接播使用 ADD。
     *
     * 引擎可能先报 onDone、后播完缓冲音频，接播若 FLUSH 会吞掉前一句尾巴。
     */
    @Synchronized
    private fun playInternal(continuesCurrentSpeech: Boolean) {
        if (isPreparing || !isRun) return
        if (!ttsInitFinish) return
        if (!requestFocus()) return
        if (contentList.isEmpty() || !isPlaybackCurrent) {
            AppLog.putDebug("朗读列表为空")
            preparePlayback()
            return
        }
        val tts = textToSpeech ?: return
        super.play()
        if (!continuesCurrentSpeech) {
            MediaHelp.playSilentSound(this@TTSReadAloudService)
        }
        val session = ++speakSession
        speakJob?.cancel()
        resetSpeechTracking()
        speakJob = execute {
            speakCurrentCue(tts, session, continuesCurrentSpeech)
        }.onError {
            AppLog.put("tts朗读出错\n${it.localizedMessage}", it, true)
        }
    }

    @Synchronized
    private fun speakCurrentCue(
        tts: TextToSpeech,
        session: Int,
        continuesCurrentSpeech: Boolean,
    ) {
        if (session != speakSession || !isRun || !isPlaybackCurrent || pause) return

        // BaseReadAloudService 已过滤常见空段；这里兜底处理绕过过滤的测试/旧数据。
        while (nowSpeak in contentList.indices &&
            contentList[nowSpeak].isBlankReadAloudUnit()
        ) {
            if (!nextParagraph()) return
        }
        val cue = nowSpeak
        if (cue !in contentList.indices) {
            nextChapter()
            return
        }

        val storedStart = paragraphStartPos.coerceIn(0, contentList[cue].length)
        val text = contentList[cue].substring(storedStart)
        if (text.isBlank()) {
            if (!nextParagraph()) return
            speakCurrentCue(tts, session, continuesCurrentSpeech)
            return
        }

        val utteranceId = ttsUtteranceId(AppConst.APP_TAG, session, cue)
        cueProgress[utteranceId] = SpeechCueProgress(storedStart)
        speechWindow.reset(session)
        speechWindow.add(cue)
        val queueMode = if (continuesCurrentSpeech && storedStart == 0) {
            TextToSpeech.QUEUE_ADD
        } else {
            TextToSpeech.QUEUE_FLUSH
        }
        val result = tts.runCatching {
            speak(text, queueMode, null, utteranceId)
        }.getOrElse {
            AppLog.put("tts出错\n${it.localizedMessage}", it, true)
            TextToSpeech.ERROR
        }
        if (result == TextToSpeech.ERROR) {
            AppLog.put("tts出错 尝试重新初始化")
            clearTTS()
            initTts()
            return
        }
        fillSpeechWindow(session)
    }

    /**
     * 只预取与当前引擎状态一致的后续句子。窗口封顶后，等回调消费再补队尾。
     *
     * 本地独立朗读没有角色音色路由，所有句子共享本次会话的引擎与语速；一旦会话、
     * 引擎或语速变化，窗口立即失效，不会把旧状态的句子接进新会话。
     */
    @Synchronized
    private fun fillSpeechWindow(session: Int) {
        if (!ttsInitFinish || !isRun || !isPlaybackCurrent || pause) return
        if (session != speakSession || speechWindow.session != session) return
        val tts = textToSpeech ?: return
        val applied = TtsSpeechState(activeEngine, appliedSpeechRate)
        val desired = TtsSpeechState(activeEngine, currentSpeechRate)
        if (!canPrefetchInSameEngineState(applied, desired)) return

        var cue = nowSpeak
        while (!speechWindow.isFull) {
            if (cue !in contentList.indices) break
            if (speechWindow.contains(cue) || cue in completedAhead) {
                cue++
                continue
            }
            val text = contentList[cue]
            if (text.isBlankReadAloudUnit()) break
            val utteranceId = ttsUtteranceId(AppConst.APP_TAG, session, cue)
            cueProgress[utteranceId] = SpeechCueProgress(0)
            speechWindow.add(cue)
            val result = tts.runCatching {
                speak(text, TextToSpeech.QUEUE_ADD, null, utteranceId)
            }.getOrElse {
                AppLog.put("tts预取出错\n${it.localizedMessage}", it)
                TextToSpeech.ERROR
            }
            if (result == TextToSpeech.ERROR) {
                speechWindow.complete(cue)
                cueProgress.remove(utteranceId)
                break
            }
            cue++
        }
    }

    private fun refillSpeechWindow() {
        val session = speakSession
        execute { fillSpeechWindow(session) }
    }

    private fun resetSpeechTracking() {
        speechWindow.clear()
        completedAhead.clear()
        cueProgress.clear()
    }

    /**
     * 把游标推到第一句尚未完成的朗读单元。
     *
     * 返回 false 表示本章已经结束并已触发换章；返回 true 时 [nowSpeak] 指向仍在
     * 引擎窗口里、或尚未提交的下一句。
     */
    private fun advancePastCompleted(): Boolean {
        while (nowSpeak in completedAhead) {
            completedAhead.remove(nowSpeak)
            if (!nextParagraph()) return false
        }
        return true
    }

    private fun nextParagraph(): Boolean {
        do {
            paragraphStartPos = 0
            nowSpeak++
            if (nowSpeak >= contentList.size) {
                nextChapter()
                return false
            }
        } while (contentList[nowSpeak].isBlankReadAloudUnit())
        // 绝对位置表重算：length+1 累加在有过滤段/内联图/独立图段时单调漂移（A6）
        composeParagraphPositions.getOrNull(nowSpeak)?.let { readAloudNumber = it }
        return true
    }

    override fun playStop() {
        speakSession++
        speakJob?.cancel()
        resetSpeechTracking()
        textToSpeech?.runCatching {
            stop()
        }
    }

    /**
     * 更新朗读速度
     */
    @Synchronized
    override fun upSpeechRate(reset: Boolean) {
        val preset = VoiceEffectStore.activePreset()
        textToSpeech?.setPitch(VoiceEffectAudio.pitchOf(preset))
        if (ReadConfig.ttsFollowSys) {
            if (preset != null) {
                val effectiveRate = VoiceEffectAudio.speedOf(
                    preset = preset,
                    base = 1f,
                    maxSpeed = PlaybackSpeedLimits.SYSTEM_TTS_MAX,
                )
                appliedSpeechRate = effectiveRate
                textToSpeech?.setSpeechRate(effectiveRate)
                if (reset && !pause) {
                    play()
                }
            } else {
                appliedSpeechRate = 1f
                if (reset) {
                    clearTTS()
                    initTts()
                }
            }
        } else {
            val baseRate = (ReadConfig.ttsSpeechRate + 5) / 10f
            val speechRate = VoiceEffectAudio.speedOf(
                preset = preset,
                base = baseRate,
                maxSpeed = PlaybackSpeedLimits.SYSTEM_TTS_MAX,
            )
            appliedSpeechRate = speechRate
            textToSpeech?.setSpeechRate(speechRate)
            if (reset && !pause) {
                play()
            }
        }
    }

    /**
     * 暂停朗读
     */
    @Synchronized
    override fun pauseReadAloud(abandonFocus: Boolean) {
        super.pauseReadAloud(abandonFocus)
        playStop()
    }

    @Synchronized
    override fun onPlaybackStateReplaced() {
        // 换章/重新定位后, 旧章节发言的迟到回调不得再改新队列状态
        speakSession++
        speakJob?.cancel()
        resetSpeechTracking()
    }

    /**
     * 朗读语言切换：语言槽换了系统 TTS 引擎时，重建队列后重初始化引擎
     * （onInit → play 用新引擎、新队列续读）；引擎未变则仅重建队列。
     */
    override fun onTtsReadLanguageChanged() {
        val engineChanged = ReadAloud.ttsEngine != initEngine
        super.onTtsReadLanguageChanged()
        if (engineChanged) {
            // 引擎槽热切换即时生效：重初始化后 onInit → play 用新引擎续读当前队列
            clearTTS()
            initTts()
        }
    }

    /**
     * 恢复朗读
     */
    @Synchronized
    override fun resumeReadAloud() {
        super.resumeReadAloud()
        play()
    }

    /** TTS binder 回调先回主线程，再与入队、停止、换章串行处理。 */
    private fun postTtsCallback(callback: () -> Unit) {
        ttsCallbackHandler.post {
            synchronized(this) { callback() }
        }
    }

    private fun liveCueOf(utteranceId: String?): Int? {
        if (!isRun || !isPlaybackCurrent) return null
        val cue = ttsCueIndex(AppConst.APP_TAG, speakSession, utteranceId) ?: return null
        return cue.takeIf { speechWindow.contains(it) }
    }

    /**
     * 朗读监听
     */
    private inner class TTSUtteranceListener : UtteranceProgressListener() {

        private val TAG = "TTSUtteranceListener"

        override fun onStart(s: String) = postTtsCallback {
            val cue = liveCueOf(s) ?: return@postTtsCallback
            // 预取句的 onStart 可能先于游标到达；只有当前句可以更新进度。
            if (cue != nowSpeak) return@postTtsCallback
            val startPos = cueProgress[s]?.startPos ?: paragraphStartPos
            LogUtils.d(TAG, "onStart nowSpeak:$nowSpeak pageIndex:$pageIndex utteranceId:$s")
            // C4 桥：朗读游标写 durChapterPos（Compose State）——画布翻页跟随 +
            // 进度持久化（位置权威在服务）；页翻越由画布位置跟随承接
            upComposeReadAloudPosFor(nowSpeak, startPos)
            upTtsProgress(readAloudNumber + 1)
            upMediaMetadata(showContent = true)
        }

        override fun onDone(s: String) = postTtsCallback {
            val cue = liveCueOf(s) ?: return@postTtsCallback
            LogUtils.d(TAG, "onDone utteranceId:$s")
            finishCue(cue, s)
        }

        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) =
            postTtsCallback {
                val cue = liveCueOf(utteranceId) ?: return@postTtsCallback
                if (cue != nowSpeak) return@postTtsCallback
                val progress = utteranceId?.let(cueProgress::get) ?: return@postTtsCallback
                paragraphStartPos = progress.startPos + start
                val msg =
                    "onRangeStart nowSpeak:$nowSpeak utteranceId:$utteranceId start:$start end:$end frame:$frame"
                LogUtils.d(TAG, msg)
                // C4 桥：句级游标同步（朗读到哪画布跟到哪）。段中恢复后的首段
                // paragraphStartPos 已含 utteranceStartPos 基准，传裸 start 会回退（A8）
                upComposeReadAloudPosFor(nowSpeak, paragraphStartPos)
            }

        override fun onError(utteranceId: String?, errorCode: Int) = postTtsCallback {
            val cue = liveCueOf(utteranceId) ?: return@postTtsCallback
            val id = utteranceId ?: return@postTtsCallback
            LogUtils.d(
                TAG,
                "onError nowSpeak:$nowSpeak pageIndex:$pageIndex utteranceId:$id errorCode:$errorCode"
            )
            finishCue(cue, id)
        }

        @Deprecated("Deprecated in Java")
        override fun onError(s: String) = postTtsCallback {
            val cue = liveCueOf(s) ?: return@postTtsCallback
            LogUtils.d(TAG, "onError nowSpeak:$nowSpeak pageIndex:$pageIndex s:$s")
            finishCue(cue, s)
        }

        /**
         * 一句收尾后的唯一出口。
         *
         * 窗口里还有预取句时只补队尾，不能重新 play：新的 play 会用 QUEUE_FLUSH
         * 冲掉已经排好的下一句。窗口为空时才走串行接播，并使用 QUEUE_ADD 保住尾音。
         */
        private fun finishCue(cue: Int, utteranceId: String) {
            if (!speechWindow.complete(cue)) return
            cueProgress.remove(utteranceId)
            completedAhead.add(cue)
            if (!advancePastCompleted()) return
            if (speechWindow.hasPending) {
                refillSpeechWindow()
                return
            }
            if (pause) return
            playInternal(continuesCurrentSpeech = true)
        }
    }

    override fun aloudServicePendingIntent(actionStr: String): PendingIntent? {
        return servicePendingIntent<TTSReadAloudService>(actionStr)
    }

}

/** 一句送入引擎时的段内起点；保留 per-utterance，预取中的后续句不会覆盖当前句。 */
private data class SpeechCueProgress(val startPos: Int)

/**
 * TTS 回调只回传 utteranceId, 播放会话号必须编码进 id,
 * 否则旧会话(暂停/停止/换章后迟到)的回调无法与当前队列区分
 */
internal fun ttsUtteranceId(appTag: String, session: Int, index: Int): String =
    "$appTag$session:$index"

internal fun ttsCueIndex(appTag: String, session: Int, utteranceId: String?): Int? {
    if (utteranceId == null) return null
    val prefix = "$appTag$session:"
    if (!utteranceId.startsWith(prefix)) return null
    return utteranceId.substring(prefix.length).toIntOrNull()
}

