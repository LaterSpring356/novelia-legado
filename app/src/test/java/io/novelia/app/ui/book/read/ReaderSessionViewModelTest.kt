// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.read

import io.novelia.app.feature.reader.core.model.ReaderPageWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderSessionViewModelTest {

    @Test
    fun submitIsHeldUntilEntranceSettles() {
        val viewModel = ReaderSessionViewModel()
        val pendingBackground = ReaderBackgroundState(meanColorArgb = 0x123456)

        viewModel.submit(
            ReaderRenderUiState(
                paginationError = "pending",
                background = pendingBackground,
            )
        )

        assertNull(viewModel.uiState.value.paginationError)
        assertEquals(0, viewModel.uiState.value.background.meanColorArgb)

        viewModel.onEntranceStateChanged(true)

        assertEquals("pending", viewModel.uiState.value.paginationError)
        assertEquals(0x123456, viewModel.uiState.value.background.meanColorArgb)
    }

    @Test
    fun pageWindowAndBackgroundBypassEntranceGate() {
        val viewModel = ReaderSessionViewModel()
        val background = ReaderBackgroundState(meanColorArgb = 0x654321)

        viewModel.submitBackground(background)
        viewModel.submitPageWindow(ReaderPageWindow())

        assertEquals(0x654321, viewModel.uiState.value.background.meanColorArgb)
        assertNull(viewModel.uiState.value.pageWindow.current)
    }

    @Test
    fun redrawRevisionAdvancesWithoutChangingPageState() {
        val viewModel = ReaderSessionViewModel()

        viewModel.requestRedraw()
        viewModel.requestRedraw()

        assertEquals(2L, viewModel.uiState.value.redrawRevision)
        assertNull(viewModel.uiState.value.pageWindow.current)
    }
}