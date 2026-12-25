package io.novelia.app.help.storage

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.net.Uri
import android.os.Environment
import androidx.core.content.edit
import androidx.core.net.toUri
import io.novelia.app.BuildConfig
import io.novelia.app.R
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.PreferKey
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookGroup
import io.novelia.app.data.entities.BookSeries
import io.novelia.app.data.entities.Bookmark
import io.novelia.app.data.entities.DictRule
import io.novelia.app.data.entities.HttpTTS
import io.novelia.app.data.entities.KeyboardAssist
import io.novelia.app.data.entities.ReplaceRule
import io.novelia.app.data.entities.RuleSub
import io.novelia.app.data.entities.SearchKeyword
import io.novelia.app.data.entities.TxtTocRule
import io.novelia.app.data.entities.readRecord.ReadRecord
import io.novelia.app.data.entities.readRecord.ReadRecordDetail
import io.novelia.app.data.entities.readRecord.ReadRecordSession
import io.novelia.app.data.repository.SettingsRepository
import io.novelia.app.help.DirectLinkUpload
import io.novelia.app.help.LauncherIconHelp
import io.novelia.app.help.book.isLocal
import io.novelia.app.help.book.upType
import io.novelia.app.help.config.LocalConfig
import io.novelia.app.help.config.ThemeConfigStore
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.parseReadStyleConfig
import io.novelia.app.help.config.validateReadStyleConfigListForRestore
import io.novelia.app.model.BookCover
import io.novelia.app.model.localBook.LocalBook
import io.novelia.app.utils.ACache
import io.novelia.app.utils.FileUtils
import io.novelia.app.utils.GSON
import io.novelia.app.utils.LogUtils
import io.novelia.app.utils.compress.ZipUtils
import io.novelia.app.utils.defaultSharedPreferences
import io.novelia.app.utils.fromJsonArray
import io.novelia.app.utils.fromJsonObject
import io.novelia.app.utils.getPrefString
import io.novelia.app.utils.isContentScheme
import io.novelia.app.utils.isUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import splitties.init.appCtx
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.util.UUID

/**
 * 恢复
 */
object Restore : KoinComponent {

    private val settingsRepository: SettingsRepository by inject()
    private const val TAG = "Restore"

    suspend fun restore(context: Context, uri: Uri) = withContext(IO) {
        BackupRestoreLock.withLock {
            LogUtils.d(TAG, "开始恢复备份 uri:$uri")
            // 只读取本次解压的内容，防止上次中断后残留的文件混入恢复。
            val staging = File(context.cacheDir, "restore-${UUID.randomUUID()}")
            try {
                try {
                    val input = if (uri.isContentScheme()) {
                        context.contentResolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())
                    } else {
                        FileInputStream(uri.path ?: throw FileNotFoundException(uri.toString()))
                    }
                    input.use { ZipUtils.unZipToPath(it, staging) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    AppLog.put("复制解压文件出错\n${e.localizedMessage}", e)
                    throw e
                }
                restoreUnzipped(staging.absolutePath)
                LocalConfig.lastBackup = System.currentTimeMillis()
            } finally {
                staging.deleteRecursively()
            }
        }
    }

    suspend fun restoreLocked(path: String) {
        BackupRestoreLock.withLock {
            restoreUnzipped(path)
        }
    }

    internal suspend fun restoreUnzipped(path: String) {
        currentCoroutineContext().ensureActive()
        // 空文件或非 ZIP 输入也可能正常读到流末尾。兼容只含部分项目的旧备份。
        val root = File(path)
        val hasBackup = Backup.backupFileNames.any { name ->
            val file = File(root, name)
            file.isFile && file.length() > 0
        }
        require(hasBackup) { appCtx.getString(R.string.invalid_format) }
        restore(path)
    }

