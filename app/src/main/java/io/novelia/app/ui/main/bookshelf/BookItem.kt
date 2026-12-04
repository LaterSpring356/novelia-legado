package io.novelia.app.ui.main.bookshelf

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.ui.config.bookshelfConfig.BookshelfConfig
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.card.TextCard
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.image.cover.BookshelfCover
import io.novelia.app.ui.widget.components.image.cover.CoilBookCover
import io.novelia.app.ui.widget.components.privacy.PrivateLockedCover
import io.novelia.app.ui.widget.components.privacy.PrivateMaskLine
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.utils.toTimeAgo

/**
 * 通用书架条目布局。列表外框对齐 Novelia（文库/网络）扁平样式：
 * 无 NormalCard 底色块，12/10 padding + 细分割线。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookshelfItem(
    isGrid: Boolean,
    gridStyle: Int, // 0: Standard, 1: Compact, 2: Cover Only
    isCompact: Boolean, // For List Mode
    immersive: Boolean = false,
    cover: @Composable (Modifier) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    titleEnd: @Composable (() -> Unit)? = null,
    subTitle: String? = null,
    desc: String? = null,
    descMaxLines: Int = 1,
    extra: @Composable (RowScope.() -> Unit)? = null,
    columnContent: @Composable (ColumnScope.() -> Unit)? = null,
    bottomContent: @Composable (() -> Unit)? = null,
    titleSmallFont: Boolean = false,
    titleCenter: Boolean = true,
    titleMaxLines: Int = 2,
    coverShadow: Boolean = false,
    titleColor: Color? = null,
    descAnnotated: AnnotatedString? = null,
    /** 锁定态文本掩码：所有文本槽换成占位条，绝不渲染真实字符串（上游 7b1e90e02a） */
    maskText: Boolean = false,
    /** null = 铺满列宽（封面尺寸随列数变化）；非 null = 固定宽度。 */
    coverWidth: Int? = 84,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val gridShape = if (immersive) RectangleShape else RoundedCornerShape(4.dp)
    val coverWidthModifier = if (coverWidth != null && !immersive) {
        Modifier.width(coverWidth.dp)
    } else {
        Modifier.fillMaxWidth()
    }
    if (isGrid) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(gridShape)
                .then(
                    if (isSelected) {
                        Modifier.background(LegadoTheme.colorScheme.secondaryContainer)
                    } else {
                        Modifier
                    }
                )
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.Center)
                    .then(coverWidthModifier)
            ) {

                Box(
                    modifier = Modifier
                        .padding(if (immersive) 0.dp else 4.dp)
                        .fillMaxWidth()
                        .aspectRatio(5f / 7f)
                        .then(
                            if (coverShadow) Modifier.shadow(4.dp, gridShape) else Modifier
                        )
                        .clip(gridShape)
                ) {
                    cover(Modifier.fillMaxSize())
                    if (gridStyle == 1) {
                        AppText(
                            text = title,
                            style = (if (titleSmallFont) LegadoTheme.typography.labelSmall else LegadoTheme.typography.labelMedium).copy(
                                color = Color.White,
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.5f),
                                    blurRadius = 4f
                                )
                            ),
                            textAlign = if (titleCenter) TextAlign.Center else TextAlign.Start,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.7f)
                                        )
                                    )
                                )
                                .padding(all = 4.dp)
                        )
                    }
                }

                if (gridStyle == 0) {
                    if (maskText) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PrivateMaskLine(widthFraction = 0.85f)
                            PrivateMaskLine(widthFraction = 0.55f, thickness = 9.dp)
                        }
                    } else {
                        AppText(
                            text = title,
                            style = if (titleSmallFont) LegadoTheme.typography.labelSmall else LegadoTheme.typography.labelMedium,
                            maxLines = titleMaxLines,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = if (titleCenter) TextAlign.Center else TextAlign.Start,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                        )
                    }
                }
            }
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(
                            color = LegadoTheme.colorScheme.primary,
                            shape = RoundedCornerShape(50),
                        )
                        .padding(3.dp),
                ) {
                    AppIcon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = LegadoTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    } else {
        val titleStyle = if (titleSmallFont) {
            LegadoTheme.typography.titleSmall
        } else {
            LegadoTheme.typography.titleMedium
        }
        Box(modifier = modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isSelected) {
                            Modifier.background(LegadoTheme.colorScheme.secondaryContainer)
                        } else {
                            Modifier
                        }
                    )
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongClick,
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = coverWidthModifier
                        .aspectRatio(5f / 7f)
                        .then(
                            if (coverShadow) {
                                Modifier.shadow(4.dp, RoundedCornerShape(4.dp))
                            } else {
                                Modifier
                            }
                        )
                        .clip(RoundedCornerShape(4.dp))
                ) {
                    cover(Modifier.fillMaxSize())
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (maskText) {
                        PrivateMaskLine(widthFraction = 0.75f)
                        PrivateMaskLine(widthFraction = 0.45f, thickness = 9.dp)
                        if (!isCompact) {
                            PrivateMaskLine(widthFraction = 0.9f, thickness = 8.dp)
                        }
                    } else {
                    Row(verticalAlignment = Alignment.Top) {
                        AppText(
                            text = title,
                            style = if (titleColor != null) {
                                titleStyle.copy(color = titleColor)
                            } else {
                                titleStyle
                            },
                            maxLines = titleMaxLines.coerceAtLeast(1),
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        titleEnd?.let {
                            Box(modifier = Modifier.padding(start = 4.dp)) {
                                it.invoke()
                            }
                        }
                    }
                    subTitle?.let {
                        AppText(
                            text = it,
                            style = LegadoTheme.typography.bodyMedium,
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!isCompact) {
                        if (descAnnotated != null) {
                            AppText(
                                text = descAnnotated,
                                style = LegadoTheme.typography.labelSmall,
                                color = LegadoTheme.colorScheme.onSurfaceVariant,
                                maxLines = descMaxLines,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            desc?.let {
                                AppText(
                                    text = it,
                                    style = LegadoTheme.typography.labelSmall,
                                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                                    maxLines = descMaxLines,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    extra?.let {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            content = it,
                        )
                    }
                    columnContent?.invoke(this)
                    bottomContent?.invoke()
                    }
                }
            }
            if (BookshelfConfig.bookshelfShowDivider) {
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
                        .background(
                            color = LegadoTheme.colorScheme.primary,
                            shape = RoundedCornerShape(50),
                        )
                        .padding(3.dp),
                ) {
                    AppIcon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = LegadoTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun BookGroupCover(
    books: List<BookUiItem>,
    coverPath: String? = null,
    leftBottomText: String? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(5f / 7f)
            .clip(RoundedCornerShape(4.dp))
    ) {
        if (!coverPath.isNullOrBlank()) {
            CoilBookCover(
                name = null,
                author = null,
                path = coverPath,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.run {
                    if (BookshelfConfig.bookshelfCoverShadow) {
                        background(LegadoTheme.colorScheme.surface)
                    } else {
                        this
                    }
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 1.dp),
                ) {
                    Row(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(1.dp)
                        ) {
                            books.getOrNull(0)?.book?.let {
                                CoilBookCover(
                                    name = it.name,
                                    author = it.author,
                                    path = it.getDisplayCover(),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(1.dp)
                        ) {
                            books.getOrNull(1)?.book?.let {
                                CoilBookCover(
                                    name = it.name,
                                    author = it.author,
                                    path = it.getDisplayCover(),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    Row(modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(1.dp)
                        ) {
                            books.getOrNull(2)?.book?.let {
                                CoilBookCover(
                                    name = it.name,
                                    author = it.author,
                                    path = it.getDisplayCover(),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(1.dp)
                        ) {
                            books.getOrNull(3)?.book?.let {
                                CoilBookCover(
                                    name = it.name,
                                    author = it.author,
                                    path = it.getDisplayCover(),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!leftBottomText.isNullOrEmpty()) {
            TextCard(
                text = leftBottomText,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(2.dp),
                cornerRadius = 4.dp,
                horizontalPadding = 4.dp,
                verticalPadding = 0.dp
            )
        }
    }
}

@Composable
fun BookGroupItemGrid(
    group: BookGroupUi,
    previewBooks: List<BookUiItem>,
    countText: String? = null,
    gridStyle: Int = 0,
    titleSmallFont: Boolean = false,
    titleCenter: Boolean = true,
    titleMaxLines: Int = 2,
    coverShadow: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    BookshelfItem(
        isGrid = true,
        gridStyle = gridStyle,
        isCompact = false,
        cover = {
            BookGroupCover(
                books = previewBooks,
                coverPath = group.cover,
                leftBottomText = countText,
                modifier = it
            )
        },
        title = group.groupName,
        modifier = modifier,
        titleSmallFont = titleSmallFont,
        titleCenter = titleCenter,
        titleMaxLines = titleMaxLines,
        coverShadow = coverShadow,
        coverWidth = BookshelfConfig.bookshelfGridCoverWidthOrNull,
        onClick = onClick,
        onLongClick = onLongClick
    )
}

@Composable
fun BookGroupItemList(
    group: BookGroupUi,
    previewBooks: List<BookUiItem>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    countText: String? = null,
    isCompact: Boolean = false,
    titleSmallFont: Boolean = false,
    titleCenter: Boolean = true,
    titleMaxLines: Int = 2,
    coverShadow: Boolean = false,
    showCoverPreview: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onBookClick: ((BookShelfItem) -> Unit)? = null
) {
    if (!showCoverPreview) {
        BookGroupItemTextOnly(
            group = group,
            previewBooks = previewBooks,
            onClick = onClick,
            modifier = modifier,
            countText = countText,
            onLongClick = onLongClick,
        )
        return
    }
    if (BookshelfConfig.bookshelfGroupListStyle == 2) {
        BookGroupItemHorizontalCovers(
            group = group,
            previewBooks = previewBooks,
            onClick = onClick,
            modifier = modifier,
            countText = countText,
            onLongClick = onLongClick,
            onBookClick = onBookClick
        )
        return
    }
    val firstBookName = previewBooks.firstOrNull()?.book?.name
    val descAnnotated = if (firstBookName != null) {
        buildAnnotatedString {
            append(stringResource(R.string.recently_read))
            withStyle(SpanStyle(fontWeight = FontWeight.Medium)) {
                append(firstBookName)
            }
        }
    } else {
        null
    }
    BookshelfItem(
        isGrid = false,
        gridStyle = 0,
        isCompact = BookshelfConfig.bookshelfGroupListStyle == 1 || isCompact,
        cover = { BookGroupCover(books = previewBooks, coverPath = group.cover, modifier = it) },
        title = group.groupName,
        subTitle = countText,
        descAnnotated = descAnnotated,
        titleSmallFont = titleSmallFont,
        titleCenter = titleCenter,
        titleMaxLines = titleMaxLines,
        coverShadow = coverShadow,
        coverWidth = BookshelfConfig.bookshelfListCoverWidth,
        modifier = modifier,
        onClick = onClick,
        onLongClick = onLongClick
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookGroupItemTextOnly(
    group: BookGroupUi,
    previewBooks: List<BookUiItem>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    countText: String? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val firstBookName = previewBooks.firstOrNull()?.book?.name
    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = group.groupName,
                    style = LegadoTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (countText != null) {
                    AppText(
                        text = countText,
                        style = LegadoTheme.typography.labelSmall,
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppIcon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "",
                    tint = LegadoTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (firstBookName != null) {
                AppText(
                    text = buildAnnotatedString {
                        append(stringResource(R.string.recently_read))
                        withStyle(SpanStyle(fontWeight = FontWeight.Medium)) {
                            append(firstBookName)
                        }
                    },
                    style = LegadoTheme.typography.labelSmall,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (BookshelfConfig.bookshelfShowDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp),
                color = LegadoTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookGroupItemHorizontalCovers(
    group: BookGroupUi,
    previewBooks: List<BookUiItem>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    countText: String? = null,
    onLongClick: (() -> Unit)? = null,
    onBookClick: ((BookShelfItem) -> Unit)? = null
) {
    // 与书目列表同为 Novelia 扁平行，不用 NormalCard 底块
    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(
                    text = group.groupName,
                    style = LegadoTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (countText != null) {
                    AppText(
                        text = countText,
                        style = LegadoTheme.typography.labelSmall,
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppIcon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "",
                    tint = LegadoTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val coverCount = BookshelfConfig.bookshelfGroupCoverCount
                previewBooks.take(coverCount).forEach { bookUi ->
                    val book = bookUi.book
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(5f / 7f)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onBookClick?.invoke(book) },
                    ) {
                        CoilBookCover(
                            name = book.name,
                            author = book.author,
                            path = book.getDisplayCover(),
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                repeat(maxOf(0, coverCount - previewBooks.size)) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        if (BookshelfConfig.bookshelfShowDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp),
                color = LegadoTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun BookItem(
    bookUi: BookUiItem,
    layoutMode: Int,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    gridStyle: Int = 0,
    immersive: Boolean = false,
    isCompact: Boolean = false,
    isUpdating: Boolean = false,
    titleSmallFont: Boolean = false,
    titleCenter: Boolean = true,
    titleMaxLines: Int = 2,
    coverShadow: Boolean = false,
    isSearchMode: Boolean = false,
    searchKey: String = "",
    /** 私密书锁定态：封面强模糊 + 文本掩码，不渲染真实字符串（上游 7b1e90e02a） */
    isLocked: Boolean = false,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    sharedCoverKey: String? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val book = bookUi.book
    val unreadCount = book.getUnreadChapterNum()
    val unreadText = if (BookshelfConfig.showUnread && unreadCount > 0) unreadCount.toString() else null
    val showUpdateBadge = BookshelfConfig.showUnread && BookshelfConfig.showUnreadNew && book.isNew
    val bookTypeLabel = if (BookshelfConfig.showTip) {
        when {
            book.isAudio -> stringResource(R.string.audio)
            book.isImage -> stringResource(R.string.manga)
            // 暂时废弃：本地书链路停用，webFile 不再显示专属角标（存量书落入下方标签分支）
            book.isLocal -> stringResource(R.string.local)
            else -> stringResource(R.string.noval)
        }
    } else {
        null
    }
    val matchedSourceLabel = if (
        isSearchMode &&
        searchKey.isNotBlank() &&
        book.originName.contains(searchKey, ignoreCase = true)
    ) {
        book.originName
    } else {
        null
    }

    BookshelfItem(
        isGrid = layoutMode != 0,
        gridStyle = gridStyle,
        immersive = immersive,
        isCompact = isCompact,
        isSelected = isSelected,
        modifier = modifier,
        titleEnd = if (layoutMode == 0 && unreadText != null) {
            {
                TextCard(
                    text = unreadText,
                    icon = if (showUpdateBadge) Icons.Default.Update else null,
                    iconSize = 12.dp,
                    cornerRadius = 4.dp,
                    horizontalPadding = 4.dp,
                    verticalPadding = 0.dp
                )
            }
        } else null,
        cover = { coverModifier ->
            if (isLocked) {
                PrivateLockedCover(
                    name = null,
                    author = null,
                    path = book.getDisplayCover(),
                    sharedCoverKey = sharedCoverKey,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    modifier = coverModifier,
                )
            } else {
                BookshelfCover(
                    name = book.name,
                    author = book.author,
                    path = book.getDisplayCover(),
                    isUpdating = isUpdating,
                    modifier = coverModifier,
                    coverModifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(5f / 7f),
                    badgeText = if (layoutMode != 0) unreadText else null,
                    showBadgeDot = showUpdateBadge,
                    showPinned = book.isPinned,
                    leftBottomText = matchedSourceLabel ?: bookTypeLabel,
                    showLoadingPlaceholder = true,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    sharedCoverKey = sharedCoverKey,
                )
            }
        },
        maskText = isLocked,
        title = book.name,
        subTitle = if (layoutMode == 0 && isCompact) {
            stringResource(R.string.author_read, book.author, unreadCount)
        } else {
            book.author
        },
        desc = book.durChapterTitle ?: "",
        columnContent = if (!isLocked && layoutMode == 0 && !isCompact && BookshelfConfig.showBookIntro) {
            {
                val showCustomTags = BookshelfConfig.bookshelfShowCustomTags
                val showSourceTags = BookshelfConfig.bookshelfShowSourceTags
                val showWordCount = BookshelfConfig.bookshelfShowWordCount
                val kindList = remember(book, showCustomTags, showSourceTags, showWordCount) {
                    book.getDisplayTags(showCustomTags, showSourceTags, showWordCount)
                }
                val intro = book.intro?.takeIf { it.isNotBlank() }
                val customTagColors = if (ThemeConfig.enableCustomTagColors) ThemeConfig.getCustomTagColors() else emptyList()
                if (BookshelfConfig.bookshelfShowTag && kindList.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        kindList.forEachIndexed { index, label ->
                            val colorPair = if (customTagColors.isNotEmpty()) {
                                customTagColors[index % customTagColors.size]
                            } else {
                                null
                            }
                            TextCard(
                                text = label,
                                backgroundColor = if (colorPair != null && colorPair.bgColor != 0) Color(colorPair.bgColor) else LegadoTheme.colorScheme.surfaceContainerHigh,
                                contentColor = if (colorPair != null && colorPair.textColor != 0) Color(colorPair.textColor) else LegadoTheme.colorScheme.primary.copy(alpha = 0.8f),
                                cornerRadius = 4.dp,
                                horizontalPadding = 4.dp,
                                verticalPadding = 2.dp,
                                textStyle = LegadoTheme.typography.labelSmallEmphasized
                            )
                        }
                    }
                }
                if (BookshelfConfig.bookshelfShowIntro && intro != null) {
                    val maxLines = if (BookshelfConfig.bookshelfIntroMaxLines == 0) Int.MAX_VALUE else BookshelfConfig.bookshelfIntroMaxLines
                    AppText(
                        text = intro,
                        style = LegadoTheme.typography.bodySmall,
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                        maxLines = maxLines,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    )
                }
            }
        } else null,
        bottomContent = null,
        extra = if (!isLocked && layoutMode == 0 && !isCompact && BookshelfConfig.showBookIntro && BookshelfConfig.bookshelfShowLatestChapter) {
            {
                if (BookshelfConfig.showLastUpdateTime && !book.isLocal) {
                    AppText(
                        text = book.latestChapterTime.toTimeAgo(),
                        style = LegadoTheme.typography.labelSmallEmphasized,
                        color = LegadoTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }
                AppText(
                    text = book.latestChapterTitle ?: "",
                    style = LegadoTheme.typography.labelSmallEmphasized,
                    color = LegadoTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        } else null,
        titleSmallFont = titleSmallFont,
        titleCenter = titleCenter,
        titleMaxLines = titleMaxLines,
        coverShadow = coverShadow,
        coverWidth = if (layoutMode == 0) {
            BookshelfConfig.bookshelfListCoverWidth
        } else if (immersive) {
            null
        } else {
            BookshelfConfig.bookshelfGridCoverWidthOrNull
        },
        onClick = onClick,
        onLongClick = onLongClick
    )
}

