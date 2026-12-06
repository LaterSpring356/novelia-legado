package io.novelia.app.ui.main.my

import android.app.Application
import androidx.compose.runtime.Stable
import androidx.lifecycle.viewModelScope
import io.novelia.app.base.BaseViewModel
import io.novelia.app.domain.novelia.NoveliaAuthRepository
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaCapabilities
import io.novelia.app.domain.novelia.NoveliaUserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Stable
data class MyUiState(
    val isNoveliaSignedIn: Boolean = false,
    val noveliaUsername: String? = null,
    val noveliaRole: NoveliaUserRole? = null,
    val noveliaCreatedAtMillis: Long? = null,
    val capabilities: NoveliaCapabilities = NoveliaCapabilities.from(null, null, 0L),
    val hasUnreadStrikes: Boolean = false,
)

sealed class PrefClickEvent {
    data class OpenUrl(val url: String) : PrefClickEvent()
    data class CopyUrl(val url: String) : PrefClickEvent()
    data class ShowMd(val title: String, val path: String) : PrefClickEvent()
    data class StartActivity(val destination: Class<*>, val configTag: String? = null) : PrefClickEvent()
    object OpenReadRecord : PrefClickEvent()
    object OpenBookCacheManage : PrefClickEvent()
    object OpenHighlightTagRule : PrefClickEvent()
    object OpenTagDict : PrefClickEvent()
    object OpenAbout : PrefClickEvent()
    object ExitApp : PrefClickEvent()
    object LogoutNovelia : PrefClickEvent()
}

class MyViewModel(
    application: Application,
    private val sessionGateway: NoveliaSessionGateway,
    private val authRepository: NoveliaAuthRepository,
) : BaseViewModel(application) {

    private fun sessionToUiState(session: NoveliaSession?): MyUiState {
        val capabilities = NoveliaCapabilities.from(
            user = session?.user,
            expiresAtMillis = session?.expiresAtMillis,
            nowMillis = System.currentTimeMillis(),
        )
        return MyUiState(
            isNoveliaSignedIn = session != null,
            noveliaUsername = session?.user?.displayName ?: session?.user?.username,
            noveliaRole = session?.user?.role,
            noveliaCreatedAtMillis = session?.user?.createdAtMillis,
            capabilities = capabilities,
        )
    }

    private var currentAccessToken: String? = null
    private val _uiState = MutableStateFlow(MyUiState())
    val uiState: StateFlow<MyUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionGateway.observeSession().collect { session ->
                currentAccessToken = session?.accessToken
                _uiState.update { current ->
                    sessionToUiState(session).copy(
                        hasUnreadStrikes = if (session == null) false else current.hasUnreadStrikes,
                    )
                }
            }
        }
    }

    fun refreshNoveliaAccount() {
        val accessToken = currentAccessToken ?: return
        viewModelScope.launch {
            runCatching { authRepository.getAttentionStatus() }
                .onSuccess { status ->
                    if (currentAccessToken == accessToken) {
                        _uiState.update { it.copy(hasUnreadStrikes = status.hasUnreadStrikes) }
                    }
                }
        }
    }

    fun onEvent(event: PrefClickEvent) {
        when (event) {
            PrefClickEvent.LogoutNovelia -> {
                viewModelScope.launch {
                    authRepository.logout()
                }
            }
            else -> Unit
        }
    }
}

