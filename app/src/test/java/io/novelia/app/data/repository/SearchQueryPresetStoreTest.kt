package io.novelia.app.data.repository

import io.novelia.app.domain.search.SearchQueryPreset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryPresetStoreTest {

    @Test
    fun `uniqueName appends numeric suffix on conflict`() {
        val existing = setOf("百合", "百合 (2)")
        assertEquals("百合 (3)", SearchQueryPresetStoreImpl.uniqueName("百合", existing))
        assertEquals("NTR", SearchQueryPresetStoreImpl.uniqueName("NTR", existing))
    }

    @Test
    fun `importJson skips invalid and renames conflicts`() = runTest {
        val store = MemorySearchQueryPresetStore(
            listOf(SearchQueryPreset(id = "1", name = "百合", queryRaw = "百合$")),
        )
        val imported = store.importJson(
            """
            {
              "type": "novelia.searchQueryPreset",
              "version": 1,
              "presets": [
                { "name": "百合", "query": "百合$ -NTR$" },
                { "name": " ", "query": "ignored$" },
                { "name": "empty", "query": "  " },
                { "name": "萝莉", "query": "ロリ$" }
              ]
            }
            """.trimIndent(),
        )
        assertEquals(2, imported)
        val names = store.observe().first().map { it.name }.toSet()
        assertTrue(names.contains("百合"))
        assertTrue(names.contains("百合 (2)"))
        assertTrue(names.contains("萝莉"))
    }

    @Test
    fun `exportJson round trips through import`() = runTest {
        val store = MemorySearchQueryPresetStore()
        store.upsert(SearchQueryPreset(id = "", name = "A", queryRaw = "百合$|NTR$"))
        store.upsert(SearchQueryPreset(id = "", name = "B", queryRaw = "-NTR$"))
        val json = store.exportJson()
        val other = MemorySearchQueryPresetStore()
        assertEquals(2, other.importJson(json))
        val exportedAgain = other.exportJson()
        val file = SearchQueryPresetStoreImpl.parseExportFile(exportedAgain)!!
        assertEquals(SearchQueryPresetStoreImpl.EXPORT_TYPE, file.type)
        assertEquals(2, file.presets.size)
        assertEquals(setOf("A", "B"), file.presets.map { it.name }.toSet())
    }

    @Test
    fun `parseExportFile rejects unknown type`() {
        val json = """{"type":"other","version":1,"presets":[{"name":"a","query":"a$"}]}"""
        assertEquals(null, SearchQueryPresetStoreImpl.parseExportFile(json))
    }
}
