package io.novelia.app.ui.widget.components.card

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.text.AnimatedTextLine
import io.novelia.app.ui.book.info.HighlightedTag

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HighlightTagRow(
    tags: List<HighlightedTag>,
    modifier: Modifier = Modifier,
    onTagClick: ((String) -> Unit)? = null,
) {
    if (tags.isEmpty()) return

    if (tags.size == 1) {
        HighlightTagItem(tag = tags[0], onTagClick = onTagClick)
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tags.forEachIndexed { index, tag ->
                if (index > 0) {
                    VerticalDivider(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .fillMaxHeight(0.5f),
                        thickness = 0.5.dp,
                        color = LegadoTheme.colorScheme.outlineVariant,
                    )
                }
                HighlightTagItem(
                    tag = tag,
                    modifier = Modifier.weight(1f),
                    onTagClick = onTagClick,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HighlightTagItem(
    tag: HighlightedTag,
    modifier: Modifier = Modifier,
    onTagClick: ((String) -> Unit)? = null,
) {
    Column(
        modifier = modifier.padding(vertical = 8.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        tag.title?.let {
            AnimatedTextLine(
                text = it,
                style = LegadoTheme.typography.labelSmall,
                color = LegadoTheme.colorScheme.onSurfaceVariant,
            )
        }

        val label = tag.matchedLabels.joinToString(" · ")
        AnimatedTextLine(
            text = label,
            modifier = Modifier
                .basicMarquee()
                .then(
                    if (onTagClick != null && tag.matchedLabels.size == 1) {
                        Modifier.clickable { onTagClick(tag.matchedLabels.first()) }
                    } else if (onTagClick != null) {
                        // Multi-label highlight: tap searches the joined display as one tag token.
                        Modifier.clickable { onTagClick(tag.matchedLabels.first()) }
                    } else {
                        Modifier
                    },
                ),
            style = LegadoTheme.typography.titleMediumEmphasized,
            color = LegadoTheme.colorScheme.secondary,
            maxLines = 1,
        )
    }
}
