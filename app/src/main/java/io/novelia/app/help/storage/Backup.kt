package io.novelia.app.help.storage

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import io.novelia.app.BuildConfig
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.PreferKey
import io.novelia.app.data.appDb
import io.novelia.app.domain.model.BackupRestoreProgress
import io.novelia.app.domain.model.BackupRestoreStage
import io.novelia.app.exception.NoStackTraceException
import io.novelia.app.help.DirectLinkUpload
import io.novelia.app.help.config.AppConfig
import io.novelia.app.help.config.LocalConfig
import io.novelia.app.help.config.ThemeConfigStore
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.coroutine.Coroutine
import io.novelia.app.model.BookCover
import io.novelia.app.utils.FileUtils
import io.novelia.app.utils.GSON
import io.novelia.app.utils.LogUtils
import io.novelia.app.utils.compress.ZipUtils
import io.novelia.app.utils.createFolderIfNotExist
import io.novelia.app.data.repository.dataStore
import io.novelia.app.utils.externalFiles
import kotlinx.coroutines.flow.first
import io.novelia.app.utils.getFile
import io.novelia.app.utils.isContentScheme
import io.novelia.app.utils.normalizeFileName
import io.novelia.app.utils.openInputStream
import io.novelia.app.utils.openOutputStream
import io.novelia.app.utils.outputStream
import io.novelia.app.utils.writeToOutputStream
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.CRC32
import java.util.zip.CheckedInputStream
import java.util.zip.ZipFile

/**
 * 备份
 */
object Backup {

    val backupPath: String by lazy {
        appCtx.filesDir.getFile("backup").createFolderIfNotExist().absolutePath
    }
    val zipFilePath = "${appCtx.externalFiles.absolutePath}${File.separator}tmp_backup.zip"

    private const val TAG = "Backup"

    internal val backupFileNames by lazy {
        listOf(
            BACKUP_MANIFEST_FILE_NAME,
            "bookshelf.json",
            "bookmark.json",
            "bookGroup.json",
            "bookSeries.json",
            "replaceRule.json",
            "readRecord.json",
            "readRecordDetail.json",
            "readRecordSession.json",
            "searchHistory.json",
            "sourceSub.json",
            "txtTocRule.json",
            "httpTTS.json",
            "keyboardAssists.json",
            "dictRule.json",
            DirectLinkUpload.ruleFileName,
            ReadBookConfig.configFileName,
            ReadBookConfig.shareConfigFileName,
            ThemeConfigStore.configFileName,
            BookCover.configFileName,
            BackupConfigPayloadCodec.readConfigPayloadFileName,
            BackupConfigPayloadCodec.themeConfigPayloadFileName,
            BackupConfigPayloadCodec.coverConfigPayloadFileName,
            BackupConfigPayloadCodec.settingsPayloadFileName,
            "config.xml"
        )
    }

    internal val backupPayloadFileNames: List<String>
        get() = backupFileNames.filterNot { it == BACKUP_MANIFEST_FILE_NAME }

    private fun getNowZipFileName(): String {
        val backupDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            .format(Date(System.currentTimeMillis()))
        return "backup${backupDate}.zip".normalizeFileName()
    }

    private fun shouldBackup(): Boolean {
        val lastBackup = LocalConfig.lastBackup
        return lastBackup + TimeUnit.DAYS.toMillis(1) < System.currentTimeMillis()
    }

    fun autoBack(context: Context) {
        if (shouldBackup()) {
            Coroutine.async {
                BackupRestoreLock.withLock {
                    if (shouldBackup()) {
                        backup(context, AppConfig.backupPath, UUID.randomUUID().toString())
                    }
                }
            }.onError {
                AppLog.put("自动备份失败\n${it.localizedMessage}")
            }
        }
    }

    private fun emitProgress(
        operationId: String,
        stage: BackupRestoreStage,
        current: Int = 0,
        total: Int = 0,
        failures: Int = 0,
    ) {
        BackupRestoreProgressBus.emit(
            BackupRestoreProgress(
                operationId = operationId,
                stage = stage,
                current = current,
                total = total,
                failures = failures,
            ),
        )
    }

