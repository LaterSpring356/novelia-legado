package io.novelia.app.help.config

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import io.novelia.app.data.local.preferences.LocalPreferencesKeys
import io.novelia.app.data.local.preferences.LocalPreferencesRepository
import io.novelia.app.utils.getBoolean
import io.novelia.app.utils.putBoolean
import io.novelia.app.utils.putLong
import io.novelia.app.utils.putString
import io.novelia.app.utils.remove
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.koin.java.KoinJavaComponent.get
import splitties.init.appCtx

@Suppress("ConstPropertyName")
object LocalConfig : SharedPreferences
by appCtx.getSharedPreferences("local", Context.MODE_PRIVATE) {

    private const val HTTP_TTS_VERSION = 6
    private const val TXT_TOC_RULE_VERSION = 3
    private const val DICT_RULE_VERSION = 2
    private const val TAG_DICT_VERSION = 1

    private val localPreferencesRepository: LocalPreferencesRepository
        by lazy { get(LocalPreferencesRepository::class.java) }

    var lastBackup: Long
        get() = runBlocking {
            localPreferencesRepository.getPreference(LocalPreferencesKeys.LAST_BACKUP, 0L).first()
        }
        set(value) {
            runBlocking {
                localPreferencesRepository.updatePreference(LocalPreferencesKeys.LAST_BACKUP, value)
            }
        }

    var privacyPolicyOk: Boolean
        get() = runBlocking {
            localPreferencesRepository.getPreference(LocalPreferencesKeys.PRIVACY_POLICY_OK, false)
                .first()
        }
        set(value) {
            runBlocking {
                localPreferencesRepository.updatePreference(
                    LocalPreferencesKeys.PRIVACY_POLICY_OK, value
                )
            }
        }

    var navExtended: Boolean
        get() = getBoolean("navExtended")
        set(value) {
            putBoolean("navExtended", value)
        }

    val readHelpVersionIsLast: Boolean
        get() = isLastVersion(1, "readHelpVersion", "firstRead")

    val backupHelpVersionIsLast: Boolean
        get() = isLastVersion(1, "backupHelpVersion", "firstBackup")

    val readMenuHelpVersionIsLast: Boolean
        get() = isLastVersion(1, "readMenuHelpVersion", "firstReadMenu")

    val ruleHelpVersionIsLast: Boolean
        get() = isLastVersion(1, "ruleHelpVersion")

    val needUpHttpTTS: Boolean
        get() = getInt("httpTtsVersion", 0) < HTTP_TTS_VERSION

    val needUpTxtTocRule: Boolean
        get() = getInt("txtTocRuleVersion", 0) < TXT_TOC_RULE_VERSION

    val needUpDictRule: Boolean
        get() = getInt("needUpDictRule", 0) < DICT_RULE_VERSION

    val needUpTagDict: Boolean
        get() = getInt("tagDictVersion", 0) < TAG_DICT_VERSION

    fun markHttpTTSUpToDate() = markDefaultDataVersion("httpTtsVersion", HTTP_TTS_VERSION)

    fun markTxtTocRuleUpToDate() =
        markDefaultDataVersion("txtTocRuleVersion", TXT_TOC_RULE_VERSION)

    fun markDictRuleUpToDate() = markDefaultDataVersion("needUpDictRule", DICT_RULE_VERSION)

    fun markTagDictUpToDate() = markDefaultDataVersion("tagDictVersion", TAG_DICT_VERSION)

    private fun markDefaultDataVersion(versionKey: String, version: Int) {
        if (getInt(versionKey, 0) < version) {
            edit { putInt(versionKey, version) }
        }
    }

    val isFirstOpenApp: Boolean
        get() = getBoolean("firstOpen", true)

    @Suppress("SameParameterValue")
    private fun isLastVersion(
        lastVersion: Int,
        versionKey: String,
        firstOpenKey: String? = null
    ): Boolean {
        var version = getInt(versionKey, 0)
        if (version == 0 && firstOpenKey != null) {
            if (!getBoolean(firstOpenKey, true)) {
                version = 1
            }
        }
        if (version < lastVersion) {
            edit { putInt(versionKey, lastVersion) }
            return false
        }
        return true
    }

    var bookInfoDeleteAlert: Boolean
        get() = getBoolean("bookInfoDeleteAlert", true)
        set(value) {
            putBoolean("bookInfoDeleteAlert", value)
        }

    var deleteBookOriginal: Boolean
        get() = getBoolean("deleteBookOriginal")
        set(value) {
            putBoolean("deleteBookOriginal", value)
        }

    var appCrash: Boolean
        get() = getBoolean("appCrash")
        set(value) {
            putBoolean("appCrash", value)
        }

}

