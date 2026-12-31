// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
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
import io.novelia.app.data.repository.dataStore
import io.novelia.app.domain.model.BackupRestoreProgress
import io.novelia.app.domain.model.BackupRestoreStage
import io.novelia.app.domain.model.RestoreCategoryResult
import io.novelia.app.domain.model.RestoreFailureReason
import io.novelia.app.domain.model.RestoreMode
import io.novelia.app.domain.model.RestoreOperationResult
import io.novelia.app.domain.model.RestorePreview
import io.novelia.app.help.DirectLinkUpload
import io.novelia.app.help.LauncherIconHelp
import io.novelia.app.help.book.isLocal
import io.novelia.app.help.book.upType
import io.novelia.app.help.config.LocalConfig
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.ThemeConfigStore
import io.novelia.app.help.config.parseReadStyleConfig
import io.novelia.app.help.config.validateReadStyleConfigListForRestore
import io.novelia.app.model.BookCover
import io.novelia.app.model.localBook.LocalBook
import io.novelia.app.utils.FileUtils
import io.novelia.app.utils.GSON
import io.novelia.app.utils.LogUtils
import io.novelia.app.utils.defaultSharedPreferences
import io.novelia.app.utils.fromJsonArray
import io.novelia.app.utils.fromJsonObject
import io.novelia.app.utils.getPrefString
import io.novelia.app.utils.isContentScheme
import io.novelia.app.utils.isUri
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import splitties.init.appCtx
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.util.UUID

/**
 * 恢复
 */
object Restore : KoinComponent {

    private val settingsRepository: SettingsRepository by inject()
    private const val TAG = "Restore"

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

    private data class ConfigRestoreTracker(
        val snapshotKeys: MutableSet<String> = mutableSetOf(),
        val writtenKeys: MutableSet<String> = mutableSetOf(),
        val ignoredKeys: MutableSet<String> = mutableSetOf(),
        val unsupportedKeys: MutableSet<String> = mutableSetOf(),
        val failedKeys: MutableSet<String> = mutableSetOf(),
    )

