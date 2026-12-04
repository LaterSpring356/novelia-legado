package io.novelia.app.ui.config.downloadCacheConfig

import io.novelia.app.BuildConfig
import io.novelia.app.constant.PreferKey
import io.novelia.app.model.CacheBook
import io.novelia.app.ui.config.prefDelegate

object DownloadCacheConfig {

    const val DEFAULT_BITMAP_CACHE_SIZE = 50
    const val DEFAULT_IMAGE_RETAIN_NUM = 0
    const val DEFAULT_PRE_DOWNLOAD_NUM = 10
    const val DEFAULT_THREAD_COUNT = 16
    const val DEFAULT_CACHE_BOOK_THREAD_COUNT = CacheBook.maxDownloadConcurrency

    var bitmapCacheSize by prefDelegate(
        PreferKey.bitmapCacheSize,
        DEFAULT_BITMAP_CACHE_SIZE
    )

    var imageRetainNum by prefDelegate(
        PreferKey.imageRetainNum,
        DEFAULT_IMAGE_RETAIN_NUM
    )

    var preDownloadNum by prefDelegate(
        PreferKey.preDownloadNum,
        DEFAULT_PRE_DOWNLOAD_NUM
    )

    var threadCount by prefDelegate(
        PreferKey.threadCount,
        DEFAULT_THREAD_COUNT
    )

    var cacheBookThreadCount by prefDelegate(
        PreferKey.cacheBookThreadCount,
        DEFAULT_CACHE_BOOK_THREAD_COUNT
    )

    private var _userAgent by prefDelegate(
        PreferKey.userAgent,
        ""
    )

    var userAgent: String
        get() = _userAgent.ifBlank {
            defaultUserAgent
        }
        set(value) {
            _userAgent = value
        }

    var cronetEnable by prefDelegate(
        PreferKey.cronet,
        false
    )

    private val defaultUserAgent: String
        get() = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/${BuildConfig.Cronet_Main_Version} Safari/537.36"

}

