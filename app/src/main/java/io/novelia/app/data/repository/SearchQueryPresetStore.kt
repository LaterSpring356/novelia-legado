package io.novelia.app.data.repository

import io.novelia.app.data.dao.SearchQueryPresetDao
import io.novelia.app.data.entities.SearchQueryPresetEntity
import io.novelia.app.data.entities.toEntity
import io.novelia.app.domain.search.SearchQueryPreset
import io.novelia.app.utils.GSON
import io.novelia.app.utils.fromJsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.util.UUID

interface SearchQueryPresetStore {
    fun observe(): Flow<List<SearchQueryPreset>>
    suspend fun upsert(preset: SearchQueryPreset): SearchQueryPreset
    suspend fun delete(id: String)
    suspend fun importJson(json: String): Int
    suspend fun exportJson(ids: Collection<String>? = null): String
}

data class SearchQueryPresetExportFile(
    val type: String = SearchQueryPresetStoreImpl.EXPORT_TYPE,
    val version: Int = SearchQueryPresetStoreImpl.EXPORT_VERSION,
    val presets: List<SearchQueryPresetExportItem> = emptyList(),
)

data class SearchQueryPresetExportItem(
    val name: String = "",
    val query: String = "",
)

class SearchQueryPresetStoreImpl(
    private val dao: SearchQueryPresetDao,
) : SearchQueryPresetStore {

    override fun observe(): Flow<List<SearchQueryPreset>> {
        return dao.observeAll().map { rows -> rows.map { it.toDomain() } }
    }

    override suspend fun upsert(preset: SearchQueryPreset): SearchQueryPreset = withContext(Dispatchers.IO) {
        val name = preset.name.trim()
        val queryRaw = preset.queryRaw.trim()
        require(name.isNotEmpty()) { "name is blank" }
        require(queryRaw.isNotEmpty()) { "query is blank" }

        val now = System.currentTimeMillis()
        val existing = preset.id.takeIf { it.isNotBlank() }?.let { dao.get(it) }
        val entity = if (existing != null) {
            existing.copy(
                name = name,
                queryRaw = queryRaw,
                updatedAt = now,
            )
        } else {
            SearchQueryPresetEntity(
                id = preset.id.ifBlank { UUID.randomUUID().toString() },
                name = name,
                queryRaw = queryRaw,
                sortNumber = dao.maxSortNumber() + 1,
                updatedAt = now,
            )
        }
        dao.upsert(entity)
        entity.toDomain()
    }

    override suspend fun delete(id: String): Unit = withContext(Dispatchers.IO) {
        dao.deleteById(id)
    }

    override suspend fun importJson(json: String): Int = withContext(Dispatchers.IO) {
        val file = parseExportFile(json) ?: return@withContext 0
        val existingNames = dao.getAllNames().toMutableSet()
        val now = System.currentTimeMillis()
        var nextSort = dao.maxSortNumber() + 1
        val toInsert = ArrayList<SearchQueryPresetEntity>(file.presets.size)
        for (item in file.presets) {
            val baseName = item.name.trim()
            val query = item.query.trim()
            if (baseName.isEmpty() || query.isEmpty()) continue
            val uniqueName = uniqueName(baseName, existingNames)
            existingNames += uniqueName
            toInsert += SearchQueryPresetEntity(
                id = UUID.randomUUID().toString(),
                name = uniqueName,
                queryRaw = query,
                sortNumber = nextSort++,
                updatedAt = now,
            )
        }
        if (toInsert.isNotEmpty()) {
            dao.upsertAll(toInsert)
        }
        toInsert.size
    }

    override suspend fun exportJson(ids: Collection<String>?): String = withContext(Dispatchers.IO) {
        val all = dao.getAll()
        val selected = if (ids == null) {
            all
        } else {
            val idSet = ids.toSet()
            all.filter { it.id in idSet }
        }
        val file = SearchQueryPresetExportFile(
            presets = selected.map {
                SearchQueryPresetExportItem(name = it.name, query = it.queryRaw)
            },
        )
        GSON.toJson(file)
    }

    companion object {
        const val EXPORT_TYPE = "novelia.searchQueryPreset"
        const val EXPORT_VERSION = 1

        fun parseExportFile(json: String): SearchQueryPresetExportFile? {
            val trimmed = json.trim()
            if (trimmed.isEmpty()) return null
            val file = GSON.fromJsonObject<SearchQueryPresetExportFile>(trimmed).getOrNull()
                ?: return null
            if (file.type.isNotBlank() && file.type != EXPORT_TYPE) return null
            return file
        }

        fun uniqueName(base: String, existing: Set<String>): String {
            if (base !in existing) return base
            var index = 2
            while ("$base ($index)" in existing) {
                index++
            }
            return "$base ($index)"
        }
    }
}

