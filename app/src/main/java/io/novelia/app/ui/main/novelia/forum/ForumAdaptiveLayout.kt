package io.novelia.app.ui.main.novelia.forum

import io.novelia.app.ui.config.forumConfig.ForumFeedColumnMode
import io.novelia.app.ui.config.forumConfig.ForumLayoutConfig

internal const val ForumAutoTwoColumnMinWidthDp = 600f
internal const val ForumAutoThreeColumnMinWidthDp = 1200f
internal const val ForumMinCardWidthDp = 280f
internal const val ForumGridGapDp = 12f
internal const val ForumPaneGapDp = 24f
internal const val ForumMinArticlePaneWidthDp = 360f
internal const val ForumMinCommentPaneWidthDp = 280f

internal fun forumFeedColumnCount(
    availableWidthDp: Float,
    isTabletLayout: Boolean,
    layoutEnabled: Boolean,
    mode: ForumFeedColumnMode,
): Int {
    if (!isTabletLayout || !layoutEnabled) return 1
    val autoColumns = when {
        availableWidthDp < ForumAutoTwoColumnMinWidthDp -> 1
        availableWidthDp < ForumAutoThreeColumnMinWidthDp -> 2
        else -> 3
    }
    val requestedColumns = when (mode) {
        ForumFeedColumnMode.Auto -> autoColumns
        ForumFeedColumnMode.FixedTwo -> 2
        ForumFeedColumnMode.FixedThree -> 3
    }
    return requestedColumns.coerceAtMost(maxFittingColumns(availableWidthDp))
}

private fun maxFittingColumns(availableWidthDp: Float): Int {
    if (availableWidthDp <= 0f) return 1
    return ((availableWidthDp + ForumGridGapDp) / (ForumMinCardWidthDp + ForumGridGapDp))
        .toInt()
        .coerceAtLeast(1)
}

internal fun shouldUseForumSplitLayout(
    windowWidthDp: Float,
    isTabletLayout: Boolean,
    layoutEnabled: Boolean,
    splitEnabled: Boolean,
    minWidthDp: Int,
): Boolean {
    if (!isTabletLayout || !layoutEnabled || !splitEnabled) return false
    val threshold = minWidthDp.coerceIn(
        ForumLayoutConfig.MinSplitWidthDp,
        ForumLayoutConfig.MaxSplitWidthDp,
    )
    val minimumUsableWidth = ForumMinArticlePaneWidthDp + ForumPaneGapDp + ForumMinCommentPaneWidthDp
    return windowWidthDp >= threshold && windowWidthDp >= minimumUsableWidth
}

internal fun resolveCommentPaneWidth(
    windowWidthDp: Float,
    preferredWidthDp: Int,
): Float {
    val preferred = preferredWidthDp.coerceIn(
        ForumLayoutConfig.MinCommentPaneWidthDp,
        ForumLayoutConfig.MaxCommentPaneWidthDp,
    ).toFloat()
    val maxWidth = (windowWidthDp - ForumPaneGapDp - ForumMinArticlePaneWidthDp)
        .coerceAtLeast(ForumMinCommentPaneWidthDp)
    return preferred.coerceAtMost(maxWidth)
}

internal fun resolveArticleMaxWidth(
    availablePaneWidthDp: Float,
    preferredWidthDp: Int,
): Float {
    val preferred = preferredWidthDp.coerceIn(
        ForumLayoutConfig.MinArticleMaxWidthDp,
        ForumLayoutConfig.MaxArticleMaxWidthDp,
    ).toFloat()
    return preferred.coerceAtMost(availablePaneWidthDp.coerceAtLeast(1f))
}