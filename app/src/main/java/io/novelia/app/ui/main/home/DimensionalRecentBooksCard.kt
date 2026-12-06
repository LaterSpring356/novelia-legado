// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.main.home

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.rememberImageSeedColor
import io.novelia.app.ui.widget.components.card.GlassCard
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.image.cover.BookshelfCover
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.ui.widget.components.image.cover.TypographicBookCover
import io.novelia.app.ui.widget.components.text.AppText
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import kotlin.math.abs

/**
 * 首页最近阅读的立体轮播。左侧/右侧封面按页偏移做透视缩放，当前封面使用封面主色作为
 * 进度强调色；没有可用封面时仍保持同一布局，只回落到主题主色。
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun DimensionalRecentBooksCard(
    books: ImmutableList<HomeRecentBookUi>,
    onBookClick: (HomeRecentBookUi) -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    modifier: Modifier = Modifier,
    sharedCoverKeyPrefix: String = "home_recent_",
) {
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppIcon(
                    imageVector = Icons.Default.Book,
                    contentDescription = null,
                    tint = LegadoTheme.colorScheme.primary,
                )
                AppText(
                    text = stringResource(R.string.home_recent_reading),
                    style = LegadoTheme.typography.titleMediumEmphasized,
                )
            }

            if (books.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppText(
                        text = stringResource(R.string.home_no_recent_reading),
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val pagerState = rememberPagerState(pageCount = { books.size })
                val scope = rememberCoroutineScope()
                val selectedBook = books[pagerState.currentPage.coerceIn(0, books.lastIndex)]
                val imageLoader = koinInject<ImageLoader>()
                val seedColor = rememberImageSeedColor(
                    imageLoader = imageLoader,
                    data = selectedBook.displayCoverPath(),
                    requestKey = selectedBook.bookUrl,
                )
                val accentColor = seedColor ?: LegadoTheme.colorScheme.primary

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 46.dp),
                    pageSpacing = 4.dp,
                ) { page ->
                    val offset = (page - pagerState.currentPage) +
                        pagerState.currentPageOffsetFraction
                    val distance = abs(offset).coerceAtMost(2f)
                    val scale = 1f - distance * 0.14f
                    val book = books[page]
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val coverModifier = Modifier
                            .width(116.dp)
                            .aspectRatio(5f / 7f)
                            .graphicsLayer {
                                rotationY = offset * 30f
                                scaleX = scale
                                scaleY = scale
                                alpha = 1f - distance * 0.18f
                                cameraDistance = 16f * density
                            }
                            .clickable {
                                if (page == pagerState.currentPage) {
                                    onBookClick(book)
                                } else {
                                    scope.launch { pagerState.animateScrollToPage(page) }
                                }
                            }
                        val coverPath = book.displayCoverPath()
                        if (coverPath == null) {
                            TypographicBookCover(
                                title = book.name,
                                author = book.author,
                                badge = book.coverBadge(),
                                modifier = coverModifier,
                                accentColor = if (page == pagerState.currentPage) {
                                    accentColor
                                } else {
                                    LegadoTheme.colorScheme.primary
                                },
                            )
                        } else {
                            BookshelfCover(
                                name = book.name,
                                author = book.author,
                                path = coverPath,
                                sourceOrigin = book.origin,
                                modifier = coverModifier,
                                coverModifier = Modifier.fillMaxSize(),
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                sharedCoverKey = book.bookUrl?.let { "$sharedCoverKeyPrefix$it" },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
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
                        AppIcon(
                            imageVector = Icons.Default.ChevronLeft,
                            contentDescription = stringResource(R.string.previous_chapter),
                            tint = LegadoTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        AppText(
                            text = selectedBook.name,
                            style = LegadoTheme.typography.titleMediumEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        AppText(
                            text = selectedBook.author.ifBlank { "" },
                            style = LegadoTheme.typography.bodySmall,
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val chapter = selectedBook.chapterTitle?.takeIf { it.isNotBlank() }
                        if (chapter != null) {
                            AppText(
                                text = chapter,
                                style = LegadoTheme.typography.bodySmall,
                                color = LegadoTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(accentColor, accentColor.copy(alpha = 0.08f))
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
                        AppIcon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = stringResource(R.string.next_chapter),
                            tint = LegadoTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun HomeRecentBookUi.coverBadge(): String = when (origin) {
    NoveliaBookMirror.ORIGIN_WENKU,
    NoveliaBookMirror.ORIGIN_WENKU_VOLUME,
    -> "文 库"
    NoveliaBookMirror.ORIGIN_WEB -> "网 络"
    else -> "书 架"
}
