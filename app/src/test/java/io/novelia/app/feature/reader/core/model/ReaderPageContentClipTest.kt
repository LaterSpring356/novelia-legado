package io.novelia.app.feature.reader.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderPageContentClipTest {
    @Test
    fun `content clip grows below the line box for a double underline`() {
        val underline = ReaderUnderline(
            mode = 4,
            colorArgb = 0xFF000000.toInt(),
            widthPx = 2f,
            offsetPx = 3f,
            doubleLineGapPx = 4f,
        )
        val page = page(
            ReaderElement.Text(
                bounds = ReaderRect(90f, 80f, 100f, 100f),
                baselinePx = 96f,
                value = "字",
                style = ReaderTextStyle(
                    colorArgb = 0xFF111111.toInt(),
                    fontSizePx = 10f,
                    underline = underline,
                ),
                selected = false,
                emphasized = false,
                chapterPosition = 0,
            )
        )

        val clip = page.contentClipRect(emptyList())

        assertEquals(100f + 3f + 4f + 2f + 1f, clip.bottom, 0.001f)
        assertEquals(0f, clip.left, 0.001f)
        assertEquals(0f, clip.top, 0.001f)
        assertEquals(100f, clip.right, 0.001f)
    }

    private fun page(vararg elements: ReaderElement) = ReaderPage(
        id = ReaderPageId(0, 0),
        chapterTitle = "chapter",
        text = "",
        widthPx = 100,
        heightPx = 100,
        contentTopPx = 0f,
        contentBottomPx = 100f,
        elements = elements.toList(),
        revision = 1L,
    )
}
