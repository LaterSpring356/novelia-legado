package io.novelia.app.data.novelia.forum

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.novelia.app.data.repository.dataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

interface ForumBlacklistGateway {
    fun observe(): Flow<Set<String>>
    suspend fun add(username: String)
    suspend fun remove(username: String)
}

/**
 * Local-only username blacklist for forum comments (mirrors upstream frontend blacklist).
 */
class ForumBlacklistStore(
    private val context: Context,
) : ForumBlacklistGateway {
    private val dataStore = context.dataStore

    override fun observe(): Flow<Set<String>> {
        return dataStore.data.map { prefs ->
            prefs[KEY]?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet().orEmpty()
        }
    }

    override suspend fun add(username: String) {
        val key = username.trim()
        if (key.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[KEY].orEmpty().toMutableSet()
            current.add(key)
            prefs[KEY] = current
        }
    }

    override suspend fun remove(username: String) {
        val key = username.trim()
        if (key.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[KEY].orEmpty().toMutableSet()
            current.remove(key)
            prefs[KEY] = current
        }
    }

    private companion object {
        val KEY = stringSetPreferencesKey("novelia_forum_blacklist")
    }
}

/** In-memory blacklist for JVM unit tests. */
class InMemoryForumBlacklistStore : ForumBlacklistGateway {
    private val state = MutableStateFlow<Set<String>>(emptySet())
    override fun observe(): Flow<Set<String>> = state
    override suspend fun add(username: String) {
        val key = username.trim()
        if (key.isEmpty()) return
        state.update { it + key }
    }
    override suspend fun remove(username: String) {
        val key = username.trim()
        if (key.isEmpty()) return
        state.update { it - key }
    }
}

