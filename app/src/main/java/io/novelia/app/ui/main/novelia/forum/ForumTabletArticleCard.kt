package io.novelia.app.ui.main.novelia.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.novelia.ForumArticle
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.text.AppText
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ForumTabletArticleCard(
    article: ForumArticle,
    titleMaxLines: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LegadoTheme.colorScheme
    val author = article.authorName?.trim().orEmpty()
    ForumSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        pressFeedbackType = PressFeedbackType.Sink,
        contentColor = colors.onSurface,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ForumStatusChipRow(pinned = article.pinned, locked = article.locked)
            AppText(
                text = article.title.ifBlank { stringResource(R.string.forum_no_title) },
                style = LegadoTheme.typography.titleMediumEmphasized,
                color = colors.onSurface,
                maxLines = titleMaxLines,
                overflow = TextOverflow.Ellipsis,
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
                ForumTabletAuthorRow(article, author)
                ForumStatPair(
                    viewCount = article.viewCount,
                    commentCount = article.commentCount,
                    modifier = Modifier.padding(start = ForumAvatarDefaults.CompactSize + 10.dp),
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceContainerHigh)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ForumTabletAuthorRow(article, author)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(colors.outlineVariant.copy(alpha = 0.55f)),
                    )
                    ForumStatPair(
                        viewCount = article.viewCount,
                        commentCount = article.commentCount,
                    )
                }
            }
        }
    }
}

@Composable
private fun ForumTabletAuthorRow(
    article: ForumArticle,
    author: String,
) {
    val colors = LegadoTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ForumAvatar(name = article.authorName, size = ForumAvatarDefaults.CompactSize)
        Column(modifier = Modifier.weight(1f)) {
            AppText(
                text = author.ifBlank { stringResource(R.string.forum_anonymous) },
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
    }
}
