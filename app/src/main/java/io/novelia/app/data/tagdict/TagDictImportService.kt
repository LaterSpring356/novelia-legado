package io.novelia.app.data.tagdict

import io.novelia.app.data.local.preferences.LocalPreferencesKeys
import io.novelia.app.data.local.preferences.LocalPreferencesRepository
import io.novelia.app.domain.tagdict.TagDictRepository
import io.novelia.app.domain.tagdict.TagDictSource
import io.novelia.app.help.http.newCallStrResponse
import io.novelia.app.help.http.okHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import java.util.UUID

data class TagDictImportResult(
    val imported: Int,
    val skipped: Int,
    val elapsedMs: Long,
    val sourceId: String = "",
)

data class TagDictMeta(
    val count: Int,
    val sourceUrl: String,
    val lastUpdate: Long,
    val sources: List<TagDictSource> = emptyList(),
)

class TagDictImportService(
    private val dao: TagDictDao,
    private val repository: TagDictRepository,
    private val preferences: LocalPreferencesRepository,
) {

    suspend fun loadMeta(): TagDictMeta = withContext(Dispatchers.IO) {
        val sources = repository.getSources()
        TagDictMeta(
            count = sources.filter { it.enabled }.sumOf { it.entryCount }.takeIf { it > 0 }
                ?: repository.getEnabledCount(),
            sourceUrl = preferences.getPreference(
                LocalPreferencesKeys.NOVELIA_TAG_DICT_SOURCE,
                "",
            ).first(),
            lastUpdate = sources.maxOfOrNull { it.lastUpdate } ?: preferences.getPreference(
                LocalPreferencesKeys.NOVELIA_TAG_DICT_LAST_UPDATE,
                0L,
            ).first(),
            sources = sources,
        )
    }

    suspend fun updateSourceUrl(url: String) {
        preferences.updatePreference(
            LocalPreferencesKeys.NOVELIA_TAG_DICT_SOURCE,
            url.trim(),
        )
    }

    suspend fun saveSourceAndImport(
        url: String,
        name: String? = null,
        sourceId: String? = null,
    ): TagDictImportResult {
        val displayUrl = url.trim()
        val result = importFromUrl(displayUrl, name, sourceId)
        updateSourceUrl(displayUrl)
        return result
    }

    suspend fun importFromConfiguredUrl(): TagDictImportResult {
        val url = preferences.getPreference(
            LocalPreferencesKeys.NOVELIA_TAG_DICT_SOURCE,
            "",
        ).first().trim()
        if (url.isEmpty()) {
            throw IllegalArgumentException("请先填写词典源 URL")
        }
        return importFromUrl(url)
    }

    suspend fun updateSource(id: String): TagDictImportResult {
        val source = withContext(Dispatchers.IO) { dao.getSource(id) }
            ?: throw IllegalArgumentException("词典不存在")
        return importFromUrl(source.url, source.name, source.id)
    }

    suspend fun replaceSourceText(id: String, text: String): TagDictImportResult {
        val source = withContext(Dispatchers.IO) { dao.getSource(id) }
            ?: throw IllegalArgumentException("词典不存在")
        return importFromText(text, source.url, source.name, source.id)
    }

    suspend fun importFromUrl(
        url: String,
        name: String? = null,
        sourceId: String? = null,
    ): TagDictImportResult {
        val downloadUrl = TagDictSourceUrl.requirePublicHttpUrl(url)
        val text = withContext(Dispatchers.IO) {
            okHttpClient.newCallStrResponse { url(downloadUrl) }.body
                ?: error("词典源返回为空")
        }
        return importFromText(text, url.trim(), name, sourceId)
    }

    suspend fun importFromText(
        raw: String,
        sourceUrl: String = "",
        name: String? = null,
        sourceId: String? = null,
    ): TagDictImportResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val entries = TagDictJsonParser.parse(raw)
        if (entries.isEmpty()) {
            throw IllegalArgumentException("词典内容为空或格式无效")
        }
        val source = resolveSource(sourceId, sourceUrl, name, entries.size)
        val tagged = entries.map { it.copy(sourceId = source.id) }
        val skipped = (raw.count { it == '{' } - entries.size).coerceAtLeast(0)
        dao.deleteBySource(source.id)
        dao.upsertAll(tagged)
        dao.upsertSource(
            source.copy(
                entryCount = tagged.size,
                lastUpdate = System.currentTimeMillis(),
            )
        )
        repository.invalidate()
        preferences.updatePreference(
            LocalPreferencesKeys.NOVELIA_TAG_DICT_LAST_UPDATE,
            System.currentTimeMillis(),
        )
        TagDictImportResult(
            imported = tagged.size,
            skipped = skipped,
            elapsedMs = System.currentTimeMillis() - started,
            sourceId = source.id,
        )
    }

    suspend fun setSourceEnabled(id: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        val source = dao.getSource(id) ?: return@withContext
        dao.updateSource(source.copy(enabled = enabled))
        repository.invalidate()
    }

    suspend fun renameSource(id: String, name: String) = withContext(Dispatchers.IO) {
        val source = dao.getSource(id) ?: return@withContext
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@withContext
        dao.updateSource(source.copy(name = trimmed))
        repository.invalidate()
    }

    suspend fun updateSource(id: String, name: String, url: String): TagDictImportResult {
        val source = withContext(Dispatchers.IO) { dao.getSource(id) }
            ?: throw IllegalArgumentException("词典不存在")
        val nextName = name.trim().ifBlank { source.name }
        val nextUrl = url.trim()
        return if (nextUrl.isNotEmpty() && nextUrl != source.url) {
            saveSourceAndImport(nextUrl, nextName, source.id)
        } else {
            renameSource(source.id, nextName)
            TagDictImportResult(imported = source.entryCount, skipped = 0, elapsedMs = 0, sourceId = source.id)
        }
    }

    suspend fun deleteSource(id: String) = withContext(Dispatchers.IO) {
        dao.deleteBySource(id)
        dao.deleteSource(id)
        repository.invalidate()
    }

    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val entries = repository.getAll()
        json.encodeToString(
            JsonArray.serializer(),
            buildJsonArray {
                entries.forEach { entry ->
                    add(
                        buildJsonObject {
                            put("src", JsonPrimitive(entry.src))
                            put("dst", JsonPrimitive(entry.dst))
                            put("info", JsonPrimitive(entry.category))
                        }
                    )
                }
            },
        )
    }

    private fun resolveSource(
        sourceId: String?,
        sourceUrl: String,
        name: String?,
        entryCount: Int,
    ): TagDictSourceEntity {
        val existing = sourceId?.let { dao.getSource(it) }
            ?: sourceUrl.takeIf { it.isNotBlank() }?.let { dao.getSourceByUrl(it) }
        val id = existing?.id ?: sourceId ?: UUID.randomUUID().toString()
        val resolvedName = name?.trim()?.takeIf { it.isNotEmpty() }
            ?: existing?.name
            ?: defaultName(sourceUrl)
        val sortOrder = existing?.sortOrder ?: dao.getAllSources().size
        return TagDictSourceEntity(
            id = id,
            name = resolvedName,
            url = sourceUrl.ifBlank { existing?.url.orEmpty() },
            enabled = existing?.enabled ?: true,
            entryCount = entryCount,
            lastUpdate = System.currentTimeMillis(),
            sortOrder = sortOrder,
        )
    }

    private fun defaultName(url: String): String {
        if (url.isBlank()) return "本地导入"
        return url.substringAfterLast('/').substringBefore('?').ifBlank { url }
    }

    companion object {
        private val json = Json { prettyPrint = true }
    }
}
