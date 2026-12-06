package io.novelia.app.ui.config.searchPreset

import androidx.compose.runtime.Stable
import io.novelia.app.domain.search.SearchQueryPreset
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Stable
data class SearchPresetConfigUiState(
    val presets: ImmutableList<SearchQueryPreset> = persistentListOf(),
    val editor: SearchPresetEditor? = null,
    val deletingId: String? = null,
    val showImportSheet: Boolean = false,
)

@Stable
data class SearchPresetEditor(
    val id: String? = null,
    val name: String = "",
    val queryRaw: String = "",
)

sealed interface SearchPresetConfigIntent {
    data object ShowAddEditor : SearchPresetConfigIntent
    data class ShowEditEditor(val id: String) : SearchPresetConfigIntent
    data object DismissEditor : SearchPresetConfigIntent
    data class SaveEditor(val name: String, val queryRaw: String) : SearchPresetConfigIntent
    data class ConfirmDelete(val id: String) : SearchPresetConfigIntent
    data object DismissDelete : SearchPresetConfigIntent
    data class Delete(val id: String) : SearchPresetConfigIntent
    data class SetImportSheetVisible(val visible: Boolean) : SearchPresetConfigIntent
    data class ImportText(val text: String) : SearchPresetConfigIntent
    data object Export : SearchPresetConfigIntent
    data object ShareAll : SearchPresetConfigIntent
    data class ShareOne(val id: String) : SearchPresetConfigIntent
}

sealed interface SearchPresetConfigEffect {
    data class ShowMessage(val message: String) : SearchPresetConfigEffect
    data class ExportJson(val json: String, val fileName: String) : SearchPresetConfigEffect
    data class ShareJson(val json: String, val title: String) : SearchPresetConfigEffect
}
