// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.readaloud.cast

import androidx.compose.runtime.Stable
import io.novelia.app.data.entities.BgmPoolEntity
import io.novelia.app.data.entities.CastCharacter
import io.novelia.app.data.entities.RegexCastRule
import io.novelia.app.data.entities.VoicePoolEntity
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

enum class CastHubTab {
    VOICE_POOLS,
    REGEX_RULES,
    CHARACTERS,
    BGM_POOLS,
}

@Stable
data class CastHubUiState(
    val selectedTab: CastHubTab = CastHubTab.VOICE_POOLS,
    val voicePools: ImmutableList<VoicePoolEntity> = persistentListOf(),
    val regexRules: ImmutableList<RegexCastRule> = persistentListOf(),
    val characters: ImmutableList<CastCharacter> = persistentListOf(),
    val bgmPools: ImmutableList<BgmPoolEntity> = persistentListOf(),
    val showCreateDialog: Boolean = false,
)

sealed interface CastHubIntent {
    data class SelectTab(val tab: CastHubTab) : CastHubIntent
    data object Refresh : CastHubIntent
    data object ShowCreateDialog : CastHubIntent
    data object DismissCreateDialog : CastHubIntent
    data class AddVoicePool(val label: String) : CastHubIntent
    data class DeleteVoicePool(val label: String) : CastHubIntent
    data class AddRegexRule(val name: String, val pattern: String, val voiceEffect: String) : CastHubIntent
    data class DeleteRegexRule(val id: String) : CastHubIntent
    data class AddCharacter(val name: String, val poolLabel: String, val voiceEffect: String) : CastHubIntent
    data class DeleteCharacter(val id: String) : CastHubIntent
    data class AddBgmPool(val name: String, val volume: Float) : CastHubIntent
    data class DeleteBgmPool(val name: String) : CastHubIntent
}

sealed interface CastHubEffect {
    data class ShowToast(val message: String) : CastHubEffect
}
