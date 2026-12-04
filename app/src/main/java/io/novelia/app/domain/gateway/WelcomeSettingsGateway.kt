package io.novelia.app.domain.gateway

data class WelcomePreferences(
    val step: Int = 0,
    val themeMode: String = "0",
    val appTheme: String = "0",
    val language: String = "zh-jp",
    val textSize: Int = 20,
    val secondaryTextSize: Int = 16,
)

interface WelcomeSettingsGateway {
    suspend fun load(): WelcomePreferences
    fun setThemeMode(value: String)
    fun setAppTheme(value: String): Boolean
    suspend fun saveReadingPreferences(language: String, textSize: Int, secondaryTextSize: Int)
    suspend fun saveStep(step: Int)
    suspend fun complete()
}
