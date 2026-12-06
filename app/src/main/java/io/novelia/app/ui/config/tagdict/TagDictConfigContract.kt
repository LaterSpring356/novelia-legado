package io.novelia.app.ui.config.tagdict

import androidx.compose.runtime.Stable
import io.novelia.app.domain.tagdict.TagDictSource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Stable
data class TagDictConfigUiState(
    val count: Int = 0,
    val sourceUrl: String = "",
    val lastUpdate: Long = 0L,
    val importing: Boolean = false,
    val showUrlDialog: Boolean = false,
    val showImportSheet: Boolean = false,
    val sources: ImmutableList<TagDictSource> = persistentListOf(),
    val editingSourceId: String? = null,
    val deletingSourceId: String? = null,
)

sealed interface TagDictConfigIntent {
    data object Refresh : TagDictConfigIntent
    data object CheckUpdate : TagDictConfigIntent
    data class SetSourceUrl(val url: String) : TagDictConfigIntent
    data class ImportText(val text: String, val sourceId: String? = null) : TagDictConfigIntent
    data class UpdateSource(val id: String) : TagDictConfigIntent
    data class SetUrlDialogVisible(val visible: Boolean) : TagDictConfigIntent
    data class SetImportSheetVisible(val visible: Boolean) : TagDictConfigIntent
    data object Export : TagDictConfigIntent
    data class SetSourceEnabled(val id: String, val enabled: Boolean) : TagDictConfigIntent
    data class EditSource(val id: String) : TagDictConfigIntent
    data object DismissEditSource : TagDictConfigIntent
    data class SaveSource(val id: String, val name: String, val url: String) : TagDictConfigIntent
    data class ConfirmDeleteSource(val id: String) : TagDictConfigIntent
    data object DismissDeleteSource : TagDictConfigIntent
    data class DeleteSource(val id: String) : TagDictConfigIntent
}

sealed interface TagDictConfigEffect {
    data class ShowMessage(val message: String) : TagDictConfigEffect
    data class ExportJson(val json: String) : TagDictConfigEffect
}
