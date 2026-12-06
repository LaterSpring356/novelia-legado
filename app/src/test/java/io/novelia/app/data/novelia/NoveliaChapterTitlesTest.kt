package io.novelia.app.data.novelia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoveliaChapterTitlesTest {

    @Test
    fun `jp-zh uses japanese primary and chinese secondary`() {
        val (primary, secondary) = NoveliaChapterTitles.layout(
            jp = "日",
            zh = "中",
            language = NoveliaWebLanguageMode.JpZh,
        )
        assertEquals("日", primary)
        assertEquals("中", secondary)
    }

    @Test
    fun `zh-jp swaps primary secondary`() {
        val (primary, secondary) = NoveliaChapterTitles.layout(
            jp = "日",
            zh = "中",
            language = NoveliaWebLanguageMode.ZhJp,
        )
        assertEquals("中", primary)
        assertEquals("日", secondary)
    }

    @Test
    fun `zh only falls back to japanese`() {
        val (primary, secondary) = NoveliaChapterTitles.layout(
            jp = "日",
            zh = null,
            language = NoveliaWebLanguageMode.Zh,
        )
        assertEquals("日", primary)
        assertNull(secondary)
    }

    @Test
    fun `volume-like titles follow language layout`() {
        // 卷名与章名共用 layout；中文优先时应出中文
        val zh = NoveliaChapterTitles.layout(
            jp = "私たちは出逢った",
            zh = "我们相遇了",
            language = NoveliaWebLanguageMode.Zh,
        )
        assertEquals("我们相遇了", zh.first)
        assertNull(zh.second)

        val jp = NoveliaChapterTitles.layout(
            jp = "私たちは出逢った",
            zh = "我们相遇了",
            language = NoveliaWebLanguageMode.Jp,
        )
        assertEquals("私たちは出逢った", jp.first)
        assertNull(jp.second)
    }

    @Test
    fun `reader title zh keeps only chinese line`() {
        assertEquals(
            "5话 雷欧",
            NoveliaChapterTitles.readerDisplayTitle(
                jp = "5話 レオン",
                zh = "5话 雷欧\n5話 レオン",
                language = NoveliaWebLanguageMode.Zh,
            ),
        )
    }

    @Test
    fun `reader title zh-jp drops japanese when japanese body missing`() {
        assertEquals(
            "中标题",
            NoveliaChapterTitles.readerDisplayTitle(
                jp = "JP标题",
                zh = "中标题",
                language = NoveliaWebLanguageMode.ZhJp,
                hasJpBody = false,
                hasZhBody = true,
            ),
        )
    }

    @Test
    fun `primary line strips secondary mark`() {
        assertEquals(
            "中标题",
            NoveliaChapterTitles.primaryLine(
                "中标题\n${NOVELIA_SECONDARY_MARK}JP标题",
            ),
        )
    }
}
