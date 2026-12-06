package io.novelia.app.ui.book.info

import org.junit.Assert.assertEquals
import org.junit.Test

class MetaLabelSplitTest {

    @Test
    fun `splitMetaLabels splits comma dunhao and slash`() {
        assertEquals(
            listOf("甲", "乙", "丙", "丁"),
            splitMetaLabels("甲, 乙、丙 / 丁"),
        )
    }

    @Test
    fun `splitMetaLabels dedupes and trims`() {
        assertEquals(
            listOf("角川", "文库"),
            splitMetaLabels("角川 / 文库 / 角川"),
        )
    }
}
