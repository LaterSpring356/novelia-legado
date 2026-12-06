package io.novelia.app.ui.config.forumConfig

import io.novelia.app.constant.PreferKey
import io.novelia.app.ui.config.prefDelegate

enum class ForumFeedColumnMode(val value: String) {
    Auto("auto"),
    FixedTwo("2"),
    FixedThree("3"),
    ;

    companion object {
        fun fromValue(raw: String?): ForumFeedColumnMode =
            entries.firstOrNull { it.value == raw } ?: Auto
    }
}

object ForumLayoutConfig {

    const val MinTitleLines = 2
    const val MaxTitleLines = 6
    const val DefaultTitleLines = 4
    const val MinSplitWidthDp = 720
    const val DefaultSplitWidthDp = 840
    const val MaxSplitWidthDp = 1000
    const val MinCommentPaneWidthDp = 320
    const val DefaultCommentPaneWidthDp = 360
    const val MaxCommentPaneWidthDp = 400
    const val MinArticleMaxWidthDp = 720
    const val DefaultArticleMaxWidthDp = 960
    const val MaxArticleMaxWidthDp = 1080

    var tabletLayoutEnabled by prefDelegate(PreferKey.forumTabletLayoutEnabled, true)

    private var rawFeedColumnMode by prefDelegate(
        PreferKey.forumFeedColumnMode,
        ForumFeedColumnMode.Auto.value,
    )

    var feedColumnMode: ForumFeedColumnMode
        get() = ForumFeedColumnMode.fromValue(rawFeedColumnMode)
        set(value) {
            rawFeedColumnMode = value.value
        }

    private var rawFeedTitleMaxLines by prefDelegate(
        PreferKey.forumFeedTitleMaxLines,
        DefaultTitleLines,
    )

    var feedTitleMaxLines: Int
        get() = rawFeedTitleMaxLines.coerceIn(MinTitleLines, MaxTitleLines)
        set(value) {
            rawFeedTitleMaxLines = value.coerceIn(MinTitleLines, MaxTitleLines)
        }

    var detailTwoPaneEnabled by prefDelegate(PreferKey.forumDetailTwoPaneEnabled, true)

    private var rawDetailTwoPaneMinWidth by prefDelegate(
        PreferKey.forumDetailTwoPaneMinWidth,
        DefaultSplitWidthDp,
    )

    var detailTwoPaneMinWidthDp: Int
        get() = rawDetailTwoPaneMinWidth.coerceIn(MinSplitWidthDp, MaxSplitWidthDp)
        set(value) {
            rawDetailTwoPaneMinWidth = value.coerceIn(MinSplitWidthDp, MaxSplitWidthDp)
        }

    private var rawCommentPaneWidth by prefDelegate(
        PreferKey.forumDetailCommentPaneWidth,
        DefaultCommentPaneWidthDp,
    )

    var commentPaneWidthDp: Int
        get() = rawCommentPaneWidth.coerceIn(MinCommentPaneWidthDp, MaxCommentPaneWidthDp)
        set(value) {
            rawCommentPaneWidth = value.coerceIn(MinCommentPaneWidthDp, MaxCommentPaneWidthDp)
        }

    private var rawArticleMaxWidth by prefDelegate(
        PreferKey.forumDetailArticleMaxWidth,
        DefaultArticleMaxWidthDp,
    )

    var articleMaxWidthDp: Int
        get() = rawArticleMaxWidth.coerceIn(MinArticleMaxWidthDp, MaxArticleMaxWidthDp)
        set(value) {
            rawArticleMaxWidth = value.coerceIn(MinArticleMaxWidthDp, MaxArticleMaxWidthDp)
        }
}