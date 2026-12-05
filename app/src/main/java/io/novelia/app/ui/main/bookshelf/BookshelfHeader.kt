// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.main.bookshelf

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import io.novelia.app.R
import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.ui.config.bookshelfConfig.BookshelfHeaderStyle
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.rememberImageSeedColor
import io.novelia.app.ui.widget.components.image.cover.BookshelfCover
import io.novelia.app.ui.widget.components.image.cover.TypographicBookCover
import io.novelia.app.ui.widget.components.text.AppText
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import kotlin.math.abs

private const val HeaderBookLimit = 8

/** 书架顶部展示：循环立体书架或斜列封面。默认 Hidden 不占用内容空间。 */
@Composable
fun BookshelfHeader(
    style: BookshelfHeaderStyle,
    books: List<BookShelfItem>,
    onOpen: (BookShelfItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (style == BookshelfHeaderStyle.Hidden || books.isEmpty()) return
    val headerBooks = books.take(HeaderBookLimit)
    when (style) {
        BookshelfHeaderStyle.Hidden -> Unit
        BookshelfHeaderStyle.Dimensional -> DimensionalBookshelfHeader(
            books = headerBooks,
            onOpen = onOpen,
            modifier = modifier,
        )
        BookshelfHeaderStyle.Diagonal -> DiagonalBookshelfHeader(
            books = headerBooks,
            onOpen = onOpen,
            modifier = modifier,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DimensionalBookshelfHeader(
    books: List<BookShelfItem>,
    onOpen: (BookShelfItem) -> Unit,
    modifier: Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { books.size })
    val selected = books[pagerState.currentPage.coerceIn(0, books.lastIndex)]
    val imageLoader = koinInject<ImageLoader>()
    val seedColor = rememberImageSeedColor(
        imageLoader = imageLoader,
        data = selected.getDisplayCover(),
        requestKey = selected.bookUrl,
    )
    val accent = seedColor ?: LegadoTheme.colorScheme.primary
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 54.dp),
            pageSpacing = 4.dp,
        ) { page ->
            val offset = (page - pagerState.currentPage) + pagerState.currentPageOffsetFraction
            val distance = abs(offset).coerceAtMost(2f)
            val scale = 1f - distance * 0.14f
            val item = books[page]
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                BookshelfItemCover(
                    item = item,
                    modifier = Modifier
                        .width(104.dp)
                        .height(146.dp)
                        .graphicsLayer {
                            rotationY = offset * 30f
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - distance * 0.18f
                            cameraDistance = 16f * density
                        }
                        .clickable {
                            if (page == pagerState.currentPage) {
                                onOpen(item)
                            } else {
                                scope.launch { pagerState.animateScrollToPage(page) }
                            }
                        },
                    accentColor = if (page == pagerState.currentPage) accent else LegadoTheme.colorScheme.primary,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    scope.launch {
                        pagerState.animateScrollToPage(
                            (pagerState.currentPage - 1).coerceAtLeast(0)
                        )
                    }
                },
                enabled = pagerState.currentPage > 0,
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Default.ChevronLeft,
                    contentDescription = stringResource(R.string.previous_chapter),
                    tint = LegadoTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                AppText(
                    text = selected.name,
                    style = LegadoTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val chapter = selected.durChapterTitle?.takeIf { it.isNotBlank() }
                if (chapter != null) {
                    AppText(
                        text = chapter,
                        style = LegadoTheme.typography.bodySmall,
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(accent, accent.copy(alpha = 0.06f))
                            )
                        )
                )
            }
            IconButton(
                onClick = {
                    scope.launch {
                        pagerState.animateScrollToPage(
                            (pagerState.currentPage + 1).coerceAtMost(books.lastIndex)
                        )
                    }
                },
                enabled = pagerState.currentPage < books.lastIndex,
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = stringResource(R.string.next_chapter),
                    tint = LegadoTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DiagonalBookshelfHeader(
    books: List<BookShelfItem>,
    onOpen: (BookShelfItem) -> Unit,
    modifier: Modifier,
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .height(154.dp),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(books, key = { _, item -> item.bookUrl }) { index, item ->
            val wave = (index % 4 - 1).toFloat()
            BookshelfItemCover(
                item = item,
                modifier = Modifier
                    .width(76.dp)
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = wave * 6.dp.toPx()
                        rotationZ = wave * 2.8f
                    }
                    .clickable { onOpen(item) },
                accentColor = LegadoTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun BookshelfItemCover(
    item: BookShelfItem,
    modifier: Modifier,
    accentColor: androidx.compose.ui.graphics.Color,
) {
    val coverPath = item.getDisplayCover()
    if (coverPath == null) {
        TypographicBookCover(
            title = item.name,
            author = item.author,
            badge = item.coverBadge(),
            modifier = modifier,
            accentColor = accentColor,
        )
    } else {
        BookshelfCover(
            name = item.name,
            author = item.author,
            path = coverPath,
            sourceOrigin = item.origin,
            modifier = modifier,
            coverModifier = Modifier.fillMaxSize(),
        )
    }
}

private fun BookShelfItem.coverBadge(): String = when (origin) {
    NoveliaBookMirror.ORIGIN_WENKU,
    NoveliaBookMirror.ORIGIN_WENKU_VOLUME,
    -> "文 库"
    NoveliaBookMirror.ORIGIN_WEB -> "网 络"
    else -> "书 架"
}
