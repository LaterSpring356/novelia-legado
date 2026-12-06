package io.novelia.app.ui.book.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.tagdict.TagDictEntry
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.text.AppText
import kotlinx.collections.immutable.ImmutableList

@Composable
fun TagSuggestionDropdown(
    suggestions: ImmutableList<TagDictEntry>,
    dictCount: Int,
    onSelect: (TagDictEntry) -> Unit,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (dictCount == 0) {
        NormalCard(
            modifier = modifier
                .fillMaxWidth()
                .clickable(onClick = onImportClick),
            cornerRadius = 16.dp,
        ) {
            AppText(
                text = stringResource(R.string.tag_dict_import_placeholder),
                style = LegadoTheme.typography.bodyMedium,
                color = LegadoTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        return
    }
    if (suggestions.isEmpty()) return
    NormalCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
    ) {
        LazyColumn(
            modifier = Modifier.heightIn(max = 360.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            itemsIndexed(suggestions, key = { index, entry -> "$index:${entry.src}" }) { _, entry ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(entry) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    AppText(
                        text = entry.src,
                        style = LegadoTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(TAG_DICT_SOURCE_TAG),
                    )
                    if (entry.dst.isNotBlank() && entry.dst != entry.src) {
                        AppText(
                            text = stringResource(R.string.tag_dict_translation, entry.dst),
                            style = LegadoTheme.typography.bodySmall,
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(TAG_DICT_TRANSLATION_TAG),
                        )
                    }
                    if (entry.category.isNotBlank()) {
                        AppText(
                            text = entry.category,
                            style = LegadoTheme.typography.labelSmall,
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

internal const val TAG_DICT_SOURCE_TAG = "tag-dict-source"
internal const val TAG_DICT_TRANSLATION_TAG = "tag-dict-translation"
