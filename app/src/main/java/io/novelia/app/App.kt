package io.novelia.app

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.graphics.scale
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.github.liuyueyi.quick.transfer.constants.TransType
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
import com.materialkolor.quantize.QuantizerCelebi
import com.materialkolor.score.Score
import com.jeremyliao.liveeventbus.LiveEventBus
import com.jeremyliao.liveeventbus.logger.DefaultLogger
import com.script.rhino.ReadOnlyJavaObject
import com.script.rhino.RhinoScriptEngine
import com.script.rhino.RhinoWrapFactory
import io.novelia.app.constant.AppConst.channelIdDownload
import io.novelia.app.constant.AppConst.channelIdReadAloud
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.PreferKey
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.entities.HttpTTS
import io.novelia.app.data.repository.SettingsRepository
import io.novelia.app.di.appDatabaseModule
import io.novelia.app.di.appModule
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.help.AppFreezeMonitor
import io.novelia.app.help.CrashHandler
import io.novelia.app.help.DefaultData
import io.novelia.app.help.DispatchersMonitor
import io.novelia.app.help.LauncherIconHelp
import io.novelia.app.help.LifecycleHelp
import io.novelia.app.help.RuleBigDataHelp
import io.novelia.app.help.StartupTaskQueue
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.config.AppConfig
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.preloadReadBookConfigStyle
import io.novelia.app.help.config.ThemeConfigStore
import io.novelia.app.help.config.ThemeConfigStore.applyDayNightInit
import io.novelia.app.help.coroutine.Coroutine
import io.novelia.app.help.http.Cronet
import io.novelia.app.help.http.ObsoleteUrlFactory
import io.novelia.app.help.http.okHttpClient
import io.novelia.app.help.rhino.NativeBaseSource
import io.novelia.app.ui.main.ShortCuts
import io.novelia.app.help.storage.Backup
import io.novelia.app.lib.theme.primaryColor
import io.novelia.app.model.BookCover
import io.novelia.app.ui.main.MainUiJankProbe
import io.novelia.app.ui.main.MainUiWarmup
import io.novelia.app.utils.ChineseUtils
import io.novelia.app.utils.LogUtils
import io.novelia.app.utils.defaultSharedPreferences
import io.novelia.app.utils.getPrefBoolean
import io.novelia.app.utils.getPrefString
import io.novelia.app.utils.isDebuggable
import io.novelia.app.utils.isNightMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.chromium.base.ThreadUtils
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext.startKoin
import splitties.init.appCtx
import splitties.systemservices.notificationManager
import java.io.File
import java.net.URL
import java.util.concurrent.TimeUnit
import java.util.logging.Level

class App : Application(), ImageLoaderFactory {

    private lateinit var oldConfig: Configuration

    override fun newImageLoader(): ImageLoader {
        return get()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // 后台朗读可让进程在没有活跃阅读窗口时继续存活。
        get<AppUiConfigurationGateway>().synchronizeSystemDarkTheme(newConfig.isNightMode)
    }