    suspend fun backupLocked(context: Context, path: String?) {
        val operationId = UUID.randomUUID().toString()
        emitProgress(operationId, BackupRestoreStage.PREPARE)
        try {
            BackupRestoreLock.withLock {
                withContext(IO) {
                    backup(context, path, operationId)
                }
            }
            emitProgress(operationId, BackupRestoreStage.COMPLETE, current = 1, total = 1)
        } catch (e: Exception) {
            emitProgress(operationId, BackupRestoreStage.PREPARE, failures = 1)
            throw e
        }
    }

    private suspend fun backup(context: Context, path: String?, operationId: String) {
        LogUtils.d(TAG, "开始备份 path:$path")
        try {
            writeBackup(context, path, operationId)
            currentCoroutineContext().ensureActive()
            LocalConfig.lastBackup = System.currentTimeMillis()
        } finally {
            clearCacheLocked()
        }
    }

    private suspend fun writeBackup(context: Context, path: String?, operationId: String) {
        emitProgress(operationId, BackupRestoreStage.EXPORT_DATABASE)
        FileUtils.delete(backupPath)
        writeListToJson(appDb.bookDao.all, "bookshelf.json", backupPath)
        writeListToJson(appDb.bookmarkDao.all, "bookmark.json", backupPath)
        writeListToJson(appDb.bookGroupDao.all, "bookGroup.json", backupPath)
        writeListToJson(appDb.bookSeriesDao.all(), "bookSeries.json", backupPath)
        writeListToJson(appDb.replaceRuleDao.all, "replaceRule.json", backupPath)
        writeListToJson(appDb.readRecordDao.all, "readRecord.json", backupPath)
        writeListToJson(appDb.readRecordDao.allDetail, "readRecordDetail.json", backupPath)
        writeListToJson(appDb.readRecordDao.allSession, "readRecordSession.json", backupPath)
        writeListToJson(appDb.searchKeywordDao.all, "searchHistory.json", backupPath)
        writeListToJson(appDb.ruleSubDao.all, "sourceSub.json", backupPath)
        writeListToJson(appDb.txtTocRuleDao.all, "txtTocRule.json", backupPath)
        writeListToJson(appDb.httpTTSDao.all, "httpTTS.json", backupPath)
        writeListToJson(appDb.keyboardAssistsDao.all, "keyboardAssists.json", backupPath)
        writeListToJson(appDb.dictRuleDao.all, "dictRule.json", backupPath)
        currentCoroutineContext().ensureActive()
        emitProgress(operationId, BackupRestoreStage.EXPORT_DATABASE, current = 1, total = 1)
        GSON.toJson(ReadBookConfig.configList).let {
            FileUtils.createFileIfNotExist(backupPath + File.separator + ReadBookConfig.configFileName)
                .writeText(it)
        }
        GSON.toJson(ReadBookConfig.shareConfig).let {
            FileUtils.createFileIfNotExist(backupPath + File.separator + ReadBookConfig.shareConfigFileName)
                .writeText(it)
        }
        GSON.toJson(ThemeConfigStore.configList).let {
            FileUtils.createFileIfNotExist(backupPath + File.separator + ThemeConfigStore.configFileName)
                .writeText(it)
        }
        DirectLinkUpload.getConfig()?.let {
            FileUtils.createFileIfNotExist(backupPath + File.separator + DirectLinkUpload.ruleFileName)
                .writeText(GSON.toJson(it))
        }
        BookCover.getConfig()?.let {
            FileUtils.createFileIfNotExist(backupPath + File.separator + BookCover.configFileName)
                .writeText(GSON.toJson(it))
        }
        currentCoroutineContext().ensureActive()
        val configMap = appCtx.dataStore.data.first()
            .asMap()
            .mapKeys { it.key.name }
        val xmlBuilder = StringBuilder()
        xmlBuilder.append("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n")
        xmlBuilder.append("<map>\n")
        configMap.forEach { (key, value) ->
            if (BackupConfig.keyIsNotIgnore(key, true)) {
                when (value) {
                    is String -> xmlBuilder.append("    <string name=\"$key\">${value.replace("&", "&amp;").replace("<", "&lt;")}</string>\n")
                    is Int -> xmlBuilder.append("    <int name=\"$key\" value=\"$value\" />\n")
                    is Long -> xmlBuilder.append("    <long name=\"$key\" value=\"$value\" />\n")
                    is Float -> xmlBuilder.append("    <float name=\"$key\" value=\"$value\" />\n")
                    is Boolean -> xmlBuilder.append("    <boolean name=\"$key\" value=\"$value\" />\n")
                }
            }
        }
        xmlBuilder.append("</map>")
        FileUtils.createFileIfNotExist(backupPath + File.separator + "config.xml")
            .writeText(xmlBuilder.toString())

        val backupConfigValues = configMap.filterKeys { BackupConfig.keyIsNotIgnore(it, true) }
        val splitConfigValues = BackupConfigPayloadCodec.split(backupConfigValues) {
            BackupConfigCategories.configCategoryForKey(it)
        }
        BackupConfigPayloadCodec.preferenceFileByCategory.forEach { (category, fileName) ->
            val encoded = BackupConfigPayloadCodec.encode(splitConfigValues[category].orEmpty())
            File(backupPath, fileName).writeText(encoded.json.orEmpty())
            if (encoded.unsupportedKeys.isNotEmpty()) {
                AppLog.put("备份配置包含不受支持的值：${encoded.unsupportedKeys.joinToString()}")
            }
        }

        currentCoroutineContext().ensureActive()
        val manifest = BackupManifestScanner.buildManifest(File(backupPath), BuildConfig.VERSION_NAME)
        File(backupPath, BACKUP_MANIFEST_FILE_NAME).writeText(BackupManifestCodec.toJson(manifest))
        emitProgress(operationId, BackupRestoreStage.GENERATE_MANIFEST, current = 1, total = 1)
        val zipFileName = getNowZipFileName()
        val paths = backupFileNames.map { File(backupPath, it).absolutePath }
        FileUtils.delete(zipFilePath)
        val backupFileName = if (AppConfig.onlyLatestBackup) {
            "backup.zip"
        } else {
            zipFileName
        }
        check(ZipUtils.zipFiles(paths, zipFilePath)) { "生成备份压缩包失败" }
        ZipFile(zipFilePath).use { zip ->
            check(zip.getEntry("config.xml") != null) { "备份压缩包缺少配置文件" }
        }
        emitProgress(operationId, BackupRestoreStage.GENERATE_ZIP, current = 1, total = 1)
        currentCoroutineContext().ensureActive()
        emitProgress(operationId, BackupRestoreStage.WRITE_LOCAL)
        when {
            path.isNullOrBlank() -> {
                copyBackup(context.externalFiles, backupFileName)
            }

            path.isContentScheme() -> {
                copyBackup(context, path.toUri(), backupFileName)
            }

            else -> {
                copyBackup(File(path), backupFileName)
            }
        }
    }

