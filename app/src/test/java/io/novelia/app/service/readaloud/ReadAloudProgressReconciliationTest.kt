package io.novelia.app.service.readaloud

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadAloudProgressReconciliationTest {

    @Test
    fun `newer following session wins after service stopped`() {
        assertEquals(
            3 to 120,
            chooseReadAloudResumePosition(
                ownsSession = true,
                following = true,
                sessionChapterTime = 200L,
                readerChapterTime = 100L,
                position = 3 to 120,
            ),
        )
    }

    @Test
    fun `detached session does not replace reader position`() {
        assertNull(
            chooseReadAloudResumePosition(
                ownsSession = true,
                following = false,
                sessionChapterTime = 200L,
                readerChapterTime = 100L,
                position = 3 to 120,
            )
        )
    }

    @Test
    fun `older session never overwrites newer reader progress`() {
        assertNull(
            chooseReadAloudResumePosition(
                ownsSession = true,
                following = true,
                sessionChapterTime = 100L,
                readerChapterTime = 200L,
                position = 3 to 120,
            )
        )
    }
}
