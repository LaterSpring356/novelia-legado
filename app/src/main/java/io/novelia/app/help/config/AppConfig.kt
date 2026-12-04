package io.novelia.app.help.config

import io.novelia.app.R
import android.content.SharedPreferences
import io.novelia.app.BuildConfig
import io.novelia.app.constant.CoverRatio
import io.novelia.app.constant.PreferKey
import io.novelia.app.constant.ReadAloudBgMode
import io.novelia.app.data.appDb
import io.novelia.app.data.repository.ReadPreferences
import io.novelia.app.ui.config.backupConfig.BackupConfig
import io.novelia.app.ui.config.bookshelfConfig.BookshelfConfig
import io.novelia.app.ui.config.coverConfig.CoverConfig
import io.novelia.app.ui.config.downloadCacheConfig.DownloadCacheConfig
import io.novelia.app.ui.config.importBookConfig.ImportBookConfig
import io.novelia.app.ui.config.otherConfig.OtherConfig
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.utils.canvasrecorder.CanvasRecorderFactory
import io.novelia.app.utils.getPrefBoolean
import io.novelia.app.utils.getPrefInt
import io.novelia.app.utils.getPrefString
import io.novelia.app.utils.isNightMode
import io.novelia.app.utils.putPrefBoolean
import io.novelia.app.utils.putPrefInt
import io.novelia.app.utils.putPrefString
import io.novelia.app.utils.sysConfiguration
import io.novelia.app.utils.toastOnUi
import splitties.init.appCtx

@Suppress("MemberVisibilityCanBePrivate", "ConstPropertyName")
object AppConfig : SharedPreferences.OnSharedPreferenceChangeListener {
    val isCronet get() = DownloadCacheConfig.cronetEnable
    val userAgent: String get() = DownloadCacheConfig.userAgent

    var isEInkMode = appCtx.getPrefString("app_theme", "0") == "4"
    var isTransparent = appCtx.getPrefString("app_theme", "0") == "13"
    val customMode get() = ThemeConfig.customMode
    var clickActionTL = appCtx.getPrefInt(PreferKey.clickActionTL, 2)
    var clickActionTC = appCtx.getPrefInt(PreferKey.clickActionTC, 2)
    var clickActionTR = appCtx.getPrefInt(PreferKey.clickActionTR, 1)
    var clickActionML = appCtx.getPrefInt(PreferKey.clickActionML, 2)
    var clickActionMC = appCtx.getPrefInt(PreferKey.clickActionMC, 0)
    var clickActionMR = appCtx.getPrefInt(PreferKey.clickActionMR, 1)
    var clickActionBL = appCtx.getPrefInt(PreferKey.clickActionBL, 2)
    var clickActionBC = appCtx.getPrefInt(PreferKey.clickActionBC, 1)
    var clickActionBR = appCtx.getPrefInt(PreferKey.clickActionBR, 1)

    val AppTheme get() = ThemeConfig.appTheme

    val swipeAnimation get() = ThemeConfig.swipeAnimation

    val useDefaultCover get() = CoverConfig.useDefaultCover
    var optimizeRender
        get() = CanvasRecorderFactory.isSupport && ReadConfig.optimizeRender
        set(value) {
            ReadConfig.optimizeRender = value
        }
    val recordLog get() = OtherConfig.recordLog

    // -- lyc 版本特性 --
    val adaptSpecialStyle get() = ReadConfig.adaptSpecialStyle
    val useUnderline get() = ReadConfig.useUnderline
    val showImageLink get() = ReadConfig.showImageLink

    private var readBarStyleFollowPageValue =
        appCtx.getPrefBoolean(PreferKey.readBarStyleFollowPage, false)
    private var readBarStyleValue = appCtx.getPrefInt(PreferKey.readBarStyle, 0)