    private suspend fun writeListToJson(list: List<Any>, fileName: String, path: String) {
        currentCoroutineContext().ensureActive()
        withContext(IO) {
            if (list.isNotEmpty()) {
                LogUtils.d(TAG, "阅读备份 $fileName 列表大小 ${list.size}")
                val file = FileUtils.createFileIfNotExist(path + File.separator + fileName)
                file.outputStream().buffered().use {
                    GSON.writeToOutputStream(it, list)
                }
                LogUtils.d(TAG, "阅读备份 $fileName 写入大小 ${file.length()}")
            } else {
                LogUtils.d(TAG, "阅读备份 $fileName 列表为空")
            }
        }
    }

    private suspend fun copyBackup(context: Context, uri: Uri, fileName: String) {
        val directory = DocumentFile.fromTreeUri(context, uri)
            ?: throw NoStackTraceException("无法打开备份目录")
        val previous = directory.findFile(fileName)
        check(previous == null || previous.isFile) { "备份目标不是普通文件，已保留原内容" }
        saveBackupDocument(
            fileName, previous,
            create = { name ->
                val file = directory.createFile("application/zip", name)
                    ?: throw NoStackTraceException("无法创建备份文件")
                check(file.uri != previous?.uri) { "无法创建独立的备份文件" }
                file
            },
            write = { target, from ->
                val source = File(zipFilePath)
                val expected = from?.length() ?: source.length()
                val input = if (from == null) source.inputStream() else from.openInputStream()
                    ?: throw NoStackTraceException("无法读取原备份")
                val checksum = CRC32()
                val copied = CheckedInputStream(input, checksum).use { stream ->
                    val output = if (target === previous) {
                        context.contentResolver.openOutputStream(target.uri, "wt")
                    } else {
                        target.openOutputStream()
                    } ?: throw NoStackTraceException("无法写入备份文件")
                    output.use { stream.copyTo(it) }
                }
                val size = target.length()
                check((expected <= 0 || copied == expected) && (size <= 0 || copied == size)) {
                    "备份文件写入不完整"
                }
                // 提供方未报告大小或不能重命名时，重新读取验证，确保回滚副本可用。
                if (size <= 0 || from != null || target === previous) {
                    val stored = CRC32()
                    val length = target.openInputStream()?.use { stream ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var total = 0L
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            stored.update(buffer, 0, count)
                            total += count
                        }
                        total
                    }
                    check(length == copied && stored.value == checksum.value) { "备份文件校验失败" }
                }
            },
            rename = DocumentFile::renameTo,
            delete = { if (!it.delete()) AppLog.put("备份临时文件未能清理：${it.name}") }
        )
    }

    private suspend fun copyBackup(rootFile: File, fileName: String) {
        rootFile.createFolderIfNotExist()
        val pending = File.createTempFile("backup-", ".tmp", rootFile)
        try {
            val source = File(zipFilePath)
            pending.outputStream().use { out -> source.inputStream().use { it.copyTo(out) } }
            check(pending.length() == source.length()) { "备份文件写入不完整" }
            currentCoroutineContext().ensureActive()
            // 临时文件与目标同目录。无法原子替换时保留旧包，避免直接截断它。
            Files.move(
                pending.toPath(), File(rootFile, fileName).toPath(),
                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (e: AtomicMoveNotSupportedException) {
            throw IOException("当前目录不支持安全替换备份，请选择其他备份目录", e)
        } catch (e: UnsupportedOperationException) {
            throw IOException("当前目录不支持安全替换备份，请选择其他备份目录", e)
        } finally {
            pending.delete()
        }
    }

    suspend fun clearCache() = BackupRestoreLock.withLock { clearCacheLocked() }

    private fun clearCacheLocked() {
        FileUtils.delete(backupPath)
        FileUtils.delete(zipFilePath)
    }
}

/**
 * 首次写入也先暂存。write 的来源为 null 时写入本次压缩包，否则复制旧文档。
 * 不支持重命名的提供方只能原地写入，开始之前必须已验证可供恢复的完整副本。
 */
internal suspend fun <T : Any> saveBackupDocument(
    fileName: String,
    previous: T?,
    create: (String) -> T,
    write: (target: T, from: T?) -> Unit,
    rename: (T, String) -> Boolean,
    delete: (T) -> Unit
) {
    suspend fun createVerified(name: String, from: T? = null): T {
        val document = create(name)
        try {
            write(document, from)
            currentCoroutineContext().ensureActive()
            return document
        } catch (error: Exception) {
            delete(document)
            throw error
        }
    }

    val token = UUID.randomUUID()
    val pending = createVerified("pending-$token.zip")
    var moved = false
    try {
        if (previous == null) {
            moved = rename(pending, fileName)
            if (!moved) createVerified(fileName)
            return
        }

        val savedName = "previous-$token.zip"
        val renamed = rename(previous, savedName)
        val saved = if (renamed) previous else createVerified(savedName, previous)
        try {
            if (renamed) {
                moved = rename(pending, fileName)
                check(moved) { "备份文件重命名失败" }
            } else {
                write(previous, null)
            }
        } catch (error: Exception) {
            try {
                if (renamed) check(rename(saved, fileName)) else write(previous, saved)
            } catch (rollbackError: Exception) {
                error.addSuppressed(rollbackError)
                throw IOException("替换失败，原备份保存在 $savedName", error)
            }
            if (!renamed) delete(saved)
            throw error
        }
        delete(saved)
    } finally {
        if (!moved) delete(pending)
    }
}
