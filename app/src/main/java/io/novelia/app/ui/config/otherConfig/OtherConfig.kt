package io.novelia.app.ui.config.otherConfig

import io.novelia.app.constant.PreferKey
import io.novelia.app.ui.config.downloadCacheConfig.DownloadCacheConfig
import io.novelia.app.ui.config.prefDelegate
import splitties.init.appCtx

object OtherConfig {

    var language by prefDelegate(
        PreferKey.language,
        "auto",
        sync = true
    )

    var autoRefresh by prefDelegate(
        PreferKey.autoRefresh,
        false
    )

    var defaultToRead by prefDelegate(
        PreferKey.defaultToRead,
        false
    )

    var defaultBookTreeUri by prefDelegate(
        PreferKey.defaultBookTreeUri,
        null as String?
    )

    var antiAlias by prefDelegate(
        PreferKey.antiAlias,
        false
    )

    var replaceEnableDefault by prefDelegate(
        PreferKey.replaceEnableDefault,
        true
    )

    var autoClearExpired by prefDelegate(
        PreferKey.autoClearExpired,
        true
    )

    var showAddToShelfAlert by prefDelegate(
        PreferKey.showAddToShelfAlert,
        true
    )

    private var _sourceEditMaxLine by prefDelegate(
        PreferKey.sourceEditMaxLine,
        Int.MAX_VALUE
    )

    var sourceEditMaxLine: Int
        get() = if (_sourceEditMaxLine < 10) Int.MAX_VALUE else _sourceEditMaxLine
        set(value) {
            _sourceEditMaxLine = value
        }

    var threadCount: Int
        get() = DownloadCacheConfig.threadCount
        set(value) {
            DownloadCacheConfig.threadCount = value
        }

    var cacheBookThreadCount: Int
        get() = DownloadCacheConfig.cacheBookThreadCount
        set(value) {
            DownloadCacheConfig.cacheBookThreadCount = value
        }

    var processText by prefDelegate(
        PreferKey.processText,
        true
    )

    var recordLog by prefDelegate(
        PreferKey.recordLog,
        false
    )

    var recordHeapDump by prefDelegate(
        PreferKey.recordHeapDump,
        false
    )

}

