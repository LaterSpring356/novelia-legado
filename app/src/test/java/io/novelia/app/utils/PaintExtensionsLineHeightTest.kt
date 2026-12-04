package io.novelia.app.utils

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 上游 1d69ec70d2 (#2221) 行为移植：部分字体（如方正新楷体）把 leading 声明为
 * 异常大的值（约 1em），按原值计入行高会把空隙全堆到字形上方、行高翻倍。
 * 阈值判定逻辑提取为纯函数 [resolveValidFontLeading]（Robolectric 无法伪造
 * Paint 的 FontMetrics，故不直接测扩展属性）。
 */
class PaintExtensionsLineHeightTest {

    @Test
    fun normalLeadingIsKeptInLineBox() {
        // 字体高度 100，leading 5 → 正常行间隙，计入
        assertEquals(5f, resolveValidFontLeading(ascent = -80f, descent = 20f, leading = 5f), 0.001f)
    }

    @Test
    fun oversizedFontLeadingIsExcluded() {
        // leading 20 > 15% 字体高度 → 视为字体文件异常声明，不计入
        assertEquals(0f, resolveValidFontLeading(ascent = -80f, descent = 20f, leading = 20f), 0.001f)
    }

    @Test
    fun exactlyAtThresholdLeadingStillCounts() {
        assertEquals(15f, resolveValidFontLeading(ascent = -80f, descent = 20f, leading = 15f), 0.001f)
    }

    @Test
    fun negativeLeadingIsKept() {
        // 部分斜体字体 leading 为负，原样保留（与上游一致）
        assertEquals(-3f, resolveValidFontLeading(ascent = -80f, descent = 20f, leading = -3f), 0.001f)
    }
}
