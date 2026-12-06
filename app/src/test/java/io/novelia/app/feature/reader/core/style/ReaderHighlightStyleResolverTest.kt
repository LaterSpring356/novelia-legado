// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.feature.reader.core.style

import android.app.Application
import io.novelia.app.data.entities.HighlightRule
import io.novelia.app.feature.reader.core.source.ReaderChapterSourceParser
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ReaderHighlightStyleResolverNightColorTest {

    @Before
    fun setUp() {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
    }

    private val rule = HighlightRule(
        name = "night",
        pattern = "甲乙",
        textColor = 0xFF111111.toInt(),
        textColorNight = 0xFFEEEEEE.toInt(),
        bgColor = 0x22111111,
        bgColorNight = 0x22444444,
        underlineMode = 1,
        underlineColor = 0xFF222222.toInt(),
        underlineColorNight = 0xFFDDDDDD.toInt(),
    )
    private val source = ReaderChapterSourceParser.parse(
        chapterIndex = 0,
        title = "",
        paragraphs = listOf("甲乙"),
        includeTitle = false,
        adaptSpecialStyle = false,
    )

    @Test
    fun dayModeMapsDayColors() {
        val style = ReaderHighlightStyleResolver.map(
            source = source,
            rules = listOf(rule),
            processes = emptyList(),
            isNightTheme = false,
        ).single().style

        assertEquals(rule.textColor, style.colorArgb)
        assertEquals(rule.bgColor, style.backgroundArgb)
        assertEquals(rule.underlineColor, style.underline?.colorArgb)
    }

    @Test
    fun nightModeMapsNightColors() {
        val style = ReaderHighlightStyleResolver.map(
            source = source,
            rules = listOf(rule),
            processes = emptyList(),
            isNightTheme = true,
        ).single().style

        assertEquals(rule.textColorNight, style.colorArgb)
        assertEquals(rule.bgColorNight, style.backgroundArgb)
        assertEquals(rule.underlineColorNight, style.underline?.colorArgb)
    }
}
