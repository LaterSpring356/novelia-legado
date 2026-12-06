// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.feature.reader

import io.novelia.app.feature.reader.core.model.ReaderElement
import io.novelia.app.feature.reader.core.model.ReaderRect
import io.novelia.app.feature.reader.core.model.ReaderTextStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ReaderTextDrawRunsTest {
    private val style = ReaderTextStyle(colorArgb = 0xFF111111.toInt(), fontSizePx = 20f)

    @Test
    fun consecutiveSameStyleTextWithEqualGapBecomesOneRun() {
        val a = text("甲", left = 0f, chapterPosition = 0)
        val b = text("乙", left = 11f, chapterPosition = 1)
        val c = text("丙", left = 22f, chapterPosition = 2)

        val runs = buildMergedTextRuns(listOf(a, b, c))

        val run = runs[a]!!
        assertSame(run, runs[b])
        assertSame(run, runs[c])
        assertEquals("甲乙丙", run.text)
        assertEquals(1f, run.gapExtraPx)
    }

    @Test
    fun unevenGapSplitsRunsWithoutLosingCharacters() {
        val a = text("甲", left = 0f, chapterPosition = 0)
        val b = text("乙", left = 11f, chapterPosition = 1)
        val c = text("丙", left = 24f, chapterPosition = 2)

        val runs = buildMergedTextRuns(listOf(a, b, c))

        assertEquals("甲乙", runs[a]!!.text)
        assertSame(runs[a], runs[b])
        assertEquals("丙", c.value)
        assertEquals(null, runs[c])
    }

    @Test
    fun linkAndDifferentBaselineAreNotMerged() {
        val a = text("甲", left = 0f, chapterPosition = 0)
        val linked = text("乙", left = 11f, chapterPosition = 1, link = "https://example.com")
        val nextLine = text("丙", left = 22f, chapterPosition = 2, baseline = 40f)

        val runs = buildMergedTextRuns(listOf(a, linked, nextLine))

        assertEquals(null, runs[a])
        assertEquals(null, runs[linked])
        assertEquals(null, runs[nextLine])
    }

    private fun text(
        value: String,
        left: Float,
        chapterPosition: Int,
        link: String? = null,
        baseline: Float = 20f,
    ): ReaderElement.Text = ReaderElement.Text(
        bounds = ReaderRect(left, 0f, left + 10f, 20f),
        baselinePx = baseline,
        value = value,
        style = style,
        selected = false,
        emphasized = false,
        link = link,
        chapterPosition = chapterPosition,
    )
}
