package io.novelia.app.ui.config.readConfig

import io.novelia.app.constant.PreferKey
import io.novelia.app.model.TtsReadLanguage
import io.novelia.app.ui.config.prefDelegate

/**
 * TTS/朗读/音频相关配置
 *
 * 被 BaseReadAloudService、TTSReadAloudService、HttpReadAloudService 读取。
 */
object ReadTtsConfig {

    private const val defaultSpeechRate = 5

    val speechRatePlay: Int
        get() = if (ttsFollowSys) defaultSpeechRate else ttsSpeechRate

    var ttsEngine by prefDelegate<String?>(
        PreferKey.ttsEngine,
        null
    )

    /** 日文语言槽引擎（朗读语言=日文时优先使用；空回退中文槽）。 */
    var ttsEngineJp by prefDelegate<String?>(
        PreferKey.ttsEngineJp,
        null
    )

    /** 全局激活的变声器预设名（空串 = 关闭）。 */
    var voiceEffectPreset by prefDelegate<String>(
        PreferKey.voiceEffectPreset,
        ""
    )

    /** 朗读语言偏好（follow/zh/jp），见 [TtsReadLanguage]。 */
    var ttsReadLanguage by prefDelegate<String>(
        PreferKey.ttsReadLanguage,
        TtsReadLanguage.Follow.wire
    )

    /**
     * 朗读脱离提示（上游 4.6 双态语义，默认关=跟随页面）：关-手动翻页后朗读跟随新页面
     * 重启；开-手动翻页页面与朗读位置解耦，出「回到朗读位置」悬浮条。
     */
    var readAloudDetachReminderEnabled by prefDelegate(
        PreferKey.readAloudDetachReminderEnabled,
        false
    )

    var ttsFollowSys by prefDelegate(
        PreferKey.ttsFollowSys,
        true
    )

    var ttsSpeechRate by prefDelegate(
        PreferKey.ttsSpeechRate,
        5
    )

    var ttsTimer by prefDelegate(
        PreferKey.ttsTimer,
        0
    )

    var readAloudTimerMode by prefDelegate(PreferKey.readAloudTimerMode, "minute")
    var readAloudTimerChapters by prefDelegate(PreferKey.readAloudTimerChapters, 0)
    var finishCurrentChapterAfterTimer by prefDelegate(PreferKey.finishCurrentChapterAfterTimer, false)
    var readAloudPlayerBgMode by prefDelegate(PreferKey.readAloudPlayerBgMode, 0)

    var ignoreAudioFocus by prefDelegate(
        PreferKey.ignoreAudioFocus,
        false
    )

    var pauseReadAloudWhilePhoneCalls by prefDelegate(
        PreferKey.pauseReadAloudWhilePhoneCalls,
        false
    )

    var readAloudWakeLock by prefDelegate(
        PreferKey.readAloudWakeLock,
        false
    )

    var mediaButtonPerNext by prefDelegate(
        "mediaButtonPerNext",
        false
    )

    var readAloudByPage by prefDelegate(
        PreferKey.readAloudByPage,
        false
    )

    var systemMediaControlCompatibilityChange by prefDelegate(
        PreferKey.systemMediaControlCompatibilityChange,
        true
    )

    var streamReadAloudAudio by prefDelegate(
        PreferKey.streamReadAloudAudio,
        false
    )

    var readAloudLoudnessBalance by prefDelegate(
        PreferKey.readAloudLoudnessBalance,
        false
    )

    var contentSelectSpeakMod by prefDelegate(
        PreferKey.contentSelectSpeakMod,
        0
    )

    var audioPreDownloadNum by prefDelegate(
        PreferKey.audioPreDownloadNum,
        10
    )

    var audioCacheCleanTimeOrgin by prefDelegate(
        PreferKey.audioCacheCleanTime,
        10
    )

    val audioCacheCleanTime: Long
        get() = audioCacheCleanTimeOrgin * 60 * 1000L
}

