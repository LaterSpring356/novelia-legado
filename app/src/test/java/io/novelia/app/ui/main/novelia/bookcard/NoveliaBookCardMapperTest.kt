package io.novelia.app.ui.main.novelia.bookcard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class NoveliaBookCardMapperTest {

    @Test
    fun `search card mappers preserve engine progress`() {
        val progress = io.novelia.app.domain.novelia.NoveliaTranslationProgress(total = 100, sakura = 70, gpt = 0)
        val summary = io.novelia.app.domain.novelia.NoveliaBookSummary(
            stableId = "test", title = "作品", translation = progress,
        )
        assertEquals(progress, NoveliaBookCardMapper.webFromSummary(summary).translation)
        assertEquals(progress, NoveliaBookCardMapper.wenkuFromSummary(summary).translation)
    }

    @Test
    fun `wenku results retain tags and favorite state`() {
        val summary = io.novelia.app.domain.novelia.NoveliaBookSummary(
            stableId = "wenku:1", title = "本", attentions = listOf("R18"), tags = listOf("奇幻", "冒险"),
        )
        val card = NoveliaBookCardMapper.wenkuFromSummary(summary, isFavorite = true)
        assertEquals(listOf("R18", "奇幻", "冒险"), card.tagParts.map { it.text })
        assertTrue(card.isFavorite)
        assertTrue(!NoveliaBookCardMapper.wenkuFromSummary(summary).isFavorite)
    }

    @Test
    fun `web results retain word count tags and favorite state`() {
        val card = NoveliaBookCardMapper.webFromSummary(
            io.novelia.app.domain.novelia.NoveliaBookSummary(
                stableId = "syosetu:1", title = "本", tags = listOf("冒险"), totalCharacters = 120_000,
            ),
            isFavorite = true,
        )
        assertEquals(listOf("冒险"), card.tagParts.map { it.text })
        assertEquals(120_000, card.totalCharacters)
        assertTrue(card.isFavorite)
    }

    @Test
    fun `bilingualTitles prefers japanese primary with chinese secondary`() {
        val (primary, secondary) = NoveliaBookCardMapper.bilingualTitles("日本語", "中文")
        assertEquals("日本語", primary)
        assertEquals("中文", secondary)
    }

    @Test
    fun `bilingualTitles promotes chinese when japanese missing`() {
        val (primary, secondary) = NoveliaBookCardMapper.bilingualTitles("", "中文")
        assertEquals("中文", primary)
        assertNull(secondary)
    }

    @Test
    fun `bilingualTitles hides secondary when chinese missing`() {
        val (primary, secondary) = NoveliaBookCardMapper.bilingualTitles("日本語", null)
        assertEquals("日本語", primary)
        assertNull(secondary)
    }

    @Test
    fun `tagParts includes status attentions and keywords`() {
        val parts = NoveliaBookCardMapper.buildTagParts(
            status = "连载中",
            attentions = listOf("R15", "残酷描写"),
            keywords = listOf("異世界", "転生"),
        )
        assertEquals("连载中 / R15 / 残酷描写 / 異世界 / 転生", NoveliaBookCardMapper.formatTagsLine(parts))
        assertEquals(
            listOf(true, false, false, false, false),
            parts.map { it.isStatus },
        )
        assertEquals(
            listOf(false, true, true, false, false),
            parts.map { it.isAttention },
        )
    }

    @Test
    fun `formatUpdateTime uses relative time on same day`() {
        val now = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 15)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val fiveMinutesAgoSec = (now - 5 * 60_000L) / 1000L
        assertEquals("5 minutes ago", NoveliaBookCardMapper.formatUpdateTime(fiveMinutesAgoSec, now))
    }

    @Test
    fun `formatUpdateTime uses absolute date on other days`() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.JULY, 28, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val yesterdaySec = (now - 24 * 60 * 60_000L) / 1000L
        val formatted = NoveliaBookCardMapper.formatUpdateTime(yesterdaySec, now)
        assertTrue(formatted != null && formatted.contains("2026"))
    }

    @Test
    fun `metaLine joins time and chapter count`() {
        val now = System.currentTimeMillis()
        val line = NoveliaBookCardMapper.buildMetaLine(
            updatedAt = now / 1000L,
            total = 32,
            nowMs = now,
        )
        assertTrue(line.contains("32 chapters"))
        assertTrue(line.contains("·"))
    }

    @Test
    fun `placeholderGlyph takes up to two chars`() {
        assertEquals("未登", NoveliaBookCardMapper.placeholderGlyph("未登录魔法少女"))
        assertEquals("Book", NoveliaBookCardMapper.placeholderGlyph("  "))
    }
}
