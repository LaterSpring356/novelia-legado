package io.novelia.app.help.storage

import io.novelia.app.R
import io.novelia.app.constant.PreferKey
import io.novelia.app.utils.FileUtils
import io.novelia.app.utils.GSON
import io.novelia.app.utils.fromJsonObject
import splitties.init.appCtx

/**
 * 备份配置
 */
@Suppress("ConstPropertyName")
object BackupConfig {

    private val ignoreConfigPath = FileUtils.getPath(appCtx.filesDir, "restoreIgnore.json")
    val ignoreConfig: HashMap<String, Boolean> by lazy {
        val file = FileUtils.createFileIfNotExist(ignoreConfigPath)
        val json = file.readText()
        GSON.fromJsonObject<HashMap<String, Boolean>>(json).getOrNull() ?: hashMapOf()
    }

    private const val readConfigKey = "readConfig"
    private const val themeConfigKey = "themeConfig"
    private const val coverConfigKey = "coverConfig"
    private const val localBookKey = "localBook"

    //配置忽略key
    val ignoreKeys = arrayOf(
        readConfigKey,
        PreferKey.themeMode,
        themeConfigKey,
        coverConfigKey,
        PreferKey.bookshelfLayout,
        PreferKey.showRss,
        PreferKey.threadCount,
        localBookKey
    )

    //配置忽略标题
    val ignoreTitle = arrayOf(
        appCtx.getString(R.string.read_config),
        appCtx.getString(R.string.theme_mode),
        appCtx.getString(R.string.theme_config),
        appCtx.getString(R.string.cover_config),
        appCtx.getString(R.string.bookshelf_layout),
        appCtx.getString(R.string.show_rss),
        appCtx.getString(R.string.thread_count),
        appCtx.getString(R.string.local_book)
    )

    //自动忽略keys
    private val ignorePrefKeys = arrayOf(
        PreferKey.defaultCover,
        PreferKey.defaultCoverDark,
        PreferKey.backupPath,
        PreferKey.defaultBookTreeUri,
        PreferKey.launcherIcon,
        PreferKey.bitmapCacheSize,
        PreferKey.readAloudWakeLock,
        PreferKey.audioPlayWakeLock
    )

    fun isRestoreCategoryIgnored(category: String): Boolean = when (category) {
        BackupConfigCategories.read -> ignoreReadConfig
        BackupConfigCategories.theme -> ignoreThemeConfig
        BackupConfigCategories.cover -> ignoreCoverConfig
        else -> false
    }

    private val bookshelfTagPrefKeys = setOf(
        PreferKey.bookshelfShowTag,
        PreferKey.bookshelfShowCustomTags,
        PreferKey.bookshelfShowSourceTags,
        PreferKey.bookshelfShowWordCount,
    )

    fun keyIsNotIgnore(key: String, isBackup: Boolean = false): Boolean {
        if (ignorePrefKeys.contains(key)) return false
        if (isBackup) return true
        return when {
            ignoreReadConfig && BackupConfigCategories.readPrefKeys.contains(key) -> false
            ignoreThemeConfig && BackupConfigCategories.themePrefKeys.contains(key) -> false
            ignoreCoverConfig && BackupConfigCategories.coverPrefKeys.contains(key) -> false
            PreferKey.themeMode == key && ignoreThemeMode -> false
            PreferKey.bookshelfLayout == key && ignoreBookshelfLayout -> false
            ignoreBookshelfLayout && key in bookshelfTagPrefKeys -> false
            PreferKey.showRss == key && ignoreShowRss -> false
            PreferKey.threadCount == key && ignoreThreadCount -> false
            else -> true
        }
    }

    val ignoreReadConfig: Boolean
        get() = ignoreConfig[readConfigKey] == true
    val ignoreThemeMode: Boolean
        get() = ignoreConfig[PreferKey.themeMode] == true
    val ignoreThemeConfig: Boolean
        get() = ignoreConfig[themeConfigKey] == true
    val ignoreCoverConfig: Boolean
        get() = ignoreConfig[coverConfigKey] == true
    val ignoreBookshelfLayout: Boolean
        get() = ignoreConfig[PreferKey.bookshelfLayout] == true
    val ignoreShowRss: Boolean
        get() = ignoreConfig[PreferKey.showRss] == true
    val ignoreThreadCount: Boolean
        get() = ignoreConfig[PreferKey.threadCount] == true
    val ignoreLocalBook: Boolean
        get() = ignoreConfig[localBookKey] == true

    fun saveIgnoreConfig() {
        val json = GSON.toJson(ignoreConfig)
        FileUtils.createFileIfNotExist(ignoreConfigPath).writeText(json)
    }

}

