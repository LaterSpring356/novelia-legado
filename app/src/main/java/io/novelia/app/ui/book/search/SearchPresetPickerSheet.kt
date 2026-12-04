package io.novelia.app.ui.book.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.search.SearchQueryPreset
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetActionStyle
import io.novelia.app.ui.widget.components.text.AppText
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.ImmutableList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchPresetPickerSheet(
    show: Boolean,
    presets: ImmutableList<SearchQueryPreset>,
    canSaveCurrent: Boolean,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit,
    onSaveCurrent: () -> Unit,
    onManage: () -> Unit,
) {
    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.search_query_preset),
        endSheetActions = persistentListOf(
            SheetAction(
                onClick = onSaveCurrent,
                enabled = canSaveCurrent,
                icon = Icons.Default.Add,
                contentDescription = stringResource(R.string.search_query_preset_save_current),
                compact = true,
                style = SheetActionStyle.PLAIN,
            ),
            SheetAction(
                onClick = onManage,
                icon = Icons.Default.Settings,
                contentDescription = stringResource(R.string.search_query_preset_manage),
                compact = true,
                style = SheetActionStyle.PLAIN,
            ),
        ),
    ) {
        if (presets.isEmpty()) {
            AppText(
                text = stringResource(R.string.search_query_preset_empty),
                color = LegadoTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(presets, key = { it.id }) { preset ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onApply(preset.id) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        AppText(text = preset.name)
                        AppText(
                            text = preset.queryRaw,
                            color = LegadoTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}
