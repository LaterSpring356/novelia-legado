package io.novelia.app.ui.book.readRecord

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Merge
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import cn.hutool.core.date.DateUtil
import io.novelia.app.R
import io.novelia.app.data.entities.readRecord.ReadRecord
import io.novelia.app.data.entities.readRecord.ReadRecordDetail
import io.novelia.app.data.entities.readRecord.ReadRecordSession
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.adaptiveContentPaddingOnlyVertical
import io.novelia.app.ui.theme.adaptiveHorizontalPadding
import io.novelia.app.ui.theme.fadingEdge
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.CollapsibleHeader
import io.novelia.app.ui.widget.components.EmptyMessage
import io.novelia.app.ui.widget.components.SearchBar
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.button.AppIconButton
import io.novelia.app.ui.widget.components.card.GlassCard
import io.novelia.app.ui.widget.components.card.TextCard
import io.novelia.app.ui.widget.components.checkBox.CheckboxItem
import io.novelia.app.ui.widget.components.heatmap.heatmapCalendarTitle
import io.novelia.app.ui.widget.components.heatmap.HeatmapConfig
import io.novelia.app.ui.widget.components.heatmap.HeatmapLegend
import io.novelia.app.ui.widget.components.heatmap.HeatmapMode
import io.novelia.app.ui.widget.components.heatmap.HeatmapWeekColumn
import io.novelia.app.ui.widget.components.heatmap.NoEarlierDataIndicator
import io.novelia.app.ui.widget.components.heatmap.WeekdayLabelsColumn
import io.novelia.app.ui.widget.components.heatmap.rememberDateRange
import io.novelia.app.ui.widget.components.heatmap.rememberDaysInRange
import io.novelia.app.ui.widget.components.heatmap.rememberWeeks
import io.novelia.app.ui.widget.components.image.cover.CoilBookCover
import io.novelia.app.ui.widget.components.privacy.PrivateLockedCover
import io.novelia.app.ui.widget.components.privacy.PrivateMaskLine
import io.novelia.app.ui.widget.components.privacy.PrivateRecordKey
import io.novelia.app.ui.widget.components.privacy.rememberPrivateLockedRecords
import io.novelia.app.ui.widget.components.list.TopFloatingStickyItem
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetActionStyle
import io.novelia.app.ui.widget.components.swipe.SwipeAction
import io.novelia.app.ui.widget.components.swipe.SwipeActionContainer
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBarDefaults
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.app.utils.StringUtils.formatFriendlyDate
import io.novelia.app.utils.formatReadDuration
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import java.time.LocalDate
import java.time.format.FormatStyle
import java.time.format.DateTimeFormatter
import java.util.Date

data class TimelineItem(
    val session: ReadRecordSession,
    val showHeader: Boolean
)

/**
 * 私密感知的记录卡片（上游 7b1e90e02a）。
 *
 * 私密且未获准：书名、作者、封面全部脱敏——只留模糊封面，不留占位条与"已隐藏"字样。
 * 记录表里没有 bookUrl，身份只能取"书名+作者"。
 */
