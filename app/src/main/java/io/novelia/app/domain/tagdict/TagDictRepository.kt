package io.novelia.app.domain.tagdict

import io.novelia.app.data.tagdict.TagDictDao
import io.novelia.app.data.tagdict.TagDictEntity
import io.novelia.app.data.tagdict.TagDictSourceEntity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class TagDictRepository(
    private val dao: TagDictDao,
) {
    @Volatile
    private var cached: List<TagDictEntity>? = null
    private val srcMap = HashMap<String, TagDictEntity>()
    private val dstMap = HashMap<String, TagDictEntity>()
    private val _changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val changes: SharedFlow<Unit> = _changes.asSharedFlow()

    @Synchronized
    fun invalidate() {
        cached = null
        srcMap.clear()
        dstMap.clear()
        _changes.tryEmit(Unit)
    }

    fun count(): Int = ensureLoaded().size

    fun getAll(): List<TagDictEntry> = ensureLoaded().map { it.toEntry() }

    fun getAllCategories(): List<String> =
        ensureLoaded().map { it.category }.filter { it.isNotBlank() }.distinct().sorted()

    fun getByCategory(category: String): List<TagDictEntry> =
        ensureLoaded().filter { it.category == category }.map { it.toEntry() }

    fun searchByDstFuzzy(query: String, limit: Int = 20): List<TagDictEntry> {
        val needle = query.trim()
        if (needle.isEmpty()) return emptyList()
        return ensureLoaded().asSequence()
            .filter {
                it.dst.contains(needle, ignoreCase = true) ||
                    it.src.contains(needle, ignoreCase = true)
            }
            .take(limit)
            .map { it.toEntry() }
            .toList()
    }

    fun translateSrcToDst(src: String): String? {
        ensureLoaded()
        return srcMap[src]?.dst?.takeIf { it.isNotBlank() }
    }

    fun translateDstToSrc(dst: String): String? {
        ensureLoaded()
        return dstMap[dst]?.src?.takeIf { it.isNotBlank() }
    }

    /** 优先匹配当前作品的原始标签，避免多个原文共用同一译名时选错。 */
    fun sourceTagForSearch(label: String, sourceTags: List<String>): String {
        val tag = label.trim().removeSuffix("$")
        if (tag in sourceTags) return tag
        return sourceTags.firstOrNull { translateSrcToDst(it) == tag }
            ?: translateDstToSrc(tag)
            ?: tag
    }

    fun getEntry(src: String): TagDictEntry? {
        ensureLoaded()
        return srcMap[src]?.toEntry()
    }

    fun getSources(): List<TagDictSource> = dao.getAllSources().map { it.toSource() }

    fun getEnabledCount(): Int = dao.countEnabled()

    fun getSource(id: String): TagDictSource? = dao.getSource(id)?.toSource()

    @Synchronized
    private fun ensureLoaded(): List<TagDictEntity> {
        cached?.let { return it }
        val all = dao.getAllEnabled()
        cached = all
        srcMap.clear()
        dstMap.clear()
        all.forEach { entity ->
            srcMap.putIfAbsent(entity.src, entity)
            if (entity.dst.isNotBlank()) {
                dstMap.putIfAbsent(entity.dst, entity)
            }
        }
        return all
    }

    private fun TagDictEntity.toEntry() = TagDictEntry(
        src = src,
        dst = dst,
        category = category,
    )

    private fun TagDictSourceEntity.toSource() = TagDictSource(
        id = id,
        name = name,
        url = url,
        enabled = enabled,
        entryCount = entryCount,
        lastUpdate = lastUpdate,
    )
}
