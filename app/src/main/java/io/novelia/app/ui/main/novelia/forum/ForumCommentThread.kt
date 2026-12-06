package io.novelia.app.ui.main.novelia.forum

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Block
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.novelia.ForumComment
import io.novelia.app.ui.main.novelia.NoveliaFeatureFlags
import io.novelia.app.ui.main.novelia.forum.markdown.ForumMarkdownSegments
import io.novelia.app.ui.main.novelia.forum.markdown.NoveliaMarkdownSegment
import io.novelia.app.ui.main.novelia.forum.markdown.isNoveliaPlainTextMarkdown
import io.novelia.app.ui.main.novelia.forum.markdown.normalizeForumMarkdownWhitespaceEntities
import io.novelia.app.ui.main.novelia.forum.markdown.splitNoveliaMarkdownSegments
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.button.series.SmallPlainButton
import io.novelia.app.ui.widget.components.button.series.SmallTonalButton
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.text.LocalMarkdownSpoilerController
import io.novelia.app.ui.widget.components.text.MarkdownSpoilerController
import io.novelia.app.utils.sendToClip

/** Website previews min(replyCount, 3); full reply pages remain 20 items. */
private const val REPLY_PREVIEW_COUNT = 3

/**
 * Shared comment thread (top-level + nested replies) used by forum detail and web novel detail.
 */