    fun syncReadPreferences(preferences: ReadPreferences) {
        ReadConfig.optimizeRender = preferences.optimizeRender
        ReadConfig.adaptSpecialStyle = preferences.adaptSpecialStyle
        ReadConfig.useUnderline = preferences.useUnderline
        ReadConfig.chineseConverterType = preferences.chineseConverterType
        clickActionTL = preferences.clickActionTL
        clickActionTC = preferences.clickActionTC
        clickActionTR = preferences.clickActionTR
        clickActionML = preferences.clickActionML
        clickActionMC = preferences.clickActionMC
        clickActionMR = preferences.clickActionMR
        clickActionBL = preferences.clickActionBL
        clickActionBC = preferences.clickActionBC
        clickActionBR = preferences.clickActionBR
        ReadConfig.screenOrientation = preferences.screenOrientation
        ReadConfig.noAnimScrollPage = preferences.noAnimScrollPage
        ReadConfig.tocUiUseReplace = preferences.tocUiUseReplace
        ReadConfig.tocCountWords = preferences.tocCountWords
        ReadConfig.clickImgWay = preferences.clickImgWay
        ReadConfig.doubleHorizontalPage = preferences.doubleHorizontalPage
        ReadConfig.progressBarBehavior = preferences.progressBarBehavior
        ReadConfig.keyPageOnLongPress = preferences.keyPageOnLongPress
        ReadConfig.volumeKeyPage = preferences.volumeKeyPage
        ReadConfig.volumeKeyPageOnPlay = preferences.volumeKeyPageOnPlay
        ReadConfig.mouseWheelPage = preferences.mouseWheelPage
        ReadConfig.paddingDisplayCutouts = preferences.paddingDisplayCutouts
        ReadConfig.pageTouchSlop = preferences.pageTouchSlop
        ReadConfig.showReadTitleAddition = preferences.showReadTitleAddition
        ReadConfig.titleBarMode = preferences.titleBarMode
        ReadBookConfig.readMenuBlurAlpha = preferences.readMenuBlurAlpha
        ReadBookConfig.readSliderMode = preferences.readSliderMode
        readBarStyleFollowPageValue = preferences.readBarStyleFollowPage
        readBarStyleValue = preferences.readBarStyle
        ReadConfig.sliderVibrator = preferences.sliderVibrator
        ReadConfig.selectVibrator = preferences.selectVibrator
        ReadBookConfig.brightnessVwPos = preferences.brightnessVwPos
        ReadBookConfig.readBrightness = preferences.readBrightness
    }

    fun updateReadBarStyleCache(value: Int) {
        readBarStyleValue = value.coerceIn(0, 2)
    }

    private fun syncReadPreferenceFromSharedPreferences(key: String?) {
        when (key) {
            PreferKey.readBarStyleFollowPage -> readBarStyleFollowPageValue =
                appCtx.getPrefBoolean(PreferKey.readBarStyleFollowPage, false)
            PreferKey.readBarStyle -> readBarStyleValue =
                appCtx.getPrefInt(PreferKey.readBarStyle, 0)
        }
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        syncReadPreferenceFromSharedPreferences(key)
        when (key) {

            PreferKey.clickActionTL -> clickActionTL =
                appCtx.getPrefInt(PreferKey.clickActionTL, 2)

            PreferKey.clickActionTC -> clickActionTC =
                appCtx.getPrefInt(PreferKey.clickActionTC, 2)

            PreferKey.clickActionTR -> clickActionTR =
                appCtx.getPrefInt(PreferKey.clickActionTR, 1)

            PreferKey.clickActionML -> clickActionML =
                appCtx.getPrefInt(PreferKey.clickActionML, 2)

            PreferKey.clickActionMC -> clickActionMC =
                appCtx.getPrefInt(PreferKey.clickActionMC, 0)

            PreferKey.clickActionMR -> clickActionMR =
                appCtx.getPrefInt(PreferKey.clickActionMR, 1)

            PreferKey.clickActionBL -> clickActionBL =
                appCtx.getPrefInt(PreferKey.clickActionBL, 2)

            PreferKey.clickActionBC -> clickActionBC =
                appCtx.getPrefInt(PreferKey.clickActionBC, 1)

            PreferKey.clickActionBR -> clickActionBR =
                appCtx.getPrefInt(PreferKey.clickActionBR, 1)

            PreferKey.readBodyToLh -> ReadBookConfig.readBodyToLh =
                appCtx.getPrefBoolean(PreferKey.readBodyToLh, true)

            PreferKey.useZhLayout -> ReadBookConfig.useZhLayout =
                appCtx.getPrefBoolean(PreferKey.useZhLayout)

        }
    }

    var isNightTheme: Boolean
        get() = when (ThemeConfig.themeMode) {
            "1" -> false
            "2" -> true
            else -> sysConfiguration.isNightMode
        }
        set(value) {
            val newMode = if (value) "2" else "1"
            if (ThemeConfig.themeMode != newMode) {
                ThemeConfig.themeMode = newMode
            }
        }

    var showUnread: Boolean
        get() = BookshelfConfig.showUnread
        set(value) {
            BookshelfConfig.showUnread = value
        }

