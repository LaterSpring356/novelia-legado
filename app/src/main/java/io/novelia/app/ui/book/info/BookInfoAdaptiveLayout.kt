package io.novelia.app.ui.book.info

internal const val BookInfoSplitMinWidthDp = 840f
internal const val BookInfoCommentsPaneWidthDp = 360f
internal const val BookInfoPaneGapDp = 24f
internal const val BookInfoMinPrimaryWidthDp = 360f
internal const val BookInfoMinCommentsWidthDp = 280f
internal const val BookInfoMaxContentWidthDp = 960f
internal const val BookInfoContentHorizontalPaddingDp = 24f
internal const val BookInfoWebBottomBarMaxWidthDp = 600f
internal const val BookInfoWebBottomBarHeightDp = 64f
internal const val BookInfoWebBottomBarBottomMarginDp = 12f
internal const val BookInfoWebBottomBarContentGapDp = 16f
internal const val BookInfoWebBottomContentMinClearanceDp = 128f
internal const val BookInfoSplitPrimaryActionWidthDp = 200f
internal const val BookInfoSplitCompactWidthDp = 480f

internal fun useCompactBookInfoSplitActions(
    splitPane: Boolean,
    availableWidthDp: Float,
): Boolean = splitPane && availableWidthDp < BookInfoSplitCompactWidthDp

internal fun shouldUseBookInfoSplitLayout(
    availableWidthDp: Float,
    isTabletLayout: Boolean,
    hasComments: Boolean,
    hostedInOuterPane: Boolean = false,
): Boolean {
    if (hostedInOuterPane || !isTabletLayout || !hasComments) return false
    val minimumUsableWidth =
        BookInfoMinPrimaryWidthDp + BookInfoPaneGapDp + BookInfoMinCommentsWidthDp
    return availableWidthDp >= BookInfoSplitMinWidthDp && availableWidthDp >= minimumUsableWidth
}

internal fun resolveBookInfoCommentsPaneWidth(
    availableWidthDp: Float,
): Float {
    val maxWidth = (availableWidthDp - BookInfoPaneGapDp - BookInfoMinPrimaryWidthDp)
        .coerceAtLeast(BookInfoMinCommentsWidthDp)
    return BookInfoCommentsPaneWidthDp.coerceAtMost(maxWidth)
}

internal fun resolveBookInfoWebBottomContentClearanceDp(
    navigationBarsBottomDp: Float,
): Float {
    val measuredClearance = navigationBarsBottomDp.coerceAtLeast(0f) +
        BookInfoWebBottomBarHeightDp +
        BookInfoWebBottomBarBottomMarginDp +
        BookInfoWebBottomBarContentGapDp
    return maxOf(BookInfoWebBottomContentMinClearanceDp, measuredClearance)
}

internal fun resolveBookInfoWebBottomBarWidthDp(
    availableWidthDp: Float,
    isTabletLayout: Boolean,
    splitLayout: Boolean,
    commentsPaneWidthDp: Float,
): Float? {
    if (!isTabletLayout) return null
    // 单栏平板下详情页没有评论侧栏，固定 600dp 会让评论区的
    // section 操作从胶囊右侧露出；此时交给详情 pane 全宽绘制。
    if (!splitLayout && availableWidthDp < BookInfoSplitMinWidthDp) return availableWidthDp
    val contentWidth = (availableWidthDp - BookInfoContentHorizontalPaddingDp * 2f)
        .coerceAtLeast(1f)
    val availableWidth = if (splitLayout) {
        (contentWidth - commentsPaneWidthDp - BookInfoPaneGapDp).coerceAtLeast(1f)
    } else {
        contentWidth.coerceAtMost(BookInfoMaxContentWidthDp)
    }
    val maxBarWidth = if (splitLayout) {
        BookInfoMaxContentWidthDp
    } else {
        BookInfoWebBottomBarMaxWidthDp
    }
    return availableWidth.coerceAtMost(maxBarWidth)
}

internal fun resolveBookInfoWebBottomBarStartPaddingDp(
    availableWidthDp: Float,
    isTabletLayout: Boolean,
    splitLayout: Boolean,
    commentsPaneWidthDp: Float,
    paneLeftDp: Float = 0f,
): Float {
    if (!isTabletLayout) return 0f
    if (!splitLayout && availableWidthDp < BookInfoSplitMinWidthDp) return paneLeftDp
    val contentWidth = (availableWidthDp - BookInfoContentHorizontalPaddingDp * 2f)
        .coerceAtLeast(1f)
    val localStart = if (splitLayout) {
        val primaryWidth = (contentWidth - commentsPaneWidthDp - BookInfoPaneGapDp)
            .coerceAtLeast(1f)
        val pageWidth = primaryWidth.coerceAtMost(BookInfoMaxContentWidthDp)
        BookInfoContentHorizontalPaddingDp + (primaryWidth - pageWidth) / 2f
    } else {
        val pageWidth = contentWidth.coerceAtMost(BookInfoMaxContentWidthDp)
        ((availableWidthDp - pageWidth) / 2f).coerceAtLeast(0f)
    }
    return paneLeftDp + localStart
}