    suspend fun restore(
        context: Context,
        uri: Uri,
        mode: RestoreMode = RestoreMode.USE_BACKUP,
        selectedCategories: Set<String>? = null,
        categoryModes: Map<String, RestoreMode> = emptyMap(),
    ): RestoreOperationResult = withContext(IO) {
        val scopeContext = currentCoroutineContext()
        val operationId = UUID.randomUUID().toString()
        emitProgress(operationId, BackupRestoreStage.PREPARE)
        try {
            BackupRestoreLock.withLock {
                LogUtils.d(TAG, "开始恢复备份 uri:$uri")
                val staging = File(context.cacheDir, "restore-${UUID.randomUUID()}")
                try {
                    try {
                        val input = if (uri.isContentScheme()) {
                            context.contentResolver.openInputStream(uri)
                                ?: throw FileNotFoundException(uri.toString())
                        } else {
                            FileInputStream(uri.path ?: throw FileNotFoundException(uri.toString()))
                        }
                        input.use { stream ->
                            BackupZipExtractor.extract(stream, staging) {
                                scopeContext.ensureActive()
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        AppLog.put("复制解压文件出错\n${e.localizedMessage}", e)
                        throw e
                    }
                    emitProgress(operationId, BackupRestoreStage.READ_BACKUP, current = 1, total = 3)
                    val root = normalizeBackupRoot(staging)
                    emitProgress(operationId, BackupRestoreStage.RESTORE_DATABASE, current = 2, total = 3)
                    val result = restoreUnzipped(
                        path = root.absolutePath,
                        selectedCategories = selectedCategories,
                        mode = mode,
                        categoryModes = categoryModes,
                    )
                    LocalConfig.lastBackup = System.currentTimeMillis()
                    emitProgress(operationId, BackupRestoreStage.COMPLETE, current = 3, total = 3)
                    result
                } finally {
                    staging.deleteRecursively()
                }
            }
        } catch (e: Exception) {
            emitProgress(operationId, BackupRestoreStage.PREPARE, failures = 1)
            throw e
        }
    }

    suspend fun restoreLocked(path: String): RestoreOperationResult {
        return BackupRestoreLock.withLock {
            restoreUnzipped(path)
        }
    }

    /** 只解压并扫描备份，不执行任何恢复写入。 */
    suspend fun preview(context: Context, uri: Uri): RestorePreview = withContext(IO) {
        val scopeContext = currentCoroutineContext()
        val previewDir = File(context.cacheDir, "backup-preview-${UUID.randomUUID()}")
        try {
            val input = if (uri.isContentScheme()) {
                context.contentResolver.openInputStream(uri)
                    ?: throw FileNotFoundException(uri.toString())
            } else {
                FileInputStream(uri.path ?: throw FileNotFoundException(uri.toString()))
            }
            input.use { stream ->
                BackupZipExtractor.extract(stream, previewDir) {
                    scopeContext.ensureActive()
                }
            }
            previewUnzipped(normalizeBackupRoot(previewDir).absolutePath)
        } finally {
            previewDir.deleteRecursively()
        }
    }

    internal suspend fun previewUnzipped(path: String): RestorePreview {
        val root = normalizeBackupRoot(File(path))
        val scan = BackupManifestScanner.scan(root)
        val applicationCounts = BackupManifestScanner.countApplicationCategories()
        return BackupManifestScanner.buildPreview(
            scan = scan,
            applicationCounts = applicationCounts,
            ignoredCategories = ignoredCategories(),
        )
    }

    internal suspend fun restoreUnzipped(
        path: String,
        selectedCategories: Set<String>? = null,
        mode: RestoreMode = RestoreMode.USE_BACKUP,
        categoryModes: Map<String, RestoreMode> = emptyMap(),
    ): RestoreOperationResult {
        currentCoroutineContext().ensureActive()
        val root = normalizeBackupRoot(File(path))
        val hasBackup = Backup.backupPayloadFileNames.any { name ->
            val file = File(root, name)
            file.isFile && file.length() > 0
        }
        require(hasBackup) { appCtx.getString(R.string.invalid_format) }
        return restoreInternal(root, selectedCategories, mode, categoryModes)
    }
    private suspend fun restoreInternal(
        root: File,
        selectedCategories: Set<String>?,
        globalMode: RestoreMode,
        categoryModes: Map<String, RestoreMode>,
    ): RestoreOperationResult {
        // 先完整解析设置，避免损坏的 XML 在书架等内容已写入后才报错。
        val legacyConfigValues = File(root, "config.xml")
            .takeIf { it.isFile }
            ?.let(::readXmlToMap)
            .orEmpty()
        val scan = BackupManifestScanner.scan(root)
        val scannedById = scan.categories.associateBy { it.id }
        val applicationBefore = BackupManifestScanner.countApplicationCategories()
        val ignored = ignoredCategories()
        val counts = scan.categories.associate { it.id to (it.itemCount ?: 0) }
        val emptyCategories = scan.categories
            .filter { it.status == BACKUP_MANIFEST_STATUS_EMPTY }
            .mapTo(linkedSetOf()) { it.id }
        val missingCategories = scan.categories
            .filter { it.status == BACKUP_MANIFEST_STATUS_MISSING }
            .mapTo(linkedSetOf()) { it.id }
        val invalidCategories = scan.categories
            .filter { it.status == BACKUP_MANIFEST_STATUS_INVALID }
            .mapTo(linkedSetOf()) { it.id }
        val effectiveSelected = if (selectedCategories == null) {
            RestoreModeResolver.resolveDirectRestoreCategories(
                categories = counts,
                emptyCategories = emptyCategories,
                missingCategories = missingCategories,
                invalidCategories = invalidCategories,
                ignoredCategories = ignored,
                associatedResourceCategoryIds = BackupRestoreCategoryCatalog.associatedResourceCategoryIds,
                resourceDependencies = BackupRestoreCategoryCatalog.resourceDependenciesByCategory,
                mode = globalMode,
            )
        } else {
            selectedCategories.filterTo(linkedSetOf()) { it in BackupRestoreCategoryCatalog.allCategoryIds }
        }

        // 旧接口直接恢复时保持原有行为：损坏的数据文件必须抛出错误，而不是静默跳过。
        if (selectedCategories == null) {
            val invalidSelected = effectiveSelected.filter { it in invalidCategories }
            if (invalidSelected.isNotEmpty()) {
                throw IllegalArgumentException("备份类别数据损坏：${invalidSelected.joinToString()}")
            }
        }

        val beforeSnapshots = linkedMapOf<String, Map<String, String>>()
        effectiveSelected.forEach { category ->
            beforeSnapshots[category] = snapshotCategory(category)
        }

        val categoryFailures = linkedMapOf<String, RestoreFailureReason>()
        val configTracker = ConfigRestoreTracker()
        BackupRestoreCategoryCatalog.allCategoryIds
            .filter { it in effectiveSelected }
            .forEach { category ->
                if (category in ignored) return@forEach
                val scanned = scannedById[category]
                when {
                    scanned == null || scanned.status == BACKUP_MANIFEST_STATUS_MISSING -> {
                        categoryFailures[category] = RestoreFailureReason.MISSING_PAYLOAD
                        return@forEach
                    }
                    scanned.status == BACKUP_MANIFEST_STATUS_INVALID -> {
                        categoryFailures[category] = RestoreFailureReason.INVALID_CATEGORY_DATA
                        return@forEach
                    }
                }
                val mode = RestoreModeResolver.resolve(globalMode, category, categoryModes)
                if (scanned.status == BACKUP_MANIFEST_STATUS_EMPTY) {
                    if (mode == RestoreMode.CLEAR_THEN_RESTORE) {
                        try {
                            restoreCategory(
                                root = root,
                                category = category,
                                mode = mode,
                                legacyConfigValues = legacyConfigValues,
                                configTracker = configTracker,
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            categoryFailures[category] = classifyFailure(category, e)
                            AppLog.put("恢复 $category 失败\n${e.localizedMessage}", e)
                        }
                    }
                    return@forEach
                }
                if (mode == RestoreMode.CLEAR_THEN_RESTORE &&
                    !BackupRestorePayloadPolicy.hasCompleteRestorablePayloadGroup(category, root)
                ) {
                    categoryFailures[category] = RestoreFailureReason.MISSING_PAYLOAD
                    return@forEach
                }
                try {
                    restoreCategory(
                        root = root,
                        category = category,
                        mode = mode,
                        legacyConfigValues = legacyConfigValues,
                        configTracker = configTracker,
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    categoryFailures[category] = classifyFailure(category, e)
                    AppLog.put("恢复 $category 失败\n${e.localizedMessage}", e)
                }
            }

        if (effectiveSelected.any { it == "readConfig" && it !in categoryFailures && it !in ignored }) {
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

        val applicationAfter = BackupManifestScanner.countApplicationCategories()
        val afterSnapshots = linkedMapOf<String, Map<String, String>>()
        effectiveSelected.forEach { category ->
            afterSnapshots[category] = snapshotCategory(category)
        }

        val resultIds = (scan.categories.map { it.id } + effectiveSelected).distinct()
            .filter { it in BackupRestoreCategoryCatalog.allCategoryIds }
            .let { ids -> BackupRestoreCategoryCatalog.allCategoryIds.filter { it in ids } }
        val categories = resultIds.map { category ->
            val scanned = scannedById[category]
            val backupCount = scanned?.itemCount ?: 0
            val beforeCount = applicationBefore[category] ?: 0
            val afterCount = applicationAfter[category] ?: 0
            val isSelected = category in effectiveSelected
            val isIgnored = category in ignored
            val hasFailure = category in categoryFailures
            val beforeSnapshot = beforeSnapshots[category].orEmpty()
            val afterSnapshot = afterSnapshots[category].orEmpty()
            val changes = if (isSelected && !isIgnored && !hasFailure) {
                RestoreChangeStatsCalculator.calculate(category, beforeSnapshot, afterSnapshot)
            } else {
                io.novelia.app.domain.model.RestoreChangeStats()
            }
            val unchanged = changes.addedCount == 0 &&
                changes.updatedCount == 0 &&
                changes.deletedCount == 0 &&
                beforeCount == afterCount
            val status = resolveRestoreCategoryStatus(
                isSelected = isSelected,
                isIgnored = isIgnored,
                hasFailure = hasFailure,
                manifestStatus = scanned?.status ?: BACKUP_MANIFEST_STATUS_MISSING,
                backupCount = backupCount,
                unchanged = unchanged,
                afterCount = afterCount,
            )
            RestoreCategoryResult(
                categoryId = category,
                backupCount = backupCount,
                beforeCount = beforeCount,
                afterCount = afterCount,
                status = status,
                failureReason = categoryFailures[category],
                changes = changes,
            )
        }
        val configReport = BackupConfigIntegrityChecker.check(
            snapshotKeys = configTracker.snapshotKeys,
            written = configTracker.writtenKeys,
            ignored = configTracker.ignoredKeys,
            unsupported = configTracker.unsupportedKeys,
            failed = configTracker.failedKeys,
        )
        return RestoreOperationResult(
            success = categoryFailures.isEmpty(),
            categories = categories.toImmutableList(),
            failureReason = categoryFailures.values.firstOrNull(),
            configKeys = configReport,
        )
    }

    private suspend fun restoreCategory(
        root: File,
        category: String,
        mode: RestoreMode,
        legacyConfigValues: Map<String, Any?>,
        configTracker: ConfigRestoreTracker,
    ) {
        if (category in BackupRestoreCategoryCatalog.configGroupCategoryIds) {
            restoreConfigCategory(root, category, mode, legacyConfigValues, configTracker)
        } else {
            restoreDataCategory(root, category, mode)
        }
    }

    private suspend fun restoreDataCategory(root: File, category: String, mode: RestoreMode) {
        when (category) {
            "bookshelf" -> restoreBookshelf(root, mode)
            "bookmark" -> restoreBookmark(root, mode)
            "bookGroup" -> restoreBookGroup(root, mode)
            "bookSeries" -> restoreBookSeries(root, mode)
            "replaceRule" -> restoreReplaceRule(root, mode)
            "readRecord" -> restoreReadRecord(root, mode)
            "searchHistory" -> restoreSearchHistory(root, mode)
            "sourceSub" -> restoreSourceSub(root, mode)
            "txtTocRule" -> restoreTxtTocRule(root, mode)
            "httpTTS" -> restoreHttpTts(root, mode)
            "keyboardAssists" -> restoreKeyboardAssists(root, mode)
            "dictRule" -> restoreDictRule(root, mode)
            "directLinkUpload" -> restoreDirectLinkUpload(root, mode)
        }
    }
    private suspend fun restoreBookshelf(root: File, mode: RestoreMode) {
        val restored = fileToListT<Book>(root.path, "bookshelf.json")
        if (restored == null) {
            if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.bookDao.deleteAll()
            return
        }
        restored.forEach { it.upType() }
        val retained = restored.filter { book ->
            io.novelia.app.data.novelia.NoveliaBookMirror.isRetainedThroughPurge(book.origin)
        }
        val existing = if (mode == RestoreMode.CLEAR_THEN_RESTORE) emptyList() else appDb.bookDao.all
        val restorePlan = planBookRestore(
            restoredBooks = retained,
            existingBooks = existing,
            ignoreLocalBook = BackupConfig.ignoreLocalBook,
            locationStatus = ::localBookLocationStatus,
        )
        restorePlan.booksToUpsert
            .filter { it.isLocal }
            .forEach { it.coverUrl = LocalBook.getCoverPath(it) }
        appDb.runInTransaction {
            if (mode == RestoreMode.CLEAR_THEN_RESTORE) {
                appDb.bookDao.deleteAll()
            }
            if (mode != RestoreMode.KEEP_APPLICATION && restorePlan.booksToUpdate.isNotEmpty()) {
                appDb.bookDao.update(*restorePlan.booksToUpdate.toTypedArray())
            }
            if (mode == RestoreMode.USE_BACKUP && restorePlan.booksToDelete.isNotEmpty()) {
                appDb.bookDao.delete(*restorePlan.booksToDelete.toTypedArray())
            }
            if (restorePlan.booksToInsert.isNotEmpty()) {
                appDb.bookDao.insert(*restorePlan.booksToInsert.toTypedArray())
            }
        }
    }

    private suspend fun restoreBookmark(root: File, mode: RestoreMode) {
        val items = fileToListT<Bookmark>(root.path, "bookmark.json")
        if (items == null) {
            if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.bookmarkDao.deleteAll()
            return
        }
        val existing = appDb.bookmarkDao.all.mapTo(hashSetOf()) { it.time }
        if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.bookmarkDao.deleteAll()
        val toInsert = if (mode == RestoreMode.KEEP_APPLICATION) {
            items.filter { it.time !in existing }
        } else {
            items
        }
        if (toInsert.isNotEmpty()) appDb.bookmarkDao.insert(*toInsert.toTypedArray())
    }

    private suspend fun restoreBookGroup(root: File, mode: RestoreMode) {
        val items = fileToListT<BookGroup>(root.path, "bookGroup.json")
        if (items == null) {
            if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.bookGroupDao.deleteAll()
            return
        }
        val existing = appDb.bookGroupDao.all.mapTo(hashSetOf()) { it.groupId }
        if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.bookGroupDao.deleteAll()
        val toInsert = if (mode == RestoreMode.KEEP_APPLICATION) {
            items.filter { it.groupId !in existing }
        } else {
            items
        }
        if (toInsert.isNotEmpty()) appDb.bookGroupDao.insert(*toInsert.toTypedArray())
    }

    private suspend fun restoreBookSeries(root: File, mode: RestoreMode) {
        val items = fileToListT<BookSeries>(root.path, "bookSeries.json")
        if (items == null) {
            if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.bookSeriesDao.deleteAll()
            return
        }
        val existing = appDb.bookSeriesDao.all().mapTo(hashSetOf()) { it.name }
        if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.bookSeriesDao.deleteAll()
        val toInsert = if (mode == RestoreMode.KEEP_APPLICATION) {
            items.filter { it.name !in existing }
        } else {
            items
        }
        toInsert.forEach { appDb.bookSeriesDao.insert(it) }
    }

    private suspend fun restoreReplaceRule(root: File, mode: RestoreMode) {
        val items = fileToListT<ReplaceRule>(root.path, "replaceRule.json")
        if (items == null) {
            if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.replaceRuleDao.deleteAll()
            return
        }
        val existing = appDb.replaceRuleDao.all.mapTo(hashSetOf()) { it.id }
        if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.replaceRuleDao.deleteAll()
        val toInsert = if (mode == RestoreMode.KEEP_APPLICATION) {
            items.filter { it.id !in existing }
        } else {
            items
        }
        if (toInsert.isNotEmpty()) appDb.replaceRuleDao.insert(*toInsert.toTypedArray())
    }

    private suspend fun restoreReadRecord(root: File, mode: RestoreMode) {
        val records = fileToListT<ReadRecord>(root.path, "readRecord.json").orEmpty()
        val details = fileToListT<ReadRecordDetail>(root.path, "readRecordDetail.json").orEmpty()
        val sessions = fileToListT<ReadRecordSession>(root.path, "readRecordSession.json").orEmpty()

        val normalizedRecords = records.map { record ->
            record.copy(
                recordKey = resolveReadRecordKey(
                    recordKey = record.recordKey.orEmpty(),
                    bookUrl = "",
                    bookName = record.bookName,
                    bookAuthor = record.bookAuthor,
                ),
            )
        }
        val normalizedDetails = details.map { detail ->
            detail.copy(
                recordKey = resolveReadRecordKey(
                    recordKey = detail.recordKey.orEmpty(),
                    bookUrl = "",
                    bookName = detail.bookName,
                    bookAuthor = detail.bookAuthor,
                ),
            )
        }
        val normalizedSessions = sessions.map { session ->
            session.copy(
                recordKey = resolveReadRecordKey(
                    recordKey = session.recordKey.orEmpty(),
                    bookUrl = session.bookUrl,
                    bookName = session.bookName,
                    bookAuthor = session.bookAuthor,
                ),
            )
        }

        val existingRecords = appDb.readRecordDao.all.associateBy { it.recordKey }
        val existingDetails = appDb.readRecordDao.allDetail
            .mapTo(hashSetOf()) { it.recordKey to it.date }
        val existingSessionIds = appDb.readRecordDao.allSession.mapTo(hashSetOf()) { it.id }
        val existingSessionKeys = appDb.readRecordDao.allSession
            .mapTo(hashSetOf()) { Triple(it.recordKey, it.startTime, it.endTime) }

        if (mode == RestoreMode.CLEAR_THEN_RESTORE) {
            appDb.readRecordDao.clear()
            appDb.readRecordDao.clearDetails()
            appDb.readRecordDao.clearSessions()
        }

        normalizedRecords.forEach { record ->
            val existing = existingRecords[record.recordKey]
            val shouldInsert = when (mode) {
                RestoreMode.KEEP_APPLICATION -> existing == null
                RestoreMode.USE_BACKUP -> existing == null || existing.readTime < record.readTime
                RestoreMode.CLEAR_THEN_RESTORE -> true
                else -> true
            }
            if (shouldInsert) {
                try {
                    appDb.readRecordDao.insert(record)
                } catch (_: SQLiteConstraintException) {
                }
            }
        }
        normalizedDetails.forEach { detail ->
            if (mode == RestoreMode.KEEP_APPLICATION &&
                (detail.recordKey to detail.date) in existingDetails
            ) return@forEach
            try {
                appDb.readRecordDao.insertDetail(detail)
            } catch (_: SQLiteConstraintException) {
            }
        }
        normalizedSessions.forEach { session ->
            if (mode == RestoreMode.KEEP_APPLICATION &&
                (session.id in existingSessionIds ||
                    Triple(session.recordKey, session.startTime, session.endTime) in existingSessionKeys)
            ) return@forEach
            try {
                appDb.readRecordDao.insertSession(session)
            } catch (_: SQLiteConstraintException) {
            }
        }
    }

    private suspend fun restoreSearchHistory(root: File, mode: RestoreMode) {
        val items = fileToListT<SearchKeyword>(root.path, "searchHistory.json")
        if (items == null) {
            if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.searchKeywordDao.deleteAll()
            return
        }
        val existing = appDb.searchKeywordDao.all.mapTo(hashSetOf()) { it.word }
        if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.searchKeywordDao.deleteAll()
        val toInsert = if (mode == RestoreMode.KEEP_APPLICATION) {
            items.filter { it.word !in existing }
        } else {
            items
        }
        if (toInsert.isNotEmpty()) appDb.searchKeywordDao.insert(*toInsert.toTypedArray())
    }

    private suspend fun restoreSourceSub(root: File, mode: RestoreMode) {
        val items = fileToListT<RuleSub>(root.path, "sourceSub.json")
        if (items == null) {
            if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.ruleSubDao.deleteAll()
            return
        }
        val existing = appDb.ruleSubDao.all.mapTo(hashSetOf()) { it.url }
        if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.ruleSubDao.deleteAll()
        val toInsert = if (mode == RestoreMode.KEEP_APPLICATION) {
            items.filter { it.url !in existing }
        } else {
            items
        }
        if (toInsert.isNotEmpty()) appDb.ruleSubDao.insert(*toInsert.toTypedArray())
    }

    private suspend fun restoreTxtTocRule(root: File, mode: RestoreMode) {
        val items = fileToListT<TxtTocRule>(root.path, "txtTocRule.json")
        if (items == null) {
            if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.txtTocRuleDao.deleteAll()
            return
        }
        val existing = appDb.txtTocRuleDao.all.mapTo(hashSetOf()) { it.id }
        if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.txtTocRuleDao.deleteAll()
        val toInsert = if (mode == RestoreMode.KEEP_APPLICATION) {
            items.filter { it.id !in existing }
        } else {
            items
        }
        if (toInsert.isNotEmpty()) appDb.txtTocRuleDao.insert(*toInsert.toTypedArray())
    }

    private suspend fun restoreHttpTts(root: File, mode: RestoreMode) {
        val items = fileToListT<HttpTTS>(root.path, "httpTTS.json")
        if (items == null) {
            if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.httpTTSDao.deleteAll()
            return
        }
        val existing = appDb.httpTTSDao.all.mapTo(hashSetOf()) { it.id }
        if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.httpTTSDao.deleteAll()
        val toInsert = if (mode == RestoreMode.KEEP_APPLICATION) {
            items.filter { it.id !in existing }
        } else {
            items
        }
        if (toInsert.isNotEmpty()) appDb.httpTTSDao.insert(*toInsert.toTypedArray())
    }

    private suspend fun restoreKeyboardAssists(root: File, mode: RestoreMode) {
        val items = fileToListT<KeyboardAssist>(root.path, "keyboardAssists.json")
        if (items == null) {
            if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.keyboardAssistsDao.deleteAll()
            return
        }
        val existing = appDb.keyboardAssistsDao.all.mapTo(hashSetOf()) { it.type to it.key }
        if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.keyboardAssistsDao.deleteAll()
        val toInsert = if (mode == RestoreMode.KEEP_APPLICATION) {
            items.filter { (it.type to it.key) !in existing }
        } else {
            items
        }
        if (toInsert.isNotEmpty()) appDb.keyboardAssistsDao.insert(*toInsert.toTypedArray())
    }

    private suspend fun restoreDictRule(root: File, mode: RestoreMode) {
        val items = fileToListT<DictRule>(root.path, "dictRule.json")
        if (items == null) {
            if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.dictRuleDao.deleteAll()
            return
        }
        val existing = appDb.dictRuleDao.all.mapTo(hashSetOf()) { it.name }
        if (mode == RestoreMode.CLEAR_THEN_RESTORE) appDb.dictRuleDao.deleteAll()
        val toInsert = if (mode == RestoreMode.KEEP_APPLICATION) {
            items.filter { it.name !in existing }
        } else {
            items
        }
        if (toInsert.isNotEmpty()) appDb.dictRuleDao.insert(*toInsert.toTypedArray())
    }

    private fun restoreDirectLinkUpload(root: File, mode: RestoreMode) {
        val backup = File(root, DirectLinkUpload.ruleFileName).takeIf { it.isFile }
        if (backup == null) {
            if (mode == RestoreMode.CLEAR_THEN_RESTORE) DirectLinkUpload.delConfig()
            return
        }
        val rule = GSON.fromJsonObject<DirectLinkUpload.Rule>(backup.readText()).getOrThrow()
        if (mode == RestoreMode.KEEP_APPLICATION && DirectLinkUpload.getConfig() != null) return
        if (mode == RestoreMode.CLEAR_THEN_RESTORE) DirectLinkUpload.delConfig()
        DirectLinkUpload.putConfig(rule)
    }
    private suspend fun restoreConfigCategory(
        root: File,
        category: String,
        mode: RestoreMode,
        legacyConfigValues: Map<String, Any?>,
        tracker: ConfigRestoreTracker,
    ) {
        val categoryValues = BackupConfigPayloadCodec.readCategoryValues(
            root = root,
            category = category,
            legacyValues = legacyConfigValues,
            categoryForKey = BackupConfigCategories::configCategoryForKey,
        )
        tracker.snapshotKeys += categoryValues.keys
        val unsupported = categoryValues.keys.filterTo(linkedSetOf()) {
            !BackupConfigPayloadCodec.isSupportedPreferenceValue(categoryValues[it])
        }
        val ignored = categoryValues.keys.filterTo(linkedSetOf()) {
            !BackupConfig.keyIsNotIgnore(it)
        }
        tracker.unsupportedKeys += unsupported
        tracker.ignoredKeys += ignored

        // 先验证所有文件载荷，再清空或写入任何本机状态。
        val validatedFiles = try {
            validateConfigFiles(root, category)
        } catch (e: Exception) {
            tracker.failedKeys += categoryValues.keys
            throw e
        }
        val currentPrefs = currentConfigMap()
        val supportedValues = categoryValues.filterKeys { it !in unsupported && it !in ignored }
        val valuesToApply = if (mode == RestoreMode.KEEP_APPLICATION) {
            supportedValues.filterKeys { !currentPrefs.containsKey(it) }
        } else {
            supportedValues
        }

        if (mode == RestoreMode.CLEAR_THEN_RESTORE) {
            val keysToRemove = currentPrefs.keys.filter {
                BackupConfigCategories.configCategoryForKey(it) == category
            }
            removeConfigKeys(keysToRemove)
        }

        if (valuesToApply.isNotEmpty()) {
            try {
                applyConfigMap(valuesToApply)
                tracker.writtenKeys += valuesToApply.keys
            } catch (e: Exception) {
                tracker.failedKeys += valuesToApply.keys
                throw e
            }
        }

        applyConfigFiles(category, validatedFiles, mode)
    }

    private fun validateConfigFiles(root: File, category: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        when (category) {
            "readConfig" -> {
                File(root, ReadBookConfig.configFileName).takeIf { it.isFile }?.let { file ->
                    val text = file.readText()
                    validateReadStyleConfigListForRestore(GSON, text).getOrThrow()
                    result[ReadBookConfig.configFileName] = text
                }
                File(root, ReadBookConfig.shareConfigFileName).takeIf { it.isFile }?.let { file ->
                    val text = file.readText()
                    parseReadStyleConfig(GSON, text).getOrThrow()
                    result[ReadBookConfig.shareConfigFileName] = text
                }
            }
            "themeConfig" -> {
                File(root, ThemeConfigStore.configFileName).takeIf { it.isFile }?.let { file ->
                    val text = file.readText()
                    val themes = GSON.fromJsonArray<ThemeConfigStore.Config>(text).getOrThrow()
                    require(themes.isNotEmpty() && themes.all {
                        !it.themeName.isNullOrBlank() && ThemeConfigStore.validateConfig(it)
                    })
                    result[ThemeConfigStore.configFileName] = text
                }
            }
            "coverConfig" -> {
                File(root, BookCover.configFileName).takeIf { it.isFile }?.let { file ->
                    val text = file.readText()
                    val rule = GSON.fromJsonObject<BookCover.CoverRule>(text).getOrThrow()
                    require(!rule.searchUrl.isNullOrBlank() && !rule.coverRule.isNullOrBlank())
                    result[BookCover.configFileName] = text
                }
            }
        }
        return result
    }

    private fun applyConfigFiles(
        category: String,
        files: Map<String, String>,
        mode: RestoreMode,
    ) {
        when (category) {
            "readConfig" -> {
                val targets = listOf(
                    ReadBookConfig.configFileName to ReadBookConfig.configFilePath,
                    ReadBookConfig.shareConfigFileName to ReadBookConfig.shareConfigFilePath,
                )
                if (mode == RestoreMode.CLEAR_THEN_RESTORE) {
                    targets.forEach { (_, path) -> File(path).delete() }
                }
                targets.forEach { (name, path) ->
                    val text = files[name] ?: return@forEach
                    if (mode == RestoreMode.KEEP_APPLICATION && File(path).isFile) return@forEach
                    val temp = File(path + ".restore")
                    temp.parentFile?.mkdirs()
                    temp.writeText(text)
                    FileUtils.copyFileAtomic(temp, path)
                    temp.delete()
                }
            }
            "themeConfig" -> {
                if (mode == RestoreMode.CLEAR_THEN_RESTORE) {
                    ThemeConfigStore.clearConfigs()
                }
                val text = files[ThemeConfigStore.configFileName]
                val target = File(ThemeConfigStore.configFilePath)
                val shouldWrite = text != null &&
                    (mode != RestoreMode.KEEP_APPLICATION || !target.isFile)
                if (shouldWrite) {
                    val temp = File(target.path + ".restore")
                    temp.parentFile?.mkdirs()
                    temp.writeText(text)
                    FileUtils.copyFileAtomic(temp, target.path)
                    temp.delete()
                    ThemeConfigStore.upConfig()
                } else if (mode == RestoreMode.CLEAR_THEN_RESTORE) {
                    ThemeConfigStore.reloadConfigs()
                }
            }
            "coverConfig" -> {
                if (mode == RestoreMode.CLEAR_THEN_RESTORE) {
                    BookCover.delCoverRule()
                }
                val text = files[BookCover.configFileName] ?: return
                if (mode == RestoreMode.KEEP_APPLICATION && BookCover.getConfig() != null) return
                BookCover.saveCoverRule(text)
            }
        }
    }
    /**
     * 旧备份可缺少这些文件。某一项损坏时保留原配置，继续恢复其他项目。
     */
    internal suspend fun restoreAppearance(
        root: File,
        selectedCategories: Set<String>? = null,
    ): Set<Int> {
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

        if (!BackupConfig.ignoreThemeConfig &&
            (selectedCategories == null || "themeConfig" in selectedCategories)
        ) {
            restoreItem(ThemeConfigStore.configFileName, R.string.theme_config) {
                val themes = GSON.fromJsonArray<ThemeConfigStore.Config>(readText()).getOrThrow()
                require(themes.isNotEmpty() && themes.all { !it.themeName.isNullOrBlank() && ThemeConfigStore.validateConfig(it) })
                FileUtils.copyFileAtomic(this, ThemeConfigStore.configFilePath)
                ThemeConfigStore.upConfig()
            }
        }
        if (!BackupConfig.ignoreCoverConfig &&
            (selectedCategories == null || "coverConfig" in selectedCategories)
        ) {
            restoreItem(BookCover.configFileName, R.string.cover_rule) {
                val json = readText()
                val rule = GSON.fromJsonObject<BookCover.CoverRule>(json).getOrThrow()
                require(!rule.searchUrl.isNullOrBlank() && !rule.coverRule.isNullOrBlank())
                BookCover.saveCoverRule(json)
            }
        }
        if (!BackupConfig.ignoreReadConfig &&
            (selectedCategories == null || "readConfig" in selectedCategories)
        ) {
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
                    when (value) {
                        is Int -> {
                            putInt(key, value)
                            finalMap[key] = value
                        }
                        is Boolean -> {
                            putBoolean(key, value)
                            finalMap[key] = value
                        }
                        is Long -> {
                            putLong(key, value)
                            finalMap[key] = value
                        }
                        is Double -> {
                            val floatValue = value.toFloat()
                            putFloat(key, floatValue)
                            finalMap[key] = floatValue
                        }
                        is Float -> {
                            putFloat(key, value)
                            finalMap[key] = value
                        }
                        is String -> {
                            putString(key, value)
                            finalMap[key] = value
                        }
                        is Set<*> -> {
                            val values = value.filterIsInstance<String>().toSet()
                            putStringSet(key, values)
                            finalMap[key] = values
                        }
                    }
                }
            }
        }
        settingsRepository.batchPutFromMap(finalMap)
    }

    private suspend fun currentConfigMap(): Map<String, Any?> =
        appCtx.dataStore.data.first().asMap().mapKeys { it.key.name }

    private suspend fun removeConfigKeys(keys: Collection<String>) {
        if (keys.isEmpty()) return
        appCtx.defaultSharedPreferences.edit {
            keys.forEach { key -> remove(key) }
        }
        keys.forEach { key -> settingsRepository.remove(key) }
    }

    private fun ignoredCategories(): Set<String> = buildSet {
        if (BackupConfig.ignoreReadConfig) add("readConfig")
        if (BackupConfig.ignoreThemeConfig) add("themeConfig")
        if (BackupConfig.ignoreCoverConfig) add("coverConfig")
    }

    private suspend fun snapshotCategory(category: String): Map<String, String> = when (category) {
        "bookshelf" -> mapOf("bookshelf" to GSON.toJson(appDb.bookDao.all))
        "bookmark" -> mapOf("bookmark" to GSON.toJson(appDb.bookmarkDao.all))
        "bookGroup" -> mapOf("bookGroup" to GSON.toJson(appDb.bookGroupDao.all))
        "bookSeries" -> mapOf("bookSeries" to GSON.toJson(appDb.bookSeriesDao.all()))
        "replaceRule" -> mapOf("replaceRule" to GSON.toJson(appDb.replaceRuleDao.all))
        "readRecord" -> mapOf(
            "readRecord" to GSON.toJson(appDb.readRecordDao.all),
            "readRecordDetail" to GSON.toJson(appDb.readRecordDao.allDetail),
            "readRecordSession" to GSON.toJson(appDb.readRecordDao.allSession),
        )
        "searchHistory" -> mapOf("searchHistory" to GSON.toJson(appDb.searchKeywordDao.all))
        "sourceSub" -> mapOf("sourceSub" to GSON.toJson(appDb.ruleSubDao.all))
        "txtTocRule" -> mapOf("txtTocRule" to GSON.toJson(appDb.txtTocRuleDao.all))
        "httpTTS" -> mapOf("httpTTS" to GSON.toJson(appDb.httpTTSDao.all))
        "keyboardAssists" -> mapOf("keyboardAssists" to GSON.toJson(appDb.keyboardAssistsDao.all))
        "dictRule" -> mapOf("dictRule" to GSON.toJson(appDb.dictRuleDao.all))
        "directLinkUpload" -> mapOf(
            "directLinkUpload" to (DirectLinkUpload.getConfig()?.let { GSON.toJson(it) } ?: "{}"),
        )
        "readConfig" -> mapOf(
            "readConfig" to (File(ReadBookConfig.configFilePath).takeIf { it.isFile }?.readText() ?: "[]"),
            "shareReadConfig" to (File(ReadBookConfig.shareConfigFilePath).takeIf { it.isFile }?.readText() ?: "{}"),
            "readConfigPrefs" to GSON.toJson(prefsForCategory("readConfig")),
        )
        "themeConfig" -> mapOf(
            "themeConfig" to (File(ThemeConfigStore.configFilePath).takeIf { it.isFile }?.readText() ?: "[]"),
            "themeConfigPrefs" to GSON.toJson(prefsForCategory("themeConfig")),
        )
        "coverConfig" -> mapOf(
            "coverConfig" to (BookCover.getConfig()?.let { GSON.toJson(it) } ?: "{}"),
            "coverConfigPrefs" to GSON.toJson(prefsForCategory("coverConfig")),
        )
        "settings" -> mapOf(
            "settingsPrefs" to GSON.toJson(prefsForCategory("settings")),
        )
        else -> emptyMap()
    }

    private suspend fun prefsForCategory(category: String): Map<String, Any?> =
        currentConfigMap().filterKeys { BackupConfigCategories.configCategoryForKey(it) == category }

    private fun classifyFailure(category: String, error: Throwable): RestoreFailureReason = when {
        category in BackupRestoreCategoryCatalog.configGroupCategoryIds -> RestoreFailureReason.CONFIG
        error is SecurityException || error is FileNotFoundException -> RestoreFailureReason.FILE_ACCESS
        error is SQLiteException -> RestoreFailureReason.DATABASE
        error is IOException -> RestoreFailureReason.STORAGE
        error is IllegalArgumentException -> RestoreFailureReason.INVALID_CATEGORY_DATA
        else -> RestoreFailureReason.UNKNOWN
    }

    private fun normalizeBackupRoot(root: File): File {
        fun looksLikeBackupRoot(dir: File): Boolean =
            File(dir, BACKUP_MANIFEST_FILE_NAME).isFile ||
                File(dir, "config.xml").isFile ||
                BackupRestoreCategoryCatalog.allPayloadFileNames.any { File(dir, it).isFile }

        if (looksLikeBackupRoot(root)) return root
        val visibleEntries = root.listFiles()
            ?.filterNot { it.name.startsWith(".") || it.name == "__MACOSX" }
            .orEmpty()
        val singleDir = visibleEntries.singleOrNull()?.takeIf(File::isDirectory) ?: return root
        return if (looksLikeBackupRoot(singleDir)) singleDir else root
    }

    private fun readXmlToMap(file: File): Map<String, Any?> = readBackupConfigXml(file)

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