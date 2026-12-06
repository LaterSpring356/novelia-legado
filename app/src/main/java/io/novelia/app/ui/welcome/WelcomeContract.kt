package io.novelia.app.ui.welcome

import androidx.compose.runtime.Stable
import io.novelia.app.data.novelia.NoveliaWebLanguageMode

@Stable
data class WelcomeUiState(
    val loading: Boolean = true,
    val saving: Boolean = false,
    val loadFailed: Boolean = false,
    val step: Int = 0,
    val themeMode: String = "0",
    val appTheme: String = "0",
    val language: NoveliaWebLanguageMode = NoveliaWebLanguageMode.ZhJp,
    val textSize: Int = 20,
    val secondaryTextSize: Int = 16,
    val practicePage: Int = 1,
    val practiceMenuVisible: Boolean = false,
)

sealed interface WelcomeIntent {
    data object Next : WelcomeIntent
    data object Back : WelcomeIntent
    data object Retry : WelcomeIntent
    data class SetThemeMode(val value: String) : WelcomeIntent
    data class SetAppTheme(val value: String) : WelcomeIntent
    data class SetLanguage(val value: NoveliaWebLanguageMode) : WelcomeIntent
    data class SetTextSize(val value: Int) : WelcomeIntent
    data class SetSecondaryTextSize(val value: Int) : WelcomeIntent
    data class PracticeTurnPage(val delta: Int) : WelcomeIntent
    data object PracticeToggleMenu : WelcomeIntent
}

sealed interface WelcomeEffect {
    data object Finished : WelcomeEffect
    data class ShowToast(val messageRes: Int) : WelcomeEffect
}
