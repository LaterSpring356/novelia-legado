package io.novelia.app.data.repository

import android.content.Context
import androidx.core.content.edit
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import io.novelia.app.constant.PreferKey
import io.novelia.app.help.config.compatDsString
import io.novelia.app.utils.defaultSharedPreferences
import io.novelia.app.utils.removePref
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    produceMigrations = { context ->
        listOf(
            SharedPreferencesMigration(
                context,
                "${context.packageName}_preferences"
            ),
            LegacyReadButtonPrefsMigration(context),
        )
    }
)

internal data class LegacyReadButtonPrefsSnapshot(
    val titleBarButtons: String?,
    val bottomBarButtons: String?,
    val titleBarActions: String?,
    val hasLegacyEntries: Boolean =
        titleBarButtons != null || bottomBarButtons != null || titleBarActions != null,
)

/**
 * 将旧版独立 SharedPreferences（`title_bar_icons` / `tool_button_config` / `title_bar_actions`）
 * 中的阅读菜单按钮配置在 DataStore 初始化阶段迁入 `settings` DataStore，并在落盘确认后由
 * DataStore 的 [cleanUp] 清理旧键，避免升级后首次开书前备份遗漏或 UI 首帧闪烁默认布局。
 */
internal class LegacyReadButtonPrefsMigration(
    private val readLegacy: () -> LegacyReadButtonPrefsSnapshot,
    private val clearLegacy: () -> Unit,
) : DataMigration<Preferences> {

    constructor(context: Context) : this(
        readLegacy = { readLegacyReadButtonPrefs(context) },
        clearLegacy = { clearLegacyReadButtonPrefs(context) },
    )

    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        readLegacy().hasLegacyEntries

    override suspend fun migrate(currentData: Preferences): Preferences =
        mergeLegacyReadButtonPrefs(currentData, readLegacy())

    override suspend fun cleanUp() {
        clearLegacy()
    }

    internal companion object {
        const val TITLE_BAR_ICON_PREFS = "title_bar_icons"
        const val TITLE_BAR_ICON_KEY = "icons"
        const val TOOL_BUTTON_PREFS = "tool_button_config"
        const val TOOL_BUTTON_KEY = "tool_buttons"
        const val TITLE_BAR_ACTION_PREFS = "title_bar_actions"
        const val TITLE_BAR_ACTION_KEY = "actions"
        const val LEGACY_MIGRATED_FLAG_PREFS = "read_menu_button_migration"

        fun readLegacyReadButtonPrefs(context: Context): LegacyReadButtonPrefsSnapshot {
            val titleBarPrefs = context.getSharedPreferences(
                TITLE_BAR_ICON_PREFS,
                Context.MODE_PRIVATE,
            )
            val toolButtonPrefs = context.getSharedPreferences(
                TOOL_BUTTON_PREFS,
                Context.MODE_PRIVATE,
            )
            val titleBarActionPrefs = context.getSharedPreferences(
                TITLE_BAR_ACTION_PREFS,
                Context.MODE_PRIVATE,
            )
            val hasEntries =
                titleBarPrefs.contains(TITLE_BAR_ICON_KEY) ||
                    toolButtonPrefs.contains(TOOL_BUTTON_KEY) ||
                    titleBarActionPrefs.contains(TITLE_BAR_ACTION_KEY)
            return LegacyReadButtonPrefsSnapshot(
                titleBarButtons = titleBarPrefs.all[TITLE_BAR_ICON_KEY] as? String,
                bottomBarButtons = toolButtonPrefs.all[TOOL_BUTTON_KEY] as? String,
                titleBarActions = titleBarActionPrefs.all[TITLE_BAR_ACTION_KEY] as? String,
                hasLegacyEntries = hasEntries,
            )
        }

        fun clearLegacyReadButtonPrefs(context: Context) {
            removeLegacyKey(context, TITLE_BAR_ICON_PREFS, TITLE_BAR_ICON_KEY)
            removeLegacyKey(context, TOOL_BUTTON_PREFS, TOOL_BUTTON_KEY)
            removeLegacyKey(context, TITLE_BAR_ACTION_PREFS, TITLE_BAR_ACTION_KEY)
            context.deleteSharedPreferences(LEGACY_MIGRATED_FLAG_PREFS)
        }

        private fun removeLegacyKey(context: Context, prefsName: String, key: String) {
            val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            if (prefs.contains(key)) {
                prefs.edit(commit = true) { remove(key) }
            }
            if (prefs.all.isEmpty()) {
                context.deleteSharedPreferences(prefsName)
            }
        }
    }
}

internal fun mergeLegacyReadButtonPrefs(
    currentData: Preferences,
    legacy: LegacyReadButtonPrefsSnapshot,
): Preferences = currentData.toMutablePreferences().apply {
    if (currentData.compatDsString(PreferKey.titleBarButtons).isNullOrBlank()) {
        legacy.titleBarButtons?.takeIf { it.isNotBlank() }?.let {
            this[stringPreferencesKey(PreferKey.titleBarButtons)] = it
        }
    }
    if (currentData.compatDsString(PreferKey.bottomBarButtons).isNullOrBlank()) {
        legacy.bottomBarButtons?.takeIf { it.isNotBlank() }?.let {
            this[stringPreferencesKey(PreferKey.bottomBarButtons)] = it
        }
    }
    if (currentData.compatDsString(PreferKey.titleBarActions).isNullOrBlank()) {
        legacy.titleBarActions?.takeIf { it.isNotBlank() }?.let {
            this[stringPreferencesKey(PreferKey.titleBarActions)] = it
        }
    }
}

