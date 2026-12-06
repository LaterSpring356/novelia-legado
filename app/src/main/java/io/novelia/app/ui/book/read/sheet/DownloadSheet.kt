package io.novelia.app.ui.book.read.sheet

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.book.read.CacheDownloadTaskUiState
import io.novelia.app.ui.book.read.CacheRangePreview
import io.novelia.app.ui.theme.LegadoTheme
import kotlin.math.max

/**
 * 阅读页离线缓存范围选择。弹窗只负责展示 ViewModel 统计出的范围预览，
 * 输入防抖后通过 [onScanRange] 请求统计，不在组合阶段扫描盘面。
 */
@Composable
fun DownloadSheet(
    bookUrl: String,
    totalChapters: Int,
    currentIndex: Int,
    preview: CacheRangePreview?,
    downloadTask: CacheDownloadTaskUiState,
    onScanRange: (start: Int, end: Int) -> Unit,
    onDismissRequest: () -> Unit,
    onDownload: (start: Int, end: Int) -> Unit,
) {
    val safeTotal = totalChapters.coerceAtLeast(0)

    fun chapterNumberText(chapterNumber: Int): String =
        chapterNumber.coerceIn(1, max(safeTotal, 1)).toString()

    var startText by remember(bookUrl) {
        mutableStateOf(chapterNumberText(currentIndex + 1))
    }
    var endText by remember(bookUrl) {
        mutableStateOf(chapterNumberText(safeTotal))
    }

    val startChapter = startText.toIntOrNull()
    val endChapter = endText.toIntOrNull()
    val startIndex = startChapter?.minus(1)
    val endIndex = endChapter?.minus(1)

    val startInvalid = startChapter != null && startChapter !in 1..safeTotal
    val endInvalid = endChapter != null && endChapter !in 1..safeTotal
    val orderInvalid = startChapter != null && endChapter != null && startChapter > endChapter
    val rangeError = when {
        safeTotal <= 0 -> stringResource(R.string.cache_range_empty_toc)
        startInvalid || endInvalid -> stringResource(R.string.cache_range_out_of_range, safeTotal)
        orderInvalid -> stringResource(R.string.cache_range_order_error)
        else -> null
    }
    val rangeSize = if (rangeError == null && startChapter != null && endChapter != null) {
        endChapter - startChapter + 1
    } else {
        null
    }

    LaunchedEffect(bookUrl, startIndex, endIndex, safeTotal) {
        if (startIndex == null || endIndex == null) return@LaunchedEffect
        if (startIndex < 0 || endIndex < startIndex || endIndex > safeTotal - 1) {
            return@LaunchedEffect
        }
        // 连续输入时只统计最后一次。
        kotlinx.coroutines.delay(250)
        onScanRange(startIndex, endIndex)
    }

    val rangePreview = preview?.takeIf {
        it.bookUrl == bookUrl && it.start == startIndex && it.end == endIndex
    }
    val confirmEnabled = rangeError == null && startIndex != null && endIndex != null

    AlertDialog(
        onDismissRequest = onDismissRequest,
        containerColor = LegadoTheme.colorScheme.surfaceContainer,
        title = { Text(stringResource(R.string.offline_cache)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                CachedSummary(
                    preview = rangePreview,
                    totalChapters = safeTotal,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.cache_range_title),
                    style = LegadoTheme.typography.labelMedium,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    TextButton(
                        onClick = {
                            startText = chapterNumberText(currentIndex + 1)
                            endText = chapterNumberText(safeTotal)
                        },
                        enabled = safeTotal > 0,
                    ) {
                        Text(stringResource(R.string.cache_range_from_current))
                    }
                    TextButton(
                        onClick = {
                            startText = chapterNumberText(1)
                            endText = chapterNumberText(safeTotal)
                        },
                        enabled = safeTotal > 0,
                    ) {
                        Text(stringResource(R.string.cache_range_all))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it.digitsOnly() },
                        label = { Text(stringResource(R.string.start_chapter)) },
                        singleLine = true,
                        isError = startInvalid || orderInvalid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { endText = it.digitsOnly() },
                        label = { Text(stringResource(R.string.end_chapter)) },
                        singleLine = true,
                        isError = endInvalid || orderInvalid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = when {
                        rangeError != null -> rangeError
                        rangePreview != null -> stringResource(
                            R.string.cache_range_summary_pending,
                            rangeSize ?: 0,
                            rangePreview.pendingChapters,
                            (rangeSize ?: 0) - rangePreview.pendingChapters,
                        )
                        rangeSize != null -> stringResource(R.string.cache_range_summary, rangeSize)
                        else -> ""
                    },
                    modifier = Modifier.padding(top = 8.dp),
                    style = LegadoTheme.typography.bodySmall,
                    color = if (rangeError != null) {
                        LegadoTheme.colorScheme.error
                    } else {
                        LegadoTheme.colorScheme.onSurfaceVariant
                    },
                )
                if (downloadTask.hasUnfinishedWork) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(
                            R.string.cache_task_running,
                            downloadTask.waitingCount,
                            downloadTask.runningCount,
                            downloadTask.pausedCount,
                            downloadTask.failedCount,
                        ),
                        style = LegadoTheme.typography.bodySmall,
                        color = LegadoTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = confirmEnabled,
                onClick = {
                    val start = startIndex ?: return@TextButton
                    val end = endIndex ?: return@TextButton
                    onDownload(start, end)
                },
            ) {
                Text(stringResource(R.string.start_cache))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun CachedSummary(
    preview: CacheRangePreview?,
    totalChapters: Int,
) {
    val text = when {
        totalChapters <= 0 -> stringResource(R.string.cache_range_empty_toc)
        preview == null -> stringResource(R.string.cache_progress_loading)
        else -> stringResource(
            R.string.cache_progress_summary,
            preview.cachedChapters,
            totalChapters,
        )
    }
    Text(
        text = text,
        style = LegadoTheme.typography.bodyMedium,
        color = LegadoTheme.colorScheme.onSurface,
    )
}

private fun String.digitsOnly(): String = filter { it.isDigit() }.take(7)
