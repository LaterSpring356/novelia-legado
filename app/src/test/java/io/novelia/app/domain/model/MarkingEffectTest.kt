package io.novelia.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkingEffectTest {

    @Test
    fun `效果到样式 - 删除线与半高荧光使用独立绘制模式且荧光不附加默认透明度`() {
        val style = MarkingEffect.HIGHLIGHT.toStyle(0xFFFFD54F.toInt())
        assertEquals(7, style.underlineMode)
        assertEquals(0xFFFFD54F.toInt(), style.underlineColor)
    }

    @Test
    fun `效果到样式 - 荧光保留所选颜色的透明度`() {
        val translucent = 0x40FFD54F.toInt()
        assertEquals(
            translucent,
            MarkingEffect.HIGHLIGHT.toStyle(translucent).underlineColor,
        )
    }
}
