package io.novelia.app.ui.main.bookshelf

sealed interface BookshelfIntent {
    data class SetSearchMode(val active: Boolean) : BookshelfIntent
    data class SetTagContent(
        val showCustomTags: Boolean,
        val showSourceTags: Boolean,
        val showWordCount: Boolean,
    ) : BookshelfIntent
    data class SetShowTags(val show: Boolean) : BookshelfIntent
}