@Composable
fun ForumCommentThread(
    comment: ForumComment,
    blacklist: Set<String>,
    canReply: Boolean,
    onReply: (commentId: String, authorName: String?) -> Unit,
    onBlock: ((userId: String?, username: String) -> Unit)?,
    onUnblock: ((userId: String?, username: String) -> Unit)?,
    canEdit: ((ForumComment) -> Boolean)? = null,
    onEdit: ((ForumComment) -> Unit)? = null,
    onDelete: ((ForumComment) -> Unit)? = null,
    /** 嵌入回复被截断时补齐：以顶层评论 id（rootId）取回复分页。 */
    onLoadMoreReplies: ((rootId: String) -> Unit)? = null,
    depth: Int = 0,
) {
    val author = comment.authorName?.trim().orEmpty()
    val blocked = author.isNotEmpty() && blacklist.any { it.equals(author, ignoreCase = true) }
    // replyCount 是服务端全量，replies 可能只是嵌入的前若干条。
    val totalReplies = maxOf(comment.replyCount, comment.replies.size)
    val hasReplies = depth == 0 && totalReplies > 0
    var repliesExpanded by rememberSaveable(comment.id) { mutableStateOf(false) }
    val previewReplies = remember(comment.replies, totalReplies, repliesExpanded) {
        if (repliesExpanded) comment.replies else comment.replies.take(REPLY_PREVIEW_COUNT)
    }

    val canEditThisComment = canEdit?.invoke(comment) == true

    Column(verticalArrangement = Arrangement.spacedBy(if (depth == 0) 6.dp else 4.dp)) {
        if (blocked) {
            ForumBlockedCommentCard(
                author = author,
                onUnblock = { onUnblock?.invoke(comment.authorId, author) },
            )
        } else {
            ForumCommentCard(
                comment = comment,
                canReply = canReply,
                compact = depth > 0,
                replyCount = if (hasReplies) totalReplies else 0,
                repliesExpanded = repliesExpanded,
                onToggleReplies = if (totalReplies > REPLY_PREVIEW_COUNT) {
                    {
                        if (!repliesExpanded) {
                            // 展开时补齐服务端尚未内嵌的回复；VM 侧对已加载的页是幂等的。
                            onLoadMoreReplies?.invoke(comment.id)
                        }
                        repliesExpanded = !repliesExpanded
                    }
                } else {
                    null
                },
                onReply = { onReply(comment.id, comment.authorName) },
                onBlock = if (author.isNotBlank()) {
                    { onBlock?.invoke(comment.authorId, author) }
                } else {
                    null
                },
                canEdit = NoveliaFeatureFlags.commentActionsEnabled && canEditThisComment,
                onEdit = if (NoveliaFeatureFlags.commentActionsEnabled && canEditThisComment) {
                    { onEdit?.invoke(comment) }
                } else null,
                onDelete = if (NoveliaFeatureFlags.commentActionsEnabled && canEditThisComment) {
                    { onDelete?.invoke(comment) }
                } else null,
            )
        }

        if (hasReplies && previewReplies.isNotEmpty()) {
            ForumReplyIndent {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    previewReplies.forEach { reply ->
                        ForumCommentThread(
                            comment = reply,
                            blacklist = blacklist,
                            canReply = canReply,
                            onReply = onReply,
                            onBlock = onBlock,
                            canEdit = canEdit,
                            onEdit = onEdit,
                            onDelete = onDelete,
                            onUnblock = onUnblock,
                            depth = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ForumCommentCard(
    comment: ForumComment,
    canReply: Boolean,
    onReply: () -> Unit,
    onBlock: (() -> Unit)?,
    canEdit: Boolean = false,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    compact: Boolean = false,
    replyCount: Int = 0,
    repliesExpanded: Boolean = true,
    onToggleReplies: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val author = comment.authorName?.trim().orEmpty()
    var showMore by remember(comment.id) { mutableStateOf(false) }
    val content = comment.content.trim()
    // status != 0：服务端软删/隐藏，内容不可用 —— 渲染占位而不是丢弃整条评论。
    val statusLabelRes = forumContentStatusLabelRes(comment.status)
    val contentPadding = if (compact) {
        Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
    } else {
        Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
    }

    ForumSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        compact = compact,
        transparentOnMochi = compact,
        containerColor = if (isForumMochi()) null else LegadoTheme.colorScheme.surfaceContainerHigh,
        contentColor = LegadoTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = contentPadding,
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ForumAvatar(
                    name = comment.authorName,
                    size = if (compact) ForumAvatarDefaults.CompactSize else ForumAvatarDefaults.Size,
                )
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = author.ifBlank { stringResource(R.string.forum_anonymous) },
                        style = LegadoTheme.typography.titleSmallEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val time = remember(comment.createdAt) { formatForumTime(comment.createdAt) }
                    if (time.isNotEmpty()) {
                        AppText(
                            text = time,
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                            style = LegadoTheme.typography.labelSmall,
                        )
                    }
                }
                if (onToggleReplies != null) {
                    SmallPlainButton(
                        onClick = onToggleReplies,
                        icon = if (repliesExpanded) {
                            Icons.Default.ExpandLess
                        } else {
                            Icons.Default.ExpandMore
                        },
                        text = if (repliesExpanded) {
                            stringResource(R.string.forum_collapse)
                        } else {
                            stringResource(R.string.forum_expand_replies, replyCount)
                        },
                        contentDescription = stringResource(
                            if (repliesExpanded) R.string.forum_collapse_replies else R.string.forum_expand_replies_a11y
                        ),
                    )
                }
                Box {
                    SmallPlainButton(
                        onClick = { showMore = true },
                        icon = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.forum_more_actions),
                    )
                    RoundDropdownMenu(
                        expanded = showMore,
                        onDismissRequest = { showMore = false },
                        skipWhenCollapsed = true,
                    ) {
                        RoundDropdownMenuItem(
                            text = stringResource(R.string.forum_copy_comment),
                            leadingIcon = { ForumCommentMenuIcon(Icons.Default.ContentCopy) },
                            enabled = content.isNotBlank(),
                            onClick = {
                                showMore = false
                                context.sendToClip(content)
                            },
                        )
                        if (onBlock != null) {
                            RoundDropdownMenuItem(
                                text = stringResource(R.string.forum_block_user),
                                color = LegadoTheme.colorScheme.error,
                                leadingIcon = {
                                    ForumCommentMenuIcon(
                                        icon = Icons.Outlined.Block,
                                        tint = LegadoTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    showMore = false
                                    onBlock?.invoke()
                                },
                            )
                        }
                        if (canEdit && onEdit != null) {
                            RoundDropdownMenuItem(
                                text = stringResource(R.string.forum_edit_comment),
                                leadingIcon = { ForumCommentMenuIcon(Icons.Default.Edit) },
                                onClick = {
                                    showMore = false
                                    onEdit()
                                },
                            )
                        }
                        if (canEdit && onDelete != null) {
                            RoundDropdownMenuItem(
                                text = stringResource(R.string.forum_delete_comment),
                                color = LegadoTheme.colorScheme.error,
                                leadingIcon = {
                                    ForumCommentMenuIcon(
                                        icon = Icons.Default.Delete,
                                        tint = LegadoTheme.colorScheme.error,
                                    )
                                },
                                onClick = {
                                    showMore = false
                                    onDelete()
                                },
                            )
                        }
                    }
                }
            }
            if (isForumMochi()) {
                ForumDivider()
            }
            if (statusLabelRes != null) {
                AppText(
                    text = stringResource(statusLabelRes),
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                    style = LegadoTheme.typography.bodyMedium,
                )
            } else if (content.isNotBlank()) {
                ForumCollapsibleCommentBody(
                    commentId = comment.id,
                    markdown = comment.content,
                )
            }
            if (canReply && statusLabelRes == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    SmallTonalButton(
                        onClick = onReply,
                        icon = Icons.AutoMirrored.Outlined.Reply,
                        text = stringResource(R.string.forum_reply),
                    )
                }
            }
        }
    }
}

@Composable
fun ForumBlockedCommentCard(
    author: String,
    onUnblock: () -> Unit,
) {
    NormalCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = LegadoTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        contentColor = LegadoTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = stringResource(R.string.forum_blocked_notice, author),
                color = LegadoTheme.colorScheme.onSurfaceVariant,
                style = LegadoTheme.typography.bodyMedium,
            )
            SmallTonalButton(onClick = onUnblock, text = stringResource(R.string.forum_unblock))
        }
    }
}

