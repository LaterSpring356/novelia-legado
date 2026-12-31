package io.novelia.app.help.config

import android.content.Context
import android.graphics.Bitmap
import android.util.DisplayMetrics
import androidx.annotation.Keep
import androidx.core.graphics.toColorInt
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.R
import io.novelia.app.constant.EventBus
import io.novelia.app.constant.PreferKey
import io.novelia.app.constant.Theme
import io.novelia.app.help.DefaultData
import io.novelia.app.utils.BitmapUtils
import io.novelia.app.utils.FileUtils
import io.novelia.app.utils.GSON
import io.novelia.app.utils.externalFiles
import io.novelia.app.utils.fromJsonArray
import io.novelia.app.utils.fromJsonObject
import io.novelia.app.utils.getCompatColor
import io.novelia.app.utils.getFile
import io.novelia.app.utils.getPrefInt
import io.novelia.app.utils.getPrefString
import io.novelia.app.utils.hexString
import io.novelia.app.utils.postEvent
import io.novelia.app.utils.printOnDebug
import io.novelia.app.utils.stackBlur
import splitties.init.appCtx
import java.io.File

@Keep
object ThemeConfigStore {
    const val configFileName = "themeConfig.json"
    val configFilePath = FileUtils.getPath(appCtx.filesDir, configFileName)

    val configList: ArrayList<Config> by lazy {
        val cList = getConfigs() ?: DefaultData.themeConfigs
        ArrayList(cList)
    }

    fun getTheme() = when {
        AppConfig.isNightTheme -> Theme.Dark
        else -> Theme.Light
    }

    fun applyDayNight(context: Context) {
        initNightMode()
        postEvent(EventBus.RECREATE, "")
        postEvent(EventBus.UP_CONFIG, arrayListOf(2))
    }

    /**
     * 切换深浅色但不发 RECREATE：Compose 界面通过 ThemeConfig.themeMode 快照状态
     * 自动换色（保留 ToggleButton 等组件的过渡动画），setDefaultNightMode 只会重建
     * 未在 manifest 声明 uiMode configChanges 的旧 View Activity
     */
    fun applyDayNightLive() {
        initNightMode()
        postEvent(EventBus.UP_CONFIG, arrayListOf(2))
    }

    fun applyDayNightInit(context: Context) {
        initNightMode()
    }

    private fun initNightMode() {
        ThemeConfig.initNightMode()
    }

    fun getBgImage(context: Context, metrics: DisplayMetrics): Bitmap? {
        val bgCfg = when (getTheme()) {
            Theme.Light -> Pair(
                ThemeConfig.bgImageLight,
                ThemeConfig.bgImageBlurring
            )

            Theme.Dark -> Pair(
                ThemeConfig.bgImageDark,
                ThemeConfig.bgImageNBlurring
            )

            else -> null
        } ?: return null
        if (bgCfg.first.isNullOrBlank()) return null
        val bgImage = BitmapUtils
            .decodeBitmap(bgCfg.first!!, metrics.widthPixels, metrics.heightPixels)
        if (bgCfg.second == 0) {
            return bgImage
        }
        return bgImage?.stackBlur(bgCfg.second)
    }

    fun getBgImageFingerprint(metrics: DisplayMetrics): String? {
        val (path, blur) = when (getTheme()) {
            Theme.Light -> ThemeConfig.bgImageLight to ThemeConfig.bgImageBlurring
            Theme.Dark -> ThemeConfig.bgImageDark to ThemeConfig.bgImageNBlurring
            else -> return null
        }
        if (path.isNullOrBlank()) return null
        val file = File(path)
        return listOf(
            getTheme().name,
            file.absolutePath,
            file.length(),
            file.lastModified(),
            blur,
            metrics.widthPixels,
            metrics.heightPixels,
        ).joinToString(":")
    }

    fun clearConfigs() {
        File(configFilePath).delete()
        configList.clear()
    }
    fun reloadConfigs() {
        configList.clear()
        configList.addAll(getConfigs() ?: DefaultData.themeConfigs)
    }
    fun upConfig() {
        getConfigs()?.forEach { config ->
            addConfig(config)
        }
    }

    fun save() {
        val json = GSON.toJson(configList)
        FileUtils.writeTextAtomic(configFilePath, json)
    }

    fun addConfig(json: String): Boolean {
        GSON.fromJsonObject<Config>(json.trim { it < ' ' }).getOrNull()
            ?.let {
                if (validateConfig(it)) {
                    addConfig(it)
                    return true
                }
            }
        return false
    }

    fun addConfig(newConfig: Config) {
        if (!validateConfig(newConfig)) {
            return
        }
        configList.forEachIndexed { index, config ->
            if (newConfig.themeName == config.themeName) {
                configList[index] = newConfig
                return
            }
        }
        configList.add(newConfig)
        save()
    }

