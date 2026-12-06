package io.novelia.app.feature.reader

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import io.novelia.app.feature.reader.core.style.ReaderBackgroundBand

/** Fill and stroke share the exact bounds and corner radius in page, scroll and editor. */
fun DrawScope.drawBackgroundBand(band: ReaderBackgroundBand) {
    val bounds = band.bounds
    if (bounds.width <= 0f || bounds.height <= 0f) return
    val topLeft = Offset(bounds.left, bounds.top)
    val size = Size(bounds.width, bounds.height)
    val radius = band.borderRadiusPx.coerceIn(0f, minOf(bounds.width, bounds.height) / 2f)
    band.colorArgb?.let { color ->
        drawRoundRect(Color(color), topLeft, size, CornerRadius(radius))
    }
    if (band.borderColorArgb != null && band.borderWidthPx > 0f) {
        drawRoundRect(Color(band.borderColorArgb), topLeft, size, CornerRadius(radius),
            style = Stroke(band.borderWidthPx))
    }
}
