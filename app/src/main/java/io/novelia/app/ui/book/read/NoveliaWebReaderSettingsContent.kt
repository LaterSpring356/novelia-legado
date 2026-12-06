package io.novelia.app.ui.book.read

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.data.novelia.NoveliaWebEngine
import io.novelia.app.data.novelia.NoveliaWebLanguageMode
import io.novelia.app.data.novelia.NoveliaWebReaderSettings
import io.novelia.app.data.novelia.NoveliaWebTranslationMode
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.button.ChoiceCard
import io.novelia.app.ui.widget.components.settingItem.TinySwitchSettingItem
import io.novelia.app.ui.widget.components.text.AppText

@Composable
fun NoveliaWebReaderSettingsContent(
    settings: NoveliaWebReaderSettings,
    llmTranslationEnabled: Boolean,
    onSettingsChange: (NoveliaWebReaderSettings) -> Unit,
    onToggleLlmTranslation: () -> Unit,
    chapterAvailableEngines: List<NoveliaWebEngine> = emptyList(),
    showTranslationSourceToggle: Boolean = true,
    /** 阅读页 AI 再译；详情页文库版本选择不展示 */
    showLlmToggle: Boolean = true,
    /** 「本章无」或文库「本卷无」/「全书无」 */
    unavailableEngineLabel: String? = null,
    tipText: String? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    modifier: Modifier = Modifier,
) {
    val resolvedUnavailableEngineLabel = unavailableEngineLabel
        ?: stringResource(R.string.novelia_no_translation_for_chapter)
    val tip = tipText ?: stringResource(
        R.string.novelia_reader_settings_tip,
        resolvedUnavailableEngineLabel,
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SettingSection(title = stringResource(R.string.language)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChoiceCard(stringResource(R.string.welcome_language_jp), settings.language == NoveliaWebLanguageMode.Jp) {
                    onSettingsChange(settings.copy(language = NoveliaWebLanguageMode.Jp))
                }
                ChoiceCard(stringResource(R.string.welcome_language_zh), settings.language == NoveliaWebLanguageMode.Zh) {
                    onSettingsChange(settings.copy(language = NoveliaWebLanguageMode.Zh))
                }
                ChoiceCard(stringResource(R.string.welcome_language_zh_jp), settings.language == NoveliaWebLanguageMode.ZhJp) {
                    onSettingsChange(settings.copy(language = NoveliaWebLanguageMode.ZhJp))
                }
                ChoiceCard(stringResource(R.string.welcome_language_jp_zh), settings.language == NoveliaWebLanguageMode.JpZh) {
                    onSettingsChange(settings.copy(language = NoveliaWebLanguageMode.JpZh))
                }
            }
        }

        SettingSection(title = stringResource(R.string.translate)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChoiceCard(
                    stringResource(R.string.translation_mode_priority),
                    settings.translationMode == NoveliaWebTranslationMode.Priority,
                ) {
                    onSettingsChange(
                        settings.copy(translationMode = NoveliaWebTranslationMode.Priority)
                    )
                }
                ChoiceCard(
                    stringResource(R.string.translation_mode_parallel),
                    settings.translationMode == NoveliaWebTranslationMode.Parallel,
                ) {
                    onSettingsChange(
                        settings.copy(translationMode = NoveliaWebTranslationMode.Parallel)
                    )
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val engines = settings.effectiveEngines
                val chapterSet = chapterAvailableEngines.toSet()
                NoveliaWebEngine.defaultOrder.forEach { engine ->
                    val index = engines.indexOf(engine)
                    val selected = index >= 0
                    val chapterHas = chapterSet.contains(engine)
                    val label = buildString {
                        append(engine.label)
                        if (selected) append(" [${index + 1}]") else append(" [x]")
                        if (!chapterHas) append(" $unavailableEngineLabel")
                    }
                    ChoiceCard(label, selected) {
                        val next = engines.toMutableList()
                        if (selected) {
                            if (next.size > 1) next.remove(engine)
                        } else {
                            next.add(engine)
                        }
                        onSettingsChange(settings.copy(engines = next))
                    }
                }
            }
        }

        if (showTranslationSourceToggle) {
            TinySwitchSettingItem(
                title = stringResource(R.string.show_translation_source),
                checked = settings.showTranslationSource,
                bottomPadding = 0.dp,
                onCheckedChange = {
                    onSettingsChange(settings.copy(showTranslationSource = it))
                },
            )
        }

        if (showLlmToggle) {
            TinySwitchSettingItem(
                title = stringResource(R.string.ai_retranslate),
                checked = llmTranslationEnabled,
                bottomPadding = 0.dp,
                onCheckedChange = { onToggleLlmTranslation() },
            )
        }

        AppText(
            text = tip,
            style = LegadoTheme.typography.labelSmall,
            color = LegadoTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SettingSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppText(
            text = title,
            style = LegadoTheme.typography.titleSmall,
        )
        content()
    }
}
