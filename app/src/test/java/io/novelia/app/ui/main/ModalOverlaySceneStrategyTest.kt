// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main

import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.SceneStrategyScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModalOverlaySceneStrategyTest {

    @Test
    fun returnsOverlaySceneKeepingParentEntriesWhenModalMetadataPresent() {
        val strategy = ModalOverlaySceneStrategy()
        val parent = NavEntry<NavKey>(MainRouteHome) {}
        val modal = NavEntry<NavKey>(
            MainRouteSearchContent(bookUrl = "novelia://web/1", searchWord = "test"),
            metadata = ModalOverlaySceneStrategy.modalOverlay(),
        ) {}

        val scene = with(strategy) {
            SceneStrategyScope<NavKey>().calculateScene(listOf(parent, modal))
        }

        assertTrue(scene is OverlayScene<NavKey>)
        val overlay = scene as OverlayScene<NavKey>
        assertEquals(listOf(modal), overlay.entries)
        assertEquals(listOf(parent), overlay.overlaidEntries)
    }

    @Test
    fun returnsNullWhenEntryHasNoOverlayMetadataOrNoParent() {
        val strategy = ModalOverlaySceneStrategy()
        val singleModal = NavEntry<NavKey>(
            MainRouteSearchContent(bookUrl = "novelia://web/1"),
            metadata = ModalOverlaySceneStrategy.modalOverlay(),
        ) {}
        val regular = NavEntry<NavKey>(MainRouteHome) {}

        val withoutParent = with(strategy) {
            SceneStrategyScope<NavKey>().calculateScene(listOf(singleModal))
        }
        val withoutMetadata = with(strategy) {
            SceneStrategyScope<NavKey>().calculateScene(listOf(singleModal, regular))
        }

        assertNull(withoutParent)
        assertNull(withoutMetadata)
    }
}
