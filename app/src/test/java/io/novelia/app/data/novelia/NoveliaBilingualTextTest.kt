package io.novelia.app.data.novelia

import org.junit.Assert.assertEquals
import org.junit.Test

class NoveliaBilingualTextTest {

    @Test
    fun `normalize secondary strips leftover fullwidth indent`() {
        assertEquals(
            NOVELIA_SECONDARY_MARK + "こんにちは",
            NoveliaBilingualText.normalizeSecondaryParagraph(
                NOVELIA_SECONDARY_MARK + "　こんにちは",
            ),
        )
    }

    @Test
    fun `normalize secondary strips two fullwidth spaces`() {
        assertEquals(
            NOVELIA_SECONDARY_MARK + "こんにちは",
            NoveliaBilingualText.normalizeSecondaryParagraph(
                NOVELIA_SECONDARY_MARK + "　　こんにちは",
            ),
        )
    }

    @Test
    fun `normalize secondary leaves primary paragraph alone`() {
        assertEquals(
            "　　大家好",
            NoveliaBilingualText.normalizeSecondaryParagraph("　　大家好"),
        )
    }

    @Test
    fun `strip leading indent removes mixed ascii and ideographic spaces`() {
        assertEquals(
            "こんにちは",
            NoveliaBilingualText.stripLeadingIndent(" 　こんにちは"),
        )
    }
}
