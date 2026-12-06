package io.novelia.app.ui.book.info.comment

import androidx.compose.runtime.Stable
import androidx.annotation.StringRes
import androidx.compose.ui.text.input.TextFieldValue
import io.novelia.app.domain.novelia.ForumComment
import io.novelia.app.ui.main.novelia.forum.ForumComposerUiState
import io.novelia.app.ui.main.novelia.forum.ForumComposeTarget
import io.novelia.app.ui.main.novelia.forum.ForumReplyComposeMode
import io.novelia.app.ui.main.novelia.forum.ForumReplyError
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

@Stable
data class WebNovelCommentCompose(
    val parentId: String? = null,
    val replyToName: String? = null,
    val replyToContent: String? = null,
    val replyToTitle: String? = null,
    val quotingArticle: Boolean = false,
) {
    fun toTarget(): ForumComposeTarget = ForumComposeTarget(
        parentId = parentId,
        replyToName = replyToName,
        replyToContent = replyToContent,
        replyToTitle = replyToTitle,
        quotingArticle = quotingArticle,
    )
}

@Stable
data class WebNovelCommentUiState(
    val site: String = "",
    val loading: Boolean = false,
    val comments: ImmutableList<ForumComment> = persistentListOf(),
    val commentPage: Int = -1,
    val hasMore: Boolean = true,
    val loadingMore: Boolean = false,
    val appendError: String? = null,
    val error: String? = null,
    val blacklist: ImmutableSet<String> = persistentSetOf(),
    val currentUserId: String? = null,
    val currentUsername: String? = null,
    val isAdmin: Boolean = false,
    val editingCommentId: String? = null,
    val pendingDeleteCommentId: String? = null,
    val compose: WebNovelCommentCompose? = null,
    val replyField: TextFieldValue = TextFieldValue(""),
    val replyComposeMode: ForumReplyComposeMode = ForumReplyComposeMode.Edit,
    val replyComposerExpanded: Boolean = false,
    val replySubmitting: Boolean = false,
    val replyError: ForumReplyError? = null,
) {
    val replyText: String get() = replyField.text

    val canSubmitReply: Boolean
        get() = replyText.isNotBlank() && !replySubmitting

    val composing: Boolean
        get() = compose != null

    val composerUi: ForumComposerUiState
        get() = ForumComposerUiState(
            replyField = replyField,
            replyComposeMode = replyComposeMode,
            replyComposerExpanded = replyComposerExpanded,
            replySubmitting = replySubmitting,
            replyError = replyError,
        )
}

sealed interface WebNovelCommentIntent {
    data class Load(val site: String) : WebNovelCommentIntent
    data object Refresh : WebNovelCommentIntent
    data object LoadMore : WebNovelCommentIntent
    data object OpenComment : WebNovelCommentIntent
    data class OpenReply(val commentId: String, val authorName: String?) : WebNovelCommentIntent
    data object DismissCompose : WebNovelCommentIntent
    data class ReplyTextChanged(val value: TextFieldValue) : WebNovelCommentIntent
    data class SetComposeMode(val mode: ForumReplyComposeMode) : WebNovelCommentIntent
    data class SetComposerExpanded(val expanded: Boolean) : WebNovelCommentIntent
    data class ApplyPalette(val actionId: String) : WebNovelCommentIntent
    data object SubmitCompose : WebNovelCommentIntent
    data class EditComment(val commentId: String) : WebNovelCommentIntent
    data class DeleteComment(val commentId: String) : WebNovelCommentIntent
    data object ConfirmDeleteComment : WebNovelCommentIntent
    data object CancelDeleteComment : WebNovelCommentIntent
    data class BlockUser(val username: String) : WebNovelCommentIntent
    data class UnblockUser(val username: String) : WebNovelCommentIntent
}

sealed interface WebNovelCommentEffect {
    data class ShowToast(val message: String) : WebNovelCommentEffect
    data class ShowToastRes(@StringRes val messageRes: Int) : WebNovelCommentEffect
    data class RequireLogin(val returnTarget: String = "bookInfo") : WebNovelCommentEffect
}
