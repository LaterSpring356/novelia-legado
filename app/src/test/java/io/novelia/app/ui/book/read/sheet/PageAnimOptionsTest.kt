package io.novelia.app.ui.book.read.sheet

import io.novelia.app.constant.PageAnim
import org.junit.Assert.assertEquals
import org.junit.Test

class PageAnimOptionsTest {

    @Test
    fun `page animation menu uses explicit persisted values`() {
        assertEquals(
            listOf(0, 1, 2, 3, 4, 5, 8),
            pageAnimOptions.map { it.value },
        )
        assertEquals(PageAnim.fadePageAnim, pageAnimOptions[4].value)
        assertEquals(PageAnim.noAnim, pageAnimOptions[5].value)
        assertEquals(PageAnim.parallaxPageAnim, pageAnimOptions.last().value)
        assertEquals(
            listOf(-1, 0, 1, 2, 3, 4, 5, 8),
            perBookPageAnimOptions.map { it.value },
        )
    }
}
