package io.novelia.app.ui.main.novelia.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.novelia.app.domain.novelia.ForumArticle
import io.novelia.app.ui.theme.LegadoTheme
import splitties.init.appCtx
import io.novelia.app.R
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.text.AnimatedTextLine
import io.novelia.app.ui.widget.components.text.AppText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.absoluteValue
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ForumArticleCard(
    article: ForumArticle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LegadoTheme.colorScheme
    ForumSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        pressFeedbackType = PressFeedbackType.Sink,
        contentColor = colors.onSurface,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ForumStatusChipRow(pinned = article.pinned, locked = article.locked)
            AppText(
                text = article.title.ifBlank { stringResource(R.string.forum_no_title) },
                style = LegadoTheme.typography.titleMediumEmphasized,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 2.dp),
            )
            if (article.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    article.tags.forEach { tag ->
                        ForumTagChip(text = tag.name)
                    }
                }
            }
            if (isForumMochi()) {
                ForumDivider()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ForumAvatar(name = article.authorName)
                Column(modifier = Modifier.weight(1f)) {
                    AppText(
                        text = article.authorName?.takeIf { it.isNotBlank() } ?: stringResource(R.string.forum_anonymous),
                        style = LegadoTheme.typography.labelLarge,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = formatForumActionTime(article)
                    if (meta.isNotEmpty()) {
                        AppText(
                            text = meta,
                            color = colors.onSurfaceVariant,
                            style = LegadoTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                ForumStatPair(
                    viewCount = article.viewCount,
                    commentCount = article.commentCount,
                )
            }
        }
    }
}

@Composable
fun ForumStatusChipRow(
    pinned: Boolean,
    locked: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!pinned && !locked) return
    val colors = LegadoTheme.colorScheme
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (pinned) {
            ForumStatusChip(
                text = stringResource(R.string.forum_pinned),
                icon = Icons.Default.PushPin,
                containerColor = colors.cardPrimaryContainer,
                contentColor = colors.primary,
            )
        }
        if (locked) {
            ForumStatusChip(
                text = stringResource(R.string.forum_locked),
                icon = Icons.Default.Lock,
                containerColor = colors.errorContainer,
                contentColor = colors.onErrorContainer,
            )
        }
    }
}

@Composable
fun ForumStatusChip(
    text: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(12.dp),
            tint = contentColor,
        )
        AppText(
            text = text,
            style = LegadoTheme.typography.labelSmallEmphasized,
            color = contentColor,
        )
    }
}

/** 帖子属性（标签）徽章：与状态徽章同一套配色，保证在各主题引擎下都可见。 */
@Composable
fun ForumTagChip(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LegadoTheme.colorScheme
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(colors.cardPrimaryContainer)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        AppText(
            text = text,
            style = LegadoTheme.typography.labelSmallEmphasized,
            color = colors.primary,
            maxLines = 1,
        )
    }
}

@Composable
fun ForumAvatar(
    name: String?,
    size: Dp = ForumAvatarDefaults.Size,
    modifier: Modifier = Modifier,
) {
    val display = name?.trim().orEmpty()
    val colorKey = remember(display) { display.lowercase(Locale.getDefault()) }
    val initial = remember(display) {
        display.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    }
    val colors = LegadoTheme.colorScheme
    val (bg, fg) = remember(
        colorKey,
        colors.primary,
        colors.onPrimary,
        colors.secondary,
        colors.onSecondary,
        colors.tertiary,
        colors.onTertiary,
    ) {
        forumAvatarColors(
            name = colorKey,
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            secondary = colors.secondary,
            onSecondary = colors.onSecondary,
            tertiary = colors.tertiary,
            onTertiary = colors.onTertiary,
        )
    }
    val fontSize = with(LocalDensity.current) {
        (size.toPx() * ForumAvatarDefaults.InitialScale).toSp()
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(
                width = 1.dp,
                color = colors.outline.copy(alpha = 0.14f),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            color = fg,
            fontSize = fontSize,
            lineHeight = fontSize,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

object ForumAvatarDefaults {
    val Size = 36.dp
    val CompactSize = 32.dp
    val LargeSize = 40.dp
    const val InitialScale = 0.40f
}

@Composable
fun ForumStatPair(
    viewCount: Int,
    commentCount: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ForumStatItem(icon = Icons.Outlined.Visibility, value = formatCount(viewCount))
        ForumStatItem(icon = Icons.Outlined.ChatBubbleOutline, value = formatCount(commentCount))
    }
}

@Composable
fun ForumStatItem(
    icon: ImageVector,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = LegadoTheme.colorScheme
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        AppIcon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = colors.onSurfaceVariant,
        )
        AppText(
            text = value,
            style = LegadoTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
        )
    }
}

