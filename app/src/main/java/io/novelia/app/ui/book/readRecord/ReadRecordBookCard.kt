package io.novelia.app.ui.book.readRecord

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.data.entities.Book
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.data.novelia.WenkuVolumeBooks
import io.novelia.app.data.repository.resolveRecentBookCover
import io.novelia.app.domain.usecase.readRecord.ResolvedReadRecordBook
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.image.cover.CoilBookCover
import io.novelia.app.ui.widget.components.text.AppText

internal fun Book.readRecordCoverPath(
    parentCoverPath: String? = null,
    volumeCovers: List<String?> = emptyList(),
): String? = resolveRecentBookCover(
    origin = origin,
    coverPath = getDisplayCover(),
    parentCoverPath = parentCoverPath,
    volumeCovers = volumeCovers,
)

internal fun Book.readRecordDisplayCover(): String? {
    val parent = when (origin) {
        NoveliaBookMirror.ORIGIN_WENKU_VOLUME -> WenkuVolumeBooks.parentOf(this)
        NoveliaBookMirror.ORIGIN_WENKU -> this
        else -> null
    }
    return readRecordCoverPath(
        parentCoverPath = parent?.getDisplayCover(),
        volumeCovers = parent?.let(WenkuVolumeBooks::volumesOf)?.map { it.cover }.orEmpty(),
    )
}

internal fun Book.toResolvedReadRecordBook(): ResolvedReadRecordBook {
    val vars = variableMap
    return ResolvedReadRecordBook(
        bookUrl = bookUrl,
        origin = origin,
        titleJp = vars[NoveliaBookMirror.VAR_TITLE_JP]?.takeIf { it.isNotBlank() } ?: name,
        titleZh = vars[NoveliaBookMirror.VAR_TITLE_ZH]?.takeIf { it.isNotBlank() },
        coverPath = readRecordDisplayCover(),
    )
}

@Composable
fun ReadRecordBookCard(
    ui: ReadRecordBookUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LegadoTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!ui.coverPath.isNullOrBlank()) {
            CoilBookCover(
                name = ui.titlePrimary,
                author = ui.author,
                path = ui.coverPath,
                ignoreUseDefaultCover = true,
                modifier = Modifier.size(48.dp, 64.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppText(
                text = ui.titlePrimary,
                style = LegadoTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!ui.titleSecondary.isNullOrBlank()) {
                AppText(
                    text = ui.titleSecondary,
                    style = LegadoTheme.typography.bodyMedium,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (ui.infoLine.isNotBlank()) {
                AppText(
                    text = ui.infoLine,
                    style = LegadoTheme.typography.labelSmall,
                    color = LegadoTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailingContent?.invoke()
    }
}