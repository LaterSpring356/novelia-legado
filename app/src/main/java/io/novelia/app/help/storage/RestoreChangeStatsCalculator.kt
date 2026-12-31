// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import io.novelia.app.domain.model.RestoreChangeStats
import java.security.MessageDigest

/** 根据恢复前后快照计算真实变更数量。 */
internal object RestoreChangeStatsCalculator {

    private val mapCategories: Set<String>
        get() = BackupRestoreCategoryCatalog.configGroupCategoryIds + "directLinkUpload"

    private val snapshotKeysByCategory: Map<String, List<String>> = mapOf(
        "bookshelf" to listOf("bookshelf"),
        "bookmark" to listOf("bookmark"),
        "bookGroup" to listOf("bookGroup"),
        "bookSeries" to listOf("bookSeries"),
        "replaceRule" to listOf("replaceRule"),
        "readRecord" to listOf("readRecord", "readRecordDetail", "readRecordSession"),
        "searchHistory" to listOf("searchHistory"),
        "sourceSub" to listOf("sourceSub"),
        "txtTocRule" to listOf("txtTocRule"),
        "httpTTS" to listOf("httpTTS"),
        "keyboardAssists" to listOf("keyboardAssists"),
        "dictRule" to listOf("dictRule"),
        "directLinkUpload" to listOf("directLinkUpload"),
        "readConfig" to listOf("readConfig", "shareReadConfig", "readConfigPrefs"),
        "themeConfig" to listOf("themeConfig", "themeConfigPrefs"),
        "coverConfig" to listOf("coverConfig", "coverConfigPrefs"),
        "settings" to listOf("settingsPrefs"),
    )

    private val hexChars = "0123456789abcdef".toCharArray()

    fun calculate(
        category: String,
        before: Map<String, String>,
        after: Map<String, String>,
    ): RestoreChangeStats = calculateFromFingerprints(
        beforeItems = collectFingerprints(category, before),
        afterItems = collectFingerprints(category, after),
    )

    fun calculateFromFingerprints(
        beforeItems: Map<String, String>,
        afterItems: Map<String, String>,
    ): RestoreChangeStats {
        val added = afterItems.keys.count { it !in beforeItems }
        val deleted = beforeItems.keys.count { it !in afterItems }
        val updated = beforeItems.keys.count { key ->
            key in afterItems && beforeItems[key] != afterItems[key]
        }
        return RestoreChangeStats(
            addedCount = added,
            updatedCount = updated,
            deletedCount = deleted,
        )
    }

    fun collectFingerprints(
        category: String,
        snapshot: Map<String, String>,
    ): Map<String, String> {
        val result = linkedMapOf<String, String>()
        snapshotKeysByCategory[category].orEmpty().forEach { snapshotKey ->
            val text = snapshot[snapshotKey] ?: return@forEach
            collectJsonText(category, snapshotKey, text, result)
        }
        return result
    }

    fun collectJsonText(
        category: String,
        snapshotKey: String,
        text: String,
        target: MutableMap<String, String>,
    ) {
        if (text.isBlank()) return
        runCatching {
            val root = JsonParser.parseString(text)
            when {
                root.isJsonArray -> root.asJsonArray.forEachIndexed { index, raw ->
                    val element = normalizeElement(category, snapshotKey, raw)
                    val id = identity(category, snapshotKey, element, index)
                    target[id] = digestElement(element)
                }
                root.isJsonObject && category in mapCategories -> {
                    root.asJsonObject.entrySet().forEach { (key, value) ->
                        target["$snapshotKey:$key"] = digestElement(value)
                    }
                }
                root.isJsonObject && root.asJsonObject.entrySet().isEmpty() -> Unit
                else -> {
                    val element = normalizeElement(category, snapshotKey, root)
                    target["$snapshotKey:singleton"] = digestElement(element)
                }
            }
        }
    }

    private fun normalizeElement(
        category: String,
        snapshotKey: String,
        element: JsonElement,
    ): JsonElement {
        if (category == "readRecord" && snapshotKey == "readRecordSession" && element.isJsonObject) {
            return element.deepCopy().apply {
                asJsonObject.remove("id")
            }
        }
        return element
    }

