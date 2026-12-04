package io.novelia.app.ui.main.novelia.bookcard

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import kotlinx.collections.immutable.ImmutableList
import io.novelia.app.ui.config.bookshelfConfig.BookshelfConfig
import io.novelia.app.ui.main.webBookSharedBounds
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.text.AppText

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun WebBookCard(
    item: WebBookCardUi,
    modifier: Modifier = Modifier,
    titleMaxLines: Int = BookshelfConfig.bookshelfTitleMaxLines,
    titleSmallFont: Boolean = BookshelfConfig.bookshelfTitleSmallFont,
    showDivider: Boolean = BookshelfConfig.bookshelfShowDivider,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    /** Container morph peer to detail body (wenku-level shared transition without cover). */
    sharedCardKey: String? = null,
    showPinned: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val titleStyle = if (titleSmallFont) {
        LegadoTheme.typography.titleSmall
    } else {
        LegadoTheme.typography.titleMedium
    }
    val sharedModifier = with(sharedTransitionScope) {
        if (this != null && animatedVisibilityScope != null && sharedCardKey != null) {
            webBookSharedBounds(
                animatedVisibilityScope = animatedVisibilityScope,
                key = sharedCardKey,
            )
        } else {
            Modifier
        }
    }
    val useCouiCardSpacing = LegadoTheme.composeEngine == ComposeEngine.Coui
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = if (useCouiCardSpacing) 8.dp else 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(sharedModifier)
                .clip(RoundedCornerShape(12.dp))
            .background(LegadoTheme.colorScheme.surface)
            .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (item.titlePrimary.isNotEmpty() || showPinned) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (item.titlePrimary.isNotEmpty()) {
                            AppText(
                                text = item.titlePrimary,
                                style = titleStyle,
                                maxLines = titleMaxLines.coerceAtLeast(1),
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!item.titleSecondary.isNullOrEmpty()) {
                            AppText(
                                text = item.titleSecondary,
                                style = LegadoTheme.typography.bodyMedium,
                                color = LegadoTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (item.isFavorite) {
                        NoveliaFavoriteBadge()
                    }
                    if (showPinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = LegadoTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            } else if (!item.titleSecondary.isNullOrEmpty()) {
                AppText(
                    text = item.titleSecondary,
                    style = LegadoTheme.typography.bodyMedium,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.tagParts.isNotEmpty()) {
                BookCardTags(item.tagParts)
            }
            if (item.metaLine.isNotEmpty()) {
                AppText(
                    text = item.metaLine,
                    style = LegadoTheme.typography.labelSmall,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.progressLine != null) {
                AppText(
                    text = item.progressLine,
                    style = LegadoTheme.typography.labelSmall,
                    color = LegadoTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            NoveliaTranslationStatus(item.translation)
            item.totalCharacters?.let { count ->
                AppText(
                    text = stringResource(R.string.novelia_original_word_count, count),
                    style = LegadoTheme.typography.labelSmall,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .background(LegadoTheme.colorScheme.primary, RoundedCornerShape(50))
                    .padding(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = LegadoTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        // COUI separates rounded cards by space, not a line beneath an overlapping card surface.
        if (showDivider && !useCouiCardSpacing) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp),
                color = LegadoTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            )
        }
    }
}

@Composable
internal fun BookCardTags(parts: ImmutableList<WebBookCardTagPart>, maxLines: Int = 2) {
    val attentionColor = LegadoTheme.colorScheme.error.copy(alpha = 0.72f)
    val tagsAnnotated = remember(parts, attentionColor) {
        buildAnnotatedString {
            parts.forEachIndexed { index, part ->
                if (index > 0) append(" / ")
                when {
                    part.isAttention -> withStyle(
                        SpanStyle(
                            color = attentionColor,
                            fontWeight = FontWeight.Medium,
                        ),
                    ) {
                        append(part.text)
                    }
                    part.isStatus -> withStyle(
                        SpanStyle(fontWeight = FontWeight.Bold),
                    ) {
                        append(part.text)
                    }
                    else -> append(part.text)
                }
            }
        }
    }
    AppText(
        text = tagsAnnotated,
        style = LegadoTheme.typography.labelMedium,
        color = LegadoTheme.colorScheme.onSurfaceVariant,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}