    var showTip: Boolean
        get() = BookshelfConfig.showTip
        set(value) {
            BookshelfConfig.showTip = value
        }

    var showUnreadNew: Boolean
        get() = BookshelfConfig.showUnreadNew
        set(value) {
            BookshelfConfig.showUnreadNew = value
        }

    var showLastUpdateTime: Boolean
        get() = BookshelfConfig.showLastUpdateTime
        set(value) {
            BookshelfConfig.showLastUpdateTime = value
        }

    var showWaitUpCount: Boolean
        get() = BookshelfConfig.showWaitUpCount
        set(value) {
            BookshelfConfig.showWaitUpCount = value
        }

    var readBrightness: Int
        get() = if (isNightTheme) {
            appCtx.getPrefInt(PreferKey.nightBrightness, 100)
        } else {
            appCtx.getPrefInt(PreferKey.brightness, 100)
        }
        set(value) {
            if (isNightTheme) {
                appCtx.putPrefInt(PreferKey.nightBrightness, value)
            } else {
                appCtx.putPrefInt(PreferKey.brightness, value)
            }
        }

    val textSelectAble: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.textSelectAble, true)

//    val isTransparentStatusBar: Boolean
//        get() = appCtx.getPrefBoolean(PreferKey.transparentStatusBar, true)
//
//    val immNavigationBar: Boolean
//        get() = appCtx.getPrefBoolean(PreferKey.immNavigationBar, true)

    val screenOrientation: String?
        get() = ReadConfig.screenOrientation

    var bookGroupStyle: Int
        get() = BookshelfConfig.bookGroupStyle
        set(value) {
            BookshelfConfig.bookGroupStyle = value
        }

    var bookshelfLayoutModePortrait: Int
        get() = BookshelfConfig.bookshelfLayoutModePortrait
        set(value) {
            BookshelfConfig.bookshelfLayoutModePortrait = value
        }

    var bookshelfLayoutModeLandscape: Int
        get() = BookshelfConfig.bookshelfLayoutModeLandscape
        set(value) {
            BookshelfConfig.bookshelfLayoutModeLandscape = value
        }

    var bookshelfLayoutGridPortrait: Int
        get() = BookshelfConfig.bookshelfLayoutGridPortrait
        set(value) {
            BookshelfConfig.bookshelfLayoutGridPortrait = value
        }

    var bookshelfLayoutGridLandscape: Int
        get() = BookshelfConfig.bookshelfLayoutGridLandscape
        set(value) {
            BookshelfConfig.bookshelfLayoutGridLandscape = value
        }

    var bookExportFileName: String?
        get() = appCtx.getPrefString(PreferKey.bookExportFileName)
        set(value) {
            appCtx.putPrefString(PreferKey.bookExportFileName, value)
        }

    // 保存 自定义导出章节模式 文件名js表达式
    var episodeExportFileName: String?
        get() = appCtx.getPrefString(PreferKey.episodeExportFileName, "")
        set(value) {
            appCtx.putPrefString(PreferKey.episodeExportFileName, value)
        }

    var bookImportFileName: String?
        get() = ImportBookConfig.bookImportFileName
        set(value) {
            ImportBookConfig.bookImportFileName = value
        }

    var backupPath: String?
        get() = BackupConfig.backupPath
        set(value) {
            BackupConfig.backupPath = value
        }

    val showHome: Boolean
        get() = ThemeConfig.showHome

    val showDiscovery: Boolean
        get() = ThemeConfig.showDiscovery

    val showStatusBar: Boolean
        get() = ThemeConfig.showStatusBar

    val showBottomView: Boolean
        get() = ThemeConfig.showBottomView

    val autoRefreshBook: Boolean
        get() = ThemeConfig.autoRefreshBook

    var enableReview: Boolean
        get() = BuildConfig.DEBUG && appCtx.getPrefBoolean(PreferKey.enableReview, false)
        set(value) {
            appCtx.putPrefBoolean(PreferKey.enableReview, value)
        }

    var threadCount: Int
        get() = DownloadCacheConfig.threadCount
        set(value) {
            DownloadCacheConfig.threadCount = value
        }

    // 添加本地选择的目录
    var importBookPath: String?
        get() = ImportBookConfig.importBookPath
        set(value) {
            ImportBookConfig.importBookPath = value
        }

    var ttsFlowSys: Boolean
        get() = ReadConfig.ttsFollowSys
        set(value) {
            ReadConfig.ttsFollowSys = value
        }

    val noAnimScrollPage: Boolean
        get() = ReadConfig.noAnimScrollPage

    const val defaultSpeechRate = 5

    var ttsSpeechRate: Int
        get() = ReadConfig.ttsSpeechRate
        set(value) {
            ReadConfig.ttsSpeechRate = value
        }

    var ttsTimer: Int
        get() = ReadConfig.ttsTimer
        set(value) {
            ReadConfig.ttsTimer = value
        }

    val speechRatePlay: Int get() = if (ttsFlowSys) defaultSpeechRate else ttsSpeechRate

    val chineseConverterType: Int
        get() = ReadConfig.chineseConverterType

    var systemTypefaces: Int
        get() = appCtx.getPrefInt(PreferKey.systemTypefaces)
        set(value) {
            appCtx.putPrefInt(PreferKey.systemTypefaces, value)
        }

