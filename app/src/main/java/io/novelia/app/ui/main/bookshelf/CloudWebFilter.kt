package io.novelia.app.ui.main.bookshelf

import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.ui.book.search.NoveliaProviders
import io.novelia.app.utils.GSON
import io.novelia.app.utils.fromJsonObject

/**
 * 云 Web tab 会话级本地筛选（对应上游 /favorite/web 的初步筛选）。
 *
 * 仅基于镜像数据可得的维度：来源 / 类型 / 分级。
 * 翻译（gpt/sakura 计数）镜像未存储，排序已有独立书架排序配置，均不做。
 *
 * 来源：空选与「全选已知来源」均视为不过滤来源，仅部分勾选时生效。
 */
data class CloudWebFilter(
    val providers: Set<String> = emptySet(),
    /** 0 全部 / 1 连载中 / 2 已完结 / 3 短篇 */
    val type: Int = 0,
    /** 0 全部 / 1 一般向 / 2 R18 */
    val level: Int = 0,
) {
    val isActive: Boolean
        get() = providersFilterActive || type != 0 || level != 0

    /** 空集或已覆盖全部已知来源 → 不按来源过滤。 */
    val providersFilterActive: Boolean
        get() = providers.isNotEmpty() && !providers.containsAll(ALL_PROVIDER_IDS)
}

/**
 * 对镜像书籍应用筛选。所有书籍须为云 Web origin（调用方保证）。
 */
fun CloudWebFilter.matches(variable: String?, bookUrl: String): Boolean {
    if (!isActive) return true
    if (providersFilterActive) {
        val providerId = NoveliaBookMirror.parseWebBookUrl(bookUrl)?.first ?: return false
        if (providerId !in providers) return false
    }
    if (type != 0 || level != 0) {
        val vars = parseVariables(variable)
        if (type != 0) {
            val status = vars?.get(NoveliaBookMirror.VAR_STATUS).orEmpty()
            if (status != WEB_TYPE_LABELS.getOrNull(type)) return false
        }
        if (level != 0) {
            val attentions = vars?.get(NoveliaBookMirror.VAR_ATTENTIONS).orEmpty()
            val isR18 = attentions.split(',').any { it.trim() == "R18" }
            if (level == 1 && isR18) return false
            if (level == 2 && !isR18) return false
        }
    }
    return true
}

private val WEB_TYPE_LABELS = listOf("", "连载中", "已完结", "短篇")
private val ALL_PROVIDER_IDS: Set<String> = NoveliaProviders.ALL.map { it.first }.toSet()

/**
 * 云文库 tab 会话级本地筛选。
 *
 * 上游 /favorite/wenku 仅支持排序；分级依赖镜像可得字段：
 * - [NoveliaBookMirror.VAR_LEVEL]（详情页写入，见 NoveliaWebBook）——精确匹配 7 档
 * - [NoveliaBookMirror.VAR_ATTENTIONS]（列表同步）——无 level 时仅能粗分 R18 / 非 R18
 *   （1–4 档结果相同，5–6 档结果相同；列表 API 无 level 字段，无法再细）
 *
 * 不使用 [NoveliaBookMirror.VAR_STATUS]：书架同步写入的是列表 type，不是分级。
 *
 * 索引与发现页 /wenku ListFilter 一致：
 * 0 全部小说 / 1 轻小说 / 2 轻文学 / 3 文学 / 4 非小说 / 5 R18男性向 / 6 R18女性向
 */
data class CloudWenkuFilter(
    val level: Int = 0,
) {
    val isActive: Boolean
        get() = level != 0
}

/**
 * 对镜像书籍应用文库分级筛选。所有书籍须为云文库 origin（调用方保证）。
 */
fun CloudWenkuFilter.matches(variable: String?): Boolean {
    if (!isActive) return true
    val vars = parseVariables(variable)
    val levelLabel = vars?.get(NoveliaBookMirror.VAR_LEVEL).orEmpty()
    val attentions = vars?.get(NoveliaBookMirror.VAR_ATTENTIONS).orEmpty()
    val isR18Attention = attentions.split(',').any { it.trim() == "R18" }
    val aliases = WENKU_LEVEL_ALIASES.getOrNull(level) ?: return true
    if (levelLabel.isNotBlank()) {
        return levelLabel in aliases
    }
    // 无 VAR_LEVEL：仅按 R18 attentions 粗分（1–4 非 R18，5–6 R18）
    return when (level) {
        in 1..4 -> !isR18Attention
        5, 6 -> isR18Attention
        else -> true
    }
}

/**
 * 详情 API level 文案 ↔ 筛选索引别名。
 * 详情：一般向 / 轻文学 / 严肃向 / 非小说 / 成人向 / 成人向女
 */
private val WENKU_LEVEL_ALIASES: List<Set<String>> = listOf(
    emptySet(),
    setOf("轻小说", "一般向"),
    setOf("轻文学"),
    setOf("文学", "严肃向"),
    setOf("非小说"),
    setOf("R18男性向", "成人向"),
    setOf("R18女性向", "成人向女"),
)

private fun parseVariables(variable: String?): Map<String, String>? {
    if (variable.isNullOrBlank()) return null
    return GSON.fromJsonObject<HashMap<String, String>>(variable).getOrNull()
}