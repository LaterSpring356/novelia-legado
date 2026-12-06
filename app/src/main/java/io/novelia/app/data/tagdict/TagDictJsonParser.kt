package io.novelia.app.data.tagdict

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray

object TagDictJsonParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(raw: String): List<TagDictEntity> {
        val root = json.parseToJsonElement(raw)
        val items = when (root) {
            is JsonArray -> root
            is JsonObject -> root["items"]?.jsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        val bySrc = LinkedHashMap<String, TagDictEntity>()
        items.forEach { element ->
            val obj = element as? JsonObject ?: return@forEach
            val src = obj.firstText("src", "source", "jp").orEmpty().trim()
            if (src.isEmpty()) return@forEach
            val dst = obj.firstText("dst", "cn", "translation").orEmpty().trim()
            val category = obj.firstText("info", "category").orEmpty().trim()
            bySrc[src] = TagDictEntity(src = src, dst = dst, category = category)
        }
        return bySrc.values.toList()
    }

    private fun JsonObject.firstText(vararg keys: String): String? {
        keys.forEach { key ->
            val value = this[key]?.asText()
            if (!value.isNullOrBlank()) return value
        }
        return null
    }

    private fun JsonElement.asText(): String? {
        return (this as? JsonPrimitive)?.contentOrNull
    }
}
