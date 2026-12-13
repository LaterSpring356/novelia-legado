package io.novelia.app.ui.book.readRecord

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowLeft
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.ui.book.readRecord.component.ReadingTimeBarChartCard
import io.novelia.app.ui.book.readRecord.component.StatItem
import io.novelia.app.ui.book.readRecord.component.StatsGridCard
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.adaptiveContentPaddingOnlyVertical
import io.novelia.app.ui.theme.adaptiveHorizontalPadding
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.button.series.MediumPlainButton
import io.novelia.app.ui.widget.components.card.GlassCard
import io.novelia.app.ui.widget.components.heatmap.HeatmapMode
import io.novelia.app.ui.widget.components.image.cover.CoilBookCover
import io.novelia.app.ui.widget.components.tabRow.AppTabRow
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import org.koin.androidx.compose.koinViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadRecordOverviewScreen(
    viewModel: ReadRecordOverviewViewModel = koinViewModel(),
    onBackClick: () -> Unit,
    onBookClick: (String, String, String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            GlassMediumFlexibleTopAppBar(
                title = stringResource(R.string.read_record_overview),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    TopBarNavigationButton(onClick = onBackClick)
                },
                // 周期/日期切换必须留在顶栏槽位：Miuix 的 AppScaffold 把 `LocalMiuixBarBackdrop`
                // 提供给整棵树，正文所在的 Box 就是这份 layer backdrop 的录制源。`AppTabRow`
                // 的玻璃胶囊会采样该 backdrop，一旦落在正文里就成了自己的子节点，hwui 在
                // prepareTree 阶段无限递归直到 RenderThread 栈溢出（native 闪退）。
                // 同理，正文不能整体 `.padding(顶栏高度)`，否则顶栏后面没有内容可采样。
                bottomContent = {
                    PeriodSelector(
                        selectedPeriod = state.period,
                        onPeriodSelected = { viewModel.setPeriod(it) }
                    )

                    DateNavigator(
                        period = state.period,
                        referenceDate = state.referenceDate,
                        onPrevClick = { viewModel.prevDate() },
                        onNextClick = { viewModel.nextDate() }
                    )
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = adaptiveContentPaddingOnlyVertical(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 16.dp
            )
        ) {

            if (state.period != ReadPeriod.ALL && state.dailyTimeData.isNotEmpty()) {
                item {
                    ReadingTimeBarChartCard(data = state.dailyTimeData, period = state.period)
                }
            }

            item {
                val stats = listOf(
                    StatItem(stringResource(R.string.reading_time), ReadRecordFormatter.formatDuration(state.totalTime)),
                    StatItem(
                        stringResource(R.string.reading_days),
                        stringResource(R.string.reading_days_count, state.readingDays),
                    ),
                    StatItem(
                        stringResource(R.string.total_books_read),
                        stringResource(R.string.books_count_value, state.totalBooks),
                    ),
                    StatItem(
                        stringResource(R.string.finished_books),
                        stringResource(R.string.books_count_value, state.finishedBooks),
                    ),
                    StatItem(
                        stringResource(R.string.books_in_progress),
                        stringResource(R.string.books_count_value, state.readingBooks),
                    ),
                    StatItem(stringResource(R.string.reading_words), ReadRecordFormatter.formatWords(state.totalWords))
                )
                StatsGridCard(title = stringResource(R.string.read_record_data), items = stats)
            }

            item {
                HeatmapCard(state)
            }

            if (state.topBooks.isNotEmpty()) {
                item {
                    TopReadingListCard(state.topBooks, state, onBookClick)
                }
            }

            item {
                ReadingCalendarCard(state, viewModel)
            }
        }
    }
}

@Composable
fun PeriodSelector(
    selectedPeriod: ReadPeriod,
    onPeriodSelected: (ReadPeriod) -> Unit
) {
    val periods = listOf(
        ReadPeriod.DAY to stringResource(R.string.period_day),
        ReadPeriod.WEEK to stringResource(R.string.period_week),
        ReadPeriod.MONTH to stringResource(R.string.period_month),
        ReadPeriod.YEAR to stringResource(R.string.period_year),
        ReadPeriod.ALL to stringResource(R.string.period_all)
    )

    AppTabRow(
        tabTitles = periods.map { it.second },
        selectedTabIndex = periods.indexOfFirst { it.first == selectedPeriod },
        onTabSelected = { index -> onPeriodSelected(periods[index].first) },
        isScrollable = false
    )
}

