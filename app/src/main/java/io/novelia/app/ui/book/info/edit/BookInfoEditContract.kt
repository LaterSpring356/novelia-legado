package io.novelia.app.ui.book.info.edit

import android.net.Uri
import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Stable
data class BookInfoEditUiState(
    val name: String = "",
    val author: String = "",
    val coverUrl: String? = null,
    val intro: String? = null,
    val remark: String? = null,
    val kindList: ImmutableList<String> = persistentListOf(),
    val originalKindList: ImmutableList<String> = persistentListOf(),
    val selectedType: BookInfoEditType = BookInfoEditType.TEXT,
    val fixedType: Boolean = false,
    val isLoaded: Boolean = false,
)

enum class BookInfoEditType {
    TEXT,
    AUDIO,
    IMAGE,
}

sealed interface BookInfoEditIntent {
    data class LoadBook(val bookUrl: String) : BookInfoEditIntent
    data class UpdateName(val name: String) : BookInfoEditIntent
    data class UpdateAuthor(val author: String) : BookInfoEditIntent
    data class UpdateCoverUrl(val coverUrl: String) : BookInfoEditIntent
    data class UpdateIntro(val intro: String) : BookInfoEditIntent
    data class UpdateRemark(val remark: String) : BookInfoEditIntent
    data class UpdateKinds(val kinds: ImmutableList<String>) : BookInfoEditIntent
    data object ResetKinds : BookInfoEditIntent
    data class UpdateBookType(val bookType: BookInfoEditType) : BookInfoEditIntent
    data class UpdateFixedType(val fixed: Boolean) : BookInfoEditIntent
    data object ResetCover : BookInfoEditIntent
    data object OpenChangeCoverSources : BookInfoEditIntent
    data object SelectCoverImage : BookInfoEditIntent
    data class CoverImageSelected(val uri: Uri) : BookInfoEditIntent
    data object Save : BookInfoEditIntent
    data object Cancel : BookInfoEditIntent
}

sealed interface BookInfoEditEffect {
    data object NavigateBack : BookInfoEditEffect
    data object SaveSucceeded : BookInfoEditEffect
    data object SaveFailed : BookInfoEditEffect
    data class OpenChangeCoverSources(
        val name: String,
        val author: String,
    ) : BookInfoEditEffect

    data object SelectCoverImage : BookInfoEditEffect
}
