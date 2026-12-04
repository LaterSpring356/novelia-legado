package io.novelia.app.ui.widget.components.conflict

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.model.ConflictBookSummary
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.image.cover.CoilBookCover
import io.novelia.app.ui.widget.components.text.AppText

/**
 * 冲突/副本清单里的一本书（上游 be4c339caf 的 ConflictBookCard，按我们组件库自绘）。
 *
 * 只做展示与点击：封面 + 书名 + 作者 + 书源 + 章节数，点击整卡交由调用方决定去向
 * （打开该副本 / 选中做迁移目标）。
 */
@Composable
fun ConflictBookCard(
    summary: ConflictBookSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NormalCard(
        modifier = modifier,
        onClick = onClick,
        containerColor = LegadoTheme.colorScheme.surfaceContainerHigh,
        contentColor = LegadoTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CoilBookCover(
                name = summary.name,
                author = summary.author,
                path = summary.displayCover,
                sourceOrigin = summary.origin,
                modifier = Modifier
                    .width(52.dp)
                    .aspectRatio(5f / 7f),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AppText(
                    text = summary.name,
                    style = LegadoTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (summary.author.isNotBlank()) {
                    AppText(
                        text = summary.author,
                        style = LegadoTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AppText(
                    text = summary.sourceName,
                    style = LegadoTheme.typography.labelMedium,
                    color = LegadoTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.all_chapter_num, summary.totalChapterNum),
                    style = LegadoTheme.typography.labelSmall,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
