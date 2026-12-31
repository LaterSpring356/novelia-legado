package io.novelia.app.ui.book.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.search.SearchTag
import io.novelia.app.domain.search.SearchTagPolarity
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppDenseTextField
import io.novelia.app.ui.widget.components.button.series.SmallPlainButton
import io.novelia.app.ui.widget.components.icon.AppIcon
import io.novelia.app.ui.widget.components.icon.AppIcons
import io.novelia.app.ui.widget.components.text.AppText
import kotlinx.collections.immutable.ImmutableList

@Composable
fun SearchTagField(
    query: String,
    selectedTags: ImmutableList<SearchTag>,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onToggleChip: (Int) -> Unit,
    onRemoveChip: (Int) -> Unit,
    onClearAll: () -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = LegadoTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(
                modifier = Modifier.padding(horizontal = 8.dp),
                imageVector = AppIcons.Search,
                contentDescription = null,
            )

            if (selectedTags.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 220.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    selectedTags.forEachIndexed { index, chip ->
                        TagChip(
                            chip = chip,
                            onClick = { onToggleChip(index) },
                            onRemove = { onRemoveChip(index) },
                        )
                    }
                }
            }

            TagFieldInput(
                query = query,
                onQueryChange = onQueryChange,
                onSearch = onSearch,
                placeholder = placeholder.takeIf {
                    query.isBlank() && selectedTags.isEmpty()
                },
                modifier = Modifier.weight(1f),
                autoFocus = autoFocus,
            )

            if (query.isNotEmpty() || selectedTags.isNotEmpty()) {
                SmallPlainButton(
                    onClick = {
                        if (query.isNotEmpty()) {
                            onQueryChange("")
                        } else {
                            onClearAll()
                        }
                    },
                    icon = AppIcons.Close,
                    contentDescription = stringResource(R.string.clear),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TagChip(
    chip: SearchTag,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val chipShape = RoundedCornerShape(12.dp)
    val (containerColor, contentColor) = when (chip.polarity) {
        SearchTagPolarity.Include -> LegadoTheme.colorScheme.primaryContainer to LegadoTheme.colorScheme.onPrimaryContainer
        SearchTagPolarity.Exclude -> LegadoTheme.colorScheme.errorContainer to LegadoTheme.colorScheme.onErrorContainer
    }

    Surface(
        shape = chipShape,
        color = containerColor,
        modifier = Modifier
            .clip(chipShape)
            .combinedClickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = chip.displayDst,
                style = LegadoTheme.typography.labelMedium,
                color = contentColor,
            )
            if (chip.src != chip.displayDst) {
                AppText(
                    text = " / ${chip.src}",
                    style = LegadoTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.7f),
                )
            }
            Spacer(modifier = Modifier.width(2.dp))
            SmallPlainButton(
                onClick = onRemove,
                icon = AppIcons.Close,
                contentDescription = stringResource(R.string.close),
                iconSize = 14.dp,
                containerSize = DpSize(24.dp, 24.dp),
            )
        }
    }
}

@Composable
private fun TagFieldInput(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    placeholder: String?,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
) {
    val textFieldState = rememberTextFieldState(initialText = query)
    val focusRequester = remember { FocusRequester() }
    val latestOnQueryChange = rememberUpdatedState(onQueryChange)

    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            focusRequester.requestFocus()
        }
    }

    LaunchedEffect(query) {
        if (query != textFieldState.text.toString()) {
            textFieldState.edit {
                replace(0, length, query)
            }
        }
    }

    LaunchedEffect(textFieldState.text) {
        snapshotFlow { textFieldState.text.toString() }
            .collect { newText ->
                if (newText != query) {
                    latestOnQueryChange.value(newText)
                }
            }
    }

    AppDenseTextField(
        state = textFieldState,
        modifier = modifier
            .focusRequester(focusRequester),
        placeholder = placeholder?.let { { AppText(it) } },
        keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
        onKeyboardAction = {
            onSearch(textFieldState.text.toString())
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        backgroundColor = Color.Transparent,
    )
}
