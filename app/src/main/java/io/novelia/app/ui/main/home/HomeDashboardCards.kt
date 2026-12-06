package io.novelia.app.ui.main.home

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Book
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.model.HomeDailyReadTime
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.card.GlassCard
import io.novelia.app.ui.widget.components.card.TextCard
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.image.cover.BookshelfCover
import io.novelia.app.ui.widget.components.text.AppText
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun StatisticCard(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    value: String,
    unit: String,
    onClick: () -> Unit,
) {
    GlassCard(
        modifier = modifier,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    top = 10.dp,
                    end = 16.dp,
                    bottom = 8.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIcon(
                imageVector = icon,
                contentDescription = null,
                tint = LegadoTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column {
                AppText(
                    text = title,
                    style = LegadoTheme.typography.bodySmall,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                )
                Row {
                    AppText(
                        text = value,
                        style = LegadoTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        modifier = Modifier
                            .alignBy(FirstBaseline)
                            .basicMarquee(),
                    )
                    AppText(
                        text = unit,
                        style = LegadoTheme.typography.bodySmall,
                        color = LegadoTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .alignBy(FirstBaseline)
                            .padding(start = 2.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun RecentBookCard(
    book: HomeRecentBookUi?,
    onClick: () -> Unit,
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    showHeader: Boolean = true,
    sharedCoverKeyPrefix: String = "home_recent_",
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = if (book != null) onClick else null,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
        ) {
            book?.chapterProgress?.let { progress ->
                RecentReadingProgress(
                    progress = progress,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                )
            }

            Column(
                modifier = Modifier.padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = 14.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showHeader) {
                    Row(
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
                }

                if (book == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(96.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        AppText(
                            text = stringResource(R.string.home_no_recent_reading),
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val coverPath = book.displayCoverPath()
                        if (coverPath != null) {
                            BookshelfCover(
                                name = book.name,
                                author = book.author,
                                path = coverPath,
                                sourceOrigin = null,
                                modifier = Modifier
                                    .width(56.dp)
                                    .aspectRatio(5f / 7f),
                                coverModifier = Modifier.fillMaxSize(),
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                sharedCoverKey = book.bookUrl?.let { "$sharedCoverKeyPrefix$it" },
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            AppText(
                                text = book.name,
                                style = LegadoTheme.typography.titleMediumEmphasized,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            AppText(
                                text = book.author,
                                style = LegadoTheme.typography.bodySmall,
                                color = LegadoTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val chapterTitle = book.chapterTitle?.takeIf { it.isNotBlank() }
                            if (chapterTitle != null || book.chapterProgress != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    chapterTitle?.let { chapter ->
                                        AppText(
                                            text = chapter,
                                            modifier = Modifier
                                                .weight(1f)
                                                .basicMarquee(),
                                            style = LegadoTheme.typography.bodySmall,
                                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Clip,
                                        )
                                    } ?: Spacer(modifier = Modifier.weight(1f))
                                    book.chapterProgress?.let { progress ->
                                        val percent = remember(progress) {
                                            (progress * 100f)
                                                .roundToInt()
                                                .coerceIn(0, 100)
                                        }
                                        TextCard(
                                            text = "$percent%",
                                            backgroundColor = LegadoTheme.colorScheme.secondaryContainer,
                                            contentColor = LegadoTheme.colorScheme.onSecondaryContainer,
                                            cornerRadius = 6.dp,
                                            horizontalPadding = 6.dp,
                                            verticalPadding = 2.dp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentReadingProgress(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        label = "RecentReadingProgress",
    )
    val progressColor = LegadoTheme.colorScheme.primary
    val trackColor = LegadoTheme.colorScheme.onSurface.copy(alpha = 0.10f)

    Canvas(
        modifier = modifier.height(48.dp),
    ) {
        val progressWidth = size.width * animatedProgress
        val barHeight = 3.dp.toPx()
        val glowHeight = size.height - barHeight
        val stripHeight = 1.dp.toPx().coerceAtLeast(1f)
        val maxDiffusion = 48.dp.toPx()

        if (progressWidth > 0f) {
            var y = 0f
            while (y < glowHeight) {
                val distanceFromTop = (y / glowHeight).coerceIn(0f, 1f)
                val alpha = 0.18f * distanceFromTop * distanceFromTop
                val diffusion = maxDiffusion * (1f - distanceFromTop)
                val fadeStart = (progressWidth - diffusion * 0.15f)
                    .coerceAtLeast(0f)
                val fadeEnd = (progressWidth + diffusion)
                    .coerceAtMost(size.width)
                val height = stripHeight.coerceAtMost(glowHeight - y)

                if (alpha > 0.001f && fadeEnd > fadeStart) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                progressColor.copy(alpha = alpha),
                                progressColor.copy(alpha = 0f),
                            ),
                            startX = fadeStart,
                            endX = fadeEnd,
                        ),
                        topLeft = Offset(0f, y),
                        size = Size(fadeEnd, height),
                    )
                }
                y += stripHeight
            }
        }
        drawRect(
            color = trackColor,
            topLeft = Offset(0f, size.height - barHeight),
            size = Size(size.width, barHeight),
        )
        drawRect(
            color = progressColor,
            topLeft = Offset(0f, size.height - barHeight),
            size = Size(progressWidth, barHeight),
        )
    }
}

@Composable
fun WeeklyReadTimeCard(
    days: List<HomeDailyReadTime>,
    onClick: () -> Unit,
) {
    val maxTime = remember(days) {
        days.maxOfOrNull { it.readTimeMillis }?.coerceAtLeast(1L) ?: 1L
    }
    val todayDate = days.lastOrNull()?.date
    val totalHours = days.sumOf { it.readTimeMillis } / 3_600_000.0

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppIcon(
                    imageVector = Icons.Default.BarChart,
                    contentDescription = null,
                    tint = LegadoTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                AppText(
                    text = stringResource(R.string.home_weekly_reading),
                    style = LegadoTheme.typography.titleMediumEmphasized,
                    modifier = Modifier.weight(1f),
                )
                AppText(
                    text = stringResource(
                        R.string.home_weekly_total,
                        totalHours,
                        stringResource(R.string.unit_hours),
                    ),
                    style = LegadoTheme.typography.bodySmall,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                days.forEach { day ->
                    val isToday = day.date == todayDate
                    val heightFactor = (day.readTimeMillis.toFloat() / maxTime)
                        .coerceIn(0f, 1f)
                        .coerceAtLeast(0.06f)
                    val barColor = when {
                        day.readTimeMillis > 0L || isToday -> LegadoTheme.colorScheme.primary
                        else -> LegadoTheme.colorScheme.surfaceVariant
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.45f)
                                    .fillMaxHeight(heightFactor)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(barColor),
                            )
                        }
                        AppText(
                            text = weekdayLabel(day.date),
                            style = LegadoTheme.typography.labelSmall,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (isToday) {
                                LegadoTheme.colorScheme.primary
                            } else {
                                LegadoTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun weekdayLabel(date: String): String {
    val dayOfWeek = remember(date) {
        runCatching { LocalDate.parse(date).dayOfWeek }.getOrNull()
    } ?: return ""
    return stringResource(dayOfWeek.weekdayRes())
}

private fun DayOfWeek.weekdayRes(): Int = when (this) {
    DayOfWeek.MONDAY -> R.string.weekday_mon
    DayOfWeek.TUESDAY -> R.string.weekday_tue
    DayOfWeek.WEDNESDAY -> R.string.weekday_wed
    DayOfWeek.THURSDAY -> R.string.weekday_thu
    DayOfWeek.FRIDAY -> R.string.weekday_fri
    DayOfWeek.SATURDAY -> R.string.weekday_sat
    DayOfWeek.SUNDAY -> R.string.weekday_sun
}