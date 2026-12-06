package io.novelia.app.ui.config.searchPreset

import androidx.compose.runtime.Stable
import io.novelia.app.domain.tagdict.TagDictEntry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Stable
data class SearchPresetEditUiState(
    val presetId: String? = null,
    val name: String = "",
    val queryRaw: String = "",
    /** Cursor / selection end in [queryRaw]; used for insert-at-caret. */
    val cursor: Int = 0,
    val loading: Boolean = false,
    val isNew: Boolean = true,
    val insertAsExclude: Boolean = false,
    val tagDictCount: Int = 0,
    val tagSuggestions: ImmutableList<TagDictEntry> = persistentListOf(),
    val normalizedPreview: String = "",
    /** Bumped when query/cursor is changed programmatically (tag / operator insert). */
    val queryRevision: Int = 0,
)

sealed interface SearchPresetEditIntent {
    data class Initialize(
        val presetId: String?,
        val initialName: String = "",
        val initialQuery: String = "",
    ) : SearchPresetEditIntent

    data class UpdateName(val name: String) : SearchPresetEditIntent
    data class UpdateQuery(
        val queryRaw: String,
        val cursor: Int,
    ) : SearchPresetEditIntent

    data class SetInsertAsExclude(val exclude: Boolean) : SearchPresetEditIntent
    data class InsertTag(val entry: TagDictEntry) : SearchPresetEditIntent
    data class InsertOperator(val operator: String) : SearchPresetEditIntent
    data object Save : SearchPresetEditIntent
    data object OpenTagDict : SearchPresetEditIntent
}

sealed interface SearchPresetEditEffect {
    data class ShowMessage(val message: String) : SearchPresetEditEffect
    data object NavigateBack : SearchPresetEditEffect
    data object NavigateToTagDict : SearchPresetEditEffect
}
