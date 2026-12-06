package io.novelia.app.ui.book.readaloud.player

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadAloudPlayerViewModelTest {

    @Test
    fun `paragraph cursor uses the latest starting paragraph`() {
        val paragraphs = listOf(
            ReadAloudPlayerParagraph(10, "a"),
            ReadAloudPlayerParagraph(30, "b"),
            ReadAloudPlayerParagraph(60, "c"),
        )

        assertEquals(-1, paragraphIndexAt(paragraphs, 0))
        assertEquals(0, paragraphIndexAt(paragraphs, 10))
        assertEquals(0, paragraphIndexAt(paragraphs, 29))
        assertEquals(1, paragraphIndexAt(paragraphs, 30))
        assertEquals(2, paragraphIndexAt(paragraphs, 100))
        assertEquals(-1, paragraphIndexAt(emptyList(), 10))
    }
}
