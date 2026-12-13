// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.readaloud.cast

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.novelia.app.R
import io.novelia.app.data.entities.BgmPoolEntity
import io.novelia.app.data.entities.CastCharacter
import io.novelia.app.data.entities.RegexCastRule
import io.novelia.app.help.readaloud.cast.BgmPoolStore
import io.novelia.app.help.readaloud.cast.BookCastStore
import io.novelia.app.help.readaloud.cast.RegexCastRuleStore
import io.novelia.app.help.readaloud.cast.VoicePoolStore
import io.novelia.app.model.ReadBook
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CastHubViewModel(
    private val application: Application,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CastHubUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<CastHubEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    init {
        refresh()
    }

    fun onIntent(intent: CastHubIntent) {
        when (intent) {
            is CastHubIntent.SelectTab -> _uiState.update { it.copy(selectedTab = intent.tab) }
            CastHubIntent.Refresh -> refresh()
            CastHubIntent.ShowCreateDialog -> _uiState.update { it.copy(showCreateDialog = true) }
            CastHubIntent.DismissCreateDialog -> _uiState.update { it.copy(showCreateDialog = false) }
            is CastHubIntent.AddVoicePool -> launchIo {
                if (intent.label.isBlank()) return@launchIo
                VoicePoolStore.savePool(intent.label)
                _uiState.update { it.copy(showCreateDialog = false) }
                refreshInternal()
                toast(application.getString(R.string.cast_hub_saved))
            }

            is CastHubIntent.DeleteVoicePool -> launchIo {
                VoicePoolStore.deletePool(intent.label)
                refreshInternal()
            }

            is CastHubIntent.AddRegexRule -> launchIo {
                if (intent.name.isBlank() || intent.pattern.isBlank()) return@launchIo
                RegexCastRuleStore.saveRule(
                    RegexCastRule(
                        id = "",
                        name = intent.name,
                        pattern = intent.pattern,
                        voiceEffect = intent.voiceEffect.trim(),
                    )
                )
                _uiState.update { it.copy(showCreateDialog = false) }
                refreshInternal()
                toast(application.getString(R.string.cast_hub_saved))
            }

            is CastHubIntent.DeleteRegexRule -> launchIo {
                RegexCastRuleStore.deleteRule(intent.id)
                refreshInternal()
            }

            is CastHubIntent.AddCharacter -> launchIo {
                if (intent.name.isBlank()) return@launchIo
                val bookUrl = ReadBook.book?.bookUrl.orEmpty()
                BookCastStore.saveCharacter(
                    CastCharacter(
                        id = "",
                        bookUrl = bookUrl,
                        name = intent.name.trim(),
                        poolLabel = intent.poolLabel.trim().ifBlank { application.getString(R.string.cast_narrator) },
                        voiceEffect = intent.voiceEffect.trim(),
                    )
                )
                _uiState.update { it.copy(showCreateDialog = false) }
                refreshInternal()
                toast(application.getString(R.string.cast_hub_saved))
            }

            is CastHubIntent.DeleteCharacter -> launchIo {
                BookCastStore.deleteCharacter(intent.id)
                refreshInternal()
            }

            is CastHubIntent.AddBgmPool -> launchIo {
                if (intent.name.isBlank()) return@launchIo
                BgmPoolStore.savePool(BgmPoolEntity(name = intent.name, volume = intent.volume))
                _uiState.update { it.copy(showCreateDialog = false) }
                refreshInternal()
                toast(application.getString(R.string.cast_hub_saved))
            }

            is CastHubIntent.DeleteBgmPool -> launchIo {
                BgmPoolStore.deletePool(intent.name)
                refreshInternal()
            }
        }
    }

    private fun refresh() = launchIo { refreshInternal() }

    private suspend fun refreshInternal() {
        val pools = VoicePoolStore.listPools()
        val rules = RegexCastRuleStore.listRules()
        val chars = BookCastStore.listCharacters(ReadBook.book?.bookUrl.orEmpty())
        val bgms = BgmPoolStore.listPools()
        _uiState.update {
            it.copy(
                voicePools = pools.toImmutableList(),
                regexRules = rules.toImmutableList(),
                characters = chars.toImmutableList(),
                bgmPools = bgms.toImmutableList(),
            )
        }
    }

    private fun launchIo(block: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) { runCatching { block() } }
    }

    private fun toast(message: String) {
        _effects.tryEmit(CastHubEffect.ShowToast(message))
    }
}