    override fun onCreate() {
        startKoin {
            androidContext(this@App)
            modules(appDatabaseModule, appModule)
        }
        applyDayNightInit(this)
        if (getPrefString("app_theme", "0") == "12") {
            if (AppConfig.customMode == "accent")
                setTheme(R.style.ThemeOverlay_WhiteBackground)

            val colorImagePath = getPrefString(PreferKey.colorImage)
            if (!colorImagePath.isNullOrBlank()) {
                val file = File(colorImagePath)
                if (file.exists()) {
                    applyImageDynamicColors(file)
                }
            }else{
                DynamicColors.applyToActivitiesIfAvailable(
                    this,
                    DynamicColorsOptions.Builder()
                        .setContentBasedSource(this.primaryColor)
                        .build()
                )
            }
        }
        super.onCreate()
        CrashHandler(this)
        if (isDebuggable) {
            ThreadUtils.setThreadAssertsDisabledForTesting(true)
        }
        oldConfig = Configuration(resources.configuration)
        registerActivityLifecycleCallbacks(LifecycleHelp)
        LauncherIconHelp.changeIcon(getPrefString(PreferKey.launcherIcon, "launcherw"))
        defaultSharedPreferences.registerOnSharedPreferenceChangeListener(AppConfig)
        // Rhino 的全局 ContextFactory 必须在任何线程执行 Context.enter() 之前安装：
        // 它只在 RhinoScriptEngine 的 object init 里通过 ContextFactory.initGlobal 生效，
        // 而 Context.enter() 取的就是这个全局工厂。原先 initRhino() 排在下面那个
        // Coroutine.async 的末尾，冷启动早期执行的脚本（书源登录/换源/解析）可能先拿到
        // 普通 Context，强转 RhinoContext 会直接崩溃并把该线程永久污染。
        // 这里改为在 onCreate 中同步执行；RhinoWrapFactory 注册同理要早于任何脚本执行。
        initRhino()
        preloadReadBookConfigStyle()
        Coroutine.async {
            // Light / necessary init only before first frames.
            LogUtils.init(this@App)
            LogUtils.d("App", "onCreate")
            createNotificationChannels()
            LiveEventBus.config()
                .lifecycleObserverAlwaysActive(true)
                .autoClear(false)
                .enableLogger(BuildConfig.DEBUG || AppConfig.recordLog)
                .setLogger(EventLogger())
            URL.setURLStreamHandlerFactory(ObsoleteUrlFactory(okHttpClient))
            launch { installGmsTlsProvider(appCtx) }

            // Defer disk-heavy maintenance until UI warm + short idle so Cronet/cache
            // do not collide with first main-tab interactions (see MainUiJankProbe / adb).
            MainUiWarmup.isWarm.first { it }
            MainUiJankProbe.event("App.warmGate")
            LogUtils.logDeviceInfo()
            delay(2_500)
            MainUiJankProbe.event("App.heavy.start")
            val startupTasks = StartupTaskQueue(
                onStart = { name -> MainUiJankProbe.event("$name.start") },
                onComplete = { name, elapsedMs ->
                    MainUiJankProbe.event("$name.done ${elapsedMs}ms")
                },
                onFailure = { name, throwable -> AppLog.put("$name failed", throwable) },
            )

            // Keep all optional startup work on one queue so Rhino, Cronet and
            // maintenance do not contend with each other or with first interactions.
            startupTasks.run("App.ShortCuts.init") {
                ShortCuts.buildShortCuts(this@App)
            }

            startupTasks.run("App.postMigrationSync") {
                get<SettingsRepository>().postMigrationSync()
            }
            startupTasks.run("App.Cronet.preDownload") {
                Cronet.preDownload()
            }
            startupTasks.run("App.DefaultData.upVersion") {
                DefaultData.upVersion()
            }
            startupTasks.run("App.monitors") {
                AppFreezeMonitor.init(this@App)
                DispatchersMonitor.init()
                BookCover.toString()
            }
            startupTasks.run("App.cacheClear") {
                appDb.cacheDao.clearDeadline(System.currentTimeMillis())
                if (getPrefBoolean(PreferKey.autoClearExpired, true)) {
                    val clearTime = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1)
                    appDb.searchBookDao.clearExpired(clearTime)
                }
                RuleBigDataHelp.clearInvalid()
                // 书源产品已卸载：清掉第三方网文书
                io.novelia.app.data.novelia.NoveliaBookMirror.purgeUnsupportedBooks()
                BookHelp.clearInvalidCache()
                Backup.clearCache()
                ReadBookConfig.clearBgAndCache()
                ThemeConfigStore.clearBg()
            }
            startupTasks.run("App.chineseUtils") {
                when (AppConfig.chineseConverterType) {
                    1 -> {
                        ChineseUtils.fixT2sDict()
                        ChineseUtils.preLoad(true, TransType.TRADITIONAL_TO_SIMPLE)
                    }

                    2 -> ChineseUtils.preLoad(true, TransType.SIMPLE_TO_TRADITIONAL)
                }
            }

            MainUiJankProbe.event("App.heavy.done")
        }
    }