/**
 * 设置仓储
 * 以 DataStore 为唯一写入源，读取以 DataStore 为准。
 * SP 同步由 PrefDelegate 双写保证（阶段 1），此处不再回写 SP。
 */
class SettingsRepository(private val context: Context) {

    private val dataStore = context.dataStore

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

    // String 类型的快捷访问
    fun getString(key: String, defaultValue: String = ""): Flow<String> =
        getPreference(stringPreferencesKey(key), defaultValue)

    suspend fun putString(key: String, value: String) =
        updatePreference(stringPreferencesKey(key), value)

    suspend fun putStrings(values: Map<String, String>) {
        dataStore.edit { preferences ->
            values.forEach { (key, value) ->
                preferences[stringPreferencesKey(key)] = value
            }
        }
    }

    // Int 类型的快捷访问
    fun getInt(key: String, defaultValue: Int = 0): Flow<Int> =
        getPreference(intPreferencesKey(key), defaultValue)

    suspend fun putInt(key: String, value: Int) =
        updatePreference(intPreferencesKey(key), value)

    // Boolean 类型的快捷访问
    fun getBoolean(key: String, defaultValue: Boolean = false): Flow<Boolean> =
        getPreference(booleanPreferencesKey(key), defaultValue)

    suspend fun putBoolean(key: String, value: Boolean) =
        updatePreference(booleanPreferencesKey(key), value)

    // Long 类型的快捷访问
    fun getLong(key: String, defaultValue: Long = 0L): Flow<Long> =
        getPreference(longPreferencesKey(key), defaultValue)

    suspend fun putLong(key: String, value: Long) =
        updatePreference(longPreferencesKey(key), value)

    // Float 类型的快捷访问
    fun getFloat(key: String, defaultValue: Float = 0f): Flow<Float> =
        getPreference(floatPreferencesKey(key), defaultValue)

    suspend fun putFloat(key: String, value: Float) =
        updatePreference(floatPreferencesKey(key), value)

    // Set<String> 类型的快捷访问
    fun getStringSet(key: String, defaultValue: Set<String> = emptySet()): Flow<Set<String>> =
        getPreference(stringSetPreferencesKey(key), defaultValue)

    suspend fun putStringSet(key: String, value: Set<String>) =
        updatePreference(stringSetPreferencesKey(key), value)

    // 批量从 Map 恢复到 DataStore (用于兼容 Restore 逻辑)
    suspend fun batchPutFromMap(map: Map<String, *>) {
        dataStore.edit { preferences ->
            map.forEach { (key, value) ->
                when (value) {
                    is String -> preferences[stringPreferencesKey(key)] = value
                    is Int -> preferences[intPreferencesKey(key)] = value
                    is Boolean -> preferences[booleanPreferencesKey(key)] = value
                    is Long -> preferences[longPreferencesKey(key)] = value
                    is Float -> preferences[floatPreferencesKey(key)] = value
                    is Set<*> -> {
                        @Suppress("UNCHECKED_CAST")
                        preferences[stringSetPreferencesKey(key)] = value as Set<String>
                    }
                }
            }
        }
    }

    /**
     * DataStore 迁移后同步校验：确保 SP 中的主题配置值未被迁移过程丢失。
     *
     * SharedPreferencesMigration 在首次访问 DataStore 时运行，将 SP 值复制到 DataStore。
     * 在某些场景下（进程被杀、ROM 行为等），迁移可能导致 SP 中的值丢失。
     * 此方法从 DataStore 读取关键主题配置，如果 SP 中缺失则补写回去。
     */
    suspend fun postMigrationSync() {
        val prefs = dataStore.data.first()
        val sp = context.defaultSharedPreferences
        val themeKeys = listOf(
            PreferKey.composeEngine,
            PreferKey.appTheme,
            PreferKey.themeMode,
            PreferKey.paletteStyle,
            PreferKey.materialVersion,
            PreferKey.customContrast,
            PreferKey.customMode,
        )
        var needsWrite = false
        val editor = mutableMapOf<String, String>()
        for (key in themeKeys) {
            if (!sp.contains(key)) {
                val dsValue = runCatching { prefs[stringPreferencesKey(key)] }.getOrNull()
                if (dsValue != null) {
                    editor[key] = dsValue
                    needsWrite = true
                }
            }
        }
        if (needsWrite) {
            sp.edit {
                editor.forEach { (key, value) ->
                    putString(key, value)
                }
            }
        }
    }

    // 移除配置
    suspend fun remove(key: String) {
        dataStore.edit { preferences ->
            preferences.remove(stringPreferencesKey(key))
            preferences.remove(intPreferencesKey(key))
            preferences.remove(booleanPreferencesKey(key))
            preferences.remove(longPreferencesKey(key))
            preferences.remove(floatPreferencesKey(key))
        }
        context.removePref(key)
    }
}

