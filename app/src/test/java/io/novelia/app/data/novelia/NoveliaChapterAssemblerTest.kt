package io.novelia.app.data.novelia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoveliaChapterAssemblerTest {

    private val tracks = NoveliaChapterTracks(
        jp = listOf("日1", "日2"),
        sakura = listOf("樱1", "樱2"),
        gpt = listOf("G1", "G2"),
        titleJp = "JP标题",
        titleZh = "中标题",
    )

    @Test
    fun `zh-jp priority uses sakura then japanese secondary`() {
        val assembled = NoveliaChapterAssembler.assemble(
            tracks,
            NoveliaWebReaderSettings(
                language = NoveliaWebLanguageMode.ZhJp,
                translationMode = NoveliaWebTranslationMode.Priority,
                engines = listOf(NoveliaWebEngine.Sakura, NoveliaWebEngine.Gpt),
            ),
        )
        assertEquals("樱1\n${NOVELIA_SECONDARY_MARK}日1\n樱2\n${NOVELIA_SECONDARY_MARK}日2", assembled.text)
        assertEquals("中标题\n${NOVELIA_SECONDARY_MARK}JP标题", assembled.title)
        assertEquals(2, assembled.logicalStarts.size)
        assertEquals(0, assembled.logicalStarts[0])
    }

    @Test
    fun `parallel stacks multiple engines`() {
        val assembled = NoveliaChapterAssembler.assemble(
            tracks,
            NoveliaWebReaderSettings(
                language = NoveliaWebLanguageMode.ZhJp,
                translationMode = NoveliaWebTranslationMode.Parallel,
                engines = listOf(NoveliaWebEngine.Sakura, NoveliaWebEngine.Gpt),
                showTranslationSource = true,
            ),
        )
        assertTrue(assembled.text.contains("樱1 〔Sakura〕"))
        assertTrue(assembled.text.contains("${NOVELIA_SECONDARY_MARK}G1 〔GPT〕"))
        assertTrue(assembled.text.contains("${NOVELIA_SECONDARY_MARK}日1"))
    }

    @Test
    fun `logical index remaps across modes`() {
        val bilingual = NoveliaChapterAssembler.assemble(
            tracks,
            NoveliaWebReaderSettings(language = NoveliaWebLanguageMode.ZhJp),
        )
        val pos = bilingual.logicalStarts[1]
        val index = NoveliaChapterAssembler.logicalIndexAt(pos, bilingual.logicalStarts)
        assertEquals(1, index)
        val jpOnly = NoveliaChapterAssembler.assemble(
            tracks,
            NoveliaWebReaderSettings(language = NoveliaWebLanguageMode.Jp),
        )
        assertEquals(
            jpOnly.logicalStarts[1],
            NoveliaChapterAssembler.charPosForLogicalIndex(index, jpOnly.logicalStarts),
        )
    }

    @Test
    fun `bilingual omits missing sides without placeholders`() {
        val uneven = NoveliaChapterTracks(
            jp = listOf("日1", ""),
            sakura = listOf("", "樱2"),
        )
        val assembled = NoveliaChapterAssembler.assemble(
            uneven,
            NoveliaWebReaderSettings(
                language = NoveliaWebLanguageMode.JpZh,
                translationMode = NoveliaWebTranslationMode.Priority,
                engines = listOf(NoveliaWebEngine.Sakura),
            ),
        )
        assertEquals("日1\n樱2", assembled.text)
        assertTrue(!assembled.text.contains("暂无"))
    }

    @Test
    fun `zh-jp promotes japanese when chinese blank at index`() {
        val tracks = NoveliaChapterTracks(
            jp = listOf("日1", "日2"),
            sakura = listOf("樱1", ""),
        )
        val assembled = NoveliaChapterAssembler.assemble(
            tracks,
            NoveliaWebReaderSettings(
                language = NoveliaWebLanguageMode.ZhJp,
                translationMode = NoveliaWebTranslationMode.Priority,
                engines = listOf(NoveliaWebEngine.Sakura),
            ),
        )
        assertEquals("樱1\n${NOVELIA_SECONDARY_MARK}日1\n日2", assembled.text)
    }

    @Test
    fun `zh language uses chinese title only`() {
        val assembled = NoveliaChapterAssembler.assemble(
            tracks,
            NoveliaWebReaderSettings(language = NoveliaWebLanguageMode.Zh),
        )
        assertEquals("中标题", assembled.title)
    }

    @Test
    fun `jp language uses japanese title only`() {
        val assembled = NoveliaChapterAssembler.assemble(
            tracks,
            NoveliaWebReaderSettings(language = NoveliaWebLanguageMode.Jp),
        )
        assertEquals("JP标题", assembled.title)
    }

    @Test
    fun `zh language drops leftover japanese line in chinese title`() {
        val mixed = NoveliaChapterTracks(
            jp = listOf("日1"),
            sakura = listOf("樱1"),
            titleJp = "5話 レオン",
            titleZh = "5话 雷欧\n5話 レオン",
        )
        val assembled = NoveliaChapterAssembler.assemble(
            mixed,
            NoveliaWebReaderSettings(language = NoveliaWebLanguageMode.Zh),
        )
        assertEquals("5话 雷欧", assembled.title)
    }

    @Test
    fun `zh-jp omits japanese title when japanese body is missing`() {
        val zhOnly = NoveliaChapterTracks(
            jp = emptyList(),
            sakura = listOf("樱1"),
            titleJp = "JP标题",
            titleZh = "中标题",
        )
        val assembled = NoveliaChapterAssembler.assemble(
            zhOnly,
            NoveliaWebReaderSettings(
                language = NoveliaWebLanguageMode.ZhJp,
                translationMode = NoveliaWebTranslationMode.Priority,
                engines = listOf(NoveliaWebEngine.Sakura),
            ),
        )
        assertEquals("中标题", assembled.title)
    }

    @Test
    fun `bilingual strips leading fullwidth indent from secondary`() {
        val indented = NoveliaChapterTracks(
            jp = listOf("　こんにちは、ヒカリちゃんです。"),
            sakura = listOf("大家好，我是小光。"),
        )
        val assembled = NoveliaChapterAssembler.assemble(
            indented,
            NoveliaWebReaderSettings(
                language = NoveliaWebLanguageMode.ZhJp,
                translationMode = NoveliaWebTranslationMode.Priority,
                engines = listOf(NoveliaWebEngine.Sakura),
            ),
        )
        assertEquals(
            "大家好，我是小光。\n${NOVELIA_SECONDARY_MARK}こんにちは、ヒカリちゃんです。",
            assembled.text,
        )
    }
}
