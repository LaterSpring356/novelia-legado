package io.novelia.app.ui.book.info.comment

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.novelia.app.ui.main.novelia.forum.ForumCommentComposer
import io.novelia.app.ui.main.novelia.forum.ForumDetailSheet
import io.novelia.app.ui.main.novelia.forum.NoveliaForumDetailIntent
import io.novelia.app.ui.main.novelia.forum.NoveliaForumDetailUiState

/**
 * Web-novel comment editor — reuses the forum [ForumCommentComposer] UI
 * (docked bar + expandable Markdown editor / preview).
 */
@Composable
fun WebNovelCommentComposer(
    state: WebNovelCommentUiState,
    onIntent: (WebNovelCommentIntent) -> Unit,
    modifier: Modifier = Modifier,
    tabletLayout: Boolean = false,
) {
    val compose = state.compose
    ForumCommentComposer(
        visible = state.composing,
        state = NoveliaForumDetailUiState(
            replyField = state.replyField,
            replyComposeMode = state.replyComposeMode,
            replyComposerExpanded = state.replyComposerExpanded,
            replySubmitting = state.replySubmitting,
            replyError = state.replyError,
        ),
        compose = compose?.let {
            ForumDetailSheet.Compose(
                parentId = it.parentId,
                replyToName = it.replyToName,
                replyToContent = it.replyToContent,
                replyToTitle = it.replyToTitle,
                quotingArticle = it.quotingArticle,
            )
        },
        onIntent = { forumIntent ->
            when (forumIntent) {
                NoveliaForumDetailIntent.DismissSheet ->
                    onIntent(WebNovelCommentIntent.DismissCompose)
                is NoveliaForumDetailIntent.ReplyTextChanged ->
                    onIntent(WebNovelCommentIntent.ReplyTextChanged(forumIntent.value))
                is NoveliaForumDetailIntent.SetComposeMode ->
                    onIntent(WebNovelCommentIntent.SetComposeMode(forumIntent.mode))
                is NoveliaForumDetailIntent.SetReplyComposerExpanded ->
                    onIntent(WebNovelCommentIntent.SetComposerExpanded(forumIntent.expanded))
                is NoveliaForumDetailIntent.ApplyPalette ->
                    onIntent(WebNovelCommentIntent.ApplyPalette(forumIntent.actionId))
                NoveliaForumDetailIntent.SubmitCompose ->
                    onIntent(WebNovelCommentIntent.SubmitCompose)
                else -> Unit
            }
        },
        modifier = modifier,
        tabletLayout = tabletLayout,
    )
}
