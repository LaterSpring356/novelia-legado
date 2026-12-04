// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.main

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.SceneInfo
import androidx.navigation3.scene.SceneState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.NavigationEventState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private const val SplitBackCancelMillis = 220

@Stable
internal class SplitBackPreviewState {
    private val animatedProgress = Animatable(0f)

    val progressFraction: Float
        get() = animatedProgress.value

    suspend fun begin() {
        animatedProgress.snapTo(0f)
    }

    suspend fun seekTo(fraction: Float) {
        animatedProgress.snapTo(fraction.coerceIn(0f, 1f))
    }

    suspend fun cancel() {
        animatedProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = SplitBackCancelMillis,
                easing = FastOutSlowInEasing,
            ),
        )
    }
}

internal val LocalSplitBackPreviewState = staticCompositionLocalOf<SplitBackPreviewState?> { null }

@Composable
internal fun rememberSplitBackPreviewState(): SplitBackPreviewState =
    remember { SplitBackPreviewState() }

/**
 * Splits predictive back into two paths:
 * - a single destination keeps Nav3's full scene-to-scene preview;
 * - an expanded list-detail scene keeps its current Scene stable and only drives the detail
 *   pane's retreat. Nav3 therefore never constructs a second SinglePane Home underneath it.
 */
@Composable
internal fun MainBackNavigationHandler(
    sceneState: SceneState<NavKey>,
    state: NavigationEventState<SceneInfo<NavKey>>,
    splitBackPreview: SplitBackPreviewState,
    onBack: () -> Unit,
) {
    val isSplitDetail = sceneState.currentScene is ListDetailScene
    NavigationBackHandler(
        state = state,
        isBackEnabled = !isSplitDetail && sceneState.currentScene.previousEntries.isNotEmpty(),
        onBackCompleted = onBack,
    )
    SplitBackPreviewHandler(
        enabled = isSplitDetail,
        preview = splitBackPreview,
        onBack = onBack,
    )
}

@Composable
internal fun SplitBackPreviewHandler(
    enabled: Boolean,
    preview: SplitBackPreviewState,
    onBack: () -> Unit,
) {
    PredictiveBackHandler(enabled = enabled) { events ->
        preview.begin()
        try {
            events.collect { event -> preview.seekTo(event.progress) }
            onBack()
        } catch (_: CancellationException) {
            withContext(NonCancellable) {
                preview.cancel()
            }
        }
    }
}
