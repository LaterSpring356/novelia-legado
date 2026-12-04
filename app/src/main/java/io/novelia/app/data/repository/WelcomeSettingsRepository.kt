package io.novelia.app.data.repository

import androidx.core.content.edit
import io.novelia.app.data.novelia.NoveliaWebLanguageMode
import io.novelia.app.data.novelia.NoveliaWebReaderSettingsStore
import io.novelia.app.domain.gateway.WelcomePreferences
import io.novelia.app.domain.gateway.WelcomeSettingsGateway
import io.novelia.app.help.config.LocalConfig
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.ThemeConfigStore
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class WelcomeSettingsRepository(
    private val readStyleRepository: ReadStyleRepository,
) : WelcomeSettingsGateway {

    override suspend fun load(): WelcomePreferences = withContext(Dispatchers.IO) {
        WelcomePreferences(
            step = LocalConfig.getInt("welcomeStep", 0),
            themeMode = ThemeConfig.themeMode,
            appTheme = ThemeConfig.appTheme,
            language = NoveliaWebReaderSettingsStore.defaultLanguage().wire,
            textSize = ReadBookConfig.textSize,
            secondaryTextSize = ReadBookConfig.secondaryTextSize,
        )
    }

    override fun setThemeMode(value: String) {
        ThemeConfig.themeMode = value
        ThemeConfigStore.applyDayNightLive()
    }

    override fun setAppTheme(value: String): Boolean {
        if (value == "13") {
            if (ThemeConfig.bgImageLight.isNullOrEmpty() || ThemeConfig.bgImageDark.isNullOrEmpty()) {
                return false
            }
            ThemeConfig.containerOpacity = 0
        }
        ThemeConfig.appTheme = value
        return true
    }

    override suspend fun saveReadingPreferences(
        language: String,
        textSize: Int,
        secondaryTextSize: Int,
    ) {
        withContext(Dispatchers.IO) {
            synchronized(ReadBookConfig) {
                ReadBookConfig.textSize = textSize
                ReadBookConfig.secondaryTextSize = secondaryTextSize
                readStyleRepository.save(ReadBookConfig.configList, ReadBookConfig.shareConfig)
            }
            NoveliaWebReaderSettingsStore.saveDefaultLanguage(
                NoveliaWebLanguageMode.fromWire(language),
            )
        }
    }

    override suspend fun saveStep(step: Int) {
        withContext(Dispatchers.IO) {
            LocalConfig.edit(commit = true) { putInt("welcomeStep", step) }
        }
    }

    override suspend fun complete() {
        withContext(Dispatchers.IO) {
            LocalConfig.edit(commit = true) {
                putBoolean("firstOpen", false)
                remove("welcomeStep")
            }
        }
    }
}
