package io.novelia.app.ui.book.readRecord.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.book.readRecord.ReadRecordBookUi
import io.novelia.app.ui.book.readRecord.ReadRecordFormatter
import io.novelia.app.ui.book.readRecord.ReadRecordUiState
import io.novelia.app.ui.book.readRecord.ReadRecordViewModel
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.adaptiveHorizontalPadding
import io.novelia.app.ui.widget.components.card.GlassCard
import io.novelia.app.ui.widget.components.image.cover.CoilBookCover
import io.novelia.app.ui.widget.components.text.AppText
import java.time.format.DateTimeFormatter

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

            ReadingSummaryCard(
                title = stringResource(
                    R.string.read_record_date_summary,
                    selectedDate.format(
                        DateTimeFormatter.ofPattern(stringResource(R.string.reading_date_md))
                    ),
                ),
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

@Composable
fun ReadingSummaryCard(
    title: String,
    bookCount: Int,
    totalTimeMillis: Long,
    bookNamesForCover: List<ReadRecordBookUi>,
    viewModel: ReadRecordViewModel,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .adaptiveHorizontalPadding(vertical = 8.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AppText(title, style = LegadoTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                AppText(
                    text = stringResource(
                        R.string.read_record_summary_format,
                        bookCount,
                        ReadRecordFormatter.formatDuration(totalTimeMillis),
                    ),
                    style = LegadoTheme.typography.bodyMedium,
                    color = LegadoTheme.colorScheme.onSurfaceVariant
                )
            }
            
            BookStackView(
                bookNamesForCover = bookNamesForCover,
                viewModel = viewModel
            )
        }
    }
}

@Composable
fun BookStackView(
    bookNamesForCover: List<ReadRecordBookUi>,
    viewModel: ReadRecordViewModel
) {
    Box(contentAlignment = Alignment.CenterEnd) {
        bookNamesForCover.reversed().forEachIndexed { index, book ->
            var coverPath by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(book.key, book.name, book.author) {
                coverPath = viewModel.getBookCover(book.key, book.name, book.author)
            }
            
            CoilBookCover(
                name = book.name,
                author = book.author,
                path = coverPath,
                modifier = Modifier
                    .padding(end = (index * 12).dp)
                    .width(32.dp)
            )
        }
    }
}

