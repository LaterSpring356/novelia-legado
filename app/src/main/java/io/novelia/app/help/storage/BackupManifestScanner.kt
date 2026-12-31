// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import com.google.gson.JsonParser
import io.novelia.app.data.appDb
import io.novelia.app.data.repository.dataStore
import io.novelia.app.help.DirectLinkUpload
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.ThemeConfigStore
import io.novelia.app.domain.model.RestorePreview
import io.novelia.app.model.BookCover
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.first
import splitties.init.appCtx
import java.io.File

/**
 * 读取新旧备份的用户类别。
 *
 * 新备份优先使用 manifest.json 的类别状态；旧备份没有清单时，只按类别目录扫描实际载荷。
 * 文件列表只存在于扫描结果，避免把技术字段重新塞入用户层清单模型。
 */
internal object BackupManifestScanner {

    data class BackupScanCategory(
        val id: String,
        val status: String,
        val itemCount: Int? = null,
        val files: List<String> = emptyList(),
        val configKeys: List<String> = emptyList(),
    )

    data class BackupScanResult(
        val manifest: BackupManifestDocument? = null,
        val categories: List<BackupScanCategory> = emptyList(),
        val manifestInvalid: Boolean = false,
    ) {
        val hasManifest: Boolean get() = manifest != null
    }

    fun scan(root: File): BackupScanResult {
        val manifestFile = File(root, BACKUP_MANIFEST_FILE_NAME)
        val manifest = manifestFile.takeIf(File::isFile)?.let { file ->
            runCatching { BackupManifestCodec.fromJson(file.readText()) }.getOrNull()
        }
        val configFile = File(root, "config.xml")
        val xmlResult = configFile.takeIf(File::isFile)?.let { runCatching { readBackupConfigXml(it) } }
        val legacyValues = xmlResult?.getOrNull().orEmpty()
        val categories = BackupRestoreCategoryCatalog.categories.mapNotNull { meta ->
            val declared = manifest?.categories?.firstOrNull { it.id == meta.id }
            val presentFiles = meta.payloadFiles.filter { File(root, it).isFile }
            if (meta.group == BackupRestoreCategoryCatalog.CategoryGroup.CONFIG) {
                scanConfigCategory(
                    root = root,
                    meta = meta,
                    declared = declared,
                    presentFiles = presentFiles,
                    configFileExists = configFile.isFile,
                    xmlResult = xmlResult,
                    legacyValues = legacyValues,
                )
            } else {
                scanDataCategory(root, meta, declared, presentFiles)
            }
        }
        return BackupScanResult(
            manifest = manifest,
            categories = categories,
            manifestInvalid = manifestFile.isFile && manifest == null,
        )
    }

    private fun scanDataCategory(
        root: File,
        meta: BackupRestoreCategoryCatalog.CategoryMeta,
        declared: BackupManifestCategory?,
        presentFiles: List<String>,
    ): BackupScanCategory? {
        if (presentFiles.isEmpty()) {
            return when (declared?.status) {
                BACKUP_MANIFEST_STATUS_EMPTY -> BackupScanCategory(
                    id = meta.id,
                    status = BACKUP_MANIFEST_STATUS_EMPTY,
                    itemCount = 0,
                )
                null -> null
                else -> BackupScanCategory(
                    id = meta.id,
                    status = BACKUP_MANIFEST_STATUS_MISSING,
                    files = meta.payloadFiles,
                )
            }
        }
        val counts = presentFiles.map { name -> countPayloadItems(File(root, name)) }
        if (counts.any { it == null }) {
            return BackupScanCategory(
                id = meta.id,
                status = BACKUP_MANIFEST_STATUS_INVALID,
                files = presentFiles,
            )
        }
        val count = counts.filterNotNull().sum()
        return BackupScanCategory(
            id = meta.id,
            status = if (count == 0) BACKUP_MANIFEST_STATUS_EMPTY else BACKUP_MANIFEST_STATUS_DATA,
            itemCount = count,
            files = presentFiles,
        )
    }

