// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

internal const val NAV_SLIDE_DURATION_MILLIS = 480
internal const val NAV_FADE_DURATION_MILLIS = 360

/** Keeps parent destinations composed beneath a Nav3 overlay scene. */
class ModalOverlaySceneStrategy(
    private val isTopEntry: (Any) -> Boolean = { true },
    private val predictiveBackEnabled: () -> Boolean = { true },
) : SceneStrategy<NavKey> {
    private val pageSlideAnimations = PageSlideAnimations()

    override fun SceneStrategyScope<NavKey>.calculateScene(
        entries: List<NavEntry<NavKey>>,
    ): Scene<NavKey>? {
        val entry = entries.lastOrNull() ?: return null
        entry.metadata[MetadataKey] ?: return null
        val previousEntries = entries.dropLast(1)
        if (previousEntries.isEmpty()) return null
        val pageBack = entry.metadata[PageSlideKey]
        if (pageBack != null) {
            return PageSlideOverlayScene(
                entry = entry,
                previousEntries = previousEntries,
                animations = pageSlideAnimations,
                onBack = pageBack,
                isTopEntry = isTopEntry,
                predictiveBackEnabled = predictiveBackEnabled,
            )
        }
        return ModalOverlayScene(
            entry = entry,
            previousEntries = previousEntries,
        )
    }

    companion object {
        private object MetadataKey : NavMetadataKey<Unit>
        private object PageSlideKey : NavMetadataKey<() -> Unit>

        fun modalOverlay(): Map<String, Any> = metadata { put(MetadataKey, Unit) }

        fun pageSlide(onBack: () -> Unit): Map<String, Any> =
            modalOverlay() + metadata { put(PageSlideKey, onBack) }
    }
}

private data class PageSlideOverlayScene(
    private val entry: NavEntry<NavKey>,
    override val previousEntries: List<NavEntry<NavKey>>,
    private val animations: PageSlideAnimations,
    private val onBack: () -> Unit,
    private val isTopEntry: (Any) -> Boolean,
    private val predictiveBackEnabled: () -> Boolean,
) : OverlayScene<NavKey> {
    override val key: Any = entry.contentKey
    override val entries: List<NavEntry<NavKey>> = listOf(entry)
    override val overlaidEntries: List<NavEntry<NavKey>> = previousEntries
    override val metadata: Map<String, Any> = entry.metadata
    private val animation = animations.state(key)

    override val content: @Composable () -> Unit = {
        val backScope = rememberCoroutineScope()
        PredictiveBackHandler(enabled = isTopEntry(entry.contentKey)) { events ->
            try {
                events.collect { event ->
                    if (predictiveBackEnabled()) animation.previewBack(event.progress)
                }
                onBack()
            } catch (cancelled: CancellationException) {
                backScope.launch { animation.cancelPreview() }
                throw cancelled
            }
        }
        LaunchedEffect(key) {
            coroutineScope {
                launch {
                    animation.progress.animateTo(
                        1f,
                        tween(NAV_SLIDE_DURATION_MILLIS, easing = FastOutSlowInEasing)
                    )
                }
                launch {
                    animation.opacity.animateTo(
                        1f,
                        tween(NAV_FADE_DURATION_MILLIS, easing = LinearOutSlowInEasing)
                    )
                }
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .zIndex(previousEntries.size.toFloat())
                .graphicsLayer {
                    translationX =
                        if (animation.removing) 0f else size.width * (1f - animation.progress.value)
                    scaleX = if (animation.removing) 0.8f + 0.2f * animation.progress.value else 1f
                    scaleY = scaleX
                    alpha = animation.opacity.value
                }
        ) {
            entry.Content()
        }
    }

    override suspend fun onRemove() {
        try {
            animation.removing = true
            coroutineScope {
                launch {
                    animation.progress.animateTo(
                        0f,
                        tween(NAV_SLIDE_DURATION_MILLIS, easing = FastOutSlowInEasing)
                    )
                }
                launch { animation.opacity.animateTo(0f, tween(NAV_FADE_DURATION_MILLIS)) }
            }
        } finally {
            animations.release(key, animation)
        }
    }
}

private data class ModalOverlayScene(
    private val entry: NavEntry<NavKey>,
    override val previousEntries: List<NavEntry<NavKey>>,
) : OverlayScene<NavKey> {
    override val key: Any = entry.contentKey
    override val entries: List<NavEntry<NavKey>> = listOf(entry)
    override val metadata: Map<String, Any> = entry.metadata
    override val overlaidEntries: List<NavEntry<NavKey>> = previousEntries
    override val content: @Composable () -> Unit = {
        Box(Modifier.zIndex(previousEntries.size.toFloat())) {
            entry.Content()
        }
    }
}

internal class PageSlideAnimation {
    val progress = Animatable(0f)
    val opacity = Animatable(0f)
    var removing by mutableStateOf(false)

    suspend fun previewBack(progress: Float) {
        removing = true
        val fraction = progress.coerceIn(0f, 1f)
        val remaining = 1f - FastOutSlowInEasing.transform(fraction)
        this.progress.snapTo(remaining)
        opacity.snapTo(remaining)
    }

    suspend fun cancelPreview() {
        coroutineScope {
            launch {
                progress.animateTo(
                    1f,
                    tween(NAV_SLIDE_DURATION_MILLIS, easing = FastOutSlowInEasing)
                )
            }
            launch { opacity.animateTo(1f, tween(NAV_FADE_DURATION_MILLIS)) }
        }
        removing = false
    }
}

private class PageSlideAnimations {
    private val byKey = mutableMapOf<Any, PageSlideAnimation>()

    fun state(key: Any): PageSlideAnimation = byKey.getOrPut(key) { PageSlideAnimation() }

    fun release(key: Any, animation: PageSlideAnimation) {
        if (byKey[key] === animation) byKey.remove(key)
    }
}
