// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.book

import org.junit.Assert.assertEquals
import org.junit.Test

class SpecialContentProtectorTest {

    @Test
    fun `replacement rules cannot corrupt images or newpage markers`() {
        val input = "第12章 标题\n<img src=\"https://example.com/12.png\" title=\"a>b\">\n[newpage]\n正文 456"
        val protected = SpecialContentProtector.protect(input)

        val replaced = protected.content.replace(Regex("""\d+"""), "X")

        assertEquals(
            "第X章 标题\n<img src=\"https://example.com/12.png\" title=\"a>b\">\n[newpage]\n正文 X",
            protected.restore(replaced),
        )
    }

    @Test
    fun `normal text remains eligible for replacement`() {
        val protected = SpecialContentProtector.protect("今天 123 明天")

        assertEquals("今天 456 明天", protected.restore(protected.content.replace("123", "456")))
    }
}