@Composable
fun PrivateAwareReadRecordCard(
    name: String,
    author: String,
    ui: ReadRecordBookUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val recordKey = PrivateRecordKey(name, author)
    val locked = recordKey in rememberPrivateLockedRecords(listOf(recordKey))
    if (locked) {
        Row(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .background(LegadoTheme.colorScheme.surface)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PrivateLockedCover(
                name = null,
                author = null,
                path = ui.coverPath,
                modifier = Modifier
                    .width(44.dp)
                    .aspectRatio(5f / 7f),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                PrivateMaskLine(widthFraction = 0.6f)
                Spacer(modifier = Modifier.height(6.dp))
                PrivateMaskLine(widthFraction = 0.35f, thickness = 8.dp)
            }
        }
    } else {
        ReadRecordBookCard(
            ui = ui,
            onClick = onClick,
            modifier = modifier,
            trailingContent = trailingContent,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReadRecordScreen(
    viewModel: ReadRecordViewModel = koinViewModel(),
    onBackClick: () -> Unit,
    onBookClick: (String, String, String) -> Unit,
    onCloudBookClick: (ReadRecordBookUi) -> Unit,
    onSummaryClick: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val noMergeCandidates = stringResource(R.string.read_record_no_merge_candidates)

    val state by viewModel.uiState.collectAsState()
    val displayMode by viewModel.displayMode.collectAsState()
    var showSearch by remember { mutableStateOf(false) }
    var showCalendar by remember { mutableStateOf(false) }
    var heatmapMode by remember { mutableStateOf(HeatmapMode.COUNT) }
    val listState = rememberLazyListState()
    val scrollBehavior = GlassTopAppBarDefaults.defaultScrollBehavior()

    var skipDeleteConfirm by remember { mutableStateOf(false) }
    var pendingDeleteAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showCloudHistoryMenu by remember { mutableStateOf(false) }
    var showClearCloudHistoryConfirm by remember { mutableStateOf(false) }
    var mergeDialogData by remember { mutableStateOf<Pair<ReadRecord, List<ReadRecord>>?>(null) }
    val onConfirmDelete: (() -> Unit) -> Unit = { action ->
        if (skipDeleteConfirm) {
            action()
        } else {
            pendingDeleteAction = action
        }
    }
    val stickyDate by remember(displayMode, listState) {
        derivedStateOf {
            if (displayMode == DisplayMode.LATEST) return@derivedStateOf null
            val stickyKey = listState.layoutInfo.visibleItemsInfo
                .firstOrNull { info ->
                    val key = info.key.toString()
                    key.startsWith("header_") ||
                        key.startsWith("timeline_header_") ||
                        key.startsWith("agg_item_") ||
                        key.startsWith("timeline_item_")
                }?.key?.toString() ?: return@derivedStateOf null

            when {
                stickyKey.startsWith("header_") -> stickyKey.removePrefix("header_")
                stickyKey.startsWith("timeline_header_") -> stickyKey.removePrefix("timeline_header_")
                stickyKey.startsWith("agg_item_") -> stickyKey.removePrefix("agg_item_").substringBefore("|")
                stickyKey.startsWith("timeline_item_") -> stickyKey.removePrefix("timeline_item_").substringBefore("|")
                else -> null
            }
        }
    }
    val floatingDate by remember(stickyDate, listState, displayMode) {
        derivedStateOf {
            if (displayMode == DisplayMode.LATEST) return@derivedStateOf null
            if (stickyDate == null) return@derivedStateOf null
            val shouldStick = listState.firstVisibleItemIndex > 1 ||
                listState.firstVisibleItemScrollOffset > 24
            if (shouldStick) stickyDate else null
        }
    }

    LaunchedEffect(state.searchKey) {
        if (state.searchKey.isNullOrBlank()) {
            listState.animateScrollToItem(0)
        }
    }

    AppScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                GlassMediumFlexibleTopAppBar(
                    title = stringResource(R.string.read_record),
                    subtitle = run {
                        val subTitle = when (displayMode) {
                            DisplayMode.AGGREGATE -> stringResource(R.string.read_record_view_aggregate)
                            DisplayMode.TIMELINE -> stringResource(R.string.read_record_view_timeline)
                            DisplayMode.LATEST -> stringResource(R.string.last_read)
                        }
                        subTitle
                    },
                    navigationIcon = {
                        TopBarNavigationButton(onClick = onBackClick)
                    },
                    actions = {
                        TopBarActionButton(
                            onClick = {
                                val newMode = when (displayMode) {
                                    DisplayMode.AGGREGATE -> DisplayMode.TIMELINE
                                    DisplayMode.TIMELINE -> DisplayMode.LATEST
                                    DisplayMode.LATEST -> DisplayMode.AGGREGATE
                                }
                                viewModel.setDisplayMode(newMode)
                            },
                            imageVector = when (displayMode) {
                                DisplayMode.AGGREGATE -> Icons.Default.Timeline
                                DisplayMode.TIMELINE -> Icons.Default.Schedule
                                DisplayMode.LATEST -> Icons.AutoMirrored.Filled.List
                            },
                            contentDescription = if (displayMode == DisplayMode.AGGREGATE) {
                                "Switch to Timeline"
                            } else {
                                "Switch to Aggregate"
                            },
                        )
                        TopBarActionButton(
                            onClick = { showCalendar = !showCalendar },
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Toggle Calendar",
                        )
                        TopBarActionButton(
                            onClick = { showSearch = !showSearch },
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                        )
                        if (state.cloudHistoryAvailable) {
                            Box {
                                TopBarActionButton(
                                    onClick = { showCloudHistoryMenu = true },
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = stringResource(R.string.cloud_history_menu),
                                )
                                RoundDropdownMenu(
                                    expanded = showCloudHistoryMenu,
                                    onDismissRequest = { showCloudHistoryMenu = false },
                                ) { dismiss ->
                                    val pauseLabel = when {
                                        !state.cloudHistoryStateLoaded ->
                                            stringResource(R.string.cloud_history_retry)
                                        state.cloudHistoryPaused ->
                                            stringResource(R.string.cloud_history_resume)
                                        else -> stringResource(R.string.cloud_history_pause)
                                    }
                                    RoundDropdownMenuItem(
                                        text = pauseLabel,
                                        enabled = !state.cloudHistoryBusy,
                                        onClick = {
                                            viewModel.toggleWebReadHistoryPaused()
                                            dismiss()
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (state.cloudHistoryPaused) {
                                                    Icons.Default.PlayCircle
                                                } else {
                                                    Icons.Default.PauseCircle
                                                },
                                                contentDescription = null,
                                            )
                                        },
                                    )
                                    RoundDropdownMenuItem(
                                        text = stringResource(R.string.cloud_history_clear),
                                        enabled = !state.cloudHistoryBusy && state.cloudHistoryStateLoaded,
                                        onClick = {
                                            showClearCloudHistoryConfirm = true
                                            dismiss()
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = null,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    },
                    scrollBehavior = scrollBehavior
                )

                AnimatedVisibility(
                    modifier = Modifier.adaptiveHorizontalPadding(),
                    visible = showSearch
                ) {
                    SearchBar(
                        query = state.searchKey ?: "",
                        onQueryChange = { viewModel.setSearchKey(it) }
                    )
                }
            }
        }
    ) { padding ->
        val contentState = when {
            state.isLoading -> "LOADING"
            (displayMode == DisplayMode.AGGREGATE && state.groupedRecords.isEmpty()) ||
                (displayMode == DisplayMode.TIMELINE && state.timelineRecords.isEmpty()) ||
                (displayMode == DisplayMode.LATEST && state.latestBooks.isEmpty()) -> "EMPTY"
            else -> "CONTENT"
        }
        AnimatedContent(
            targetState = contentState,
            label = "MainContentAnimation"
        ) { targetState ->
            when (targetState) {
                "LOADING" -> {
                    EmptyMessage(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = padding.calculateTopPadding(),
                                bottom = padding.calculateBottomPadding()
                            ),
                        message = stringResource(R.string.loading),
                        isLoading = true
                    )
                }

                "EMPTY" -> {
                    EmptyMessage(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = padding.calculateTopPadding(),
                                bottom = padding.calculateBottomPadding()
                            ),
                        message = stringResource(R.string.read_record_empty)
                    )
                }

                "CONTENT" -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = adaptiveContentPaddingOnlyVertical(
                                top = padding.calculateTopPadding(),
                                bottom = padding.calculateBottomPadding() + 16.dp
                            )
                        ) {
                            item(key = "summary_card") {
                                SummarySection(state, viewModel, onSummaryClick)
                            }
                            if (state.cloudHistoryPaused || state.cloudHistoryError != null) {
                                item(key = "cloud_history_status") {
                                    CloudHistoryStatusCard(
                                        paused = state.cloudHistoryPaused,
                                        error = state.cloudHistoryError,
                                    )
                                }
                            }
                            renderListByMode(
                                displayMode = displayMode,
                                state = state,
                                viewModel = viewModel,
                                onBookClick = onBookClick,
                                onCloudBookClick = onCloudBookClick,
                                onConfirmDelete = onConfirmDelete,
                                onMergeClick = { record ->
                                    scope.launch {
                                        val candidates = viewModel.getMergeCandidates(record)
                                        if (candidates.isEmpty()) {
                                            snackbarHostState.showSnackbar(noMergeCandidates)
                                        } else {
                                            mergeDialogData = record to candidates
                                        }
                                    }
                                }
                            )
                        }

                        TopFloatingStickyItem(
                            item = floatingDate,
                            modifier = Modifier.padding(
                                top = padding.calculateTopPadding() + 4.dp,
                                start = 8.dp
                            )
                        ) { date ->
                            val text = buildString {
                                append(formatFriendlyDate(date))
                                if (displayMode == DisplayMode.AGGREGATE) {
                                    val dailyTotal = state.groupedRecords[date]?.sumOf { it.readTime } ?: 0L
                                    append(" · ")
                                    append(formatDuring(dailyTotal))
                                }
                            }
                            TextCard(
                                text = text,
                                textStyle = LegadoTheme.typography.labelLarge,
                                backgroundColor = LegadoTheme.colorScheme.cardContainer,
                                contentColor = LegadoTheme.colorScheme.onCardContainer,
                                cornerRadius = 8.dp,
                                horizontalPadding = 8.dp,
                                verticalPadding = 8.dp
                            )
                        }
                    }
                }
            }
        }
    }

    var skipDeleteConfirmTemp by remember(pendingDeleteAction != null) { mutableStateOf(false) }

    AppAlertDialog(
        data = pendingDeleteAction,
        onDismissRequest = { pendingDeleteAction = null },
        title = stringResource(R.string.confirm_delete),
        content = { _ ->
            Column {
                AppText(stringResource(R.string.ui_msg_confirm_delete_read_record))
                Spacer(modifier = Modifier.height(8.dp))
                CheckboxItem(
        title = stringResource(R.string.dont_remind_again),
                    checked = skipDeleteConfirmTemp,
                    onCheckedChange = { skipDeleteConfirmTemp = it }
                )
            }
        },
        confirmText = stringResource(R.string.delete),
        onConfirm = { action ->
            action.invoke()
            pendingDeleteAction = null
            skipDeleteConfirm = skipDeleteConfirmTemp
        },
        dismissText = stringResource(R.string.cancel),
        onDismiss = {
            pendingDeleteAction = null
        }
    )

    AppAlertDialog(
        show = showClearCloudHistoryConfirm,
        onDismissRequest = { showClearCloudHistoryConfirm = false },
        title = stringResource(R.string.cloud_history_clear_title),
        text = stringResource(R.string.cloud_history_clear_message),
        confirmText = stringResource(R.string.cloud_history_clear),
        confirmEnabled = !state.cloudHistoryBusy,
        onConfirm = {
            viewModel.clearWebReadHistory()
            showClearCloudHistoryConfirm = false
        },
        dismissText = stringResource(R.string.cancel),
        onDismiss = { showClearCloudHistoryConfirm = false },
    )

    AppModalBottomSheet(
        show = showCalendar,
        onDismissRequest = { showCalendar = false },
        title = heatmapCalendarTitle(),
        startSheetAction = SheetAction(
            onClick = {
                heatmapMode = if (heatmapMode == HeatmapMode.TIME) HeatmapMode.COUNT else HeatmapMode.TIME
            },
            icon = if (heatmapMode == HeatmapMode.TIME) {
                Icons.Default.AccessTime
            } else {
                Icons.Default.FormatListNumbered
            },
            text = stringResource(R.string.by_duration),
            selected = heatmapMode == HeatmapMode.TIME,
        ),
        endSheetAction = SheetAction(
            onClick = {
                viewModel.setSelectedDate(null)
                showCalendar = false
            },
            icon = Icons.Outlined.Delete,
            contentDescription = stringResource(R.string.delete),
            style = SheetActionStyle.OUTLINED,
        )
    ) {
        HeatmapCalendarSection(
            dailyReadCounts = state.dailyReadCounts,
            dailyReadTimes = state.dailyReadTimes,
            currentMode = heatmapMode,
            selectedDate = state.selectedDate,
            onDateSelected = { date ->
                viewModel.setSelectedDate(date)
                showCalendar = false
            }
        )
    }

    var selectedAuthors by remember(mergeDialogData != null) {
        mutableStateOf(
            mergeDialogData?.let { (_, candidates) ->
                candidates.map { it.bookAuthor }.toSet()
            } ?: emptySet()
        )
    }

    AppAlertDialog(
        data = mergeDialogData,
        onDismissRequest = { mergeDialogData = null },
        title = stringResource(R.string.merge_read_records),
        content = { (targetRecord, candidates) ->
            Column {
                val unknownAuthor = stringResource(R.string.ui_msg_unknown_author)
                AppText(
                    stringResource(
                        R.string.ui_msg_confirm_merge_read_records,
                        targetRecord.bookName,
                        targetRecord.bookAuthor.ifBlank { unknownAuthor },
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))

                candidates.forEach { candidate ->
                    val author = candidate.bookAuthor.ifBlank { unknownAuthor }
                    val isChecked = selectedAuthors.contains(candidate.bookAuthor)

                    CheckboxItem(
                        title = stringResource(
                            R.string.ui_msg_author_with_duration,
                            author,
                            formatDuring(candidate.readTime),
                        ),
                        checked = isChecked,
                        onCheckedChange = { checked ->
                            selectedAuthors = if (checked) {
                                selectedAuthors + candidate.bookAuthor
                            } else {
                                selectedAuthors - candidate.bookAuthor
                            }
                        }
                    )
                }
            }
        },
        confirmText = stringResource(R.string.merge),
        onConfirm = { (targetRecord, candidates) ->
            viewModel.mergeReadRecords(
                targetRecord,
                candidates.filter { selectedAuthors.contains(it.bookAuthor) }
            )
            mergeDialogData = null
        },
        dismissText = stringResource(R.string.cancel),
        onDismiss = { mergeDialogData = null }
    )
}

