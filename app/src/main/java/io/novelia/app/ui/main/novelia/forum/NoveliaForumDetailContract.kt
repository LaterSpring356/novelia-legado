package io.novelia.app.ui.main.novelia.forum

import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import androidx.compose.ui.text.input.TextFieldValue
import io.novelia.app.domain.novelia.ForumArticle
import io.novelia.app.domain.novelia.ForumComment
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import splitties.init.appCtx

@Stable
data class NoveliaForumDetailUiState(
    val loading: Boolean = true,
    val article: ForumArticle? = null,
    val content: String = "",
    val comments: ImmutableList<ForumComment> = persistentListOf(),
    val commentPage: Int = -1,
    val commentsHasMore: Boolean = true,
    val commentsLoadingMore: Boolean = false,
    val commentsAppendError: String? = null,
    val error: String? = null,
    val blacklist: ImmutableSet<String> = persistentSetOf(),
    val currentUsername: String? = null,
    val currentUserId: String? = null,
    /** role == admin：不受 20 分钟编辑窗口限制。 */
    val isAdmin: Boolean = false,
    val activeSheet: ForumDetailSheet? = null,
    val replyField: TextFieldValue = TextFieldValue(""),
    val replyComposeMode: ForumReplyComposeMode = ForumReplyComposeMode.Edit,
    /** false = compact quick reply; true = full editor with toolbar/preview. */
    val replyComposerExpanded: Boolean = false,
    val replySubmitting: Boolean = false,
    /**
     * 评论错误走 [ForumReplyError]：静态文案只带资源 ID（纯 JVM 单测不能触发
     * splitties appCtx，见 NoveliaAuthContract 的规则），服务端文案原样透传。
     */
    val replyError: ForumReplyError? = null,
    /** 收藏请求在途：避免连点产生并发写。 */
    val favoritePending: Boolean = false,
    val editingCommentId: String? = null,
    val pendingDeleteCommentId: String? = null,
) {
    val replyText: String get() = replyField.text

    val isAuthor: Boolean
        get() {
            val me = currentUsername?.trim().orEmpty()
            val author = article?.authorName?.trim().orEmpty()
            return me.isNotEmpty() && author.isNotEmpty() && me.equals(author, ignoreCase = true)
        }

    /**
     * 作者的改/删入口仅在 createdAt + 20 分钟内出现（服务端本就拒绝超窗写入，
     * 入口过期消失而不是点了报错）；管理员不受限。
     */
    val canEditArticle: Boolean
        get() = canAuthorEditArticle(
            isAuthor = isAuthor,
            isAdmin = isAdmin,
            createdAt = article?.createdAt,
            now = System.currentTimeMillis(),
        )

    val canComment: Boolean
        get() = article?.locked != true

    val canSubmitReply: Boolean
        get() = replyText.isNotBlank() && !replySubmitting

    val composerUi: ForumComposerUiState
        get() = ForumComposerUiState(
            replyField = replyField,
            replyComposeMode = replyComposeMode,
            replyComposerExpanded = replyComposerExpanded,
            replySubmitting = replySubmitting,
            replyError = replyError,
        )
}

/** 作者编辑窗口：上游规定作者可在发帖后 20 分钟内改/删。 */
const val FORUM_AUTHOR_EDIT_WINDOW_MS: Long = 20 * 60 * 1000L

const val COMMENT_AUTHOR_EDIT_WINDOW_MS: Long = 20 * 60 * 1000L

fun canEditComment(
    comment: ForumComment,
    currentUserId: String?,
    currentUsername: String?,
    isAdmin: Boolean,
    now: Long,
): Boolean {
    if (comment.status != 0) return false
    if (isAdmin) return true
    val sameUser = when {
        !currentUserId.isNullOrBlank() && !comment.authorId.isNullOrBlank() ->
            currentUserId == comment.authorId
        !currentUsername.isNullOrBlank() && !comment.authorName.isNullOrBlank() ->
            currentUsername.equals(comment.authorName, ignoreCase = true)
        else -> false
    }
    if (!sameUser) return false
    val created = comment.createdAt ?: return false
    return now <= created + COMMENT_AUTHOR_EDIT_WINDOW_MS
}

