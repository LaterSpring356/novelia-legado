// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import io.novelia.app.help.DirectLinkUpload
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.ThemeConfigStore
import io.novelia.app.model.BookCover
import java.io.File

/**
 * 本地普通备份的文件—用户类别目录。
 * 清单、扫描、预览和恢复都复用这份目录，避免按文件名猜类别。
 */
internal object BackupRestoreCategoryCatalog {

    enum class CategoryGroup {
        DATA,
        CONFIG,
        RESOURCE,
    }

    data class CategoryMeta(
        val id: String,
        val group: CategoryGroup,
        val displayName: String,
        val payloadFiles: List<String> = emptyList(),
        val isAssociatedResource: Boolean = false,
        val resourceDependencies: Set<String> = emptySet(),
        val isDbIgnorable: Boolean = false,
    )

    val categories: List<CategoryMeta> = listOf(
        CategoryMeta("bookshelf", CategoryGroup.DATA, "书架", listOf("bookshelf.json")),
        CategoryMeta("bookmark", CategoryGroup.DATA, "书签与划线", listOf("bookmark.json"), isDbIgnorable = true),
        CategoryMeta("bookGroup", CategoryGroup.DATA, "书架分组", listOf("bookGroup.json"), isDbIgnorable = true),
        CategoryMeta("bookSeries", CategoryGroup.DATA, "书架系列", listOf("bookSeries.json"), isDbIgnorable = true),
        CategoryMeta("replaceRule", CategoryGroup.DATA, "替换规则", listOf("replaceRule.json"), isDbIgnorable = true),
        CategoryMeta(
            "readRecord",
            CategoryGroup.DATA,
            "阅读记录",
            listOf("readRecord.json", "readRecordDetail.json", "readRecordSession.json"),
            isDbIgnorable = true,
        ),
        CategoryMeta("searchHistory", CategoryGroup.DATA, "搜索历史", listOf("searchHistory.json"), isDbIgnorable = true),
        CategoryMeta("sourceSub", CategoryGroup.DATA, "书源订阅", listOf("sourceSub.json"), isDbIgnorable = true),
        CategoryMeta("txtTocRule", CategoryGroup.DATA, "TXT 目录规则", listOf("txtTocRule.json"), isDbIgnorable = true),
        CategoryMeta("httpTTS", CategoryGroup.DATA, "HTTP 朗读源与音色", listOf("httpTTS.json"), isDbIgnorable = true),
        CategoryMeta("keyboardAssists", CategoryGroup.DATA, "键盘辅助", listOf("keyboardAssists.json"), isDbIgnorable = true),
        CategoryMeta("dictRule", CategoryGroup.DATA, "字典规则", listOf("dictRule.json"), isDbIgnorable = true),
        CategoryMeta("directLinkUpload", CategoryGroup.DATA, "直链上传规则", listOf(DirectLinkUpload.ruleFileName), isDbIgnorable = true),
        CategoryMeta(
            "readConfig",
            CategoryGroup.CONFIG,
            "阅读配置",
            listOf(
                ReadBookConfig.configFileName,
                ReadBookConfig.shareConfigFileName,
                BackupConfigPayloadCodec.readConfigPayloadFileName,
            ),
        ),
        CategoryMeta(
            "themeConfig",
            CategoryGroup.CONFIG,
            "主题配置",
            listOf(ThemeConfigStore.configFileName, BackupConfigPayloadCodec.themeConfigPayloadFileName),
        ),
        CategoryMeta(
            "coverConfig",
            CategoryGroup.CONFIG,
            "封面配置",
            listOf(BookCover.configFileName, BackupConfigPayloadCodec.coverConfigPayloadFileName),
        ),
        CategoryMeta(
            "settings",
            CategoryGroup.CONFIG,
            "应用通用设置",
            listOf("config.xml", BackupConfigPayloadCodec.settingsPayloadFileName),
        ),
    )

    val allCategoryIds: List<String> = categories.map { it.id }
    val dbIgnorableCategoryIds: List<String> = categories.filter { it.isDbIgnorable }.map { it.id }
    val configGroupCategoryIds: Set<String> = categories
        .filter { it.group == CategoryGroup.CONFIG }
        .mapTo(linkedSetOf()) { it.id }
    val resourceGroupCategoryIds: Set<String> = categories
        .filter { it.group == CategoryGroup.RESOURCE }
        .mapTo(linkedSetOf()) { it.id }
    val associatedResourceCategoryIds: Set<String> = categories
        .filter { it.isAssociatedResource }
        .mapTo(linkedSetOf()) { it.id }
    val resourceDependenciesByCategory: Map<String, Set<String>> = categories
        .filter { it.resourceDependencies.isNotEmpty() }
        .associateTo(linkedMapOf()) { it.id to it.resourceDependencies }
    val displayNameById: Map<String, String> = categories.associateTo(linkedMapOf()) { it.id to it.displayName }
    val filesByCategory: Map<String, List<String>> = categories
        .filter { it.payloadFiles.isNotEmpty() }
        .associateTo(linkedMapOf()) { it.id to it.payloadFiles }
    val allPayloadFileNames: List<String> = filesByCategory.values.flatten().distinct()

    fun expectedPayloadFiles(category: String): List<String> = filesByCategory[category].orEmpty()

    fun payloadFiles(root: File, category: String): List<String> =
        expectedPayloadFiles(category).filter { File(root, it).isFile }

    fun hasAnyPayload(root: File, category: String): Boolean =
        payloadFiles(root, category).isNotEmpty()

    private val categoryByFileName: Map<String, String> = buildMap {
        filesByCategory.forEach { (category, files) ->
            files.forEach { fileName -> put(fileName, category) }
        }
    }

    fun categoryForFile(fileName: String): String? = categoryByFileName[fileName]
}