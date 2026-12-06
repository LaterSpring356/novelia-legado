package io.novelia.app.data.novelia.api

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.nullable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.format.DateTimeParseException

/**
 * 论坛/评论外迁后 id 从 24-hex ObjectId 变成数字（如 380），
 * 且同一字段在不同接口里既可能是 number 也可能是 string —— 统一按字符串承载。
 */
object NoveliaIdSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("NoveliaId", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: String) = encoder.encodeString(value)

    override fun deserialize(decoder: Decoder): String =
        decoder.decodeIdPrimitive() ?: error("Novelia id 不应为 null")
}

/** [NoveliaIdSerializer] 的可空版本（顶层评论的 rootId、可空的 authorId）。 */
@OptIn(ExperimentalSerializationApi::class)
object NoveliaNullableIdSerializer : KSerializer<String?> {
    override val descriptor: SerialDescriptor = NoveliaIdSerializer.descriptor.nullable

    override fun serialize(encoder: Encoder, value: String?) {
        if (value == null) encoder.encodeNull() else encoder.encodeString(value)
    }

    override fun deserialize(decoder: Decoder): String? = decoder.decodeIdPrimitive()
}

private fun Decoder.decodeIdPrimitive(): String? {
    val jsonDecoder = this as? JsonDecoder ?: return decodeString()
    val element = jsonDecoder.decodeJsonElement()
    if (element is JsonNull) return null
    return element.jsonPrimitive.content
}

/**
 * 新契约的时间是 ISO-8601 字符串（实测小数位 2/3/5/6 位都出现过）。
 * 一条坏时间不应毁掉整页 —— 解析失败回落 null，不抛。
 */
internal fun String?.toEpochMillis(): Long? {
    val raw = this?.trim().orEmpty()
    if (raw.isEmpty()) return null
    return try {
        Instant.parse(raw).toEpochMilli()
    } catch (_: DateTimeParseException) {
        null
    }
}