class MemorySearchQueryPresetStore(
    initial: List<SearchQueryPreset> = emptyList(),
) : SearchQueryPresetStore {
    private val presets = MutableStateFlow(initial.sortedWith(compareBy({ it.sortNumber }, { -it.updatedAt })))

    override fun observe(): Flow<List<SearchQueryPreset>> = presets

    override suspend fun upsert(preset: SearchQueryPreset): SearchQueryPreset {
        val name = preset.name.trim()
        val queryRaw = preset.queryRaw.trim()
        require(name.isNotEmpty()) { "name is blank" }
        require(queryRaw.isNotEmpty()) { "query is blank" }
        val now = System.currentTimeMillis()
        val current = presets.value
        val existingIndex = current.indexOfFirst { it.id == preset.id && preset.id.isNotBlank() }
        val saved = if (existingIndex >= 0) {
            current[existingIndex].copy(name = name, queryRaw = queryRaw, updatedAt = now)
        } else {
            SearchQueryPreset(
                id = preset.id.ifBlank { UUID.randomUUID().toString() },
                name = name,
                queryRaw = queryRaw,
                sortNumber = (current.maxOfOrNull { it.sortNumber } ?: -1) + 1,
                updatedAt = now,
            )
        }
        presets.update { list ->
            if (existingIndex >= 0) {
                list.toMutableList().also { it[existingIndex] = saved }
            } else {
                list + saved
            }.sortedWith(compareBy({ it.sortNumber }, { -it.updatedAt }))
        }
        return saved
    }

    override suspend fun delete(id: String) {
        presets.update { it.filterNot { preset -> preset.id == id } }
    }

    override suspend fun importJson(json: String): Int {
        val file = SearchQueryPresetStoreImpl.parseExportFile(json) ?: return 0
        val existingNames = presets.value.map { it.name }.toMutableSet()
        val now = System.currentTimeMillis()
        var nextSort = (presets.value.maxOfOrNull { it.sortNumber } ?: -1) + 1
        val added = ArrayList<SearchQueryPreset>()
        for (item in file.presets) {
            val baseName = item.name.trim()
            val query = item.query.trim()
            if (baseName.isEmpty() || query.isEmpty()) continue
            val uniqueName = SearchQueryPresetStoreImpl.uniqueName(baseName, existingNames)
            existingNames += uniqueName
            added += SearchQueryPreset(
                id = UUID.randomUUID().toString(),
                name = uniqueName,
                queryRaw = query,
                sortNumber = nextSort++,
                updatedAt = now,
            )
        }
        if (added.isNotEmpty()) {
            presets.update {
                (it + added).sortedWith(compareBy({ it.sortNumber }, { -it.updatedAt }))
            }
        }
        return added.size
    }

    override suspend fun exportJson(ids: Collection<String>?): String {
        val selected = if (ids == null) {
            presets.value
        } else {
            val idSet = ids.toSet()
            presets.value.filter { it.id in idSet }
        }
        return GSON.toJson(
            SearchQueryPresetExportFile(
                presets = selected.map {
                    SearchQueryPresetExportItem(name = it.name, query = it.queryRaw)
                },
            ),
        )
    }
}
