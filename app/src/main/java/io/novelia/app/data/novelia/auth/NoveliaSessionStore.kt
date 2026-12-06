package io.novelia.app.data.novelia.auth

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.novelia.app.data.novelia.api.AuthTokenProvider
import io.novelia.app.data.repository.dataStore
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.novelia.NoveliaUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class NoveliaSessionStore(
    private val context: Context,
) : AuthTokenProvider, NoveliaSessionGateway {

    private val dataStore = context.dataStore

    override suspend fun accessToken(): String? {
        return dataStore.data.first()[AccessTokenKey]?.takeIf { it.isNotBlank() }
    }

    override suspend fun getSession(): NoveliaSession? {
        return sessionFromPrefs(dataStore.data.first())
    }

    override fun observeSession(): Flow<NoveliaSession?> {
        return dataStore.data
            .map { sessionFromPrefs(it) }
            .distinctUntilChanged()
    }

    suspend fun saveSession(session: NoveliaSession) {
        dataStore.edit { prefs ->
            prefs[AccessTokenKey] = session.accessToken
            session.refreshToken?.let { prefs[RefreshTokenKey] = it } ?: prefs.remove(RefreshTokenKey)
            session.user?.id?.let { prefs[UserIdKey] = it } ?: prefs.remove(UserIdKey)
            session.user?.username?.let { prefs[UsernameKey] = it } ?: prefs.remove(UsernameKey)
            session.user?.displayName?.let { prefs[DisplayNameKey] = it } ?: prefs.remove(DisplayNameKey)
            session.user?.avatar?.let { prefs[AvatarKey] = it } ?: prefs.remove(AvatarKey)
        }
    }

    suspend fun clearSession() {
        dataStore.edit { prefs ->
            prefs.remove(AccessTokenKey)
            prefs.remove(RefreshTokenKey)
            prefs.remove(UserIdKey)
            prefs.remove(UsernameKey)
            prefs.remove(DisplayNameKey)
            prefs.remove(AvatarKey)
        }
    }

    private fun sessionFromPrefs(prefs: Preferences): NoveliaSession? {
        val accessToken = prefs[AccessTokenKey]?.takeIf { it.isNotBlank() } ?: return null
        val claims = NoveliaJwtClaims.parse(accessToken)
        val userId = prefs[UserIdKey]
        val username = prefs[UsernameKey]
        val displayName = prefs[DisplayNameKey]
        val avatar = prefs[AvatarKey]
        val tokenUser = claims?.toUser(username)
        return NoveliaSession(
            accessToken = accessToken,
            refreshToken = prefs[RefreshTokenKey],
            user = if (userId == null && username == null && displayName == null && avatar == null) {
                tokenUser
            } else {
                NoveliaUser(
                    id = userId ?: tokenUser?.id,
                    username = username ?: tokenUser?.username,
                    displayName = displayName,
                    avatar = avatar,
                    role = tokenUser?.role,
                    createdAtMillis = tokenUser?.createdAtMillis,
                )
            },
            expiresAtMillis = claims?.expiresAtMillis,
        )
    }

    private companion object {
        val AccessTokenKey = stringPreferencesKey("novelia_access_token")
        val RefreshTokenKey = stringPreferencesKey("novelia_refresh_token")
        val UserIdKey = stringPreferencesKey("novelia_user_id")
        val UsernameKey = stringPreferencesKey("novelia_username")
        val DisplayNameKey = stringPreferencesKey("novelia_display_name")
        val AvatarKey = stringPreferencesKey("novelia_avatar")
    }
}

