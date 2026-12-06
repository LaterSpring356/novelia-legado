package io.novelia.app.service

import kotlin.math.abs

/** 同时留在系统 TTS 引擎里的朗读句上限（包含正在播放的一句）。 */
internal const val SPEECH_WINDOW_DEPTH = 3

private const val SPEECH_STATE_EPSILON = 0.001f

/** 本地朗读没有角色音色队列；引擎与语速是唯一会变化的引擎级状态。 */
internal data class TtsSpeechState(
    val engineId: String,
    val rate: Float,
)

internal fun canPrefetchInSameEngineState(
    applied: TtsSpeechState,
    next: TtsSpeechState,
): Boolean = applied.engineId == next.engineId &&
    abs(applied.rate - next.rate) < SPEECH_STATE_EPSILON

/**
 * 已送进引擎、尚未收到 onDone/onError 的句子。
 *
 * 只存段落下标；文本和段内偏移由服务按 utteranceId 另存。填充在 IO 上进行，
 * 消费在 TTS 回调线程上进入主线程队列，因此每个方法都自带锁。
 */
internal class SystemTtsSpeechWindow(private val capacity: Int = SPEECH_WINDOW_DEPTH) {

    private val queued = LinkedHashSet<Int>()

    /** 当前播放会话号；换会话后旧窗口里的句子一律作废。 */
    var session: Int = Int.MIN_VALUE
        private set

    @get:Synchronized
    val size: Int
        get() = queued.size

    @get:Synchronized
    val isFull: Boolean
        get() = queued.size >= capacity

    @get:Synchronized
    val hasPending: Boolean
        get() = queued.isNotEmpty()

    @Synchronized
    fun reset(session: Int) {
        this.session = session
        queued.clear()
    }

    @Synchronized
    fun clear() {
        session = Int.MIN_VALUE
        queued.clear()
    }

    @Synchronized
    fun contains(cueIndex: Int): Boolean = queued.contains(cueIndex)

    @Synchronized
    fun add(cueIndex: Int) {
        queued.add(cueIndex)
    }

    /** 返回 false 表示这句已经消费过，用于忽略引擎的重复回调。 */
    @Synchronized
    fun complete(cueIndex: Int): Boolean = queued.remove(cueIndex)
}
