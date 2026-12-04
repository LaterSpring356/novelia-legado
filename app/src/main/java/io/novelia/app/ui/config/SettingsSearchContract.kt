// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.config

import androidx.compose.runtime.Stable
import androidx.navigation3.runtime.NavKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Stable
internal data class SettingsSearchItem(
    val title: String,
    val groupTitle: String,
    val keywords: String,
    val route: NavKey,
)

@Stable
internal data class SettingsSearchUiState(
    val query: String = "",
    val results: ImmutableList<SettingsSearchItem> = persistentListOf(),
)

internal sealed interface SettingsSearchIntent {
    data class QueryChanged(val query: String) : SettingsSearchIntent
    data class IndexChanged(val entries: ImmutableList<SettingsSearchItem>) : SettingsSearchIntent
    data class OpenSetting(val route: NavKey) : SettingsSearchIntent
}

internal sealed interface SettingsSearchEffect {
    data class OpenSetting(val route: NavKey) : SettingsSearchEffect
}
