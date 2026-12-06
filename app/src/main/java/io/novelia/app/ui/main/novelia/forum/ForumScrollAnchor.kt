package io.novelia.app.ui.main.novelia.forum

import io.novelia.app.domain.novelia.ForumArticle

internal fun resolveForumFirstVisibleArticleId(
    items: List<ForumArticle>,
    visibleIndices: Iterable<Int>,
): String? {
    val firstVisibleIndex = visibleIndices
        .filter { it in items.indices }
        .minOrNull()
        ?: return null
    return items[firstVisibleIndex].id
}

internal fun resolveForumArticleIndex(items: List<ForumArticle>, articleId: String?): Int? {
    if (articleId == null) return null
    return items.indexOfFirst { it.id == articleId }.takeIf { it >= 0 }
}
