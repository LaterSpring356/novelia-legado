// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.config

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadStyleConfigCompatTest {

    private val gson = Gson()

    @Test
    fun parseLegacyConfigMergesDefaultsAndDropsUnknownOrNullFields() {
        val legacyJson = """
            {
              "name": "Legacy",
              "textSize": 0,
              "lineSpacingExtra": 0,
              "titleLineSpacingExtra": -3,
              "bgAlpha": 150,
              "bgStr": "   ",
              "textFont": null,
              "tipColor": -12345,
              "titleMode": 9,
              "headerMode": 5,
              "footerMode": -1,
              "titleSegScaling": 5.0,
              "secondaryFont": null,
              "highlightRules": [
                "bad-entry",
                {
                  "id": "",
                  "name": "Rule A",
                  "pattern": "foo",
                  "enabled": "not-a-bool"
                }
              ]
            }
        """.trimIndent()

        val parsed = parseReadStyleConfig(gson, legacyJson).getOrThrow()
        val defaults = ReadBookConfig.Config()

        assertEquals("Legacy", parsed.name)
        assertEquals(defaults.textSize, parsed.textSize)
        assertEquals(defaults.lineSpacingExtra, parsed.lineSpacingExtra)
        assertEquals(defaults.titleLineSpacingExtra, parsed.titleLineSpacingExtra)
        assertEquals(defaults.bgAlpha, parsed.bgAlpha)
        assertEquals(defaults.bgStr, parsed.bgStr)
        assertEquals(defaults.textFont, parsed.textFont)
        assertEquals(defaults.titleMode, parsed.titleMode)
        assertEquals(defaults.headerMode, parsed.headerMode)
        assertEquals(defaults.footerMode, parsed.footerMode)
        assertEquals(2f, parsed.titleSegScaling, 0.0001f)
        assertEquals(defaults.secondaryFont, parsed.secondaryFont)
        assertEquals(1, parsed.highlightRules.size)
        assertTrue(parsed.highlightRules.first().id.isNotBlank())
        assertEquals("Rule A", parsed.highlightRules.first().name)
    }

    @Test
    fun parseConfigPreservesValidZeroAndNegativeValuesAndNoveliaFields() {
        val json = """
            {
              "name": "Custom",
              "bgAlpha": 0,
              "letterSpacing": -0.05,
              "paragraphSpacing": 0,
              "titleSize": -2,
              "underlineHeight": 0,
              "secondaryTextSize": 16,
              "secondaryTextItalic": true
            }
        """.trimIndent()

        val parsed = parseReadStyleConfig(gson, json).getOrThrow()

        assertEquals(0, parsed.bgAlpha)
        assertEquals(-0.05f, parsed.letterSpacing, 0.0001f)
        assertEquals(0, parsed.paragraphSpacing)
        assertEquals(-2, parsed.titleSize)
        assertEquals(0, parsed.underlineHeight)
        assertEquals(16, parsed.secondaryTextSize)
        assertTrue(parsed.secondaryTextItalic)
    }

    @Test
    fun validateForRestoreRejectsEmptyOrCorruptedLists() {
        assertTrue(validateReadStyleConfigListForRestore(gson, "[]").isFailure)
        assertTrue(validateReadStyleConfigListForRestore(gson, "   ").isFailure)
        assertTrue(validateReadStyleConfigListForRestore(gson, "{\"not\":\"array\"}").isFailure)
        assertTrue(validateReadStyleConfigListForRestore(gson, "[{\"name\":\"OK\"}]").isSuccess)
    }
}
