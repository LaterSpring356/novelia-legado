package io.novelia.app.ui.main.novelia.forum

import androidx.compose.runtime.Stable
import androidx.compose.ui.text.input.TextFieldValue
import io.novelia.app.domain.novelia.ForumComment

/**
 * 新契约是**扁平两层**：回复一律挂顶层 rootId，而不是被回复评论的 id。
 * 顶层评论的 rootId 为 null，故取其自身 id；找不到父评论时按原值兜底（服务端会拒绝无效 rootId）。
 */
fun resolveReplyRootId(comments: List<ForumComment>, parentId: String?): String? {
    val id = parentId?.takeIf { it.isNotBlank() } ?: return null
    val parent = comments.firstOrNull { it.id == id }
        ?: comments.firstNotNullOfOrNull { top -> top.replies.firstOrNull { it.id == id } }
    return parent?.rootId?.takeIf { it.isNotBlank() } ?: parent?.id ?: id
}

enum class ForumReplyComposeMode {
    Edit,
    Preview,
}

/** Quote / reply target shown above the composer. */
@Stable
data class ForumComposeTarget(
    val parentId: String?,
    val replyToName: String?,
    val replyToContent: String? = null,
    val replyToTitle: String? = null,
    val quotingArticle: Boolean = false,
)

@Stable
data class ForumComposerUiState(
    val replyField: TextFieldValue = TextFieldValue(""),
    val replyComposeMode: ForumReplyComposeMode = ForumReplyComposeMode.Edit,
    val replyComposerExpanded: Boolean = false,
    val replySubmitting: Boolean = false,
    /** 错误走 [ForumReplyError]：静态文案只带资源 ID，服务端文案原样透传。 */
    val replyError: ForumReplyError? = null,
) {
    val replyText: String get() = replyField.text

    val canSubmitReply: Boolean
        get() = replyText.isNotBlank() && !replySubmitting
}

sealed interface ForumComposerIntent {
    data object Dismiss : ForumComposerIntent
    data class TextChanged(val value: TextFieldValue) : ForumComposerIntent
    data class SetComposeMode(val mode: ForumReplyComposeMode) : ForumComposerIntent
    data class SetExpanded(val expanded: Boolean) : ForumComposerIntent
    data class ApplyPalette(val actionId: String) : ForumComposerIntent
    data object Submit : ForumComposerIntent
}