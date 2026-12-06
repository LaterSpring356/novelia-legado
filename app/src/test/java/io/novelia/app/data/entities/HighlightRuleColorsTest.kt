// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.entities

import org.junit.Assert.assertEquals
import org.junit.Test

class HighlightRuleColorsTest {

    @Test
    fun dayModeUsesDayColors() {
        val colors = HighlightRule(
            textColor = 1,
            textColorNight = 4,
            bgColor = 2,
            bgColorNight = 5,
            underlineColor = 3,
            underlineColorNight = 6,
        ).colorsFor(isNightTheme = false)

        assertEquals(1, colors.textColor)
        assertEquals(2, colors.bgColor)
        assertEquals(3, colors.underlineColor)
    }

    @Test
    fun nightModeUsesNightColorsAndFallsBackToDay() {
        val colors = HighlightRule(
            textColor = 1,
            textColorNight = 4,
            bgColor = 2,
            underlineColor = 3,
            underlineColorNight = 6,
        ).colorsFor(isNightTheme = true)

        assertEquals(4, colors.textColor)
        assertEquals(2, colors.bgColor)
        assertEquals(6, colors.underlineColor)
    }
}