//    var elevation: Int
//        get() = if (isEInkMode) 0 else appCtx.getPrefInt(
//            PreferKey.barElevation,
//            AppConst.sysElevation
//        )
//        set(value) {
//            appCtx.putPrefInt(PreferKey.barElevation, value)
//        }

    var readUrlInBrowser: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.readUrlOpenInBrowser)
        set(value) {
            appCtx.putPrefBoolean(PreferKey.readUrlOpenInBrowser, value)
        }

    var exportCharset: String
        get() {
            val c = appCtx.getPrefString(PreferKey.exportCharset)
            if (c.isNullOrBlank()) {
                return "UTF-8"
            }
            return c
        }
        set(value) {
            appCtx.putPrefString(PreferKey.exportCharset, value)
        }

    var exportUseReplace: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.exportUseReplace, true)
        set(value) {
            appCtx.putPrefBoolean(PreferKey.exportUseReplace, value)
        }

    var exportNoChapterName: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.exportNoChapterName)
        set(value) {
            appCtx.putPrefBoolean(PreferKey.exportNoChapterName, value)
        }

    // 是否启用自定义导出 default->false
    var enableCustomExport: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.enableCustomExport, false)
        set(value) {
            appCtx.putPrefBoolean(PreferKey.enableCustomExport, value)
        }

    var exportType: Int
        get() = appCtx.getPrefInt(PreferKey.exportType)
        set(value) {
            appCtx.putPrefInt(PreferKey.exportType, value)
        }
    var exportPictureFile: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.exportPictureFile, false)
        set(value) {
            appCtx.putPrefBoolean(PreferKey.exportPictureFile, value)
        }

    var exportOrganizeFolders: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.exportOrganizeFolders, false)
        set(value) {
            appCtx.putPrefBoolean(PreferKey.exportOrganizeFolders, value)
        }

    var parallelExportBook: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.parallelExportBook, false)
        set(value) {
            appCtx.putPrefBoolean(PreferKey.parallelExportBook, value)
        }

    var ttsEngine: String?
        get() = io.novelia.app.ui.config.readConfig.ReadConfig.ttsEngine
        set(value) {
            io.novelia.app.ui.config.readConfig.ReadConfig.ttsEngine = value
        }

    var tocUiUseReplace: Boolean
        get() = ReadConfig.tocUiUseReplace
        set(value) {
            ReadConfig.tocUiUseReplace = value
        }

    var tocCountWords: Boolean
        get() = ReadConfig.tocCountWords
        set(value) {
            ReadConfig.tocCountWords = value
        }

    var enableReadRecord: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.enableReadRecord, true)
        set(value) {
            appCtx.putPrefBoolean(PreferKey.enableReadRecord, value)
        }

    var openBookInfoByClickTitle: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.openBookInfoByClickTitle, true)
        set(value) {
            appCtx.putPrefBoolean(PreferKey.openBookInfoByClickTitle, value)
        }

    var showBookshelfFastScroller: Boolean
        get() = BookshelfConfig.showBookshelfFastScroller
        set(value) {
            BookshelfConfig.showBookshelfFastScroller = value
        }

    var contentSelectSpeakMod: Int
        get() = appCtx.getPrefInt(PreferKey.contentSelectSpeakMod)
        set(value) {
            appCtx.putPrefInt(PreferKey.contentSelectSpeakMod, value)
        }

    val importKeepName get() = appCtx.getPrefBoolean(PreferKey.importKeepName)
    val importKeepGroup get() = appCtx.getPrefBoolean(PreferKey.importKeepGroup)
    var importKeepEnable: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.importKeepEnable, false)
        set(value) {
            appCtx.putPrefBoolean(PreferKey.importKeepEnable, value)
        }

    var previewImageByClick: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.previewImageByClick, false)
        set(value) {
            appCtx.putPrefBoolean(PreferKey.previewImageByClick, value)
        }

    val clickImgWay: String?
        get() = ReadConfig.clickImgWay
    var preDownloadNum
        get() = DownloadCacheConfig.preDownloadNum
        set(value) {
            DownloadCacheConfig.preDownloadNum = value
        }

    val mediaButtonOnExit get() = appCtx.getPrefBoolean(PreferKey.mediaButtonOnExit, true)

    val readAloudByMediaButton
        get() = appCtx.getPrefBoolean(PreferKey.readAloudByMediaButton, false)

    val replaceEnableDefault get() = OtherConfig.replaceEnableDefault

    val recordHeapDump get() = OtherConfig.recordHeapDump

    val showAddToShelfAlert get() = OtherConfig.showAddToShelfAlert

    var ignoreAudioFocus
        get() = ReadConfig.ignoreAudioFocus
        set(value) {
            ReadConfig.ignoreAudioFocus = value
        }

    var pauseReadAloudWhilePhoneCalls
        get() = ReadConfig.pauseReadAloudWhilePhoneCalls
        set(value) {
            ReadConfig.pauseReadAloudWhilePhoneCalls = value
        }

    val onlyLatestBackup get() = BackupConfig.onlyLatestBackup

    val defaultHomePage get() = ThemeConfig.defaultHomePage

    var streamReadAloudAudio
        get() = ReadConfig.streamReadAloudAudio
        set(value) {
            ReadConfig.streamReadAloudAudio = value
        }

    val doublePageHorizontal: String?
        get() = ReadConfig.doubleHorizontalPage

    val progressBarBehavior: String?
        get() = ReadConfig.progressBarBehavior

    val keyPageOnLongPress
        get() = ReadConfig.keyPageOnLongPress

    val volumeKeyPage
        get() = ReadConfig.volumeKeyPage

    val volumeKeyPageOnPlay
        get() = ReadConfig.volumeKeyPageOnPlay

    val mouseWheelPage
        get() = ReadConfig.mouseWheelPage

    val paddingDisplayCutouts
        get() = ReadConfig.paddingDisplayCutouts

    var pageTouchSlop: Int
        get() = ReadConfig.pageTouchSlop
        set(value) {
            ReadConfig.pageTouchSlop = value
        }

    var bookshelfSort: Int
        get() = BookshelfConfig.bookshelfSort
        set(value) {
            BookshelfConfig.bookshelfSort = value
        }

    var bookshelfSortOrder: Int
        get() = BookshelfConfig.bookshelfSortOrder
        set(value) {
            BookshelfConfig.bookshelfSortOrder = value
        }

    fun getBookSortByGroupId(groupId: Long): Int {
        return appDb.bookGroupDao.getByID(groupId)?.getRealBookSort()
            ?: bookshelfSort
    }

    var bitmapCacheSize: Int
        get() = DownloadCacheConfig.bitmapCacheSize
        set(value) {
            DownloadCacheConfig.bitmapCacheSize = value
        }

    var imageRetainNum: Int
        get() = DownloadCacheConfig.imageRetainNum
        set(value) {
            DownloadCacheConfig.imageRetainNum = value
        }

    var showReadTitleBarAddition: Boolean
        get() = ReadConfig.showReadTitleAddition
        set(value) {
            ReadConfig.showReadTitleAddition = value
        }

    var readBarStyleFollowPage: Boolean
        get() = readBarStyleFollowPageValue
        set(value) {
            readBarStyleFollowPageValue = value
            appCtx.putPrefBoolean(PreferKey.readBarStyleFollowPage, value)
        }

    var readBarStyle: Int
        get() = readBarStyleValue
        set(value) {
            readBarStyleValue = value.coerceIn(0, 2)
            appCtx.putPrefInt(PreferKey.readBarStyle, readBarStyleValue)
        }

    var sourceEditMaxLine: Int
        get() = OtherConfig.sourceEditMaxLine
        set(value) {
            OtherConfig.sourceEditMaxLine = value
        }

    var audioPlayUseWakeLock: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.audioPlayWakeLock)
        set(value) {
            appCtx.putPrefBoolean(PreferKey.audioPlayWakeLock, value)
        }

    var audioPlayBgMode: Int
        get() = appCtx.getPrefInt(PreferKey.audioPlayBgMode, ReadAloudBgMode.Blur)
        set(value) {
            appCtx.putPrefInt(PreferKey.audioPlayBgMode, value)
        }

    var audioPlayCoverRatio: Int
        get() = appCtx.getPrefInt(PreferKey.audioPlayCoverRatio, CoverRatio.Unrestricted)
        set(value) {
            appCtx.putPrefInt(PreferKey.audioPlayCoverRatio, value)
        }

    var brightnessVwPos: Boolean
        get() = appCtx.getPrefBoolean(PreferKey.brightnessVwPos)
        set(value) {
            appCtx.putPrefBoolean(PreferKey.brightnessVwPos, value)
        }

    fun detectClickArea() {
        if (clickActionTL * clickActionTC * clickActionTR
            * clickActionML * clickActionMC * clickActionMR
            * clickActionBL * clickActionBC * clickActionBR != 0
        ) {
            appCtx.putPrefInt(PreferKey.clickActionMC, 0)
                    appCtx.toastOnUi(R.string.ui_msg_menu_region_restored)
        }
    }

    var titleBarMode
        get() = ReadConfig.titleBarMode
        set(value) {
            ReadConfig.titleBarMode = value
        }

    var tabletInterface
        get() = ThemeConfig.tabletInterface
        set(value) {
            ThemeConfig.tabletInterface = value
        }

    var pureBlack
        get() = ThemeConfig.isPureBlack
        set(value) {
            ThemeConfig.isPureBlack = value
        }

    val hasLightBg: Boolean
        get() = !ThemeConfig.bgImageLight.isNullOrEmpty()

    val hasDarkBg: Boolean
        get() = !ThemeConfig.bgImageDark.isNullOrEmpty()

    val hasImageBg: Boolean
        get() = hasLightBg && hasDarkBg

    var labelVisibilityMode
        get() = ThemeConfig.labelVisibilityMode
        set(value) {
            ThemeConfig.labelVisibilityMode = value
        }

    var paletteStyle
        get() = ThemeConfig.paletteStyle
        set(value) {
            ThemeConfig.paletteStyle = value
        }

    var enableBlur
        get() = ThemeConfig.enableBlur
        set(value) {
            ThemeConfig.enableBlur = value
        }

    @Deprecated("Use ReadBookConfig.readMenuBlurAlpha instead", ReplaceWith("ReadBookConfig.readMenuBlurAlpha"))
    var menuAlpha: Int
        get() = ReadBookConfig.readMenuBlurAlpha
        set(value) {
            ReadBookConfig.readMenuBlurAlpha = value
        }

    var readSliderMode
        get() = ReadBookConfig.readSliderMode
        set(value) {
            ReadBookConfig.readSliderMode = value
        }

    var bookshelfRefreshingLimit: Int
        get() = BookshelfConfig.bookshelfRefreshingLimit
        set(value) {
            BookshelfConfig.bookshelfRefreshingLimit = value
        }

    var systemMediaControlCompatibilityChange: Boolean
        get() = ReadConfig.systemMediaControlCompatibilityChange
        set(value) {
            ReadConfig.systemMediaControlCompatibilityChange = value
        }

    var isPredictiveBackEnabled: Boolean
        get() = ThemeConfig.isPredictiveBackEnabled
        set(value) {
            ThemeConfig.isPredictiveBackEnabled = value
        }

    var shouldShowExpandButton: Boolean
        get() = BookshelfConfig.shouldShowExpandButton
        set(value) {
            BookshelfConfig.shouldShowExpandButton = value
        }

    var sliderVibrator: Boolean
        get() = ReadConfig.sliderVibrator
        set(value) {
            ReadConfig.sliderVibrator = value
        }

    var selectVibrator: Boolean
        get() = ReadConfig.selectVibrator
        set(value) {
            ReadConfig.selectVibrator = value
        }

    val audioPreDownloadNum: Int
        get() = appCtx.getPrefInt(PreferKey.audioPreDownloadNum, 10)

    val audioCacheCleanTimeOrgin: Int
        get() = appCtx.getPrefInt(PreferKey.audioCacheCleanTime, 10)

    val audioCacheCleanTime: Long
        get() {
            val str = appCtx.getPrefInt(PreferKey.audioCacheCleanTime, 10)
            return str * 60 * 1000L
        }

    var containerOpacity: Int
        get() = ThemeConfig.containerOpacity
        set(value) {
            ThemeConfig.containerOpacity = value
        }
}

