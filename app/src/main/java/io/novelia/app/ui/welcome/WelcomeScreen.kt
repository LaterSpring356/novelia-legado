package io.novelia.app.ui.welcome

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.novelia.app.R
import io.novelia.app.data.novelia.NoveliaWebLanguageMode
import io.novelia.app.ui.config.themeConfig.ThemeCard
import io.novelia.app.ui.config.themeConfig.ThemeColorSelector
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.config.themeConfig.ThemeModeSelector
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.button.ChoiceCard
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.AppSlider
import io.novelia.app.ui.widget.components.button.PrimaryButton
import io.novelia.app.ui.widget.components.button.SecondaryButton
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.text.AppText
import io.novelia.app.ui.widget.components.topbar.GlassMediumFlexibleTopAppBar
import kotlin.math.roundToInt

@Composable
fun WelcomeScreen(state: WelcomeUiState, onIntent: (WelcomeIntent) -> Unit) {
    BackHandler(enabled = state.step > 0 || state.saving) { onIntent(WelcomeIntent.Back) }
    AppScaffold(
        disableHazeSource = true,
        topBar = {
            GlassMediumFlexibleTopAppBar(title = stringResource(R.string.welcome_app_title))
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                    )
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.step > 0) {
                    SecondaryButton(
                        text = stringResource(R.string.welcome_previous),
                        enabled = !state.loading && !state.saving,
                        onClick = { onIntent(WelcomeIntent.Back) },
                    )
                }
                PrimaryButton(
                    text = stringResource(
                        when {
                            state.loadFailed -> R.string.welcome_retry
                            state.saving -> R.string.welcome_saving
                            state.step == 2 -> R.string.welcome_finish
                            else -> R.string.welcome_next
                        },
                    ),
                    enabled = !state.loading && !state.saving,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onIntent(if (state.loadFailed) WelcomeIntent.Retry else WelcomeIntent.Next)
                    },
                )
            }
        },
    ) { padding ->
        key(state.step) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                AppText(
                    text = stringResource(R.string.welcome_step, state.step + 1, 3),
                    color = LegadoTheme.colorScheme.primary,
                    style = LegadoTheme.typography.labelLarge,
                )
                LinearProgressIndicator(
                    progress = { (state.step + 1) / 3f },
                    modifier = Modifier.fillMaxWidth(),
                )
                AppText(
                    text = stringResource(
                        when (state.step) {
                            0 -> R.string.welcome_theme_title
                            1 -> R.string.welcome_reading_title
                            else -> R.string.welcome_tutorial_title
                        },
                    ),
                    style = LegadoTheme.typography.headlineMedium,
                )
                when {
                    state.loading -> AppText(stringResource(R.string.welcome_loading))
                    state.loadFailed -> AppText(stringResource(R.string.welcome_load_failed))
                    state.step == 0 -> WelcomeTheme(state, onIntent)
                    state.step == 1 -> WelcomeReading(state, onIntent)
                    else -> WelcomeTutorial(state, onIntent)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun WelcomeTheme(state: WelcomeUiState, onIntent: (WelcomeIntent) -> Unit) {
    val context = LocalContext.current
    AppText(stringResource(R.string.welcome_theme_summary))
    ThemeModeSelector(state.themeMode) { onIntent(WelcomeIntent.SetThemeMode(it)) }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        ThemeCard(
            context = context,
            value = state.appTheme,
            isDark = LegadoTheme.isDark,
            isAmoled = ThemeConfig.isPureBlack,
            paletteStyle = ThemeConfig.paletteStyle,
            customLightSeedColor = ThemeConfig.cPrimary,
            customNightSeedColor = ThemeConfig.cNPrimary,
        )
    }
    val labels = stringArrayResource(R.array.themes_item)
    val values = stringArrayResource(R.array.themes_value)
    ThemeColorSelector(
        context = context,
        themes = labels.zip(values),
        selectedTheme = state.appTheme,
        isDark = LegadoTheme.isDark,
        isAmoled = ThemeConfig.isPureBlack,
        paletteStyle = ThemeConfig.paletteStyle,
        customLightSeedColor = ThemeConfig.cPrimary,
        customNightSeedColor = ThemeConfig.cNPrimary,
        onThemeSelected = { onIntent(WelcomeIntent.SetAppTheme(it)) },
    )
}

@Composable
private fun WelcomeReading(state: WelcomeUiState, onIntent: (WelcomeIntent) -> Unit) {
    AppText(stringResource(R.string.welcome_reading_summary))
    AppText(stringResource(R.string.welcome_language), style = LegadoTheme.typography.titleMedium)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        NoveliaWebLanguageMode.entries.forEach { language ->
            ChoiceCard(
                label = languageLabel(language),
                selected = state.language == language,
                onClick = { onIntent(WelcomeIntent.SetLanguage(language)) },
            )
        }
    }
    AppText(
        stringResource(R.string.welcome_text_size, state.textSize),
        style = LegadoTheme.typography.titleMedium,
    )
    AppSlider(
        value = state.textSize.toFloat(),
        valueRange = 5f..50f,
        steps = 44,
        onValueChange = { onIntent(WelcomeIntent.SetTextSize(it.roundToInt())) },
    )
    if (state.language.isBilingual) {
        AppText(
            stringResource(R.string.welcome_secondary_text_size, state.secondaryTextSize),
            style = LegadoTheme.typography.titleMedium,
        )
        AppSlider(
            value = state.secondaryTextSize.toFloat(),
            valueRange = 5f..50f,
            steps = 44,
            onValueChange = {
                onIntent(WelcomeIntent.SetSecondaryTextSize(it.roundToInt()))
            },
        )
    }
    NormalCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppText(
                stringResource(R.string.welcome_preview),
                color = LegadoTheme.colorScheme.onSurfaceVariant,
                style = LegadoTheme.typography.labelMedium,
            )
            val primaryJapanese = state.language == NoveliaWebLanguageMode.Jp ||
                state.language == NoveliaWebLanguageMode.JpZh
            AppText(
                stringResource(if (primaryJapanese) R.string.welcome_sample_jp else R.string.welcome_sample_zh),
                fontSize = state.textSize.sp,
                lineHeight = (state.textSize * 1.6f).sp,
            )
            if (state.language.isBilingual) {
                AppText(
                    stringResource(if (primaryJapanese) R.string.welcome_sample_zh else R.string.welcome_sample_jp),
                    fontSize = state.secondaryTextSize.sp,
                    lineHeight = (state.secondaryTextSize * 1.6f).sp,
                    color = LegadoTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    AppText(
        stringResource(R.string.welcome_reading_later),
        color = LegadoTheme.colorScheme.onSurfaceVariant,
        style = LegadoTheme.typography.bodySmall,
    )
}

@Composable
private fun languageLabel(language: NoveliaWebLanguageMode): String = stringResource(
    when (language) {
        NoveliaWebLanguageMode.Jp -> R.string.welcome_language_jp
        NoveliaWebLanguageMode.Zh -> R.string.welcome_language_zh
        NoveliaWebLanguageMode.ZhJp -> R.string.welcome_language_zh_jp
        NoveliaWebLanguageMode.JpZh -> R.string.welcome_language_jp_zh
    },
)

@Composable
private fun WelcomeTutorial(state: WelcomeUiState, onIntent: (WelcomeIntent) -> Unit) {
    AppText(stringResource(R.string.welcome_tutorial_summary))
    NormalCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AppText(
                stringResource(R.string.welcome_practice_page, state.practicePage),
                style = LegadoTheme.typography.titleMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PracticeTarget(R.string.welcome_practice_previous, Modifier.weight(1f)) {
                    onIntent(WelcomeIntent.PracticeTurnPage(-1))
                }
                PracticeTarget(R.string.welcome_practice_menu, Modifier.weight(1f)) {
                    onIntent(WelcomeIntent.PracticeToggleMenu)
                }
                PracticeTarget(R.string.welcome_practice_next, Modifier.weight(1f)) {
                    onIntent(WelcomeIntent.PracticeTurnPage(1))
                }
            }
            if (state.practiceMenuVisible) {
                AppText(
                    stringResource(R.string.welcome_practice_menu_open),
                    color = LegadoTheme.colorScheme.primary,
                )
            }
        }
    }
    TutorialTip(R.string.welcome_turn_title, R.string.welcome_turn_summary)
    TutorialTip(R.string.welcome_menu_title, R.string.welcome_menu_summary)
    TutorialTip(R.string.welcome_selection_title, R.string.welcome_selection_summary)
    TutorialTip(R.string.welcome_display_title, R.string.welcome_display_summary)
}

@Composable
private fun PracticeTarget(label: Int, modifier: Modifier, onClick: () -> Unit) {
    NormalCard(
        modifier = modifier.clickable(role = Role.Button, onClick = onClick),
        border = BorderStroke(1.dp, LegadoTheme.colorScheme.outlineVariant),
    ) {
        Box(Modifier.fillMaxWidth().height(88.dp).padding(8.dp), contentAlignment = Alignment.Center) {
            AppText(stringResource(label), style = LegadoTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun TutorialTip(title: Int, summary: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AppText(stringResource(title), style = LegadoTheme.typography.titleMedium)
        AppText(stringResource(summary), color = LegadoTheme.colorScheme.onSurfaceVariant)
    }
}
