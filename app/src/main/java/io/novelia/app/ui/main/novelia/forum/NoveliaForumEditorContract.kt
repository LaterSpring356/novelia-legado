package io.novelia.app.ui.main.novelia.forum

import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import androidx.compose.ui.text.input.TextFieldValue
import io.novelia.app.ui.main.novelia.editor.MarkdownEditorValue
import io.novelia.app.ui.main.novelia.editor.toMarkdownEditorValue
import io.novelia.app.ui.main.novelia.editor.toTextFieldValue
import splitties.init.appCtx

@Stable
data class NoveliaForumEditorUiState(
    val articleId: String? = null,
    val title: String = "",
    val bodyField: TextFieldValue = TextFieldValue(""),
    val composeMode: ForumReplyComposeMode = ForumReplyComposeMode.Edit,
    val category: String = ForumCategory.Novel.apiValue,
    /** 非管理员不能发布到 announcements（上游规则：可见可读、仅管理员可发）。 */
    val canPostAnnouncements: Boolean = false,
    /** Local draft last write time (epoch millis); null if never saved this session. */
    val draftSavedAt: Long? = null,
    val loading: Boolean = false,
    val submitting: Boolean = false,
    /** 服务端/异常透出的动态文案；为空时由 [errorRes] 兜底。 */
    val error: String? = null,
    /** 本次错误的本地化文案（纯 JVM 单测只判资源 ID）。 */
    @StringRes val errorRes: Int? = null,
    val saved: Boolean = false,
) {
    val body: String get() = bodyField.text
}

sealed interface NoveliaForumEditorIntent {
    data class Load(val articleId: String?) : NoveliaForumEditorIntent
    data class ChangeTitle(val value: String) : NoveliaForumEditorIntent
    data class ChangeBody(val value: TextFieldValue) : NoveliaForumEditorIntent
    data class ApplyPalette(val actionId: String) : NoveliaForumEditorIntent
    data class SetComposeMode(val mode: ForumReplyComposeMode) : NoveliaForumEditorIntent
    data class ChangeCategory(val value: String) : NoveliaForumEditorIntent
    data object Submit : NoveliaForumEditorIntent
}

sealed interface NoveliaForumEditorEffect {
    data object Saved : NoveliaForumEditorEffect

    /**
     * Toast 文案：[ShowToastRes] 走本地资源，[ShowToastText] 是服务端/异常透出的动态文案。
     * 资源文案由 Composable 调用地解析（纯 JVM 单测不触发 splitties appCtx，见 NoveliaAuthContract 的规则）。
     */
    data class ShowToastRes(@StringRes val messageRes: Int) : NoveliaForumEditorEffect
    data class ShowToastText(val message: String) : NoveliaForumEditorEffect
}

internal fun bodyFieldFromText(text: String): TextFieldValue =
    MarkdownEditorValue.fromText(text).toTextFieldValue()

internal fun TextFieldValue.applyPalette(actionId: String): TextFieldValue =
    io.novelia.app.ui.main.novelia.editor.MarkdownPaletteApply
        .apply(
            actionId = actionId,
            value = toMarkdownEditorValue(),
            stringResolver = runCatching { appCtx }.getOrNull()?.let { context ->
                { id: Int -> context.getString(id) }
            },
        )
        .toTextFieldValue()

/**
 * 本地草稿上次保存时间的相对形态。
 *
 * 只判形状、不拼文案：资源 ID 之外的解析（含设备时钟格式）留在 Composable 调用地，
 * 纯 JVM 单测不能触发 splitties appCtx（见 NoveliaAuthContract 的规则）。
 */
internal sealed interface DraftTime {
    data object JustNow : DraftTime
    data class Minutes(val minutes: Long) : DraftTime
    data class Hours(val hours: Long) : DraftTime
    /** 超过 24h 直接显示设备时钟（`M/d HH:mm`）。 */
    data class Clock(val text: String) : DraftTime
}

internal fun draftTimeOf(millis: Long, now: Long = System.currentTimeMillis()): DraftTime {
    val diff = (now - millis).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> DraftTime.JustNow
        diff < 3_600_000L -> DraftTime.Minutes(diff / 60_000L)
        diff < 86_400_000L -> DraftTime.Hours(diff / 3_600_000L)
        else -> DraftTime.Clock(
            java.text.SimpleDateFormat("M/d HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date(millis))
        )
    }
}
