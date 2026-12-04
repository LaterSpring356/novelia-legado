package io.novelia.app.ui.config.readConfig

import io.novelia.app.constant.PreferKey
import io.novelia.app.ui.config.prefDelegate

/**
 * 数据同步/缓存/屏幕相关配置
 *
 * 被 ReadBookViewModel、ReadBook、BookHelp 读取。
 */
object ReadDataConfig {

    var autoSuggestDayNight by prefDelegate(
        PreferKey.autoSuggestDayNight,
        false
    )

    var readUrlInBrowser by prefDelegate(
        PreferKey.readUrlOpenInBrowser,
        false
    )

    var tocUiUseReplace by prefDelegate(
        PreferKey.tocUiUseReplace,
        false
    )

    var tocCountWords by prefDelegate(
        PreferKey.tocCountWords,
        true
    )

    var preDownloadNum by prefDelegate(
        PreferKey.preDownloadNum,
        10
    )

    var imageRetainNum by prefDelegate(
        PreferKey.imageRetainNum,
        0
    )

    var keepLight by prefDelegate(
        PreferKey.keepLight,
        "0"
    )

    var screenOrientation by prefDelegate(
        PreferKey.screenOrientation,
        "0"
    )
}

