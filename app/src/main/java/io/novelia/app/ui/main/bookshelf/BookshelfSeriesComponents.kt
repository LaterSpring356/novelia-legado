// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.main.bookshelf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppTextFieldSurface
import io.novelia.app.ui.widget.components.alert.AppAlertDialog
import io.novelia.app.ui.widget.components.card.GlassCard
import io.novelia.app.ui.widget.components.image.cover.CoilBookCover
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenu
import io.novelia.app.ui.widget.components.menuItem.RoundDropdownMenuItem
import io.novelia.app.ui.widget.components.text.AppText
import kotlinx.collections.immutable.ImmutableList

/** 折叠态隐藏系列成员；展开态把成员按系列顺序置顶，保持非系列书原顺序。 */
internal fun foldSeriesBooks(
    books: List<BookUiItem>,
    series: List<BookshelfSeriesUi>,
    expandedSeriesIds: Set<String>,
): List<BookUiItem> {
    if (series.isEmpty()) return books
    val membersByUrl = series.flatMap { it.books }.associateBy { it.book.bookUrl }
    if (membersByUrl.isEmpty()) return books
    val expandedMembers = series
        .asSequence()
        .filter { it.name in expandedSeriesIds }
        .flatMap { it.books.asSequence() }
        .distinctBy { it.book.bookUrl }
        .toList()
    val remaining = books.filter { item ->
        item.book.bookUrl !in membersByUrl
    }
    return expandedMembers + remaining
}

@Composable
internal fun BookshelfSeriesRow(
    series: ImmutableList<BookshelfSeriesUi>,
    expandedSeriesIds: Set<String>,
    onToggleExpanded: (String) -> Unit,
    onRename: (String) -> Unit,
    onDissolve: (String) -> Unit,
    onSetCover: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (series.isEmpty()) return
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(series, key = { it.name }) { item ->
            BookshelfSeriesCard(
                series = item,
                expanded = item.name in expandedSeriesIds,
                onToggleExpanded = { onToggleExpanded(item.name) },
                onRename = { onRename(item.name) },
                onDissolve = { onDissolve(item.name) },
                onSetCover = { onSetCover(item.name) },
            )
        }
    }
}

@Composable
private fun BookshelfSeriesCard(
    series: BookshelfSeriesUi,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onRename: () -> Unit,
    onDissolve: () -> Unit,
    onSetCover: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    GlassCard(
        modifier = Modifier.width(112.dp),
        onClick = onToggleExpanded,
        onLongClick = { showMenu = true },
        cornerRadius = 12.dp,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
        ) {
            CoilBookCover(
                name = series.name,
                author = null,
                path = series.cover,
                radius = 8.dp,
                modifier = Modifier.fillMaxWidth(),
                sourceOrigin = null,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .background(LegadoTheme.colorScheme.primary, RoundedCornerShape(50))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                AppText(
                    text = if (series.books.size == 1) {
                        stringResource(R.string.bookshelf_series_one_volume)
                    } else {
                        stringResource(
                            R.string.bookshelf_series_volume_count,
                            series.books.size,
                        )
                    },
                    style = LegadoTheme.typography.labelSmall,
                    color = LegadoTheme.colorScheme.onPrimary,
                )
            }
        }
        AppText(
            text = series.name,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            style = LegadoTheme.typography.titleSmallEmphasized,
            color = LegadoTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }

    if (showMenu) {
        RoundDropdownMenu(
            expanded = true,
            onDismissRequest = { showMenu = false },
        ) { dismiss ->
            RoundDropdownMenuItem(
                text = stringResource(R.string.bookshelf_series_rename),
                onClick = {
                    dismiss()
                    showMenu = false
                    onRename()
                },
                leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null) },
            )
            RoundDropdownMenuItem(
                text = stringResource(R.string.bookshelf_series_set_cover),
                onClick = {
                    dismiss()
                    showMenu = false
                    onSetCover()
                },
                leadingIcon = { Icon(Icons.Default.Image, null) },
            )
            RoundDropdownMenuItem(
                text = stringResource(R.string.bookshelf_series_dissolve),
                onClick = {
                    dismiss()
                    showMenu = false
                    onDissolve()
                },
                leadingIcon = { Icon(Icons.Default.DeleteSweep, null) },
            )
        }
    }
}

@Composable
internal fun BookshelfSeriesNameDialog(
    show: Boolean,
    title: String,
    initialName: String,
    confirmText: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(show, initialName) { mutableStateOf(initialName) }
    val normalized = name.trim()
    AppAlertDialog(
        show = show,
        onDismissRequest = onDismiss,
        title = title,
        content = {
            AppTextFieldSurface(
                value = name,
                onValueChange = { name = it.take(80) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { AppText(stringResource(R.string.bookshelf_series_name_hint)) },
                singleLine = true,
            )
        },
        confirmText = confirmText,
        confirmEnabled = normalized.isNotEmpty(),
        onConfirm = { onConfirm(normalized) },
        dismissText = stringResource(R.string.cancel),
        onDismiss = onDismiss,
    )
}
