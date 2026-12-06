package io.novelia.app.feature.reader.core.layout

/** Width arrays are owned by the shaped result and read-only after publication. */
data class GlyphClusters(val text: List<String>, val widthsPx: FloatArray)

fun clusterGlyphs(text: String, measuredWidthsPx: FloatArray, start: Int = 0): GlyphClusters {
    require(start >= 0 && start + text.length <= measuredWidthsPx.size)
    val clusters = ArrayList<String>()
    val widths = FloatArray(text.length)
    var index = 0
    var clusterCount = 0
    while (index < text.length) {
        val clusterStart = index++
        widths[clusterCount++] = measuredWidthsPx[start + clusterStart]
        while (index < text.length && measuredWidthsPx[start + index] == 0f &&
            text[index].code !in setOf(0x200B, 0x200C, 0x200D, 0x2060)
        ) index++
        clusters += text.substring(clusterStart, index)
    }
    return GlyphClusters(clusters, if (clusterCount == widths.size) widths else widths.copyOf(clusterCount))
}

data class ReaderContentBounds(
    val widthPx: Int,
    val heightPx: Int,
    val rightPx: Int,
    val bottomPx: Int,
)

fun calculateContentBounds(
    viewportWidthPx: Int,
    viewportHeightPx: Int,
    paddingLeftPx: Int,
    paddingTopPx: Int,
    paddingRightPx: Int,
    paddingBottomPx: Int,
    columns: Int = 1,
): ReaderContentBounds {
    require(columns > 0)
    val columnWidth = viewportWidthPx / columns
    val width = (columnWidth - paddingLeftPx - paddingRightPx).coerceAtLeast(0)
    val height = (viewportHeightPx - paddingTopPx - paddingBottomPx).coerceAtLeast(0)
    return ReaderContentBounds(width, height, columnWidth - paddingRightPx, paddingTopPx + height)
}
