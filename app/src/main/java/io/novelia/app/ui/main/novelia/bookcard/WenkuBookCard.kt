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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.ui.config.bookshelfConfig.BookshelfConfig
import io.novelia.app.ui.config.coverConfig.CoverConfig
import io.novelia.app.ui.widget.components.image.cover.DefaultCoverAspectRatio
import io.novelia.app.ui.widget.components.image.cover.boundedCoverAspectRatio
import io.novelia.app.ui.widget.components.image.cover.rememberCoverAspectRatio
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.image.cover.CoilBookCover
import io.novelia.app.ui.widget.components.text.AppText

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun WenkuBookCard(
    item: WenkuBookCardUi,
    isGrid: Boolean,
    modifier: Modifier = Modifier,
    titleMaxLines: Int = BookshelfConfig.bookshelfTitleMaxLines,
    gridStyle: Int = 0,
    titleSmallFont: Boolean = BookshelfConfig.bookshelfTitleSmallFont,
    coverShadow: Boolean = BookshelfConfig.bookshelfCoverShadow,
    showDivider: Boolean = BookshelfConfig.bookshelfShowDivider,
    listCoverWidth: Int = BookshelfConfig.bookshelfListCoverWidth,
    gridCoverWidth: Int? = BookshelfConfig.bookshelfGridCoverWidth,
    immersive: Boolean = false,
    adaptCoverAspectRatio: Boolean = true,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    sharedCoverKey: String? = null,
    showPinned: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    if (isGrid) {
        WenkuGridCard(
            item = item,
            modifier = modifier,
            titleMaxLines = titleMaxLines,
            titleSmallFont = titleSmallFont,
            gridStyle = gridStyle,
            coverShadow = coverShadow,
            coverWidth = gridCoverWidth,
            immersive = immersive,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            sharedCoverKey = sharedCoverKey,
            showPinned = showPinned,
            isSelected = isSelected,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        WenkuListCard(
            item = item,
            modifier = modifier,
            titleMaxLines = titleMaxLines,
            titleSmallFont = titleSmallFont,
            coverShadow = coverShadow,
            showDivider = showDivider,
            coverWidth = listCoverWidth,
            adaptCoverAspectRatio = adaptCoverAspectRatio,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope,
            sharedCoverKey = sharedCoverKey,
            showPinned = showPinned,
            isSelected = isSelected,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun WenkuGridCard(
    item: WenkuBookCardUi,
    modifier: Modifier,
    titleMaxLines: Int,
    titleSmallFont: Boolean,
    gridStyle: Int,
    coverShadow: Boolean,
    coverWidth: Int?,
    immersive: Boolean,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    sharedCoverKey: String?,
    showPinned: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val cardShape = if (immersive) RectangleShape else RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(if (immersive) 0.dp else 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = if (coverWidth != null && !immersive) {
                Modifier.width(coverWidth.dp)
            } else {
                Modifier.fillMaxWidth()
            }
        ) {
            Box {
                WenkuCover(
                    coverUrl = item.coverUrl,
                    title = item.gridTitle.ifBlank { item.titlePrimary },
                    coverShadow = coverShadow,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    sharedCoverKey = sharedCoverKey,
                    modifier = Modifier.fillMaxWidth(),
                    immersive = immersive,
                )
                if (item.isFavorite) {
                    NoveliaFavoriteBadge(Modifier.align(Alignment.BottomStart).padding(4.dp))
                }
                if (showPinned) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = null,
                        tint = LegadoTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                            .size(14.dp),
                    )
                }
                if (gridStyle == 1) {
                    AppText(
                        text = item.gridTitle,
                        style = (if (titleSmallFont) {
                            LegadoTheme.typography.labelSmall
                        } else {
                            LegadoTheme.typography.labelMedium
                        }).copy(
                            color = Color.White,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.5f),
                                blurRadius = 4f,
                            ),
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = titleMaxLines.coerceAtLeast(1),
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.7f),
                                    )
                                )
                            )
                            .padding(4.dp),
                    )
                }
            }
            if (gridStyle == 0) {
                AppText(
                    text = item.gridTitle,
                    style = if (titleSmallFont) {
                        LegadoTheme.typography.labelSmall
                    } else {
                        LegadoTheme.typography.labelMedium
                    },
                    maxLines = titleMaxLines.coerceAtLeast(1),
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                )
                if (item.tagParts.isNotEmpty()) {
                    BookCardTags(item.tagParts)
                }
                NoveliaTranslationStatus(item.translation, wenku = true)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun WenkuListCard(
    item: WenkuBookCardUi,
    modifier: Modifier,
    titleMaxLines: Int,
    titleSmallFont: Boolean,
    coverShadow: Boolean,
    showDivider: Boolean,
    coverWidth: Int,
    adaptCoverAspectRatio: Boolean,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    sharedCoverKey: String?,
    showPinned: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val titleStyle = if (titleSmallFont) {
        LegadoTheme.typography.titleSmall
    } else {
        LegadoTheme.typography.titleMedium
    }
    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(modifier = Modifier.width(coverWidth.dp)) {
                    WenkuCover(
                        coverUrl = item.coverUrl,
                        title = item.titlePrimary.ifBlank { item.gridTitle },
                        adaptCoverAspectRatio = adaptCoverAspectRatio,
                        coverShadow = coverShadow,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        sharedCoverKey = sharedCoverKey,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (item.isFavorite) {
                    NoveliaFavoriteBadge(Modifier.align(Alignment.BottomStart).padding(4.dp))
                }
                if (showPinned) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = LegadoTheme.colorScheme.primary,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(4.dp)
                                .size(14.dp),
                        )
                    }
                }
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
                    if (item.tagParts.isNotEmpty()) {
                        BookCardTags(item.tagParts)
                    }
                    NoveliaTranslationStatus(item.translation, wenku = true)
                    if (!item.progressLine.isNullOrEmpty()) {
                        AppText(
                            text = item.progressLine,
                            style = LegadoTheme.typography.labelSmall,
                            color = LegadoTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (showDivider) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    color = LegadoTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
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
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun WenkuCover(
    coverUrl: String?,
    title: String,
    coverShadow: Boolean,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    sharedCoverKey: String?,
    modifier: Modifier = Modifier,
    adaptCoverAspectRatio: Boolean = false,
    immersive: Boolean = false,
) {
    val shape = if (immersive) RectangleShape else RoundedCornerShape(4.dp)
    val adapt = adaptCoverAspectRatio && !CoverConfig.restrictCoverRatio && !CoverConfig.useDefaultCover
    val ratio = rememberCoverAspectRatio(coverUrl, adapt)
    CoilBookCover(
        name = title,
        author = null,
        path = coverUrl,
        radius = if (immersive) 0.dp else 4.dp,
        // CDN absolute URL; Novelia origin is not a book source (would thrash SourceHelp miss).
        sourceOrigin = null,
        modifier = modifier.then(
            if (coverShadow) Modifier.shadow(4.dp, shape) else Modifier
        ),
        // 未加载完：CoilBookCover 自带 surface + 书图标 + 书名叠字占位（封面级骨架）。
        showLoadingPlaceholder = true,
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        sharedCoverKey = sharedCoverKey,
        aspectRatio = if (adapt) boundedCoverAspectRatio(ratio.floatValue) else DefaultCoverAspectRatio,
        onImageAspectRatio = if (adapt) { value -> ratio.floatValue = value } else null,
    )
}

