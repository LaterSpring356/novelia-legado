// SPDX-License-Identifier: GPL-3.0-only

@file:OptIn(androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi::class)

package io.novelia.app.ui.main

import androidx.compose.material3.adaptive.HingeInfo
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.get
import androidx.navigation3.scene.SceneStrategyScope
import androidx.navigation3.ui.NavDisplay
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MainAdaptiveLayoutTest {
    @Test
    fun startupAndTinyWindowsNeverProduceNegativeContentDimensions() {
        assertEquals(Rect.Zero, mainContentBounds(DpSize.Zero, 20f, 24f, 20f, 24f))
        val bounds = mainContentBounds(DpSize(40.dp, 40.dp), 24f, 24f, 24f, 24f)
        assertEquals(0f, bounds.width)
        assertEquals(0f, bounds.height)
    }

    @Test
    fun strategyRejectsInsufficientSpaceAndKeepsBothEntriesWhenWide() {
        var environment = environment(width = 700f)
        val home = NavEntry<NavKey>(
            MainRouteHome,
            metadata = ListDetailSceneStrategy.containerPane(),
        ) {}
        val settings = NavEntry<NavKey>(
            MainRouteSettings,
            metadata = ListDetailSceneStrategy.listAndDetailPane(),
        ) {}
        val entries = listOf(home, settings)
        val strategy = ListDetailSceneStrategy(
            isEnabled = { true },
            environment = { environment },
        )
        val scope = SceneStrategyScope<NavKey>()
        assertNull(with(strategy) { scope.calculateScene(entries) })

        environment = environment(width = 900f)
        val scene = checkNotNull(
            with(strategy) { scope.calculateScene(entries) } as? ListDetailScene,
        )
        assertEquals(entries, scene.entries)
        assertNotNull(scene.metadata[NavDisplay.TransitionKey])
        assertNotNull(scene.metadata[NavDisplay.PopTransitionKey])
        assertNotNull(scene.metadata[NavDisplay.PredictivePopTransitionKey])
        val sceneLayout = checkNotNull(scene.layout)
        assertEquals(420f, sceneLayout.listBounds.width)
        assertTrue(sceneLayout.detailBounds.width >= MainPaneMinWidth)
    }

    @Test
    fun bothPanesRequireMinimumWidthAndHeight() {
        assertNull(environment(width = 743f).paneLayout(false))
        val exact = checkNotNull(environment(width = 744f).paneLayout(false))
        assertEquals(360f, exact.listBounds.width)
        assertEquals(360f, exact.detailBounds.width)

        val container = checkNotNull(environment(width = 800f).paneLayout(true))
        assertEquals(416f, container.listBounds.width)
        assertEquals(360f, container.detailBounds.width)

        assertNull(environment(height = 319f).paneLayout(false))
        assertNotNull(environment(height = 320f).paneLayout(false))
    }

    @Test
    fun containerPaneIncludesMeasuredNavigationRailWidth() {
        val layout = checkNotNull(
            environment(width = 1000f).paneLayout(
                isContainer = true,
                navigationRailWidth = 96f,
            ),
        )
        assertEquals(456f, layout.listBounds.width)
        assertEquals(520f, layout.detailBounds.width)
        assertNull(
            environment(width = 800f).paneLayout(
                isContainer = true,
                navigationRailWidth = 96f,
            ),
        )
    }

    @Test
    fun insetsAreExcludedFromMinimumSpaceAndRetainedInCoordinates() {
        assertNull(environment(width = 700f, bounds = Rect(24f, 0f, 724f, 1000f)).paneLayout(false))
        val layout = checkNotNull(
            environment(bounds = Rect(24f, 40f, 976f, 980f)).paneLayout(false),
        )
        assertEquals(24f, layout.listBounds.left)
        assertEquals(40f, layout.listBounds.top)
        assertEquals(980f, layout.detailBounds.bottom)
    }

    @Test
    fun verticalSeparatingHingePlacesPanesOnPhysicalSides() {
        val hinge = fold(Rect(490f, 0f, 510f, 1000f), vertical = true, occluding = true)
        val layout = checkNotNull(environment(hinges = arrayOf(hinge)).paneLayout(false))
        assertTrue(layout.usesHinge)
        assertTrue(layout.listBounds.right < hinge.bounds.left)
        assertTrue(layout.detailBounds.left > hinge.bounds.right)
        assertEquals(478f, layout.listBounds.width)
    }

    @Test
    fun zeroWidthFoldStillSeparatesRegions() {
        val environment = environment(
            width = 800f,
            hinges = arrayOf(fold(Rect(400f, 0f, 400f, 1000f), vertical = true)),
        )
        assertNotNull(environment.paneLayout(false))
        assertEquals(2, environment.safeRegions().size)
    }

    @Test
    fun tabletopUsesTopAndBottomRegions() {
        val hinge = fold(Rect(0f, 490f, 1000f, 510f), vertical = false)
        val layout = checkNotNull(environment(hinges = arrayOf(hinge)).paneLayout(false))
        assertTrue(layout.listBounds.bottom < hinge.bounds.top)
        assertTrue(layout.detailBounds.top > hinge.bounds.bottom)
        assertEquals(1000f, layout.detailBounds.width)
    }

    @Test
    fun narrowHingeSideFallsBackToLargestSafeRegion() {
        val environment = environment(
            hinges = arrayOf(fold(Rect(300f, 0f, 320f, 1000f), vertical = true)),
        )
        assertNull(environment.paneLayout(false))
        assertEquals(
            Rect(332f, 0f, 1000f, 1000f),
            environment.safeRegions().maxBy { it.width },
        )
        val short = environment(
            height = 600f,
            hinges = arrayOf(fold(Rect(0f, 300f, 1000f, 300f), vertical = false)),
        )
        assertNull(short.paneLayout(false))
    }

    @Test
    fun flatNonSeparatingFoldDoesNotChangeLayout() {
        val hinge = fold(
            Rect(500f, 0f, 500f, 1000f),
            vertical = true,
            separating = false,
        )
        val environment = environment(hinges = arrayOf(hinge))
        assertEquals(1, environment.safeRegions().size)
        assertFalse(checkNotNull(environment.paneLayout(false)).usesHinge)
    }

    @Test
    fun multipleHingesNeverCreatePanesAcrossOcclusion() {
        val environment = environment(
            width = 1500f,
            hinges = arrayOf(
                fold(Rect(490f, 0f, 510f, 1000f), vertical = true),
                fold(Rect(990f, 0f, 1010f, 1000f), vertical = true),
            ),
        )
        assertEquals(3, environment.safeRegions().size)
        val layout = checkNotNull(environment.paneLayout(false))
        assertTrue(layout.listBounds.right <= 478f)
        assertTrue(layout.detailBounds.left >= 522f)
        assertTrue(layout.detailBounds.right <= 978f)
    }

    private fun environment(
        width: Float = 1000f,
        height: Float = 1000f,
        bounds: Rect = Rect(0f, 0f, width, height),
        hinges: Array<HingeInfo> = emptyArray(),
    ) = MainAdaptiveLayoutEnvironment(
        bounds = bounds,
        windowSize = DpSize(width.dp, height.dp),
        hinges = hinges.toList().toImmutableList(),
    )

    private fun MainAdaptiveLayoutEnvironment.paneLayout(
        isContainer: Boolean,
        navigationRailWidth: Float,
    ): MainPaneLayout? = copy(navigationRailWidth = navigationRailWidth)
        .paneLayout(isContainer = isContainer)

    private fun fold(
        bounds: Rect,
        vertical: Boolean,
        separating: Boolean = true,
        occluding: Boolean = false,
    ) = HingeInfo(bounds, false, vertical, separating, occluding)
}
