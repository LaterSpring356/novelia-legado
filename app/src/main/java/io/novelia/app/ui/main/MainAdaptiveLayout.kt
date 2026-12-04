@file:OptIn(androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi::class)

package io.novelia.app.ui.main

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.waterfall
import androidx.compose.material3.adaptive.HingeInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

internal const val MainPaneMinWidth = 360f
internal const val MainPaneMinHeight = 320f
internal const val MainPaneGap = 24f
private const val HingeGap = MainPaneGap

/** IME does not change pane topology; only system bars, cutouts and waterfall insets do. */
internal val mainAdaptiveInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars
        .union(WindowInsets.displayCutout)
        .union(WindowInsets.waterfall)

@Stable
internal data class MainAdaptiveLayoutEnvironment(
    val bounds: Rect,
    val windowSize: DpSize,
    val hinges: ImmutableList<HingeInfo>,
    val navigationRailWidth: Float = 0f,
)

@Stable
internal data class MainPaneLayout(
    val listBounds: Rect,
    val detailBounds: Rect,
    val usesHinge: Boolean,
)

internal fun mainContentBounds(
    size: DpSize,
    leftInset: Float,
    topInset: Float,
    rightInset: Float,
    bottomInset: Float,
): Rect {
    val left = leftInset.coerceIn(0f, size.width.value)
    val top = topInset.coerceIn(0f, size.height.value)
    return Rect(
        left,
        top,
        (size.width.value - rightInset).coerceIn(left, size.width.value),
        (size.height.value - bottomInset).coerceIn(top, size.height.value),
    )
}

@Composable
internal fun currentMainAdaptiveLayoutEnvironment(
    navigationRailWidth: Float = 0f,
): MainAdaptiveLayoutEnvironment {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val insets = mainAdaptiveInsets
    val windowSize = with(density) {
        val size = LocalWindowInfo.current.containerSize
        DpSize(size.width.toDp(), size.height.toDp())
    }
    val posture = currentWindowAdaptiveInfoV2().windowPosture
    return MainAdaptiveLayoutEnvironment(
        bounds = mainContentBounds(
            size = windowSize,
            leftInset = with(density) { insets.getLeft(this, layoutDirection).toDp().value },
            topInset = with(density) { insets.getTop(this).toDp().value },
            rightInset = with(density) { insets.getRight(this, layoutDirection).toDp().value },
            bottomInset = with(density) { insets.getBottom(this).toDp().value },
        ),
        windowSize = windowSize,
        hinges = posture.hingeList.map { hinge ->
            HingeInfo(
                bounds = Rect(
                    hinge.bounds.left / density.density,
                    hinge.bounds.top / density.density,
                    hinge.bounds.right / density.density,
                    hinge.bounds.bottom / density.density,
                ),
                isFlat = hinge.isFlat,
                isVertical = hinge.isVertical,
                isSeparating = hinge.isSeparating,
                isOccluding = hinge.isOccluding,
            )
        }.toImmutableList(),
        navigationRailWidth = navigationRailWidth,
    )
}

/** Split the usable content around separating/occluding folds, leaving the standard pane gap. */
internal fun MainAdaptiveLayoutEnvironment.safeRegions(): List<Rect> {
    var regions = listOf(bounds)
    for (hinge in hinges.filter { it.isSeparating || it.isOccluding }) {
        regions = regions.flatMap { region ->
            val fold = hinge.bounds
            if (hinge.isVertical && fold.left < region.right && fold.right > region.left &&
                fold.bottom > region.top && fold.top < region.bottom
            ) {
                listOf(
                    Rect(
                        region.left,
                        region.top,
                        (fold.left - HingeGap / 2).coerceIn(region.left, region.right),
                        region.bottom
                    ),
                    Rect(
                        (fold.right + HingeGap / 2).coerceIn(region.left, region.right),
                        region.top,
                        region.right,
                        region.bottom
                    ),
                ).filter { it.width > 0f }
            } else if (!hinge.isVertical && fold.top < region.bottom && fold.bottom > region.top &&
                fold.right > region.left && fold.left < region.right
            ) {
                listOf(
                    Rect(
                        region.left,
                        region.top,
                        region.right,
                        (fold.top - HingeGap / 2).coerceIn(region.top, region.bottom)
                    ),
                    Rect(
                        region.left,
                        (fold.bottom + HingeGap / 2).coerceIn(region.top, region.bottom),
                        region.right,
                        region.bottom
                    ),
                ).filter { it.height > 0f }
            } else listOf(region)
        }
    }
    return regions
}

internal fun MainAdaptiveLayoutEnvironment.paneLayout(isContainer: Boolean): MainPaneLayout? {
    val listMinWidth = MainPaneMinWidth + if (isContainer) navigationRailWidth else 0f
    val regions = safeRegions()
    if (regions.size > 1) {
        for (listRegion in regions) {
            for (detailRegion in regions) {
                val ordered = listRegion.right <= detailRegion.left ||
                    listRegion.bottom <= detailRegion.top
                if (ordered &&
                    listRegion.width >= listMinWidth &&
                    detailRegion.width >= MainPaneMinWidth &&
                    listRegion.height >= MainPaneMinHeight &&
                    detailRegion.height >= MainPaneMinHeight
                ) {
                    return MainPaneLayout(
                        listBounds = listRegion,
                        detailBounds = detailRegion,
                        usesHinge = true,
                    )
                }
            }
        }
        return null
    }

    val region = regions.singleOrNull() ?: return null
    if (region.width < listMinWidth + MainPaneGap + MainPaneMinWidth ||
        region.height < MainPaneMinHeight
    ) {
        return null
    }
    val preferredWidth = if (isContainer) maxOf(420f, listMinWidth) else listMinWidth
    val listWidth = preferredWidth.coerceAtMost(
        region.width - MainPaneGap - MainPaneMinWidth
    )
    return MainPaneLayout(
        listBounds = Rect(region.left, region.top, region.left + listWidth, region.bottom),
        detailBounds = Rect(
            region.left + listWidth + MainPaneGap,
            region.top,
            region.right,
            region.bottom,
        ),
        usesHinge = false,
    )
}
