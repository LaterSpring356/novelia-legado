package io.novelia.app.ui.widget.components.image.cover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember

internal const val DefaultCoverAspectRatio = 5f / 7f
private val coverAspectRatios = object : LinkedHashMap<String, Float>(256, .75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Float>?): Boolean = size > 256
}

internal fun cacheCoverAspectRatio(path: String, ratio: Float?) {
    synchronized(coverAspectRatios) {
        if (ratio != null && ratio.isFinite() && ratio > 0f) coverAspectRatios[path] = ratio
        else coverAspectRatios.remove(path)
    }
}

@Composable
internal fun rememberCoverAspectRatio(path: String?, adapt: Boolean): MutableFloatState =
    remember(path, adapt) {
        mutableFloatStateOf(if (adapt && !path.isNullOrBlank()) {
            synchronized(coverAspectRatios) { coverAspectRatios[path] } ?: DefaultCoverAspectRatio
        } else DefaultCoverAspectRatio)
    }

/** Same bounds at every width: 80..140dp high at the reference list width of 72dp. */
internal fun boundedCoverAspectRatio(ratio: Float): Float =
    (if (ratio.isFinite() && ratio > 0f) ratio else DefaultCoverAspectRatio)
        .coerceIn(72f / 140f, 72f / 80f)
