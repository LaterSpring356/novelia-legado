package io.novelia.app.data.local.preferences

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

class LocalPreferencesRepository(private val context: Context) {

    private val dataStore = context.localDataStore

    suspend fun snapshot(): Preferences {
        return dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .first()
    }
    fun <T> getPreference(key: Preferences.Key<T>, defaultValue: T): Flow<T> {
        return dataStore.data
            .catch { exception ->
                if (exception is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { preferences ->
                preferences[key] ?: defaultValue
            }
    }

    suspend fun <T> updatePreference(key: Preferences.Key<T>, value: T) {
        dataStore.edit { preferences ->
            preferences[key] = value
        }
    }

    /** 一次 edit 原子写多个键（私密凭据要求 salt/信封/开关同生共死，不许半更新） */
    suspend fun updatePreferences(values: Map<Preferences.Key<*>, Any?>) {
        dataStore.edit { preferences ->
            values.forEach { (key, value) ->
                @Suppress("UNCHECKED_CAST")
                when (value) {
                    is Boolean -> preferences[key as Preferences.Key<Boolean>] = value
                    is Int -> preferences[key as Preferences.Key<Int>] = value
                    is Long -> preferences[key as Preferences.Key<Long>] = value
                    is Float -> preferences[key as Preferences.Key<Float>] = value
                    is String -> preferences[key as Preferences.Key<String>] = value
                }
            }
        }
    }
}

