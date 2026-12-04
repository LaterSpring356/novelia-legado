package io.novelia.app.feature.reader.core.layout

import io.novelia.app.feature.reader.core.layout.ReaderImageLayoutMode
import io.novelia.app.feature.reader.core.layout.ReaderTextAlignment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderImageUrlOptionsParserTest {
    @Test
    fun parsesTypedImageUrlOptions() {
        val options = ReaderImageUrlOptionsParser.resolve(
            "https://example/image, {\"style\":\"right\",\"width\":\"37.5%\",\"click\":\"open(\\\"x\\\")\"}",
            htmlParagraph = false,
        )!!
        assertEquals(ReaderImageLayoutMode.STANDALONE, options.layoutMode)
        assertEquals(ReaderTextAlignment.END, options.horizontalAlignment)
        assertEquals(.375f, options.requestedWidthFraction!!, 0f)
        assertEquals("open(\"x\")", options.action)
    }

    @Test
    fun parsesAbsoluteWidthAndKnownModesCaseInsensitively() {
        val options = ReaderImageUrlOptionsParser
            .resolve("x,{\"style\":\"full\",\"width\":\"123\"}", htmlParagraph = false)!!
        assertEquals(ReaderImageLayoutMode.FULL_WIDTH, options.layoutMode)
        assertEquals(123f, options.requestedWidthPx!!, 0f)
    }

    @Test fun malformedOrAbsentOptionsDoNotInventOverrides() {
        assertNull(ReaderImageUrlOptionsParser.resolve("x", htmlParagraph = false))
        assertNull(ReaderImageUrlOptionsParser.resolve("x,{bad}", htmlParagraph = false))
    }

    /** 旧纯文本路径的 `iStyle == "text" || iStyle == "TEXT"` 是精确匹配，迁移必须保留。 */
    @Test
    fun onlyExactLegacyTextSpellingsBecomeInlineImages() {
        fun layoutMode(style: String, htmlParagraph: Boolean = false) =
            ReaderImageUrlOptionsParser
                .resolve("x,{\"style\":\"$style\"}", htmlParagraph)!!.layoutMode

        assertEquals(ReaderImageLayoutMode.INLINE, layoutMode("text"))
        assertEquals(ReaderImageLayoutMode.INLINE, layoutMode("TEXT"))
        // 混合大小写/带空格的拼写在旧 `setTypeImage` 里按整图排版（不区分大小写的前提不成立）。
        assertEquals(ReaderImageLayoutMode.STANDALONE, layoutMode("Text"))
        assertEquals(ReaderImageLayoutMode.STANDALONE, layoutMode("tExT"))
        assertEquals(ReaderImageLayoutMode.STANDALONE, layoutMode("text "))
        assertEquals(ReaderImageLayoutMode.STANDALONE, layoutMode("Text "))
        // HTML 段落不区分大小写（旧 `setTypeHtml` 用 `iStyle?.uppercase() == "TEXT"`）。
        assertEquals(ReaderImageLayoutMode.INLINE, layoutMode("Text", htmlParagraph = true))
        assertEquals(ReaderImageLayoutMode.INLINE, layoutMode("tExT", htmlParagraph = true))
    }
}
