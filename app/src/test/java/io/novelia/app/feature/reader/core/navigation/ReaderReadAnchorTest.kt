// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.feature.reader.core.navigation

import io.novelia.app.feature.reader.core.model.ReaderElement
import io.novelia.app.feature.reader.core.model.ReaderPage
import io.novelia.app.feature.reader.core.model.ReaderPageId
import io.novelia.app.feature.reader.core.model.ReaderPageWindow
import io.novelia.app.feature.reader.core.model.ReaderRect
import io.novelia.app.feature.reader.core.model.ReaderTextStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderReadAnchorTest {

    @Test
    fun resolvesContainingBodyTextToViewportTop() {
        val window = ReaderPageWindow(current = page())

        assertEquals(
            -30f,
            ReaderScrollAnchorResolver.offsetForPosition(window, ReaderReadAnchor(2, 11))!!,
            0.001f,
        )
        assertEquals(
            -80f,
            ReaderScrollAnchorResolver.offsetForPosition(window, ReaderReadAnchor(2, 15))!!,
            0.001f,
        )
    }

    @Test
    fun ignoresTitleOnlyTextAndWrongChapter() {
        val titleOnly = ReaderPageWindow(
            current = page(
                elements = listOf(text(top = 20f, start = 0, value = "标题", emphasized = true)),
            ),
        )

        assertNull(ReaderScrollAnchorResolver.offsetForPosition(titleOnly, ReaderReadAnchor(2, 0)))
        assertNull(ReaderScrollAnchorResolver.offsetForPosition(ReaderPageWindow(current = page()), ReaderReadAnchor(3, 11)))
    }

    @Test
    fun clampsToScrollableViewportBottom() {
        val bottomOnly = ReaderPageWindow(
            current = page(
                elements = listOf(text(top = 250f, start = 10, value = "正文")),
                scrollExtentPx = 300f,
            ),
        )

        assertEquals(
            -200f,
            ReaderScrollAnchorResolver.offsetForPosition(bottomOnly, ReaderReadAnchor(2, 10))!!,
            0.001f,
        )
    }

    @Test
    fun fallsBackToNearestBodyTextForGapOrChapterStart() {
        val window = ReaderPageWindow(current = page())

        assertEquals(
            -30f,
            ReaderScrollAnchorResolver.offsetForPosition(window, ReaderReadAnchor(2, 10))!!,
            0.001f,
        )
        assertEquals(
            -30f,
            ReaderScrollAnchorResolver.offsetForPosition(window, ReaderReadAnchor(2, 13))!!,
            0.001f,
        )
        assertNull(ReaderScrollAnchorResolver.offsetForPosition(window, ReaderReadAnchor(2, 0)))
    }

    @Test
    fun recognizesOnlyMatchingSavedAnchorAsOwnEcho() {
        val reported = ReaderReadAnchor(chapterIndex = 2, chapterPosition = 15)

        assertTrue(
            ReaderScrollAnchorFeedbackPolicy.isOwnEcho(
                saved = reported,
                lastReported = reported,
            ),
        )
        assertFalse(
            ReaderScrollAnchorFeedbackPolicy.isOwnEcho(
                saved = ReaderReadAnchor(chapterIndex = 2, chapterPosition = 18),
                lastReported = reported,
            ),
        )
        assertFalse(
            ReaderScrollAnchorFeedbackPolicy.isOwnEcho(
                saved = null,
                lastReported = null,
            ),
        )
    }
    private fun page(
        elements: List<ReaderElement> = listOf(
            text(top = 0f, start = 0, value = "标题", emphasized = true),
            text(top = 50f, start = 10, value = "甲乙丙丁"),
            text(top = 100f, start = 14, value = "戊己"),
        ),
        scrollExtentPx: Float = 300f,
    ) = ReaderPage(
        id = ReaderPageId(chapterIndex = 2, pageIndex = 0),
        chapterTitle = "章",
        text = "标题甲乙丙丁戊己",
        widthPx = 100,
        heightPx = 120,
        contentTopPx = 20f,
        contentBottomPx = 120f,
        elements = elements,
        revision = 1,
        scrollExtentPx = scrollExtentPx,
    )

    private fun text(
        top: Float,
        start: Int,
        value: String,
        emphasized: Boolean = false,
    ) = ReaderElement.Text(
        bounds = ReaderRect(0f, top, 100f, top + 20f),
        baselinePx = top + 16f,
        value = value,
        style = ReaderTextStyle(colorArgb = 0xff000000.toInt(), fontSizePx = 20f),
        selected = false,
        emphasized = emphasized,
        chapterPosition = start,
    )
}
