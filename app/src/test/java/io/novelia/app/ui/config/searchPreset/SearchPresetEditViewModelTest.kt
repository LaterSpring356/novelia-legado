package io.novelia.app.ui.config.searchPreset

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchPresetEditViewModelTest {

    @Test
    fun `tokenAt uses cursor not only string end`() {
        val raw = "百合$ ロリ"
        assertEquals(0 to 3, SearchPresetEditViewModel.tokenAt(raw, 2))
        assertEquals(4 to 6, SearchPresetEditViewModel.tokenAt(raw, raw.length))
        assertEquals(4 to 7, SearchPresetEditViewModel.tokenAt("foo|bar", 6))
        assertEquals(1 to 4, SearchPresetEditViewModel.tokenAt("(baz", 4))
        assertNull(SearchPresetEditViewModel.tokenAt("", 0))
        assertNull(SearchPresetEditViewModel.tokenAt("完结$ ", 4))
    }

    @Test
    fun `currentToken is token at end`() {
        assertEquals(4 to 6, SearchPresetEditViewModel.currentToken("百合$ ロリ"))
    }
}