    private suspend fun restore(path: String) {
        // 先完整解析设置，避免损坏的 XML 在书架等内容已写入后才报错。
        val config = File(path, "config.xml").takeIf { it.exists() }?.let(::readXmlToMap)
        fileToListT<Book>(path, "bookshelf.json")?.let {
            it.forEach { book ->
                book.upType()
            }
            val restoredBooks = it.filter { book ->
                io.novelia.app.data.novelia.NoveliaBookMirror.isRetainedThroughPurge(book.origin)
            }
            val restorePlan = planBookRestore(
                restoredBooks = restoredBooks,
                existingBooks = appDb.bookDao.all,
                ignoreLocalBook = BackupConfig.ignoreLocalBook,
                locationStatus = ::localBookLocationStatus,
            )
            restorePlan.booksToUpsert
                .filter { book -> book.isLocal }
                .forEach { book ->
                    book.coverUrl = LocalBook.getCoverPath(book)
                }
            appDb.runInTransaction {
                if (restorePlan.booksToDelete.isNotEmpty()) {
                    appDb.bookDao.delete(*restorePlan.booksToDelete.toTypedArray())
                }
                if (restorePlan.booksToUpdate.isNotEmpty()) {
                    appDb.bookDao.update(*restorePlan.booksToUpdate.toTypedArray())
                }
                if (restorePlan.booksToInsert.isNotEmpty()) {
                    appDb.bookDao.insert(*restorePlan.booksToInsert.toTypedArray())
                }
            }
        }
        fileToListT<Bookmark>(path, "bookmark.json")?.let {
            try {
                appDb.bookmarkDao.insert(*it.toTypedArray())
            } catch (_: SQLiteConstraintException) {
            }
        }
        fileToListT<BookGroup>(path, "bookGroup.json")?.let {
            try {
                appDb.bookGroupDao.insert(*it.toTypedArray())
            } catch (_: SQLiteConstraintException) {
            }
        }
        fileToListT<BookSeries>(path, "bookSeries.json")?.let { series ->
            series.forEach { appDb.bookSeriesDao.insert(it) }
        }
        // Legacy bookSource.json entries are intentionally ignored.
        fileToListT<ReplaceRule>(path, "replaceRule.json")?.let {
            try {
                appDb.replaceRuleDao.insert(*it.toTypedArray())
            } catch (_: SQLiteConstraintException) {
            }
        }
        fileToListT<SearchKeyword>(path, "searchHistory.json")?.let {
            try {
                appDb.searchKeywordDao.insert(*it.toTypedArray())
            } catch (_: SQLiteConstraintException) {
            }
        }
        fileToListT<RuleSub>(path, "sourceSub.json")?.let {
            try {
                appDb.ruleSubDao.insert(*it.toTypedArray())
            } catch (_: SQLiteConstraintException) {
            }
        }
        fileToListT<TxtTocRule>(path, "txtTocRule.json")?.let {
            try {
                appDb.txtTocRuleDao.insert(*it.toTypedArray())
            } catch (_: SQLiteConstraintException) {
            }
        }
        fileToListT<HttpTTS>(path, "httpTTS.json")?.let {
            try {
                appDb.httpTTSDao.insert(*it.toTypedArray())
            } catch (_: SQLiteConstraintException) {
            }
        }
        fileToListT<DictRule>(path, "dictRule.json")?.let {
            try {
                appDb.dictRuleDao.insert(*it.toTypedArray())
            } catch (_: SQLiteConstraintException) {
            }
        }
        fileToListT<KeyboardAssist>(path, "keyboardAssists.json")?.let {
            try {
                appDb.keyboardAssistsDao.insert(*it.toTypedArray())
            } catch (_: SQLiteConstraintException) {
            }
        }
        fileToListT<ReadRecord>(path, "readRecord.json")?.let {
            it.forEach { readRecord ->
                val recordKey = resolveReadRecordKey(
                    recordKey = readRecord.recordKey.orEmpty(),
                    bookUrl = "",
                    bookName = readRecord.bookName,
                    bookAuthor = readRecord.bookAuthor,
                )
                val normalized = readRecord.copy(recordKey = recordKey)
                val time = appDb.readRecordDao.getReadTime(recordKey)
                if (time == null || time < normalized.readTime) {
                    try {
                        appDb.readRecordDao.insert(normalized)
                    } catch (_: SQLiteConstraintException) {
                    }
                }
            }
        }
        fileToListT<ReadRecordDetail>(path, "readRecordDetail.json")?.let {
            it.forEach { detail ->
                val recordKey = resolveReadRecordKey(
                    recordKey = detail.recordKey.orEmpty(),
                    bookUrl = "",
                    bookName = detail.bookName,
                    bookAuthor = detail.bookAuthor,
                )
                try {
                    appDb.readRecordDao.insertDetail(detail.copy(recordKey = recordKey))
                } catch (_: SQLiteConstraintException) {
                }
            }
        }
        fileToListT<ReadRecordSession>(path, "readRecordSession.json")?.let {
            it.forEach { session ->
                val recordKey = resolveReadRecordKey(
                    recordKey = session.recordKey.orEmpty(),
                    bookUrl = session.bookUrl,
                    bookName = session.bookName,
                    bookAuthor = session.bookAuthor,
                )
                try {
                    appDb.readRecordDao.insertSession(session.copy(recordKey = recordKey))
                } catch (_: SQLiteConstraintException) {
                }
            }
        }
        File(path, DirectLinkUpload.ruleFileName).takeIf {
            it.exists()
        }?.runCatching {
            val json = readText()
            ACache.get(cacheDir = false).put(DirectLinkUpload.ruleFileName, json)
        }?.onFailure {
            AppLog.put("恢复直链上传出错\n${it.localizedMessage}", it)
        }
        val failedItems = restoreAppearance(File(path))

        config?.let { applyConfigMap(it) }
        if (!BackupConfig.ignoreReadConfig) {
            // 两个阅读配置文件与 config.xml（含 readStyleSelect / shareLayout）都落地后再整体重读，
            // 既避免 shareConfig 兜底取到旧列表，也保证样式状态与恢复后的选中样式、共享开关一致。
            ReadBookConfig.initConfigs()
            ReadBookConfig.initShareConfig()
        }

        withContext(Main) {
            delay(100)
            if (!BuildConfig.DEBUG) {
                LauncherIconHelp.changeIcon(appCtx.getPrefString(PreferKey.launcherIcon))
            }
            ThemeConfigStore.applyDayNight(appCtx)
        }
        // 先完成其余设置的应用和刷新，再向所有恢复入口报告未恢复的项目。
        check(failedItems.isEmpty()) {
            appCtx.getString(R.string.restore_incomplete, failedItems.joinToString { appCtx.getString(it) })
        }
    }

