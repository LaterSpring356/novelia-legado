package io.novelia.app.data.tagdict

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TagDictJsonParserTest {

    @Test
    fun parses_src_dst_info_entries() {
        val json = """
            [
              {"src":"ファンタジー","dst":"奇幻","info":"类型"},
              {"src":"異世界","dst":"异世界","info":"背景"}
            ]
        """.trimIndent()

        val entries = TagDictJsonParser.parse(json)
        assertEquals(
            listOf(
                TagDictEntity("ファンタジー", "奇幻", "类型"),
                TagDictEntity("異世界", "异世界", "背景"),
            ),
            entries,
        )
    }

    @Test
    fun accepts_variant_field_names() {
        val json = """
            [
              {"source":"転生","cn":"转生","category":"情节"},
              {"jp":"R18","translation":"限制级","info":"分级"}
            ]
        """.trimIndent()

        val entries = TagDictJsonParser.parse(json)
        assertEquals(
            listOf(
                TagDictEntity("転生", "转生", "情节"),
                TagDictEntity("R18", "限制级", "分级"),
            ),
            entries,
        )
    }

    @Test
    fun bundled_dictionary_is_valid_and_large() {
        val entries = TagDictJsonParser.parse(bundledDictionaryFile().readText())

        assertTrue("expected at least 20k entries, got ${entries.size}", entries.size >= 20_000)
        assertEquals(entries.size, entries.map { it.src }.distinct().size)
        assertEquals(
            "圆满结局",
            entries.first { it.src == "ハッピーエンド" }.dst,
        )
    }

    @Test
    fun later_src_wins_and_blank_src_is_skipped() {
        val json = """
            [
              {"src":"R18","dst":"旧","info":"分级"},
              {"src":"","dst":"空","info":"无效"},
              {"src":"R18","dst":"限制级","info":"分级"}
            ]
        """.trimIndent()

        val entries = TagDictJsonParser.parse(json)
        assertEquals(listOf(TagDictEntity("R18", "限制级", "分级")), entries)
    }

    private fun bundledDictionaryFile(): File {
        var directory: File? = File("").absoluteFile
        while (directory != null) {
            val candidates = listOf(
                File(directory, "app/src/main/assets/defaultData/tagDict.json"),
                File(directory, "src/main/assets/defaultData/tagDict.json"),
            )
            candidates.firstOrNull { it.isFile }?.let { return it }
            directory = directory.parentFile
        }
        error("Cannot locate bundled tag dictionary")
    }
}