@Composable
fun ForumCollapsibleCommentBody(
    commentId: String,
    markdown: String,
) {
    val plainBody = remember(markdown) {
        val normalized = normalizeForumMarkdownWhitespaceEntities(markdown)
        normalized.takeIf(::isNoveliaPlainTextMarkdown)
    }
    val segments = remember(markdown, plainBody) {
        if (plainBody != null) emptyList() else splitNoveliaMarkdownSegments(markdown)
    }
    // Keep leading star ratings outside the clipped region so collapse never cuts them
    // (or mid-line text sitting under a fixed height that already spent space on stars).
    val leadingStars = remember(segments) {
        segments.takeWhile { it is NoveliaMarkdownSegment.Star }
    }
    val bodySegments = remember(segments, leadingStars.size) {
        segments.drop(leadingStars.size)
    }
    val bodyMarkdownProbe = remember(bodySegments, plainBody) {
        plainBody ?: bodySegments.joinToString("\n") { segment ->
            when (segment) {
                is NoveliaMarkdownSegment.Body -> segment.markdown
                is NoveliaMarkdownSegment.Details -> segment.title + "\n" + segment.body
                is NoveliaMarkdownSegment.Star -> ""
            }
        }
    }
    val shouldCollapse = remember(bodyMarkdownProbe) {
        bodyMarkdownProbe.trim().length >= COMMENT_COLLAPSE_CHAR_THRESHOLD ||
            bodyMarkdownProbe.lineSequence().count { it.isNotBlank() } >= COMMENT_COLLAPSE_LINE_THRESHOLD
    }
    var expanded by rememberSaveable(commentId) { mutableStateOf(false) }

    if (plainBody != null) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (shouldCollapse && !expanded) {
                            Modifier
                                .heightIn(max = COMMENT_COLLAPSE_MAX_HEIGHT)
                                .clipToBounds()
                        } else {
                            Modifier
                        },
                    ),
            ) {
                AppText(
                    text = plainBody,
                    style = LegadoTheme.typography.bodyLarge,
                    color = LegadoTheme.colorScheme.onSurface,
                )
            }
            if (shouldCollapse) {
                SmallPlainButton(
                    onClick = { expanded = !expanded },
                    icon = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    text = stringResource(if (expanded) R.string.forum_collapse else R.string.forum_expand),
                    contentDescription = stringResource(
                        if (expanded) R.string.forum_collapse_comments else R.string.forum_expand_comments
                    ),
                )
            }
        }
        return
    }

    val spoilerController = remember(commentId) { MarkdownSpoilerController() }

    CompositionLocalProvider(LocalMarkdownSpoilerController provides spoilerController) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (leadingStars.isNotEmpty()) {
                ForumMarkdownSegments(segments = leadingStars)
            }
            if (bodySegments.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (shouldCollapse && !expanded) {
                                    Modifier
                                        .heightIn(max = COMMENT_COLLAPSE_MAX_HEIGHT)
                                        .clipToBounds()
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        ForumMarkdownSegments(segments = bodySegments)
                    }
                    if (shouldCollapse) {
                        SmallPlainButton(
                            onClick = { expanded = !expanded },
                            icon = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            text = stringResource(if (expanded) R.string.forum_collapse else R.string.forum_expand),
                            contentDescription = stringResource(
                                if (expanded) R.string.forum_collapse_comments else R.string.forum_expand_comments
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ForumCommentMenuIcon(
    icon: ImageVector,
    tint: androidx.compose.ui.graphics.Color = LegadoTheme.colorScheme.onSurfaceVariant,
) {
    AppIcon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
        tint = tint,
    )
}

private const val COMMENT_COLLAPSE_CHAR_THRESHOLD = 240
private const val COMMENT_COLLAPSE_LINE_THRESHOLD = 5
private val COMMENT_COLLAPSE_MAX_HEIGHT = 120.dp
