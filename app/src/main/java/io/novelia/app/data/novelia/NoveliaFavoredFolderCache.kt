package io.novelia.app.data.novelia

import android.content.Context
import android.content.Context.MODE_PRIVATE
import androidx.core.content.edit
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaFavoredFolder
import io.novelia.app.domain.novelia.NoveliaFavoredFolderLists
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** 云夹列表 + TTL 磁盘缓存：登录离线 / 冷启动先出 Tab，再按 TTL 拉网。 */
class NoveliaFavoredFolderCache(
    context: Context,
) {
    private val sp = context.applicationContext.getSharedPreferences(PREFS, MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun load(): NoveliaFavoredFolderLists? {
        val raw = sp.getString(KEY_LISTS, null)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            val dto = json.decodeFromString(CachedListsDto.serializer(), raw)
            NoveliaFavoredFolderLists(
                web = dto.web.map { it.toDomain(NoveliaContentKind.Web) },
                wenku = dto.wenku.map { it.toDomain(NoveliaContentKind.Wenku) },
            )
        }.getOrNull()
    }

    fun save(lists: NoveliaFavoredFolderLists) {
        val dto = CachedListsDto(
            web = lists.web.map { CachedFolderDto(it.id, it.title) },
            wenku = lists.wenku.map { CachedFolderDto(it.id, it.title) },
        )
        sp.edit {
            putString(KEY_LISTS, json.encodeToString(CachedListsDto.serializer(), dto))
        }
    }

    fun loadSyncAt(): Map<NoveliaContentKind, Long> {
        val web = sp.getLong(KEY_SYNC_WEB, 0L)
        val wenku = sp.getLong(KEY_SYNC_WENKU, 0L)
        return mapOf(
            NoveliaContentKind.Web to web,
            NoveliaContentKind.Wenku to wenku,
        )
    }

    fun saveSyncAt(map: Map<NoveliaContentKind, Long>) {
        sp.edit {
            putLong(KEY_SYNC_WEB, map[NoveliaContentKind.Web] ?: 0L)
            putLong(KEY_SYNC_WENKU, map[NoveliaContentKind.Wenku] ?: 0L)
        }
    }

    /** 本地夹排序（favoredId 顺序，按 kind 各一套）。 */
    fun loadOrder(): Map<NoveliaContentKind, List<String>> {
        val web = decodeOrder(sp.getString(KEY_ORDER_WEB, null))
        val wenku = decodeOrder(sp.getString(KEY_ORDER_WENKU, null))
        return buildMap {
            web?.let { put(NoveliaContentKind.Web, it) }
            wenku?.let { put(NoveliaContentKind.Wenku, it) }
        }
    }

    fun saveOrder(kind: NoveliaContentKind, ids: List<String>) {
        val raw = json.encodeToString(ListSerializer(String.serializer()), ids)
        sp.edit {
            when (kind) {
                NoveliaContentKind.Web -> putString(KEY_ORDER_WEB, raw)
                NoveliaContentKind.Wenku -> putString(KEY_ORDER_WENKU, raw)
            }
        }
    }

    private fun decodeOrder(raw: String?): List<String>? =
        raw?.takeIf { it.isNotBlank() }?.let {
            runCatching { json.decodeFromString(ListSerializer(String.serializer()), it) }.getOrNull()
        }

    @Serializable
    private data class CachedListsDto(
        val web: List<CachedFolderDto> = emptyList(),
        val wenku: List<CachedFolderDto> = emptyList(),
    )

    @Serializable
    private data class CachedFolderDto(
        val id: String,
        val title: String = "",
    ) {
        fun toDomain(kind: NoveliaContentKind) = NoveliaFavoredFolder(
            id = id,
            title = title,
            kind = kind,
        )
    }

    private companion object {
        const val PREFS = "novelia_favored_folders"
        const val KEY_LISTS = "lists_json"
        const val KEY_SYNC_WEB = "sync_web_ms"
        const val KEY_SYNC_WENKU = "sync_wenku_ms"
        const val KEY_ORDER_WEB = "order_web_json"
        const val KEY_ORDER_WENKU = "order_wenku_json"
    }
}
