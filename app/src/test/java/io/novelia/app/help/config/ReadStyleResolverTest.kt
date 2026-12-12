// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.config

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadStyleResolverTest {

    @Test
    fun nightModeTakesPrecedenceOverEInkForReaderContent() {
        assertEquals(
            ReadStyleResolver.ReadStyleMode.Night,
            resolveReadStyleMode(isEInkMode = true, isNightTheme = true),
        )
        assertEquals(
            ReadStyleResolver.ReadStyleMode.EInk,
            resolveReadStyleMode(isEInkMode = true, isNightTheme = false),
        )
        assertEquals(
            ReadStyleResolver.ReadStyleMode.Night,
            resolveReadStyleMode(isEInkMode = false, isNightTheme = true),
        )
        assertEquals(
            ReadStyleResolver.ReadStyleMode.Day,
            resolveReadStyleMode(isEInkMode = false, isNightTheme = false),
        )
    }
}