//    override fun onConfigurationChanged(newConfig: Configuration) {
//        super.onConfigurationChanged(newConfig)
//        val diff = newConfig.diff(oldConfig)
//        if ((diff and ActivityInfo.CONFIG_UI_MODE) != 0) {
//            applyDayNight(this)
//        }
//        oldConfig = Configuration(newConfig)
//    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
    }

    /**
     * 尝试在安装了GMS的设备上(GMS或者MicroG)使用GMS内置的Conscrypt
     * 作为首选JCE提供程序，而使Okhttp在低版本Android上
     * 能够启用TLSv1.3
     * https://f-droid.org/zh_Hans/2020/05/29/android-updates-and-tls-connections.html
     * https://developer.android.google.cn/reference/javax/net/ssl/SSLSocket
     *
     * @param context
     * @return
     */
    private fun installGmsTlsProvider(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return
        }
        try {
            val gmsPackageName = "com.google.android.gms"
            val appInfo = packageManager.getApplicationInfo(gmsPackageName, 0)
            if ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) == 0) {
                return
            }
            val gms = context.createPackageContext(
                gmsPackageName,
                CONTEXT_INCLUDE_CODE or CONTEXT_IGNORE_SECURITY
            )
            gms.classLoader
                .loadClass("com.google.android.gms.common.security.ProviderInstallerImpl")
                .getMethod("insertProvider", Context::class.java)
                .invoke(null, gms)
        } catch (e: java.lang.Exception) {
            e.printStackTrace()
        }
    }

    /**
     * 创建通知ID
     */
    private fun createNotificationChannels() {
        val downloadChannel = NotificationChannel(
            channelIdDownload,
            getString(R.string.action_download),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val readAloudChannel = NotificationChannel(
            channelIdReadAloud,
            getString(R.string.read_aloud),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        //向notification manager 提交channel
        notificationManager.createNotificationChannels(
            listOf(
                downloadChannel,
                readAloudChannel
            )
        )
    }

    private fun initRhino() {
        // 摸一次 object 触发 initGlobal(ContextFactory)，必须早于任何 Context.enter()
        @Suppress("UNUSED_EXPRESSION")
        RhinoScriptEngine
        RhinoWrapFactory.register(HttpTTS::class.java, NativeBaseSource.factory)
        RhinoWrapFactory.register(BookChapter::class.java, ReadOnlyJavaObject.factory)
        RhinoWrapFactory.register(Book.ReadConfig::class.java, ReadOnlyJavaObject.factory)
    }

    private fun applyImageDynamicColors(file: File) {
        val fingerprint = "${file.absolutePath}:${file.length()}:${file.lastModified()}"
        val prefs = defaultSharedPreferences
        val cachedFingerprint = prefs.getString(COLOR_IMAGE_FINGERPRINT_KEY, null)
        val cachedSeed = if (prefs.contains(COLOR_IMAGE_SEED_KEY)) {
            prefs.getInt(COLOR_IMAGE_SEED_KEY, 0)
        } else {
            null
        }
        val seed = if (cachedFingerprint == fingerprint && cachedSeed != null) {
            cachedSeed
        } else {
            val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return
            val targetWidth = (bitmap.width / 4).coerceAtMost(256).coerceAtLeast(1)
            val targetHeight = (bitmap.height / 4).coerceAtMost(256).coerceAtLeast(1)
            val scaled = bitmap.scale(targetWidth, targetHeight, false)
            val pixels = IntArray(scaled.width * scaled.height)
            scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
            val extracted = Score.score(
                QuantizerCelebi.quantize(pixels, 128),
                1,
                0xff4285f4.toInt(),
                true,
            ).first()
            if (scaled !== bitmap) scaled.recycle()
            bitmap.recycle()
            prefs.edit()
                .putString(COLOR_IMAGE_FINGERPRINT_KEY, fingerprint)
                .putInt(COLOR_IMAGE_SEED_KEY, extracted)
                .apply()
            extracted
        }
        DynamicColors.applyToActivitiesIfAvailable(
            this,
            DynamicColorsOptions.Builder().setContentBasedSource(seed).build(),
        )
    }

    class EventLogger : DefaultLogger() {

        override fun log(level: Level, msg: String) {
            super.log(level, msg)
            LogUtils.d(TAG, msg)
        }

        override fun log(level: Level, msg: String, th: Throwable?) {
            super.log(level, msg, th)
            LogUtils.d(TAG, "$msg\n${th?.stackTraceToString()}")
        }

        companion object {
            private const val TAG = "[LiveEventBus]"
        }
    }

    companion object {
        private const val COLOR_IMAGE_FINGERPRINT_KEY = "internal_color_image_fingerprint"
        private const val COLOR_IMAGE_SEED_KEY = "internal_color_image_seed"

        init {
            if (BuildConfig.DEBUG) {
                System.setProperty("kotlinx.coroutines.debug", "on")
            }
        }
    }

}

