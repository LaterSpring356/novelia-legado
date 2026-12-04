package io.novelia.app.ui.main

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import ui.feice.mochi.anim.MochiMotions
import kotlin.math.roundToInt

private const val UnderPageTravel = 0.25f
private const val SidePushResponseSeconds = 0.46f
private const val PredictiveDurationMillis = 300

/**
 * Nav3 list-detail scenes own their geometry. Single-page scenes use the same side-push motion
 * as upstream instead of the old slide + scale combination.
 */
internal fun AnimatedContentTransitionScope<Scene<NavKey>>.navigationPreset(
    forward: Boolean,
    layoutDirection: LayoutDirection,
    swipeEdge: Int? = null,
): ContentTransform? {
    if (initialState is ListDetailScene || targetState is ListDetailScene) return null
    if (initialState.entries.size != 1 || targetState.entries.size != 1) return null
    val direction = if (layoutDirection == LayoutDirection.Rtl) -1 else 1
    return sidePushTransform(forward, direction, swipeEdge != null)
}

private fun sidePushTransform(forward: Boolean, direction: Int, predictive: Boolean): ContentTransform {
    // NavDisplay seeks this transition by gesture progress; keep the mapping linear.
    val motion = if (predictive) {
        tween<IntOffset>(durationMillis = PredictiveDurationMillis, easing = LinearEasing)
    } else {
        spring(
            dampingRatio = 1f,
            stiffness = MochiMotions.stiffnessFor(SidePushResponseSeconds),
            visibilityThreshold = IntOffset(1, 1),
        )
    }
    return if (forward) {
        slideInHorizontally(motion) { width -> direction * width } togetherWith
            slideOutHorizontally(motion) { width -> (-direction * width * UnderPageTravel).roundToInt() }
    } else {
        slideInHorizontally(motion) { width -> (-direction * width * UnderPageTravel).roundToInt() } togetherWith
            slideOutHorizontally(motion) { width -> direction * width }
    }
}