@Composable
private fun CloudHistoryStatusCard(
    paused: Boolean,
    error: String?,
) {
    val isError = error != null
    val containerColor = if (isError) {
        LegadoTheme.colorScheme.errorContainer
    } else {
        LegadoTheme.colorScheme.secondaryContainer
    }
    val contentColor = if (isError) {
        LegadoTheme.colorScheme.onErrorContainer
    } else {
        LegadoTheme.colorScheme.onSecondaryContainer
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .adaptiveHorizontalPadding()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isError) Icons.Default.Delete else Icons.Default.PauseCircle,
                contentDescription = null,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AppText(
                    text = stringResource(
                        if (isError) {
                            R.string.cloud_history_load_failed
                        } else {
                            R.string.cloud_history_paused_title
                        }
                    ),
                    style = LegadoTheme.typography.titleSmall,
                    color = contentColor,
                )
                AppText(
                    text = error ?: stringResource(R.string.cloud_history_paused_message),
                    style = LegadoTheme.typography.bodySmall,
                    color = contentColor,
                )
            }
        }
    }
}

@Composable
fun SummarySection(
    state: ReadRecordUiState,
    viewModel: ReadRecordViewModel,
    onSummaryClick: () -> Unit
) {
    val selectedDate = state.selectedDate

    if (selectedDate != null) {
        val dateKey = selectedDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val dailyDetails = state.groupedRecords[dateKey] ?: emptyList()

        if (dailyDetails.isNotEmpty()) {
            val distinctBooks = dailyDetails.distinctBy { it.recordKey }
                .mapNotNull { state.resolvedBooks[it.recordKey] }
            val dailyTime = dailyDetails.sumOf { it.readTime }

            val locale = LocalConfiguration.current.locales[0]
            val dateText = selectedDate.format(
                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
            )
            ReadingSummaryCard(
                title = stringResource(R.string.ui_msg_read_overview_title, dateText),
                bookCount = distinctBooks.size,
                totalTimeMillis = dailyTime,
                bookNamesForCover = distinctBooks.take(3),
                viewModel = viewModel,
                onClick = onSummaryClick
            )
        }
    } else {
        val allBooksCount = state.latestRecords.size
        val totalTime = state.totalReadTime

        if (allBooksCount > 0) {
            ReadingSummaryCard(
                title = stringResource(R.string.cumulative_reading_achievement),
                bookCount = allBooksCount,
                totalTimeMillis = totalTime,
                bookNamesForCover = state.latestBooks.take(5),
                viewModel = viewModel,
                onClick = onSummaryClick
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HeatmapCalendarSection(
    modifier: Modifier = Modifier,
    dailyReadCounts: Map<LocalDate, Int>,
    dailyReadTimes: Map<LocalDate, Long>,
    currentMode: HeatmapMode,
    selectedDate: LocalDate?,
    onDateSelected: (LocalDate) -> Unit,
    config: HeatmapConfig = HeatmapConfig()
) {
    val (startDate, endDate) = rememberDateRange(dailyReadCounts, dailyReadTimes)
    val days = rememberDaysInRange(startDate, endDate)
    val weeks = rememberWeeks(days, startDate)

    val listState = rememberLazyListState()

    LaunchedEffect(weeks) {
        if (weeks.isNotEmpty()) {
            listState.scrollToItem(weeks.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .padding(bottom = 32.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            WeekdayLabelsColumn(
                cellSize = config.cellSize,
                cellSpacing = config.cellSpacing
            )

            LazyRow(
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(config.cellSpacing),
                modifier = Modifier
                    .weight(1f)
                    .fadingEdge(listState, config.gradientWidth)
            ) {
                val firstReadDate = listOfNotNull(
                    dailyReadCounts.filterValues { it > 0 }.keys.minOrNull(),
                    dailyReadTimes.filterValues { it > 0L }.keys.minOrNull()
                ).minOrNull()

                if (firstReadDate != null) {
                    item {
                        NoEarlierDataIndicator(cellSize = config.cellSize)
                    }
                }

                items(weeks.size) { weekIndex ->
                    HeatmapWeekColumn(
                        week = weeks[weekIndex],
                        mode = currentMode,
                        dailyReadCounts = dailyReadCounts,
                        dailyReadTimes = dailyReadTimes,
                        selectedDate = selectedDate,
                        config = config,
                        onDateSelected = onDateSelected
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        HeatmapLegend(
            mode = currentMode,
            config = config
        )
    }
}

fun LazyListScope.renderListByMode(
    displayMode: DisplayMode,
    state: ReadRecordUiState,
    viewModel: ReadRecordViewModel,
    onBookClick: (String, String, String) -> Unit,
    onCloudBookClick: (ReadRecordBookUi) -> Unit,
    onConfirmDelete: (() -> Unit) -> Unit,
    onMergeClick: (ReadRecord) -> Unit
) {

    when (displayMode) {
        DisplayMode.AGGREGATE -> {
            state.groupedRecords.forEach { (date, details) ->
                item(key = "header_$date") {
                    DateHeader(date, details.sumOf { it.readTime })
                }
                items(
                    items = details,
                    key = { "agg_item_${detailKey(it)}" }
                ) { detail ->
                    SwipeActionContainer(
                        modifier = Modifier.animateItem(),
                        startAction = SwipeAction(
                            icon = Icons.Default.Delete,
                            background = LegadoTheme.colorScheme.error,
                            onSwipe = {
                                onConfirmDelete { viewModel.deleteDetail(detail) }
                            }
                        )
                    ) {
                        ReadRecordItem(
                            detail = detail,
                            state = state,
                            onClick = { onBookClick(detail.recordKey, detail.bookName, detail.bookAuthor) })
                    }
                }
            }
        }

        DisplayMode.TIMELINE -> {
            state.timelineRecords.forEach { (date, sessions) ->
                item(key = "timeline_header_$date") { DateHeader(date) }
                items(items = sessions, key = { "timeline_item_${date}|${it.id}" }) { session ->
                    SwipeActionContainer(
                        modifier = Modifier.animateItem(),
                        startAction = SwipeAction(
                            icon = Icons.Default.Delete,
                            background = LegadoTheme.colorScheme.error,
                            onSwipe = {
                                onConfirmDelete { viewModel.deleteSession(session) }
                            }
                        )
                    ) {
                        TimelineSessionItem(
                            item = TimelineItem(session, true),
                            state = state,
                            viewModel = viewModel,
                            onBookClick = onBookClick
                        )
                    }
                }
            }
        }

        DisplayMode.LATEST -> {
            items(items = state.latestBooks, key = { it.key }) { ui ->
                val record = ui.localRecord
                val cloud = ui.cloudRecord
                val deleteCloud = cloud?.let { item ->
                    {
                        onConfirmDelete {
                            viewModel.deleteWebReadHistory(item)
                        }
                    }
                }
                if (record != null) {
                    SwipeActionContainer(
                        modifier = Modifier.animateItem(),
                        startAction = SwipeAction(
                            icon = Icons.Default.Delete,
                            background = LegadoTheme.colorScheme.error,
                            onSwipe = {
                                onConfirmDelete { viewModel.deleteReadRecord(record) }
                            }
                        ),
                        endAction = SwipeAction(
                            icon = Icons.Default.Merge,
                            background = LegadoTheme.colorScheme.primary,
                            onSwipe = {
                                onMergeClick(record)
                            }
                        )
                    ) {
                        PrivateAwareReadRecordCard(
                            name = record.bookName,
                            author = record.bookAuthor,
                            ui = ui,
                            onClick = { onBookClick(record.recordKey, record.bookName, record.bookAuthor) },
                            modifier = Modifier.adaptiveHorizontalPadding(vertical = 4.dp),
                            trailingContent = {
                                if (deleteCloud != null) {
                                    CloudHistoryDeleteButton(
                                        enabled = !state.cloudHistoryBusy,
                                        onClick = deleteCloud,
                                    )
                                }
                            },
                        )
                    }
                } else {
                    SwipeActionContainer(
                        modifier = Modifier.animateItem(),
                        startAction = deleteCloud?.let { action ->
                            SwipeAction(
                                icon = Icons.Default.Delete,
                                background = LegadoTheme.colorScheme.error,
                                onSwipe = action,
                            )
                        },
                    ) {
                        PrivateAwareReadRecordCard(
                            name = ui.name,
                            author = ui.author,
                            ui = ui,
                            onClick = { onCloudBookClick(ui) },
                            modifier = Modifier.adaptiveHorizontalPadding(vertical = 4.dp),
                            trailingContent = {
                                if (deleteCloud != null) {
                                    CloudHistoryDeleteButton(
                                        enabled = !state.cloudHistoryBusy,
                                        onClick = deleteCloud,
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudHistoryDeleteButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    AppIconButton(
        onClick = onClick,
        enabled = enabled,
    ) {
        Icon(
            imageVector = Icons.Default.Delete,
            contentDescription = stringResource(R.string.delete_cloud_read_history),
            tint = LegadoTheme.colorScheme.error,
        )
    }
}

@Composable
fun TimelineSessionItem(
    item: TimelineItem,
    state: ReadRecordUiState,
    viewModel: ReadRecordViewModel,
    onBookClick: (String, String, String) -> Unit
) {
    val session = item.session
    var chapterTitle by remember { mutableStateOf<String?>(null) }
    val fallbackChapterTitle = stringResource(
        R.string.ui_msg_chapter_title_fallback,
        session.words,
    )

    LaunchedEffect(session.bookName, session.bookAuthor, session.words) {
        val title = viewModel.getChapterTitle(session.bookName, session.bookAuthor, session.words)
        chapterTitle = title ?: fallbackChapterTitle
    }

    val endTimeText = DateUtil.format(Date(session.endTime), "HH:mm")

    val nodeRadius = 4.dp
    val lineWidth = 2.dp
    val timelineX = 24.dp
    val contentPaddingStart = 32.dp

    val lineColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val nodeColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val x = timelineX.toPx()
                val h = size.height
                val cy = h / 2f

                drawLine(
                    color = lineColor,
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = lineWidth.toPx()
                )

                drawCircle(
                    color = nodeColor,
                    radius = nodeRadius.toPx(),
                    center = Offset(x, cy)
                )
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = contentPaddingStart, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.width(48.dp),
                verticalArrangement = Arrangement.Center
            ) {
                AppText(
                    text = endTimeText,
                    style = LegadoTheme.typography.bodySmall
                )
            }

            PrivateAwareReadRecordCard(
                name = session.bookName,
                author = session.bookAuthor,
                ui = state.resolvedBooks[session.recordKey]
                    ?.withInfoLine(chapterTitle.orEmpty())
                    ?: localReadRecordBookUiPlaceholder(
                        recordKey = session.recordKey,
                        name = session.bookName,
                        author = session.bookAuthor,
                        infoLine = chapterTitle,
                    ),
                onClick = { onBookClick(session.recordKey, session.bookName, session.bookAuthor) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun ReadRecordItem(
    detail: ReadRecordDetail,
    state: ReadRecordUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val base = state.resolvedBooks[detail.recordKey]
    val readingTime = stringResource(R.string.reading_time_tag) + " " +
        formatDuring(detail.readTime)
    val ui = (base?.withInfoLine(readingTime)
        ?: localReadRecordBookUiPlaceholder(
            recordKey = detail.recordKey,
            name = detail.bookName,
            author = detail.bookAuthor,
            infoLine = readingTime,
        ))
    PrivateAwareReadRecordCard(
        name = detail.bookName,
        author = detail.bookAuthor,
        ui = ui,
        onClick = onClick,
        modifier = modifier.adaptiveHorizontalPadding(vertical = 4.dp),
    )
}

private fun localReadRecordBookUiPlaceholder(
    recordKey: String,
    name: String,
    author: String,
    infoLine: String?,
): ReadRecordBookUi = ReadRecordBookUi(
    key = recordKey,
    name = name,
    author = author,
    titlePrimary = name,
    titleSecondary = null,
    coverPath = null,
    infoLine = infoLine.orEmpty(),
    localRecord = null,
)

private fun detailKey(detail: ReadRecordDetail): String =
    "${detail.recordKey}|${detail.date}"

@Composable
fun DateHeader(
    date: String,
    dailyTotalTime: Long? = null
) {
    CollapsibleHeader(
        showIcon = false,
        isCollapsed = false,
        onToggle = { },
        title = "",
        titleContent = {
            val dateText = formatFriendlyDate(date)
            AppText(
                text = dateText,
                style = LegadoTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = LegadoTheme.colorScheme.primary
            )
            dailyTotalTime?.let { total ->
                AppText(
                    text = stringResource(R.string.read_record_day_summary, formatDuring(total)),
                    style = LegadoTheme.typography.bodySmall,
                    color = LegadoTheme.colorScheme.onSurface
                )
            }
        }
    )
}

@Composable
fun ReadingSummaryCard(
    title: String,
    bookCount: Int,
    totalTimeMillis: Long,
    bookNamesForCover: List<ReadRecordBookUi>,
    viewModel: ReadRecordViewModel,
    onClick: () -> Unit
) {

    val stackCovers by produceState(
        initialValue = emptyList<Pair<ReadRecordBookUi, String>>(),
        key1 = bookNamesForCover,
    ) {
        value = bookNamesForCover.mapNotNull { book ->
            val cover = viewModel.getBookCover(book.key, book.name, book.author)
                ?: return@mapNotNull null
            book to cover
        }
    }

    val totalDurationMinutes = totalTimeMillis / 60000

    GlassCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .adaptiveHorizontalPadding(vertical = 8.dp),
        containerColor = LegadoTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {

            Column(modifier = Modifier.weight(1f)) {

                AppText(
                    text = title,
                    style = LegadoTheme.typography.labelLarge,
                    color = LegadoTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    AppText(
                        text = stringResource(R.string.read_record_books_prefix),
                        style = LegadoTheme.typography.titleMedium
                    )
                    AppText(
                        text = "$bookCount",
                        style = LegadoTheme.typography.headlineMedium,
                        color = LegadoTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    AppText(
                        text = stringResource(R.string.read_record_books_suffix),
                        style = LegadoTheme.typography.titleMedium
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                val hours = totalDurationMinutes / 60
                val minutes = totalDurationMinutes % 60
                val timeString = if (hours > 0) {
                    stringResource(R.string.duration_hours_minutes, hours, minutes)
                } else {
                    stringResource(R.string.duration_minutes, minutes)
                }

                AppText(
                    text = stringResource(R.string.read_record_total_duration, timeString),
                    style = LegadoTheme.typography.bodySmall,
                    color = LegadoTheme.colorScheme.onSurfaceVariant
                )
            }

            if (stackCovers.isNotEmpty()) {
                BookStackView(books = stackCovers)
            }
        }
    }
}

@Composable
fun BookStackView(books: List<Pair<ReadRecordBookUi, String>>) {
    val xOffsetStep = 12.dp
    val stackWidth = 44.dp + (xOffsetStep * (books.size - 1).coerceAtLeast(0))

    Box(
        modifier = Modifier
            .width(stackWidth)
            .height(64.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        books.forEachIndexed { index, (info, path) ->
            Box(
                modifier = Modifier
                    .padding(start = xOffsetStep * index)
                    .zIndex(index.toFloat())
                    .rotate(if (index % 2 == 0) 3f else -3f)
            ) {
                Surface(
                    shadowElevation = 4.dp,
                    shape = RoundedCornerShape(4.dp),
                    color = Color.Transparent
                ) {
                    CoilBookCover(
                        name = info.name,
                        author = info.author,
                        path = path,
                        ignoreUseDefaultCover = true,
                        modifier = Modifier.width(44.dp)
                    )
                }
            }
        }
    }
}

fun formatDuring(mss: Long): String {
    return formatReadDuration(mss)
}

