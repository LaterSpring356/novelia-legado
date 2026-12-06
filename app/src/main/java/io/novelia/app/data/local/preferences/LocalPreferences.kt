package io.novelia.app.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

val Context.localDataStore: DataStore<Preferences> by preferencesDataStore(name = "local_ui_status")

object LocalPreferencesKeys {
    val SHOW_THEME_REFACTOR_TIP = booleanPreferencesKey("show_theme_refactor_tip")
    val SEARCH_LAYOUT_MODE = intPreferencesKey("search_layout_mode")
    val SEARCH_SCOPE = stringPreferencesKey("search_scope")
    val MATCH_MODE = intPreferencesKey("match_mode")
    val EXPLORE_LAYOUT_MODE = intPreferencesKey("explore_layout_mode")
    val EXPLORE_LAYOUT_GRID_PORTRAIT = intPreferencesKey("explore_layout_grid_portrait")
    val EXPLORE_LAYOUT_GRID_LANDSCAPE = intPreferencesKey("explore_layout_grid_landscape")
    val READ_URL_IN_BROWSER = booleanPreferencesKey("read_url_in_browser")
    val LAST_BACKUP = longPreferencesKey("last_backup")

    // 私密内容解锁（上游 7b1e90e02a）：下面几项是密码的校验值与生物快捷解锁信封。
    // salt/verifier 由密码派生，绝不存放明文密码；envelope 是 Keystore 中
    // 「每次使用都需生物验证」密钥加密后的密码，只有生物验证成功才能解开。
    // 这组键不进备份：local_ui_status DataStore 整体不在备份链路，换设备需重新设置。
    val PRIVATE_PASSWORD_SALT = stringPreferencesKey("private_password_salt")
    val PRIVATE_PASSWORD_VERIFIER = stringPreferencesKey("private_password_verifier")
    val PRIVATE_BIOMETRIC_ENABLED = booleanPreferencesKey("private_biometric_enabled")
    val PRIVATE_BIOMETRIC_ENVELOPE = stringPreferencesKey("private_biometric_envelope")
    val PRIVATE_BIOMETRIC_IV = stringPreferencesKey("private_biometric_iv")
    val PRIVATE_VERIFY_ON_ENTER_GROUP = booleanPreferencesKey("private_verify_on_enter_group")
    val PRIVATE_VERIFY_ON_OPEN_BOOK = booleanPreferencesKey("private_verify_on_open_book")
    val PRIVATE_VERIFY_ON_APP_START = booleanPreferencesKey("private_verify_on_app_start")
    val PRIVATE_UNLOCK_SCOPE = stringPreferencesKey("private_unlock_scope")

    // 私密功能总开关：关掉即整体休眠（不验证、不脱敏、不守卫），密码与标记都留着。
    // 默认关闭（上游 45d5f51d19）。
    val PRIVATE_ENABLED = booleanPreferencesKey("private_enabled")

    // "离开应用前有效"频率下的宽限期（秒）：0 = 离开即失效
    val PRIVATE_BACKGROUND_GRACE_SECONDS = intPreferencesKey("private_background_grace_seconds")

    // 悬浮窗/底栏胶囊（上游 db8e715d8a）：capsuleAutoCollapse 与上游既有键同名对齐
    val SHOW_READ_ALOUD_CAPSULE = booleanPreferencesKey("capsule_auto_show")
    val CAPSULE_AUTO_COLLAPSE = booleanPreferencesKey("capsuleAutoCollapse")
    val CAPSULE_OFFSET_X = floatPreferencesKey("read_aloud_capsule_offset_x")
    val CAPSULE_OFFSET_Y = floatPreferencesKey("read_aloud_capsule_offset_y")

    val PRIVACY_POLICY_OK = booleanPreferencesKey("privacy_policy_ok")
    val PERMISSION_CHECKED = booleanPreferencesKey("permission_checked")
    val DAILY_READING_GOAL_MINUTES = intPreferencesKey("daily_reading_goal_minutes")
    val HOME_SOURCE_SET_URL = stringPreferencesKey("home_source_set_url")
    val HOME_DASHBOARD_SECTIONS = stringPreferencesKey("home_dashboard_sections")

    // Change source options

    // Novelia search filters
    val NOVELIA_SEARCH_PROVIDERS = stringPreferencesKey("novelia_search_providers")
    val NOVELIA_SEARCH_TYPE = stringPreferencesKey("novelia_search_type")
    val NOVELIA_SEARCH_LEVEL = stringPreferencesKey("novelia_search_level")
    val NOVELIA_SEARCH_TRANSLATE = stringPreferencesKey("novelia_search_translate")
    val NOVELIA_SEARCH_SORT = stringPreferencesKey("novelia_search_sort")
    val NOVELIA_SEARCH_WORD_COUNT = stringPreferencesKey("novelia_search_word_count")
    val NOVELIA_SEARCH_WENKU_LEVEL = stringPreferencesKey("novelia_search_wenku_level")
    val NOVELIA_SEARCH_ACTIVE_SECTION = stringPreferencesKey("novelia_search_active_section")
    val NOVELIA_SEARCH_EDIT_MODE = stringPreferencesKey("novelia_search_edit_mode")
    val NOVELIA_TAG_DICT_SOURCE = stringPreferencesKey("novelia_tag_dict_source")
    val NOVELIA_TAG_DICT_LAST_UPDATE = longPreferencesKey("novelia_tag_dict_last_update")
}

