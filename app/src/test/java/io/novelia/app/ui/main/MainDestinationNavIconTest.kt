// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main

import org.junit.Assert.assertEquals
import org.junit.Test

class MainDestinationNavIconTest {

    @Test
    fun `日间按未选中与选中槽位解析`() {
        assertEquals(
            "day-home",
            resolveNavIconPath(
                dayUnselected = "day-home",
                daySelected = "day-home-selected",
                nightUnselected = "night-home",
                nightSelected = "night-home-selected",
                selected = false,
                dark = false,
            ),
        )
        assertEquals(
            "day-home-selected",
            resolveNavIconPath(
                dayUnselected = "day-home",
                daySelected = "day-home-selected",
                nightUnselected = "night-home",
                nightSelected = "night-home-selected",
                selected = true,
                dark = false,
            ),
        )
    }

    @Test
    fun `夜间选中优先回退夜间未选中再回退日间选中和日间未选中`() {
        assertEquals(
            "night-home-selected",
            resolveNavIconPath(
                dayUnselected = "day-home",
                daySelected = "day-home-selected",
                nightUnselected = "night-home",
                nightSelected = "night-home-selected",
                selected = true,
                dark = true,
            ),
        )
        assertEquals(
            "night-home",
            resolveNavIconPath(
                dayUnselected = "day-home",
                daySelected = "day-home-selected",
                nightUnselected = "night-home",
                nightSelected = "",
                selected = true,
                dark = true,
            ),
        )
        assertEquals(
            "day-home-selected",
            resolveNavIconPath(
                dayUnselected = "day-home",
                daySelected = "day-home-selected",
                nightUnselected = "",
                nightSelected = "",
                selected = true,
                dark = true,
            ),
        )
        assertEquals(
            "day-home",
            resolveNavIconPath(
                dayUnselected = "day-home",
                daySelected = "",
                nightUnselected = "",
                nightSelected = "",
                selected = true,
                dark = true,
            ),
        )
    }

    @Test
    fun `夜间未选中为空时回退日间未选中`() {
        assertEquals(
            "day-home",
            resolveNavIconPath(
                dayUnselected = "day-home",
                daySelected = "day-home-selected",
                nightUnselected = "",
                nightSelected = "night-home-selected",
                selected = false,
                dark = true,
            ),
        )
    }

    @Test
    fun `全部槽位为空时返回空串`() {
        listOf(false, true).forEach { dark ->
            listOf(false, true).forEach { selected ->
                assertEquals(
                    "",
                    resolveNavIconPath(
                        dayUnselected = "",
                        daySelected = "",
                        nightUnselected = "",
                        nightSelected = "",
                        selected = selected,
                        dark = dark,
                    ),
                )
            }
        }
    }
}
