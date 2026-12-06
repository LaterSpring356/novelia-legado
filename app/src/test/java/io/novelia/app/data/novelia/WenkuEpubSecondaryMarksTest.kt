package io.novelia.app.data.novelia

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WenkuEpubSecondaryMarksTest {

    @Test
    fun dimmedOpacityDetectsServerStyle() {
        assertTrue(WenkuEpubSecondaryMarks.isDimmedOpacity("opacity:0.4;"))
        assertTrue(WenkuEpubSecondaryMarks.isDimmedOpacity("color:red; opacity: 0.4"))
        assertFalse(WenkuEpubSecondaryMarks.isDimmedOpacity("opacity:1"))
        assertFalse(WenkuEpubSecondaryMarks.isDimmedOpacity("opacity:1.0;"))
        assertFalse(WenkuEpubSecondaryMarks.isDimmedOpacity(""))
        assertFalse(WenkuEpubSecondaryMarks.isDimmedOpacity("font-size:12px"))
    }

    @Test
    fun markOpacitySecondaryPrefixesText() {
        val doc = Jsoup.parseBodyFragment(
            """
            <p>中文主行</p>
            <p style="opacity:0.4;">日文辅行</p>
            <p style="opacity:1;">不该标</p>
            """.trimIndent()
        )
        WenkuEpubSecondaryMarks.markOpacitySecondary(doc.body())
        val paragraphs = doc.select("p")
        assertEquals("中文主行", paragraphs[0].text())
        assertTrue(paragraphs[1].text().startsWith(NOVELIA_SECONDARY_MARK))
        assertEquals(NOVELIA_SECONDARY_MARK + "日文辅行", paragraphs[1].text())
        assertEquals("不该标", paragraphs[2].text())
    }
}