    private fun identity(
        category: String,
        snapshotKey: String,
        item: JsonElement,
        index: Int,
    ): String {
        if (category == "directLinkUpload") return "$snapshotKey:singleton"
        val obj = item.takeIf { it.isJsonObject }?.asJsonObject
        if (obj != null) {
            val composite = when {
                category == "readRecord" && snapshotKey == "readRecordDetail" ->
                    listOf("recordKey", "date")
                category == "readRecord" && snapshotKey == "readRecordSession" ->
                    listOf("recordKey", "startTime", "endTime")
                category == "readRecord" -> listOf("recordKey")
                category == "keyboardAssists" -> listOf("type", "key")
                else -> emptyList()
            }
            if (composite.isNotEmpty() && composite.all { obj.has(it) }) {
                return "$snapshotKey:" + composite.joinToString("\u0000") { obj.get(it).toString() }
            }
            val candidates = when (category) {
                "bookmark" -> listOf("time")
                "bookGroup" -> listOf("groupId")
                "bookSeries" -> listOf("name")
                "replaceRule" -> listOf("id")
                "searchHistory" -> listOf("word")
                "sourceSub" -> listOf("url")
                "txtTocRule" -> listOf("id")
                "httpTTS" -> listOf("id")
                "dictRule" -> listOf("name")
                else -> listOf("id", "bookUrl", "name", "url")
            }
            candidates.firstOrNull { obj.has(it) }?.let { key ->
                return "$snapshotKey:$key:${obj.get(key)}"
            }
        }
        if (category in mapCategories) return "$snapshotKey:$index"
        return "$snapshotKey:$index:${digestElement(item)}"
    }

    private fun digestElement(item: JsonElement): String {
        val digest = MessageDigest.getInstance("SHA-256")
        updateDigest(digest, item)
        val bytes = digest.digest()
        val chars = CharArray(bytes.size * 2)
        bytes.forEachIndexed { idx, byte ->
            val unsigned = byte.toInt() and 0xFF
            chars[idx * 2] = hexChars[unsigned ushr 4]
            chars[idx * 2 + 1] = hexChars[unsigned and 0x0F]
        }
        return String(chars)
    }

    private fun updateDigest(digest: MessageDigest, item: JsonElement) {
        when {
            item.isJsonNull -> digest.update(TAG_NULL)
            item.isJsonObject -> {
                digest.update(TAG_OBJECT_START)
                item.asJsonObject.entrySet()
                    .sortedBy { it.key }
                    .forEach { (key, value) ->
                        digest.update(key.toByteArray(Charsets.UTF_8))
                        digest.update(TAG_KV_SEP)
                        updateDigest(digest, value)
                        digest.update(TAG_ITEM_SEP)
                    }
                digest.update(TAG_OBJECT_END)
            }
            item.isJsonArray -> {
                digest.update(TAG_ARRAY_START)
                item.asJsonArray.forEach { child ->
                    updateDigest(digest, child)
                    digest.update(TAG_ITEM_SEP)
                }
                digest.update(TAG_ARRAY_END)
            }
            item.isJsonPrimitive -> {
                val primitive = item.asJsonPrimitive
                when {
                    primitive.isBoolean -> {
                        digest.update(TAG_BOOL)
                        digest.update(if (primitive.asBoolean) 1 else 0)
                    }
                    primitive.isNumber -> {
                        digest.update(TAG_NUM)
                        digest.update(primitive.asString.toByteArray(Charsets.UTF_8))
                    }
                    else -> {
                        digest.update(TAG_STR)
                        digest.update(primitive.asString.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
    }

    private val TAG_NULL = byteArrayOf(0)
    private val TAG_OBJECT_START = byteArrayOf(1)
    private val TAG_OBJECT_END = byteArrayOf(2)
    private val TAG_ARRAY_START = byteArrayOf(3)
    private val TAG_ARRAY_END = byteArrayOf(4)
    private val TAG_KV_SEP = byteArrayOf(5)
    private val TAG_ITEM_SEP = byteArrayOf(6)
    private val TAG_BOOL = byteArrayOf(7)
    private val TAG_NUM = byteArrayOf(8)
    private val TAG_STR = byteArrayOf(9)
}