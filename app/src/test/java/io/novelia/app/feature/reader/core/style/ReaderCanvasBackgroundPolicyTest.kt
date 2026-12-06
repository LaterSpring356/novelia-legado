package io.novelia.app.feature.reader.core.style

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderCanvasBackgroundPolicyTest {

    @Test
    fun colorBackgroundIsParsedAsOpaque() {
        assertEquals(
            0xFFCCEEDD.toInt(),
            resolveReaderCanvasBackgroundArgb(
                backgroundType = 0,
                backgroundValue = "#CCEEDD",
                meanColorArgb = 0,
                fallbackArgb = 0xFFEEEEEE.toInt(),
            ),
        )
    }

    @Test
    fun transparentBackgroundArgbIsForcedOpaque() {
        assertEquals(
            0xFFCCEEDD.toInt(),
            resolveReaderCanvasBackgroundArgb(
                backgroundType = 0,
                backgroundValue = "#00CCEEDD",
                meanColorArgb = 0,
                fallbackArgb = 0xFFEEEEEE.toInt(),
            ),
        )
    }

    @Test
    fun imageBackgroundUsesMeanColorThenFallback() {
        assertEquals(
            0xFF334455.toInt(),
            resolveReaderCanvasBackgroundArgb(
                backgroundType = 2,
                backgroundValue = "background.jpg",
                meanColorArgb = 0xFF334455.toInt(),
                fallbackArgb = 0xFFEEEEEE.toInt(),
            ),
        )
        assertEquals(
            0xFFEEEEEE.toInt(),
            resolveReaderCanvasBackgroundArgb(
                backgroundType = 2,
                backgroundValue = "background.jpg",
                meanColorArgb = 0,
                fallbackArgb = 0xFFEEEEEE.toInt(),
            ),
        )
    }
}
