package io.novelia.app.data.novelia

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

@Serializable
data class WenkuVolumeStored(
    val asin: String,
    val title: String,
    val cover: String? = null,
    /** 预览高清封面；旧数据可能为空 */
    val coverHires: String? = null,
    val publishAt: Long? = null,
    val translated: Int = 0,
    val total: Int = 0,
    val baidu: Int = 0,
    val youdao: Int = 0,
    val gpt: Int = 0,
    val sakura: Int = 0,
    /** volumeJp 文件名；阅读时打开对应 EPUB */
    val filename: String? = null,
)

object WenkuVolumeStorage {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(volumes: List<WenkuVolumeStored>): String =
        json.encodeToString(ListSerializer(WenkuVolumeStored.serializer()), volumes)

    fun decode(raw: String?): List<WenkuVolumeStored> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(WenkuVolumeStored.serializer()), raw)
        }.getOrDefault(emptyList())
    }
}