    /** 旧备份可缺少这些文件。某一项损坏时保留原配置，继续恢复其他项目。 */
    internal suspend fun restoreAppearance(root: File): Set<Int> {
        val failures = mutableSetOf<Int>()

        suspend fun restoreItem(name: String, label: Int, apply: suspend File.() -> Unit) {
            currentCoroutineContext().ensureActive()
            val file = File(root, name)
            if (!file.exists()) return
            try {
                file.apply()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failures += label
                AppLog.put("恢复 $name 出错\n${e.localizedMessage}", e)
            }
        }

        if (!BackupConfig.ignoreThemeConfig) {
            restoreItem(ThemeConfigStore.configFileName, R.string.theme_config) {
                val themes = GSON.fromJsonArray<ThemeConfigStore.Config>(readText()).getOrThrow()
                require(themes.isNotEmpty() && themes.all { !it.themeName.isNullOrBlank() && ThemeConfigStore.validateConfig(it) })
                FileUtils.copyFileAtomic(this, ThemeConfigStore.configFilePath)
                ThemeConfigStore.upConfig()
            }
        }
        if (!BackupConfig.ignoreCoverConfig) {
            restoreItem(BookCover.configFileName, R.string.cover_rule) {
                val json = readText()
                val rule = GSON.fromJsonObject<BookCover.CoverRule>(json).getOrThrow()
                require(!rule.searchUrl.isNullOrBlank() && !rule.coverRule.isNullOrBlank())
                BookCover.saveCoverRule(json)
            }
        }
        if (!BackupConfig.ignoreReadConfig) {
            restoreItem(ReadBookConfig.configFileName, R.string.read_config) {
                validateReadStyleConfigListForRestore(GSON, readText()).getOrThrow()
                FileUtils.copyFileAtomic(this, ReadBookConfig.configFilePath)
            }
            restoreItem(ReadBookConfig.shareConfigFileName, R.string.read_config) {
                parseReadStyleConfig(GSON, readText()).getOrThrow()
                FileUtils.copyFileAtomic(this, ReadBookConfig.shareConfigFilePath)
            }
        }
        return failures
    }

    private suspend fun applyConfigMap(map: Map<String, Any?>) {
        val finalMap = mutableMapOf<String, Any>()
        appCtx.defaultSharedPreferences.edit {
            map.forEach { (key, value) ->
                if (BackupConfig.keyIsNotIgnore(key)) {
                    if (value != null) {
                        when (value) {
                            is Int -> { putInt(key, value); finalMap[key] = value }
                            is Boolean -> { putBoolean(key, value); finalMap[key] = value }
                            is Long -> { putLong(key, value); finalMap[key] = value }
                            is Double -> { // JSON 数字会被解析为 Double
                                val floatValue = value.toFloat()
                                putFloat(key, floatValue)
                                finalMap[key] = floatValue
                            }
                            is Float -> { putFloat(key, value); finalMap[key] = value }
                            is String -> { putString(key, value); finalMap[key] = value }
                        }
                    }
                }
            }
        }
        // 同步恢复到 DataStore
        settingsRepository.batchPutFromMap(finalMap)
    }