    internal fun validateConfig(config: Config): Boolean {
        try {
            config.primaryColor.toColorInt()
            config.accentColor.toColorInt()
            config.backgroundColor.toColorInt()
            config.bottomBackground.toColorInt()
            return true
        } catch (_: Exception) {
            return false
        }
    }

    private fun getConfigs(): List<Config>? {
        val configFile = File(configFilePath)
        if (configFile.exists()) {
            kotlin.runCatching {
                val json = configFile.readText()
                return GSON.fromJsonArray<Config>(json).getOrThrow()
            }.onFailure {
                it.printOnDebug()
            }
        }
        return null
    }

    /**
     * 清理无用背景图片
     */
    fun clearBg() {
        val bgImagePath = ThemeConfig.bgImageLight
        appCtx.externalFiles.getFile(PreferKey.bgImage).listFiles()?.forEach {
            if (it.absolutePath != bgImagePath) {
                it.delete()
            }
        }
        val bgImageNPath = ThemeConfig.bgImageDark
        appCtx.externalFiles.getFile(PreferKey.bgImageN).listFiles()?.forEach {
            if (it.absolutePath != bgImageNPath) {
                it.delete()
            }
        }
    }

    fun getDurConfig(context: Context): Config {
        val isNight = AppConfig.isNightTheme
        val name = if (isNight) {
            "MD3-Night"
        } else {
            "MD3-Day"
        }
        return if (isNight) {
            getNightTheme(context, name)
        } else {
            getDayTheme(context, name)
        }
    }

    private fun getDayTheme(context: Context, name: String): Config {
        val primary =
            context.getPrefInt(PreferKey.cPrimary, context.getCompatColor(R.color.md_brown_500))
        val accent =
            context.getPrefInt(PreferKey.cAccent, context.getCompatColor(R.color.md_red_600))
        val background =
            context.getPrefInt(PreferKey.cBackground, context.getCompatColor(R.color.md_grey_100))
        val bBackground =
            context.getPrefInt(PreferKey.cBBackground, context.getCompatColor(R.color.md_grey_200))
        val bgImgPath =
            ThemeConfig.bgImageLight
        val bgImgBlur =
            ThemeConfig.bgImageBlurring

        return Config(
            themeName = name,
            isNightTheme = false,
            primaryColor = "#${primary.hexString}",
            accentColor = "#${accent.hexString}",
            backgroundColor = "#${background.hexString}",
            bottomBackground = "#${bBackground.hexString}",
            backgroundImgPath = bgImgPath,
            backgroundImgBlur = bgImgBlur
        )
    }

    private fun getNightTheme(context: Context, name: String): Config {
        val primary =
            context.getPrefInt(
                PreferKey.cNPrimary,
                context.getCompatColor(R.color.md_blue_grey_600)
            )
        val accent =
            context.getPrefInt(
                PreferKey.cNAccent,
                context.getCompatColor(R.color.md_deep_orange_800)
            )
        val background =
            context.getPrefInt(PreferKey.cNBackground, context.getCompatColor(R.color.md_grey_900))
        val bBackground =
            context.getPrefInt(PreferKey.cNBBackground, context.getCompatColor(R.color.md_grey_850))
        val bgImgPath =
            ThemeConfig.bgImageDark
        val bgImgBlur =
            ThemeConfig.bgImageNBlurring
        return Config(
            themeName = name,
            isNightTheme = true,
            primaryColor = "#${primary.hexString}",
            accentColor = "#${accent.hexString}",
            backgroundColor = "#${background.hexString}",
            bottomBackground = "#${bBackground.hexString}",
            backgroundImgPath = bgImgPath,
            backgroundImgBlur = bgImgBlur
        )
    }

    @Keep
    data class Config(
        var themeName: String,
        var isNightTheme: Boolean,
        var primaryColor: String,
        var accentColor: String,
        var backgroundColor: String,
        var bottomBackground: String,
        var backgroundImgPath: String?,
        var backgroundImgBlur: Int
    ) {

        override fun hashCode(): Int {
            return GSON.toJson(this).hashCode()
        }

        override fun equals(other: Any?): Boolean {
            other ?: return false
            if (other is Config) {
                return other.themeName == themeName
                        && other.isNightTheme == isNightTheme
                        && other.primaryColor == primaryColor
                        && other.accentColor == accentColor
                        && other.backgroundColor == backgroundColor
                        && other.bottomBackground == bottomBackground
                        && other.backgroundImgPath == backgroundImgPath
                        && other.backgroundImgBlur == backgroundImgBlur
            }
            return false
        }

        fun toMap() = mapOf(
            "themeName" to themeName,
            "isNightTheme" to isNightTheme,
            "primaryColor" to primaryColor,
            "accentColor" to accentColor,
            "backgroundColor" to backgroundColor,
            "bottomBackground" to bottomBackground,
            "backgroundImgPath" to backgroundImgPath,
            "backgroundImgBlur" to backgroundImgBlur
        )

    }

}

