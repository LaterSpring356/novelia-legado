package io.novelia.app.feature.reader.core.model

import androidx.compose.runtime.Stable

/** 书签角标锚点。TOP_START/TOP_END 贴正文区上缘，CUSTOM 使用正文区左上角偏移。 */
enum class ReaderBookmarkBadgePosition(val preferenceValue: String) {
    TOP_START("topStart"),
    TOP_END("topEnd"),
    CUSTOM("custom"),
    ;

    companion object {
        fun fromPreference(value: String?): ReaderBookmarkBadgePosition =
            entries.firstOrNull { it.preferenceValue == value } ?: TOP_END
    }
}

/** Per-page decoration, so page transforms and curl clipping also apply to the bookmark. */
@Stable
data class ReaderBookmarkBadge(
    val leftPx: Float,
    val topPx: Float,
    val widthPx: Int,
    val heightPx: Int,
    val imageSource: String = "",
    val imageVersion: String = "",
) {
    companion object {
        private const val GAP_DP = 6f

        fun create(
            hasBookmark: Boolean,
            isScroll: Boolean,
            pageWidthPx: Int,
            contentTopPx: Float,
            contentRightPaddingPx: Int,
            density: Float,
            sizeDp: Int,
            imageSource: String = "",
            imageVersion: String = "",
            position: ReaderBookmarkBadgePosition = ReaderBookmarkBadgePosition.TOP_END,
            contentLeftPaddingPx: Int = 0,
            offsetXDp: Int = 0,
            offsetYDp: Int = 0,
            pageHeightPx: Int = 0,
        ): ReaderBookmarkBadge? {
            if (!hasBookmark || isScroll || sizeDp <= 0) return null
            val width = (sizeDp * density).toInt().coerceAtLeast(1)
            val height = width * 2
            val gapPx = GAP_DP * density
            val leftPx: Float
            val topPx: Float
            when (position) {
                ReaderBookmarkBadgePosition.TOP_START -> {
                    leftPx = contentLeftPaddingPx + gapPx
                    topPx = contentTopPx
                }

                ReaderBookmarkBadgePosition.CUSTOM -> {
                    leftPx = contentLeftPaddingPx + offsetXDp * density
                    topPx = contentTopPx + offsetYDp * density
                }

                ReaderBookmarkBadgePosition.TOP_END -> {
                    leftPx = pageWidthPx - contentRightPaddingPx - gapPx - width
                    topPx = contentTopPx
                }
            }
            val maxLeftPx = (pageWidthPx - width).coerceAtLeast(0).toFloat()
            val maxTopPx = if (pageHeightPx > 0) {
                (pageHeightPx - height).coerceAtLeast(0).toFloat()
            } else Float.MAX_VALUE
            return ReaderBookmarkBadge(
                leftPx = leftPx.coerceIn(0f, maxLeftPx),
                topPx = topPx.coerceIn(0f, maxTopPx),
                widthPx = width,
                heightPx = height,
                imageSource = imageSource,
                imageVersion = imageVersion,
            )
        }
    }
}