    private fun scanConfigCategory(
        root: File,
        meta: BackupRestoreCategoryCatalog.CategoryMeta,
        declared: BackupManifestCategory?,
        presentFiles: List<String>,
        configFileExists: Boolean,
        xmlResult: Result<Map<String, Any?>>?,
        legacyValues: Map<String, Any?>,
    ): BackupScanCategory? {
        val preferenceFile = BackupConfigPayloadCodec.preferenceFileByCategory[meta.id]
        val preferenceFilePresent = preferenceFile != null && File(root, preferenceFile).isFile
        val preferenceResult = if (preferenceFilePresent) {
            runCatching { BackupConfigPayloadCodec.readCategoryPayload(root, preferenceFile) }
        } else {
            null
        }
        val independentValues = preferenceResult?.getOrNull()?.values
        val usesLegacyXml = !preferenceFilePresent && configFileExists
        val invalidPreference = preferenceResult?.isFailure == true
        val invalidLegacy = usesLegacyXml && xmlResult?.isFailure == true
        val nonPreferenceFiles = presentFiles.filterNot { it == preferenceFile || it == "config.xml" }
        val nonPreferenceCounts = nonPreferenceFiles.map { countPayloadItems(File(root, it)) }
        val invalidNonPreference = nonPreferenceCounts.any { it == null }
        val configKeys = when {
            independentValues != null -> independentValues.keys
                .filter { BackupConfigCategories.configCategoryForKey(it) == meta.id }
                .sorted()
            usesLegacyXml && xmlResult?.isSuccess == true -> legacyValues.keys
                .filter { BackupConfigCategories.configCategoryForKey(it) == meta.id }
                .sorted()
            else -> emptyList()
        }
        val preferenceCount = configKeys.size
        val fileCount = nonPreferenceCounts.filterNotNull().sum()
        val count = preferenceCount + fileCount
        val invalid = invalidPreference || invalidLegacy || invalidNonPreference
        val declaredMissing = declared?.status != null &&
            declared.status != BACKUP_MANIFEST_STATUS_EMPTY &&
            presentFiles.isEmpty() && count == 0
        if (!invalid && !declaredMissing && presentFiles.isEmpty() && count == 0 && declared == null) {
            return null
        }
        val status = when {
            invalid -> BACKUP_MANIFEST_STATUS_INVALID
            declared?.status == BACKUP_MANIFEST_STATUS_MISSING -> BACKUP_MANIFEST_STATUS_MISSING
            declaredMissing -> BACKUP_MANIFEST_STATUS_MISSING
            declared?.status == BACKUP_MANIFEST_STATUS_EMPTY && presentFiles.isEmpty() && count == 0 ->
                BACKUP_MANIFEST_STATUS_EMPTY
            count == 0 -> BACKUP_MANIFEST_STATUS_EMPTY
            else -> BACKUP_MANIFEST_STATUS_CONFIGURED
        }
        val files = buildList {
            addAll(presentFiles)
            if (usesLegacyXml && configKeys.isNotEmpty()) add("config.xml")
        }
        return BackupScanCategory(
            id = meta.id,
            status = status,
            itemCount = if (invalid || status == BACKUP_MANIFEST_STATUS_MISSING) null else count,
            files = files.distinct(),
            configKeys = configKeys,
        )
    }

    fun buildManifest(root: File, appVersion: String): BackupManifestDocument {
        val categories = BackupRestoreCategoryCatalog.categories.map { meta ->
            val count = countCategoryItems(root, meta)
            val status = when {
                count == null -> BACKUP_MANIFEST_STATUS_MISSING
                count == 0 -> BACKUP_MANIFEST_STATUS_EMPTY
                meta.group == BackupRestoreCategoryCatalog.CategoryGroup.CONFIG ->
                    BACKUP_MANIFEST_STATUS_CONFIGURED
                else -> BACKUP_MANIFEST_STATUS_DATA
            }
            BackupManifestCategory(
                id = meta.id,
                status = status,
                itemCount = count?.takeIf { it > 0 },
            )
        }
        return BackupManifestDocument(
            formatVersion = BACKUP_MANIFEST_FORMAT_VERSION,
            appVersion = appVersion,
            createdAt = System.currentTimeMillis(),
            categories = categories,
        )
    }

    private fun countCategoryItems(root: File, meta: BackupRestoreCategoryCatalog.CategoryMeta): Int? {
        val presentFiles = meta.payloadFiles.filter { File(root, it).isFile }
        return if (meta.group == BackupRestoreCategoryCatalog.CategoryGroup.CONFIG) {
            val preferenceFile = BackupConfigPayloadCodec.preferenceFileByCategory[meta.id]
            val preferenceFilePresent = preferenceFile != null && File(root, preferenceFile).isFile
            val independentValues = if (preferenceFilePresent) {
                runCatching { BackupConfigPayloadCodec.readCategoryPayload(root, preferenceFile) }
                    .getOrNull()?.values
            } else {
                null
            }
            val legacyValues = if (!preferenceFilePresent && File(root, "config.xml").isFile) {
                runCatching { readBackupConfigXml(File(root, "config.xml")) }.getOrNull()
            } else {
                null
            }
            val preferenceCount = (independentValues ?: legacyValues.orEmpty())
                .keys
                .count { BackupConfigCategories.configCategoryForKey(it) == meta.id }
            val nonPreferenceFiles = presentFiles.filterNot { it == preferenceFile || it == "config.xml" }
            val nonPreferenceCounts = nonPreferenceFiles.map { countPayloadItems(File(root, it)) }
            if (nonPreferenceCounts.any { it == null }) null else {
                preferenceCount + nonPreferenceCounts.filterNotNull().sum()
            }
        } else {
            if (presentFiles.isEmpty()) return 0
            val counts = presentFiles.map { countPayloadItems(File(root, it)) }
            if (counts.any { it == null }) null else counts.filterNotNull().sum()
        }
    }

