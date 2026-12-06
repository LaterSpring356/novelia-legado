package io.novelia.app.ui.book.read

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadBookTranslationMenuTest {

    @Test
    fun retranslateLongPressRequiresTranslationMode() {
        assertFalse(ReadBookUiState().canRetranslateCurrentChapter())
        assertTrue(
            ReadBookUiState(translationMode = true)
                .canRetranslateCurrentChapter()
        )
    }

    @Test
    fun retranslateLongPressIsUnavailableWhileTranslating() {
        assertFalse(
            ReadBookUiState(
                translationMode = true,
                isTranslationInProgress = true,
            ).canRetranslateCurrentChapter()
        )
    }
}
