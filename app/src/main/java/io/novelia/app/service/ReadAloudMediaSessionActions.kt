@file:Suppress("DEPRECATION")
// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.service

import android.support.v4.media.session.PlaybackStateCompat
import io.novelia.app.R
import io.novelia.app.constant.IntentAction

/** 系统媒体卡片的自定义动作 ID；与通知 Intent action 分开，避免两套语义共用字符串。 */
internal const val ACTION_PREV_SENTENCE = "io.novelia.app.action.PREV_READ_ALOUD_SENTENCE"
internal const val ACTION_NEXT_SENTENCE = "io.novelia.app.action.NEXT_READ_ALOUD_SENTENCE"

/**
 * 通知按钮与系统媒体控件共用的上一/下一动作定义。
 *
 * 章节模式使用 SKIP_TO_PREVIOUS/SKIP_TO_NEXT，段落模式使用 REWIND/FAST_FORWARD。
 * 系统媒体卡片按 [ReadAloudSkipAction.playbackAction] 决定按钮语义，声明和实际执行
 * 必须保持同源，避免 Android 13+ 显示“下一章”却执行“下一句”。
 */
internal data class ReadAloudSkipAction(
    val intentAction: String,
    val iconRes: Int,
    val labelRes: Int,
    val playbackAction: Long,
    /** 仅段落模式发布到系统媒体卡片；章节模式不发布自定义动作。 */
    val mediaAction: String = intentAction,
)

internal fun readAloudSkipAction(
    forward: Boolean,
    navigateByChapter: Boolean,
): ReadAloudSkipAction =
    if (navigateByChapter) {
        ReadAloudSkipAction(
            intentAction = if (forward) IntentAction.next else IntentAction.prev,
            iconRes = if (forward) R.drawable.ic_skip_next else R.drawable.ic_skip_previous,
            labelRes = if (forward) R.string.next_chapter else R.string.previous_chapter,
            playbackAction = if (forward) {
                PlaybackStateCompat.ACTION_SKIP_TO_NEXT
            } else {
                PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
            },
        )
    } else {
        ReadAloudSkipAction(
            intentAction = if (forward) IntentAction.nextParagraph else IntentAction.prevParagraph,
            iconRes = if (forward) R.drawable.ic_fast_forward else R.drawable.ic_fast_rewind,
            labelRes = if (forward) R.string.next_sentence else R.string.prev_sentence,
            playbackAction = if (forward) {
                PlaybackStateCompat.ACTION_FAST_FORWARD
            } else {
                PlaybackStateCompat.ACTION_REWIND
            },
            mediaAction = if (forward) ACTION_NEXT_SENTENCE else ACTION_PREV_SENTENCE,
        )
    }

/**
 * 朗读媒体会话的固定动作。系统按 actions 绘制卡片按钮，段落模式不能声明 SKIP_TO_*，
 * 上一/下一由 [readAloudMediaSessionActions] 按当前模式补充。
 */
private val READ_ALOUD_MEDIA_SESSION_BASE_ACTIONS =
    PlaybackStateCompat.ACTION_PLAY or
        PlaybackStateCompat.ACTION_PAUSE or
        PlaybackStateCompat.ACTION_PLAY_PAUSE or
        PlaybackStateCompat.ACTION_STOP or
        PlaybackStateCompat.ACTION_SEEK_TO

/** 一次媒体状态发布使用的标准动作与自定义动作。 */
internal data class ReadAloudMediaSessionActions(
    val playbackActions: Long,
    val customActions: List<ReadAloudSkipAction>,
)

internal fun readAloudMediaSessionActions(
    navigateByChapter: Boolean,
): ReadAloudMediaSessionActions {
    val previous = readAloudSkipAction(forward = false, navigateByChapter = navigateByChapter)
    val next = readAloudSkipAction(forward = true, navigateByChapter = navigateByChapter)
    return ReadAloudMediaSessionActions(
        playbackActions = READ_ALOUD_MEDIA_SESSION_BASE_ACTIONS or
            previous.playbackAction or next.playbackAction,
        customActions = if (navigateByChapter) emptyList() else listOf(previous, next),
    )
}