fun canAuthorEditArticle(
    isAuthor: Boolean,
    isAdmin: Boolean,
    createdAt: Long?,
    now: Long,
): Boolean {
    if (!isAuthor) return false
    if (isAdmin) return true
    val created = createdAt ?: return false
    return now <= created + FORUM_AUTHOR_EDIT_WINDOW_MS
}

sealed interface ForumDetailSheet {
    data class Compose(
        val parentId: String?,
        val replyToName: String?,
        /** Plain/markdown body of the article or comment being replied to. */
        val replyToContent: String? = null,
        /** Article title when composing a top-level comment. */
        val replyToTitle: String? = null,
        /** true = quoting the article; false = quoting a comment. */
        val quotingArticle: Boolean = false,
    ) : ForumDetailSheet {
        fun toTarget(): ForumComposeTarget = ForumComposeTarget(
            parentId = parentId,
            replyToName = replyToName,
            replyToContent = replyToContent,
            replyToTitle = replyToTitle,
            quotingArticle = quotingArticle,
        )
    }
}

sealed interface NoveliaForumDetailIntent {
    data class Load(val articleId: String) : NoveliaForumDetailIntent
    data object LoadMoreComments : NoveliaForumDetailIntent
    /** 展开某条顶层评论被截断的回复（replyCount > 已嵌入条数）。 */
    data class LoadMoreReplies(val rootId: String) : NoveliaForumDetailIntent
    data object Refresh : NoveliaForumDetailIntent
    data object OpenTopLevelComment : NoveliaForumDetailIntent
    data class OpenReply(val commentId: String, val authorName: String?) : NoveliaForumDetailIntent
    data object DismissSheet : NoveliaForumDetailIntent
    data class ReplyTextChanged(val value: TextFieldValue) : NoveliaForumDetailIntent
    data class SetComposeMode(val mode: ForumReplyComposeMode) : NoveliaForumDetailIntent
    data class SetReplyComposerExpanded(val expanded: Boolean) : NoveliaForumDetailIntent
    data class ApplyPalette(val actionId: String) : NoveliaForumDetailIntent
    data object SubmitCompose : NoveliaForumDetailIntent
    data class EditComment(val commentId: String) : NoveliaForumDetailIntent
    data class DeleteComment(val commentId: String) : NoveliaForumDetailIntent
    data object ConfirmDeleteComment : NoveliaForumDetailIntent
    data object CancelDeleteComment : NoveliaForumDetailIntent
    data object EditArticle : NoveliaForumDetailIntent
    /** 收藏 / 取消收藏（`PUT|DELETE post/{id}/favorite`，需登录）。 */
    data object ToggleFavorite : NoveliaForumDetailIntent
    /** 拉黑作者：userId=评论作者或贴主 id（服务端黑名单按 id），username 仅用于文案。 */
    data class BlockUser(val userId: String?, val username: String) : NoveliaForumDetailIntent
    data class UnblockUser(val userId: String?, val username: String) : NoveliaForumDetailIntent
}

sealed interface NoveliaForumDetailEffect {
    /**
     * Toast 文案有两种来源：
     * - [ShowToast.Res] 持本地资源 ID（可带格式化参数），文案延迟到 Composable 读取 [ShowToast.message] 时解析；
     * - [ShowToast.Text] 持服务端/异常透出的动态文案（`toUserMessage`），原样显示。
     *
     * 纯 JVM 单测里 splitties appCtx 未初始化（见 NoveliaAuthContract 的规则），
     * 故测试只断言资源 ID，不断言具体文案。
     */
    sealed interface ShowToast : NoveliaForumDetailEffect {
        val message: String

        class Res(
            @StringRes val messageRes: Int,
            private val formatArgs: List<Any> = emptyList(),
        ) : ShowToast {
            override val message: String
                get() = appCtx.getString(messageRes, *formatArgs.toTypedArray())
        }

        class Text(override val message: String) : ShowToast
    }

    data class RequireLogin(val returnTarget: String) : NoveliaForumDetailEffect
    data class NavigateToEditor(val articleId: String) : NoveliaForumDetailEffect
}
