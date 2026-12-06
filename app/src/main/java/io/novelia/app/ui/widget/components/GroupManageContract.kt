package io.novelia.app.ui.widget.components

import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf

@Stable
data class GroupManageUiState(
    val selecting: Boolean = false,
    val selected: ImmutableSet<String> = persistentSetOf(),
    val pendingDelete: ImmutableSet<String> = persistentSetOf(),
)

sealed interface GroupManageIntent {
    data class StartSelection(val group: String? = null) : GroupManageIntent
    data object ExitSelection : GroupManageIntent
    data class Toggle(val group: String) : GroupManageIntent
    data object ToggleAll : GroupManageIntent
    data object RequestDelete : GroupManageIntent
    data object CancelDelete : GroupManageIntent
    data object ConfirmDelete : GroupManageIntent
}