@Composable
fun ForumSectionHeader(
    title: String,
    count: Int? = null,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = LegadoTheme.typography.titleMediumEmphasized,
    trailing: @Composable (() -> Unit)? = null,
) {
    val colors = LegadoTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppText(
            text = title,
            style = titleStyle,
            color = colors.onSurface,
        )
        if (count != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.cardPrimaryContainer)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                AppText(
                    text = formatCount(count),
                    style = LegadoTheme.typography.labelSmallEmphasized,
                    color = colors.primary,
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun ForumReplyIndent(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp, bottom = 2.dp)
                .width(2.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(999.dp))
                .background(LegadoTheme.colorScheme.primary.copy(alpha = 0.28f)),
        )
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}

@Composable
fun ForumDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .height(0.5.dp)
            .background(LegadoTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    )
}

fun formatForumActionTime(article: ForumArticle): String {
    val time = formatForumTime(article.updatedAt ?: article.createdAt)
    if (time.isEmpty()) return ""
    val action = if (article.updatedAt != null &&
        article.createdAt != null &&
        article.updatedAt != article.createdAt
    ) {
        appCtx.getString(R.string.forum_updated_at, time)
    } else {
        appCtx.getString(R.string.forum_published_at, time)
    }
    return action
}

fun formatForumTime(raw: Long?): String {
    if (raw == null || raw <= 0L) return ""
    val millis = if (raw < 10_000_000_000L) raw * 1000L else raw
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
}

@Composable
fun CommentInviteHint(
    empty: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    faces: List<String> = listOf(
        "´･ω･`", "(￣▽￣)～■", "(｡•̀ᴗ-)✧", "(๑˃̵ᴗ˂̵)و",
        "(´▽`ʃ♡ƪ)", "(・∀・)", "ヽ(´▽`)ノ"
    ),
) {
    val colors = LegadoTheme.colorScheme
    var currentFace by remember { mutableStateOf(faces.random()) }
    val title = when {
        !enabled && empty -> stringResource(R.string.forum_no_comments)
        empty -> stringResource(R.string.forum_no_comments_cta)
        else -> stringResource(R.string.forum_end_of_comments)
    }
    val subtitle = when {
        !enabled -> null
        empty -> stringResource(R.string.forum_empty_hint)
        else -> stringResource(R.string.forum_empty_more)
    }
    ForumSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick.takeIf { enabled },
        pressFeedbackType = if (enabled) PressFeedbackType.Sink else PressFeedbackType.None,
        contentColor = colors.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 16.dp,
                    vertical = if (empty) 36.dp else 20.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AnimatedTextLine(
                text = currentFace,
                fontSize = 28.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.clickable { currentFace = faces.random() }
            )
            AppText(
                text = title,
                color = colors.onSurfaceVariant,
                style = LegadoTheme.typography.bodyMedium,
            )
            if (subtitle != null) {
                AppText(
                    text = subtitle,
                    color = colors.onSurfaceVariant,
                    style = LegadoTheme.typography.bodySmall,
                )
            }
        }
    }
}

/**
 * 服务端 status 语义（数值）：0 = 正常，1 = 已隐藏，2 = 已删除。
 * 未知值按「已隐藏」降级；映射集中在此处，UI 不再各自解释数字。
 */
fun forumContentStatusLabelRes(status: Int): Int? = when (status) {
    0 -> null
    2 -> R.string.forum_comment_deleted
    else -> R.string.forum_comment_hidden
}

fun formatCount(value: Int): String {
    return when {
        value < 1_000 -> value.toString()
        value < 10_000 -> String.format(Locale.getDefault(), "%.1fk", value / 1_000f)
        value < 1_000_000 -> "${value / 1_000}k"
        else -> String.format(Locale.getDefault(), "%.1fM", value / 1_000_000f)
    }
}

private fun forumAvatarColors(
    name: String,
    primary: Color,
    onPrimary: Color,
    secondary: Color,
    onSecondary: Color,
    tertiary: Color,
    onTertiary: Color,
): Pair<Color, Color> {
    // Use filled theme roles so initials stay readable across Material / Miuix / custom seeds.
    val palette = listOf(
        primary to onPrimary,
        secondary to onSecondary,
        tertiary to onTertiary,
    )
    if (name.isEmpty()) return palette.first()
    val index = name.hashCode().absoluteValue % palette.size
    return palette[index]
}

