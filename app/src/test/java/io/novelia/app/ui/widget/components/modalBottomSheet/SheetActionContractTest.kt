// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.widget.components.modalBottomSheet

import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetActionContractTest {
    @Test
    fun `plural actions override the single action slot`() {
        val single = SheetAction(text = "single")
        val first = SheetAction(text = "first")
        val second = SheetAction(text = "second")

        val resolved = resolveSheetActions(single, persistentListOf(first, second))

        assertEquals(listOf(first, second), resolved)
    }

    @Test
    fun `single action remains available for legacy one slot callers`() {
        val single = SheetAction(text = "single")

        val resolved = resolveSheetActions(single, persistentListOf())

        assertEquals(listOf(single), resolved)
    }

    @Test
    fun `menu action keeps identity state and callback`() {
        var clicked = false
        val menuItem = SheetMenuAction(
            id = "toggle",
            label = "Toggle",
            onClick = { clicked = true },
            checked = true,
        )

        assertSame(menuItem, persistentListOf(menuItem).single())
        assertTrue(menuItem.checked == true)
        menuItem.onClick()
        assertTrue(clicked)
    }
}