    fun buildPreview(
        scan: BackupScanResult,
        applicationCounts: Map<String, Int> = emptyMap(),
        ignoredCategories: Set<String> = emptySet(),
    ): RestorePreview {
        val categories = scan.categories.associate { it.id to (it.itemCount ?: 0) }
        return RestorePreview(
            legacyFormat = scan.manifest == null,
            categories = categories.toImmutableMap(),
            applicationCounts = applicationCounts.toImmutableMap(),
            emptyCategories = scan.categories
                .filter { it.status == BACKUP_MANIFEST_STATUS_EMPTY }
                .mapTo(linkedSetOf()) { it.id }
                .toImmutableSet(),
            missingCategories = scan.categories
                .filter { it.status == BACKUP_MANIFEST_STATUS_MISSING }
                .mapTo(linkedSetOf()) { it.id }
                .toImmutableSet(),
            invalidCategories = scan.categories
                .filter { it.status == BACKUP_MANIFEST_STATUS_INVALID }
                .mapTo(linkedSetOf()) { it.id }
                .toImmutableSet(),
            ignoredCategories = scan.categories
                .filter { it.id in ignoredCategories }
                .mapTo(linkedSetOf()) { it.id }
                .toImmutableSet(),
        )
    }

    internal fun countPayloadItems(file: File): Int? = runCatching {
        if (!file.isFile) return@runCatching null
        val text = file.readText()
        if (text.isBlank()) return@runCatching null
        val json = JsonParser.parseString(text)
        when {
            json.isJsonArray -> json.asJsonArray.size()
            json.isJsonObject -> if (json.asJsonObject.entrySet().isEmpty()) 0 else 1
            else -> null
        }
    }.getOrNull()

    suspend fun countApplicationCategories(): Map<String, Int> {
        val prefs = runCatching {
            appCtx.dataStore.data.first().asMap().mapKeys { it.key.name }
        }.getOrDefault(emptyMap())
        fun configCount(category: String): Int = prefs.keys.count {
            BackupConfigCategories.configCategoryForKey(it) == category
        }
        val readConfigFileCount = runCatching {
            countPayloadItems(File(ReadBookConfig.configFilePath)) ?: 0
        }.getOrDefault(0)
        val shareConfigCount = runCatching {
            countPayloadItems(File(ReadBookConfig.shareConfigFilePath)) ?: 0
        }.getOrDefault(0)
        val themeConfigCount = runCatching { ThemeConfigStore.configList.size }.getOrDefault(0)
        val coverConfigCount = if (runCatching { BookCover.getConfig() }.getOrNull() != null) 1 else 0
        return linkedMapOf(
            "bookshelf" to appDb.bookDao.all.size,
            "bookmark" to appDb.bookmarkDao.all.size,
            "bookGroup" to appDb.bookGroupDao.all.size,
            "bookSeries" to appDb.bookSeriesDao.all().size,
            "replaceRule" to appDb.replaceRuleDao.all.size,
            "readRecord" to (appDb.readRecordDao.all.size + appDb.readRecordDao.allDetail.size +
                appDb.readRecordDao.allSession.size),
            "searchHistory" to appDb.searchKeywordDao.all.size,
            "sourceSub" to appDb.ruleSubDao.all.size,
            "txtTocRule" to appDb.txtTocRuleDao.all.size,
            "httpTTS" to appDb.httpTTSDao.all.size,
            "keyboardAssists" to appDb.keyboardAssistsDao.all.size,
            "dictRule" to appDb.dictRuleDao.all.size,
            "directLinkUpload" to if (DirectLinkUpload.getConfig() != null) 1 else 0,
            "readConfig" to (readConfigFileCount + shareConfigCount + configCount("readConfig")),
            "themeConfig" to (themeConfigCount + configCount("themeConfig")),
            "coverConfig" to (coverConfigCount + configCount("coverConfig")),
            "settings" to configCount("settings"),
        )
    }
}