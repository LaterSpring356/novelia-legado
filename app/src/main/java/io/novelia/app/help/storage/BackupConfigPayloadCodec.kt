// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File

/**
 * 配置偏好载荷的唯一物理编解码。
 *
 * 每个配置键只归入一个逻辑类别。新版独立 JSON 优先于旧 config.xml 中同类别同键的值；
 * 旧 config.xml 仅在对应新载荷不存在时参与兼容读取。
 */
internal object BackupConfigPayloadCodec {

    const val FORMAT_VERSION = 1

    const val readConfigPayloadFileName = "readConfigPayload.json"
    const val themeConfigPayloadFileName = "themeConfigPayload.json"
    const val coverConfigPayloadFileName = "coverConfigPayload.json"
    const val settingsPayloadFileName = "settingsPayload.json"

    val preferenceFileByCategory: Map<String, String> = linkedMapOf(
        "readConfig" to readConfigPayloadFileName,
        "themeConfig" to themeConfigPayloadFileName,
        "coverConfig" to coverConfigPayloadFileName,
        "settings" to settingsPayloadFileName,
    )

    val allPreferenceFileNames: List<String> = preferenceFileByCategory.values.toList()

    data class EncodeResult(
        val json: String?,
        val unsupportedKeys: Set<String> = emptySet(),
    )

    fun isSupportedPreferenceValue(value: Any?): Boolean = when (value) {
        is String, is Int, is Long, is Float, is Boolean -> true
        is Set<*> -> value.all { it is String }
        else -> false
    }

    fun split(
        values: Map<String, Any?>,
        categoryForKey: (String) -> String?,
    ): Map<String, Map<String, Any?>> {
        val result = linkedMapOf<String, MutableMap<String, Any?>>()
        values.forEach { (key, value) ->
            val category = categoryForKey(key) ?: return@forEach
            result.getOrPut(category) { linkedMapOf() }[key] = value
        }
        return result.mapValues { it.value.toMap() }
    }

    fun encode(values: Map<String, Any?>): EncodeResult {
        val valuesJson = JsonObject()
        val unsupportedKeys = mutableSetOf<String>()
        values.toSortedMap().forEach { (key, value) ->
            val entry = JsonObject()
            when (value) {
                is String -> {
                    entry.addProperty("type", "string")
                    entry.addProperty("value", value)
                }
                is Int -> {
                    entry.addProperty("type", "int")
                    entry.addProperty("value", value)
                }
                is Long -> {
                    entry.addProperty("type", "long")
                    entry.addProperty("value", value)
                }
                is Float -> {
                    entry.addProperty("type", "float")
                    entry.addProperty("value", value)
                }
                is Boolean -> {
                    entry.addProperty("type", "boolean")
                    entry.addProperty("value", value)
                }
                is Set<*> -> {
                    if (value.all { it is String }) {
                        entry.addProperty("type", "stringSet")
                        entry.add(
                            "value",
                            JsonArray().apply {
                                value.map { it as String }.sorted().forEach { add(it) }
                            },
                        )
                    } else {
                        unsupportedKeys += key
                        return@forEach
                    }
                }
                else -> {
                    unsupportedKeys += key
                    return@forEach
                }
            }
            valuesJson.add(key, entry)
        }
        val root = JsonObject().apply {
            addProperty("formatVersion", FORMAT_VERSION)
            add("values", valuesJson)
        }
        return EncodeResult(root.toString(), unsupportedKeys)
    }

    data class CategoryPayload(
        val values: Map<String, Any?>,
        val extras: Map<String, JsonElement> = emptyMap(),
    )

    fun decodeCategory(text: String): CategoryPayload {
        val root = JsonParser.parseString(text).takeIf { it.isJsonObject }?.asJsonObject
            ?: error("配置载荷不是 JSON 对象")
        val values = decode(root.toString())
        val extras = root.entrySet()
            .filterNot { it.key == "formatVersion" || it.key == "values" }
            .associate { it.key to it.value }
        return CategoryPayload(values, extras)
    }

    fun readCategoryPayload(root: File, fileName: String): CategoryPayload? {
        val file = File(root, fileName)
        if (!file.isFile) return null
        return decodeCategory(file.readText())
    }

    fun decode(text: String): Map<String, Any?> {
        val root = JsonParser.parseString(text).takeIf { it.isJsonObject }
            ?.asJsonObject ?: error("配置载荷不是 JSON 对象")
        val formatVersion = root.get("formatVersion")?.takeIf { it.isJsonPrimitive }
            ?.asJsonPrimitive?.asInt ?: error("配置载荷缺少格式版本")
        require(formatVersion == FORMAT_VERSION) {
            "不支持的配置载荷格式版本: $formatVersion"
        }
        val values = root.get("values")?.takeIf { it.isJsonObject }?.asJsonObject
            ?: error("配置载荷缺少 values")
        return values.entrySet().associate { (key, rawEntry) ->
            val entry = rawEntry.takeIf { it.isJsonObject }?.asJsonObject
                ?: error("配置 $key 的载荷格式无效")
            val type = entry.get("type")?.takeIf { it.isJsonPrimitive }
                ?.asJsonPrimitive?.asString ?: error("配置 $key 缺少类型")
            val rawValue = entry.get("value")
            key to when (type) {
                "string" -> rawValue?.asJsonPrimitive?.asString
                    ?: error("配置 $key 缺少字符串值")
                "int" -> rawValue?.asJsonPrimitive?.asInt
                    ?: error("配置 $key 缺少 int 值")
                "long" -> rawValue?.asJsonPrimitive?.asLong
                    ?: error("配置 $key 缺少 long 值")
                "float" -> rawValue?.asJsonPrimitive?.asFloat
                    ?: error("配置 $key 缺少 float 值")
                "boolean" -> rawValue?.asJsonPrimitive?.asBoolean
                    ?: error("配置 $key 缺少 boolean 值")
                "stringSet" -> rawValue?.takeIf { it.isJsonArray }?.asJsonArray
                    ?.map { it.asJsonPrimitive.asString }?.toSet()
                    ?: error("配置 $key 缺少字符串集合值")
                else -> error("配置 $key 的类型不受支持: $type")
            }
        }
    }

    fun readValues(root: File, fileName: String): Map<String, Any?>? {
        val file = File(root, fileName)
        if (!file.isFile) return null
        return decode(file.readText())
    }

    /**
     * 读取一个逻辑类别的偏好键。
     *
     * [legacyValues] 只在该类别没有新版偏好载荷时使用，并统一按 [categoryForKey] 归一化，
     * 防止旧 config.xml 的专项键静默落入应用通用设置。
     */
    fun readCategoryValues(
        root: File,
        category: String,
        legacyValues: Map<String, Any?>,
        categoryForKey: (String) -> String?,
    ): Map<String, Any?> {
        val preferenceFile = preferenceFileByCategory[category]
        val independentValues = preferenceFile?.let { readValues(root, it) }
        val sourceValues = independentValues ?: legacyValues
        return sourceValues.filterKeys { categoryForKey(it) == category }
    }
}