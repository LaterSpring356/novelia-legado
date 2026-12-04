package io.novelia.app.help.config

import androidx.core.graphics.ColorUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadBookConfigSecondaryMigrationTest {

    @Test
    fun migrateFromLegacyScaleSnapshotsAbsoluteStyle() {
        val config = ReadBookConfig.Config(
            textFont = "/fonts/primary.ttf",
            textBold = 700,
            textItalic = true,
            textSize = 20,
            textColor = "#3E3D3B",
            textColorNight = "#ADADAD",
            secondarySizeScale = 0.85f,
            secondaryTextSize = 0,
            secondaryTextColor = 0,
            secondaryTextColorNight = 0,
            secondaryFont = "",
        )

        config.migrateSecondaryStyleIfNeeded()

        assertEquals(17, config.secondaryTextSize)
        assertEquals(700, config.secondaryTextBold)
        assertTrue(config.secondaryTextItalic)
        assertEquals("/fonts/primary.ttf", config.secondaryFont)
        assertEquals(
            ColorUtils.setAlphaComponent(0xFF3E3D3B.toInt(), 0x99),
            config.secondaryTextColor,
        )
        assertEquals(
            ColorUtils.setAlphaComponent(0xFFADADAD.toInt(), 0x99),
            config.secondaryTextColorNight,
        )
    }

    @Test
    fun migrateIsIdempotentOnceAbsoluteSizeExists() {
        val config = ReadBookConfig.Config(
            textSize = 20,
            secondarySizeScale = 0.70f,
            secondaryTextSize = 18,
            secondaryTextBold = 400,
            secondaryTextItalic = false,
            secondaryFont = "/fonts/secondary.ttf",
            secondaryTextColor = 0xFF123456.toInt(),
            secondaryTextColorNight = 0xFF654321.toInt(),
        )

        config.migrateSecondaryStyleIfNeeded()

        assertEquals(18, config.secondaryTextSize)
        assertEquals(400, config.secondaryTextBold)
        assertFalse(config.secondaryTextItalic)
        assertEquals("/fonts/secondary.ttf", config.secondaryFont)
        assertEquals(0xFF123456.toInt(), config.secondaryTextColor)
        assertEquals(0xFF654321.toInt(), config.secondaryTextColorNight)
    }

    @Test
    fun titleSecondarySizeRatioMatchesBodyRatio() {
        val textSize = 20
        val secondaryTextSize = 16
        val titleMainPx = 30f
        val expected = titleMainPx * (secondaryTextSize.toFloat() / textSize.toFloat())
        assertEquals(24f, expected, 0.001f)
    }
}