@Composable
fun DateNavigator(
    period: ReadPeriod,
    referenceDate: LocalDate,
    onPrevClick: () -> Unit,
    onNextClick: () -> Unit
) {
    if (period == ReadPeriod.ALL) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        MediumPlainButton(
            onClick = onPrevClick,
            icon = Icons.AutoMirrored.Filled.ArrowLeft,
            contentDescription = stringResource(R.string.read_record_previous_period),
        )
        AnimatedContent(
            targetState = referenceDate,
            transitionSpec = {
                if (targetState.isAfter(initialState)) {
                    (slideInHorizontally { it / 2 } + fadeIn()).togetherWith(slideOutHorizontally { -it / 2 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 2 } + fadeIn()).togetherWith(slideOutHorizontally { it / 2 } + fadeOut())
                }.using(SizeTransform(clip = false))
            },
            label = "DateNavigator"
        ) { targetDate ->
            val text = when (period) {
                ReadPeriod.DAY -> targetDate.format(
                    DateTimeFormatter.ofPattern(stringResource(R.string.reading_date_ymd))
                )
                ReadPeriod.WEEK -> {
                    val start = targetDate.with(java.time.DayOfWeek.MONDAY)
                    val end = targetDate.with(java.time.DayOfWeek.SUNDAY)
                    "${start.format(DateTimeFormatter.ofPattern("M.d"))} - ${
                        end.format(
                            DateTimeFormatter.ofPattern("M.d")
                        )
                    }"
                }

                ReadPeriod.MONTH -> targetDate.format(
                    DateTimeFormatter.ofPattern(stringResource(R.string.reading_date_ym))
                )
                ReadPeriod.YEAR -> targetDate.format(
                    DateTimeFormatter.ofPattern(stringResource(R.string.reading_date_y))
                )
                ReadPeriod.ALL -> ""
            }
            AppText(
                text = text,
                style = LegadoTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        MediumPlainButton(
            onClick = onNextClick,
            icon = Icons.AutoMirrored.Filled.ArrowRight,
            contentDescription = stringResource(R.string.read_record_next_period),
        )
    }
}

@Composable
fun HeatmapCard(state: ReadRecordOverviewUiState) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .adaptiveHorizontalPadding(vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.GridOn,
                    contentDescription = null,
                    tint = LegadoTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                AppText(stringResource(R.string.reading_heatmap), style = LegadoTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(8.dp))
            HeatmapCalendarSection(
                dailyReadCounts = state.allReadCounts,
                dailyReadTimes = state.allReadTimes,
                currentMode = HeatmapMode.TIME,
                selectedDate = null,
                onDateSelected = {}
            )
        }
    }
}

@Composable
fun TopReadingListCard(
    topBooks: List<ReadBookRanking>,
    state: ReadRecordOverviewUiState,
    onBookClick: (String, String, String) -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .adaptiveHorizontalPadding(vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(vertical = 16.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Leaderboard,
                    contentDescription = null,
                    tint = LegadoTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                AppText(
                    text = stringResource(R.string.read_duration_ranking),
                    style = LegadoTheme.typography.titleMedium
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            
            topBooks.forEachIndexed { index, book ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppText(
                        text = "${index + 1}",
                        style = LegadoTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 16.dp, end = 4.dp),
                        textAlign = TextAlign.Center,
                        color = if (index < 3) LegadoTheme.colorScheme.primary else LegadoTheme.colorScheme.onSurfaceVariant
                    )
                    ReadRecordBookCard(
                        ui = state.resolvedBooks[book.recordKey]
                            ?.withInfoLine(ReadRecordFormatter.formatDuration(book.readTime))
                            ?: ReadRecordBookUi(
                                key = book.recordKey,
                                name = book.bookName,
                                author = book.bookAuthor,
                                titlePrimary = book.bookName,
                                infoLine = ReadRecordFormatter.formatDuration(book.readTime),
                            ),
                        onClick = { onBookClick(book.recordKey, book.bookName, book.bookAuthor) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun ReadingCalendarCard(
    state: ReadRecordOverviewUiState,
    viewModel: ReadRecordOverviewViewModel
) {
    val currentMonth = YearMonth.from(state.referenceDate)
    val daysInMonth = currentMonth.lengthOfMonth()
    val firstDayOfMonth = currentMonth.atDay(1)
    val firstDayOfWeek = firstDayOfMonth.dayOfWeek.value % 7 // 0 for Sunday

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .adaptiveHorizontalPadding(vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = LegadoTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                AppText(stringResource(R.string.reading_calendar), style = LegadoTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(modifier = Modifier.fillMaxWidth()) {
                val days = stringArrayResource(R.array.weekday_short).toList()
                days.forEach { day ->
                    AppText(
                        text = day,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = LegadoTheme.typography.labelSmall
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))

            val totalCells = ((daysInMonth + firstDayOfWeek + 6) / 7) * 7
            for (i in 0 until totalCells step 7) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (j in 0 until 7) {
                        val cellIndex = i + j
                        val dayOfMonth = cellIndex - firstDayOfWeek + 1
                        
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(0.75f)
                                .padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (dayOfMonth in 1..daysInMonth) {
                                val date = currentMonth.atDay(dayOfMonth)
                                CalendarDayCell(date, state, viewModel)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CalendarDayCell(
    date: LocalDate,
    state: ReadRecordOverviewUiState,
    viewModel: ReadRecordOverviewViewModel
) {
    val topBook = state.dailyTopBook[date]
    var coverPath by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(topBook?.recordKey) {
        coverPath = topBook?.let {
            viewModel.getBookCover(it.recordKey, it.bookName, it.bookAuthor)
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(4.dp))
            .background(LegadoTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (coverPath != null && topBook != null) {
            CoilBookCover(
                name = topBook.bookName,
                author = topBook.bookAuthor,
                path = coverPath,
                ignoreUseDefaultCover = true,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.4f)
            )
        }
        
        AppText(
            text = date.dayOfMonth.toString(),
            style = LegadoTheme.typography.bodySmall,
            fontWeight = if (topBook != null) FontWeight.Bold else FontWeight.Normal,
            color = if (topBook != null) LegadoTheme.colorScheme.primary else LegadoTheme.colorScheme.onSurface
        )
    }
}

