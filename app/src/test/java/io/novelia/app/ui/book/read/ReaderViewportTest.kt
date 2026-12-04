// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.read

import io.novelia.app.feature.reader.core.model.ReaderPadding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReaderViewportTest {

    @Test
    fun contentSizeSubtractsConfiguredPadding() {
        val viewport = ReaderViewport(
            widthPx = 1_000,
            heightPx = 2_000,
            density = 2f,
            contentPadding = ReaderPadding(left = 10, top = 20, right = 30, bottom = 40),
        )

        assertEquals(960, viewport.contentWidthPx)
        assertEquals(1_940, viewport.contentHeightPx)
        assertEquals(true, viewport.isReady)
    }

    @Test
    fun coordinatorIgnoresUnreadyViewportAndDeduplicatesContentSize() {
        var layoutUpdates = 0
        var relayoutRequests = 0
        val coordinator = ReaderLayoutCoordinator(
            updateLayoutSize = { _, _ -> layoutUpdates++ },
            relayoutContent = { relayoutRequests++ },
        )

        coordinator.updateViewport(ReaderViewport(widthPx = 0, heightPx = 0, density = 2f))
        assertNull(coordinator.viewport.value)

        val readingViewport = ReaderViewport(
            widthPx = 1_000,
            heightPx = 2_000,
            density = 2f,
            contentPadding = ReaderPadding(left = 10, top = 20, right = 30, bottom = 40),
        )
        coordinator.updateViewport(readingViewport)
        coordinator.updateViewport(readingViewport.copy(density = 3f))
        coordinator.requestRelayout()

        assertEquals(1, layoutUpdates)
        assertEquals(1, relayoutRequests)
        assertEquals(960, coordinator.viewport.value?.contentWidthPx)
        assertEquals(1_940, coordinator.viewport.value?.contentHeightPx)
    }
    @Test
    fun modeOnlyChangeUpdatesViewportWithoutResizingLayout() {
        var layoutUpdates = 0
        val coordinator = ReaderLayoutCoordinator(
            updateLayoutSize = { _, _ -> layoutUpdates++ },
            relayoutContent = {},
        )
        val paged = ReaderViewport(widthPx = 1_000, heightPx = 2_000, density = 2f)

        coordinator.updateViewport(paged)
        coordinator.updateViewport(paged.copy(mode = ReaderLayoutMode.SCROLL))

        assertEquals(1, layoutUpdates)
        assertEquals(ReaderLayoutMode.SCROLL, coordinator.viewport.value?.mode)
    }

}