    private fun readXmlToMap(file: File): Map<String, Any?> {
        val map = mutableMapOf<String, Any?>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        FileInputStream(file).use { fis ->
            parser.setInput(fis, "UTF-8")
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG) {
                    val tagName = parser.name
                    val name = parser.getAttributeValue(null, "name")
                    if (name != null) {
                        when (tagName) {
                            "string" -> map[name] = parser.nextText()
                            "int" -> map[name] = parser.getAttributeValue(null, "value").toInt()
                            "long" -> map[name] = parser.getAttributeValue(null, "value").toLong()
                            "float" -> map[name] = parser.getAttributeValue(null, "value").toFloat()
                            "boolean" -> map[name] = parser.getAttributeValue(null, "value").toBoolean()
                        }
                    }
                }
                eventType = parser.next()
            }
        }
        return map
    }

    private fun localBookLocationStatus(bookUrl: String): LocalBookLocationStatus {
        val uri = bookUrl.takeIf { it.isUri() }?.toUri()
        if (uri?.isContentScheme() == true) {
            // Provider 离线、临时权限问题与文件确实删除无法可靠区分，失败时保守保留记录。
            return kotlin.runCatching {
                if (appCtx.contentResolver.openInputStream(uri)?.use { true } == true) {
                    LocalBookLocationStatus.Available
                } else {
                    LocalBookLocationStatus.Unknown
                }
            }.getOrDefault(LocalBookLocationStatus.Unknown)
        }

        val file = File(uri?.path ?: bookUrl)
        if (file.isFile) return LocalBookLocationStatus.Available
        return when (runCatching { Environment.getExternalStorageState(file) }.getOrNull()) {
            Environment.MEDIA_MOUNTED,
            Environment.MEDIA_MOUNTED_READ_ONLY -> LocalBookLocationStatus.Missing

            else -> LocalBookLocationStatus.Unknown
        }
    }

    private inline fun <reified T> fileToListT(path: String, fileName: String): List<T>? {
        try {
            val file = File(path, fileName)
            if (file.exists()) {
                LogUtils.d(TAG, "阅读恢复备份 $fileName 文件大小 ${file.length()}")
                FileInputStream(file).use {
                    return GSON.fromJsonArray<T>(it).getOrThrow().also { list ->
                        LogUtils.d(TAG, "阅读恢复备份 $fileName 列表大小 ${list.size}")
                    }
                }
            } else {
                LogUtils.d(TAG, "阅读恢复备份 $fileName 文件不存在")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.put("$fileName\n读取解析出错\n${e.localizedMessage}", e)
            // 损坏的文件不能当成缺失，否则恢复会静默跳过数据。
            throw e
        }
        return null
    }

    private fun resolveReadRecordKey(
        recordKey: String,
        bookUrl: String,
        bookName: String,
        bookAuthor: String,
    ): String {
        if (recordKey.isNotBlank() &&
            !recordKey.startsWith(io.novelia.app.data.novelia.NoveliaBookMirror.LEGACY_READ_RECORD_KEY_PREFIX)
        ) return recordKey

        io.novelia.app.data.novelia.NoveliaBookMirror.parseWebBookUrl(bookUrl)?.let { (providerId, novelId) ->
            return io.novelia.app.data.novelia.NoveliaBookMirror.stableId(
                io.novelia.app.domain.novelia.NoveliaContentKind.Web,
                providerId,
                novelId,
            )
        }
        io.novelia.app.data.novelia.NoveliaBookMirror.parseWenkuBookUrl(bookUrl)?.let { novelId ->
            return io.novelia.app.data.novelia.NoveliaBookMirror.stableId(
                io.novelia.app.domain.novelia.NoveliaContentKind.Wenku,
                novelId,
            )
        }
        appDb.bookDao.getBook(bookUrl)?.let {
            return io.novelia.app.data.novelia.WenkuVolumeBooks.readRecordKey(it)
        }
        val book = appDb.bookDao.getBook(bookName, bookAuthor)
            ?: io.novelia.app.data.repository.pickPreferredRecentBook(
                named = appDb.bookDao.findByName(bookName),
                author = bookAuthor,
            )
        return book?.let(io.novelia.app.data.novelia.WenkuVolumeBooks::readRecordKey)
            ?: recordKey.takeIf { it.isNotBlank() }
            ?: io.novelia.app.data.novelia.NoveliaBookMirror.legacyReadRecordKey(bookName, bookAuthor)
    }

}

