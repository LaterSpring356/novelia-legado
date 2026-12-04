package io.novelia.app.ui.main

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun bookCoverSharedElementKey(bookUrl: String, sourceId: String? = null): String {
    val source = sourceId?.takeIf { it.isNotBlank() } ?: return "book-cover:$bookUrl"
    return "book-cover:$source:$bookUrl"
}

/** Cover-less web cards: container morph (not title text morph). */
fun bookWebSharedElementKey(bookUrl: String, sourceId: String? = null): String {
    val source = sourceId?.takeIf { it.isNotBlank() } ?: return "book-web:$bookUrl"
    return "book-web:$source:$bookUrl"
}

fun isBookWebSharedElementKey(key: String?): Boolean =
    key?.startsWith("book-web:") == true

/** Soft, low-bounce spring — snappier than StiffnessLow so enter settles before detail hydrate. */
@OptIn(ExperimentalSharedTransitionApi::class)
val SoftWebBookBoundsTransform = BoundsTransform { _, _ ->
    spring(
        dampingRatio = 0.9f,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = Rect.VisibilityThreshold,
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SharedTransitionScope.webBookSharedBounds(
    animatedVisibilityScope: AnimatedVisibilityScope,
    key: String,
    clipRadius: Dp = 12.dp,
): Modifier {
    val shape = RoundedCornerShape(clipRadius)
    return Modifier.sharedBounds(
        sharedContentState = rememberSharedContentState(key),
        animatedVisibilityScope = animatedVisibilityScope,
        boundsTransform = SoftWebBookBoundsTransform,
        // Default resizeMode is scaleToBounds(FillWidth) — scales layer, avoids text reflow jank.
        clipInOverlayDuringTransition = OverlayClip(shape),
        enter = fadeIn(animationSpec = tween(280, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(220, easing = FastOutSlowInEasing)),
    )
}
