package io.novelia.app.ui.book.read.sheet

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Constraints
import io.novelia.app.feature.reader.drawBackgroundBand
import io.novelia.app.feature.reader.core.style.ReaderBackgroundBand
import io.novelia.app.feature.reader.core.model.ReaderRect
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.data.entities.HighlightRule
import io.novelia.app.data.repository.ReadSettingsRepository
import io.novelia.app.data.repository.configNames
import io.novelia.app.data.repository.toJsonArray
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.ReadStyleResolver
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.AppTextField
import io.novelia.app.ui.widget.components.FontFolderState
import io.novelia.app.ui.widget.components.FontSelectSheet
import io.novelia.app.ui.widget.components.SectionTitle
import io.novelia.app.ui.widget.components.card.NormalCard
import io.novelia.app.ui.widget.components.dialog.ColorPickerSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetAction
import io.novelia.app.ui.widget.components.modalBottomSheet.SheetActionStyle
import io.novelia.app.ui.widget.components.settingItem.TinyClickableSettingItem
import io.novelia.app.ui.widget.components.settingItem.TinyColorSettingItem
import io.novelia.app.ui.widget.components.settingItem.TinyDropdownSettingItem
import io.novelia.app.ui.widget.components.settingItem.TinySliderSettingItem
import io.novelia.app.ui.widget.components.settingItem.TinySwitchSettingItem
import io.novelia.app.ui.widget.components.text.AppText
import kotlinx.coroutines.launch
import splitties.init.appCtx
import java.io.File

@Composable
fun HighlightRuleEditSheet(
    show: Boolean,
    rule: HighlightRule?,
    onDismissRequest: () -> Unit,
    onSave: (HighlightRule) -> Unit,
) {
    val isNew = rule == null
    val initial = remember(show, rule) { rule ?: HighlightRule() }
    val context = LocalContext.current

    // Rule info state
    var pattern by remember(show, rule) { mutableStateOf(initial.pattern) }
    var name by remember(show, rule) { mutableStateOf(initial.name) }
    var targetScope by remember(show, rule) { mutableIntStateOf(initial.targetScope) }
    var enabled by remember(show, rule) { mutableStateOf(initial.enabled) }
    val defaultSampleText = stringResource(R.string.ui_sample_dialogue_default)
    var sampleText by remember(show, rule) {
        mutableStateOf(initial.sampleText.ifBlank { defaultSampleText })
    }

    // Style state
    var textColor by remember(show, rule) {
        mutableIntStateOf(
            initial.textColor ?: 0xFF63C37D.toInt()
        )
    }
    var hasTextColor by remember(show, rule) { mutableStateOf(initial.textColor != null) }
    var textColorNight by remember(show, rule) {
        mutableIntStateOf(initial.textColorNight ?: initial.textColor ?: 0xFF63C37D.toInt())
    }
    var hasTextColorNight by remember(show, rule) {
        mutableStateOf(initial.textColorNight != null)
    }
    var bgColor by remember(show, rule) { mutableIntStateOf(initial.bgColor ?: 0x20FFEB3B) }
    var hasBgColor by remember(show, rule) { mutableStateOf(initial.bgColor != null) }
    var bgColorNight by remember(show, rule) {
        mutableIntStateOf(initial.bgColorNight ?: initial.bgColor ?: 0x20FFEB3B)
    }
    var hasBgColorNight by remember(show, rule) {
        mutableStateOf(initial.bgColorNight != null)
    }
    var hasBorder by remember(show, rule) { mutableStateOf(initial.borderColor != null) }
    var borderColor by remember(show, rule) { mutableIntStateOf(initial.borderColor ?: 0xff63c37d.toInt()) }
    var borderWidth by remember(show, rule) { mutableFloatStateOf(initial.borderWidth) }
    var borderRadius by remember(show, rule) { mutableFloatStateOf(initial.borderRadius) }
    var showBorderColorPicker by remember(show, rule) { mutableStateOf(false) }
    var hasUnderline by remember(show, rule) { mutableStateOf(initial.underlineMode > 0) }
    var underlineMode by remember(
        show,
        rule
    ) { mutableIntStateOf(if (initial.underlineMode > 0) initial.underlineMode else 1) }
    var underlineColor by remember(show, rule) {
        mutableIntStateOf(
            initial.underlineColor ?: 0xFF63C37D.toInt()
        )
    }
    var hasUnderlineColor by remember(show, rule) { mutableStateOf(initial.underlineColor != null) }
    var underlineColorNight by remember(show, rule) {
        mutableIntStateOf(initial.underlineColorNight ?: initial.underlineColor ?: 0xFF63C37D.toInt())
    }
    var hasUnderlineColorNight by remember(show, rule) {
        mutableStateOf(initial.underlineColorNight != null)
    }
    var previewNight by remember(show, rule) { mutableStateOf(ReadStyleResolver.isNightTheme()) }
    var underlineWidth by remember(show, rule) { mutableFloatStateOf(initial.underlineWidth) }
    var underlineOffset by remember(show, rule) { mutableFloatStateOf(initial.underlineOffset) }
    var underlineSvgPath by remember(
        show,
        rule
    ) { mutableStateOf(initial.underlineSvgPath.orEmpty()) }
    var bgImage by remember(show, rule) { mutableStateOf(initial.bgImage.orEmpty()) }
    var bgImageFit by remember(show, rule) { mutableIntStateOf(initial.bgImageFit) }
    var bgImageScale by remember(show, rule) { mutableFloatStateOf(initial.bgImageScale) }
    var hasBgImage by remember(show, rule) { mutableStateOf(initial.bgImage?.isNotBlank() == true) }

    // Config binding state — empty set = global (applies to all configs)
    val allConfigNames = remember { ReadBookConfig.configList.map { it.name }.filter { it.isNotBlank() } }
    var configNames by remember(show, rule) {
        mutableStateOf(initial.configName.orEmpty().configNames().toSet())
    }

    // Font state
    var hasFont by remember(show, rule) { mutableStateOf(initial.fontPath?.isNotBlank() == true) }
    var fontPath by remember(show, rule) { mutableStateOf(initial.fontPath.orEmpty()) }

    // Color picker state
    var showTextColorPicker by remember(show, rule) { mutableStateOf(false) }
    var showTextColorNightPicker by remember(show, rule) { mutableStateOf(false) }
    var showBgColorPicker by remember(show, rule) { mutableStateOf(false) }
    var showBgColorNightPicker by remember(show, rule) { mutableStateOf(false) }
    var showUnderlineColorPicker by remember(show, rule) { mutableStateOf(false) }
    var showUnderlineColorNightPicker by remember(show, rule) { mutableStateOf(false) }
    var showFontSelect by remember(show, rule) { mutableStateOf(false) }

    // Validation
    var patternError by remember(show, rule) { mutableStateOf<String?>(null) }

    // SAF image picker
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val dir = File(appCtx.filesDir, "bg_images")
            if (!dir.exists()) dir.mkdirs()
            val target = File(dir, "bg_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            bgImage = target.absolutePath
        }
    }

    val titleRes = if (isNew) R.string.new_rule else R.string.edit_rule

    fun saveCurrentRule() {
        if (pattern.isNotBlank()) {
            val result = runCatching { Regex(pattern) }
            if (result.isFailure) {
                patternError = result.exceptionOrNull()?.message
                return
            }
        }
        patternError = null
        onSave(
            HighlightRule(
                id = initial.id,
                name = name,
                pattern = pattern,
                sampleText = sampleText,
                targetScope = targetScope,
                enabled = enabled,
                position = initial.position,
                textColor = if (hasTextColor) textColor else null,
                textColorNight = if (hasTextColorNight) textColorNight else null,
                bgColor = if (hasBgColor) bgColor else null,
                bgColorNight = if (hasBgColorNight) bgColorNight else null,
                borderColor = if (hasBorder) borderColor else null,
                borderWidth = borderWidth,
                borderRadius = borderRadius,
                underlineMode = if (hasUnderline) underlineMode else 0,
                underlineColor = if (hasUnderlineColor && hasUnderline) underlineColor else null,
                underlineColorNight = if (hasUnderlineColorNight && hasUnderline) underlineColorNight else null,
                underlineWidth = underlineWidth,
                underlineOffset = underlineOffset,
                underlineSvgPath = underlineSvgPath.ifBlank { null },
                bgImage = if (hasBgImage) bgImage.ifBlank { null } else null,
                bgImageFit = bgImageFit,
                bgImageScale = bgImageScale,
                configName = if (configNames.isEmpty()) null else configNames.toList().toJsonArray(),
                fontPath = if (hasFont) fontPath.ifBlank { null } else null,
            )
        )
    }

    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(titleRes),
        endSheetAction = SheetAction(
            onClick = ::saveCurrentRule,
            icon = Icons.Default.Done,
            contentDescription = stringResource(R.string.action_save),
            compact = true,
            style = SheetActionStyle.PLAIN,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            // === Section 1: Rule Info ===
            SectionTitle(stringResource(R.string.rule_info))

            AppTextField(
                value = pattern,
                onValueChange = {
                    pattern = it
                    patternError = null
                },
                label = stringResource(R.string.rule_pattern),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                isError = patternError != null,
                supportingText = patternError?.let {
                    { AppText(it, color = MaterialTheme.colorScheme.error) }
                },
            )

            Spacer(Modifier.height(8.dp))

            AppTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.rule_name),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(8.dp))

            val scopeEntries = arrayOf(
                stringResource(R.string.target_all),
                stringResource(R.string.target_title),
                stringResource(R.string.target_body),
            )
            val scopeValues = arrayOf(
                HighlightRule.TARGET_ALL.toString(),
                HighlightRule.TARGET_TITLE.toString(),
                HighlightRule.TARGET_BODY.toString(),
            )
            TinyDropdownSettingItem(
                title = stringResource(R.string.target_scope),
                selectedValue = targetScope.toString(),
                displayEntries = scopeEntries,
                entryValues = scopeValues,
                onValueChange = { targetScope = it.toIntOrNull() ?: HighlightRule.TARGET_ALL },
            )

            TinySwitchSettingItem(
                title = stringResource(R.string.enable_rule),
                checked = enabled,
                onCheckedChange = { enabled = it },
            )

            // === Section 2: Style Settings ===
            SectionTitle(stringResource(R.string.style_settings))

            val modeEntries = arrayOf(stringResource(R.string.day), stringResource(R.string.night))
            TinyDropdownSettingItem(
                title = stringResource(R.string.theme_mode),
                selectedValue = if (previewNight) "night" else "day",
                displayEntries = modeEntries,
                entryValues = arrayOf("day", "night"),
                onValueChange = { previewNight = it == "night" },
            )

            // Text color
            TinySwitchSettingItem(
                title = stringResource(R.string.text_color),
                checked = if (previewNight) hasTextColorNight else hasTextColor,
                onCheckedChange = { enabled ->
                    if (previewNight) hasTextColorNight = enabled else hasTextColor = enabled
                },
            )
            if (previewNight && hasTextColorNight) {
                TinyColorSettingItem(
                    title = stringResource(R.string.select_color),
                    colorValue = textColorNight,
                    onClick = { showTextColorNightPicker = true },
                )
            } else if (!previewNight && hasTextColor) {
                TinyColorSettingItem(
                    title = stringResource(R.string.select_color),
                    colorValue = textColor,
                    onClick = { showTextColorPicker = true },
                )
            }

            // Underline
            TinySwitchSettingItem(
                title = stringResource(R.string.underline_style),
                checked = hasUnderline,
                onCheckedChange = { hasUnderline = it },
            )
            if (hasUnderline) {
                val underlineEntries = arrayOf(
                    stringResource(R.string.underline_solid),
                    stringResource(R.string.underline_dashed),
                    stringResource(R.string.underline_wave),
                    stringResource(R.string.underline_title_bar),
                    stringResource(R.string.underline_svg),
                )
                val underlineValues = arrayOf("1", "2", "3", "4", "5")
                TinyDropdownSettingItem(
                    title = stringResource(R.string.underline_style),
                    selectedValue = underlineMode.toString(),
                    displayEntries = underlineEntries,
                    entryValues = underlineValues,
                    onValueChange = { underlineMode = it.toIntOrNull() ?: 1 },
                )

                TinySwitchSettingItem(
                    title = stringResource(R.string.underline_color),
                    checked = if (previewNight) hasUnderlineColorNight else hasUnderlineColor,
                    onCheckedChange = { enabled ->
                        if (previewNight) hasUnderlineColorNight = enabled else hasUnderlineColor = enabled
                    },
                )
                if (previewNight && hasUnderlineColorNight) {
                    TinyColorSettingItem(
                        title = stringResource(R.string.select_color),
                        colorValue = underlineColorNight,
                        onClick = { showUnderlineColorNightPicker = true },
                    )
                } else if (!previewNight && hasUnderlineColor) {
                    TinyColorSettingItem(
                        title = stringResource(R.string.select_color),
                        colorValue = underlineColor,
                        onClick = { showUnderlineColorPicker = true },
                    )
                }

                TinySliderSettingItem(
                    title = stringResource(R.string.underline_width),
                    value = underlineWidth,
                    valueRange = 0.1f..10f,
                    description = String.format("%.1f dp", underlineWidth),
                    onValueChange = { underlineWidth = (it * 10).toInt() / 10f },
                )

                TinySliderSettingItem(
                    title = stringResource(R.string.underline_offset),
                    value = underlineOffset,
                    valueRange = 0f..20f,
                    description = String.format("%.1f dp", underlineOffset),
                    onValueChange = { underlineOffset = (it * 10).toInt() / 10f },
                )

                if (underlineMode == 5) {
                    AppTextField(
                        value = underlineSvgPath,
                        onValueChange = { underlineSvgPath = it },
                        label = stringResource(R.string.svg_path),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Background color
            TinySwitchSettingItem(
                title = stringResource(R.string.bg_color),
                checked = if (previewNight) hasBgColorNight else hasBgColor,
                onCheckedChange = { enabled ->
                    if (previewNight) hasBgColorNight = enabled else hasBgColor = enabled
                },
            )
            if (previewNight && hasBgColorNight) {
                TinyColorSettingItem(
                    title = stringResource(R.string.select_color),
                    colorValue = bgColorNight,
                    onClick = { showBgColorNightPicker = true },
                )
            } else if (!previewNight && hasBgColor) {
                TinyColorSettingItem(
                    title = stringResource(R.string.select_color),
                    colorValue = bgColor,
                    onClick = { showBgColorPicker = true },
                )
            }

            // Border
            TinySwitchSettingItem(
                title = stringResource(R.string.highlight_border),
                checked = hasBorder, onCheckedChange = { hasBorder = it },
            )
            if (hasBorder) {
                TinyColorSettingItem(title = stringResource(R.string.select_color),
                    colorValue = borderColor, onClick = { showBorderColorPicker = true })
                TinySliderSettingItem(title = stringResource(R.string.highlight_border_width),
                    value = borderWidth, valueRange = 0.5f..10f,
                    onValueChange = { borderWidth = it })
                TinySliderSettingItem(title = stringResource(R.string.highlight_border_radius),
                    value = borderRadius, valueRange = 0f..24f,
                    onValueChange = { borderRadius = it })
            }

            // Background image
            TinySwitchSettingItem(
                title = stringResource(R.string.highlight_bg_image),
                checked = hasBgImage,
                onCheckedChange = { hasBgImage = it },
            )
            if (hasBgImage) {
                TinyClickableSettingItem(
                    title = stringResource(R.string.highlight_bg_image),
                    description = bgImage.ifBlank { null }?.let { File(it).name },
                    onClick = { imagePicker.launch("image/*") },
                )
            }
            if (hasBgImage && bgImage.isNotBlank()) {
                val fitEntries = arrayOf(
                    stringResource(R.string.bg_fit_tile),
                    stringResource(R.string.bg_fit_stretch),
                    stringResource(R.string.bg_fit_crop),
                )
                val fitValues = arrayOf("0", "1", "2")
                TinyDropdownSettingItem(
                    title = stringResource(R.string.bg_image_fit),
                    selectedValue = bgImageFit.toString(),
                    displayEntries = fitEntries,
                    entryValues = fitValues,
                    onValueChange = { bgImageFit = it.toIntOrNull() ?: 0 },
                )

                TinySliderSettingItem(
                    title = stringResource(R.string.highlight_bg_image_scale),
                    value = bgImageScale,
                    valueRange = 0.1f..5f,
                    description = String.format("%.1fx", bgImageScale),
                    onValueChange = { bgImageScale = (it * 10).toInt() / 10f },
                )
            }

            // === Section 3: Config Binding ===
            if (allConfigNames.isNotEmpty()) {
                    SectionTitle(stringResource(R.string.ui_title_apply_typography))
                LazyRow(
                    modifier = Modifier.padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Global toggle
                    item {
                        val selected = configNames.isEmpty()
                        val bg = if (selected) LegadoTheme.colorScheme.secondaryContainer
                        else LegadoTheme.colorScheme.surfaceContainerLow
                        val fg = if (selected) LegadoTheme.colorScheme.onSecondaryContainer
                        else LegadoTheme.colorScheme.onSurfaceVariant
                        NormalCard(
                            onClick = { configNames = emptySet() },
                            containerColor = bg,
                            cornerRadius = 8.dp,
                        ) {
                            AppText(
                    stringResource(R.string.read_config_global_theme),
                                style = LegadoTheme.typography.labelMedium,
                                color = fg,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                    itemsIndexed(allConfigNames) { _, cn ->
                        val selected = cn in configNames
                        val bg = if (selected) LegadoTheme.colorScheme.secondaryContainer
                        else LegadoTheme.colorScheme.surfaceContainerLow
                        val fg = if (selected) LegadoTheme.colorScheme.onSecondaryContainer
                        else LegadoTheme.colorScheme.onSurfaceVariant
                        NormalCard(
                            onClick = {
                                configNames = if (selected) configNames - cn
                                else configNames + cn
                            },
                            containerColor = bg,
                            cornerRadius = 8.dp,
                        ) {
                            AppText(
                                cn,
                                style = LegadoTheme.typography.labelMedium,
                                color = fg,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            // === Section 4: Font ===
                SectionTitle(stringResource(R.string.ui_title_font_replacement))
            TinySwitchSettingItem(
            title = stringResource(R.string.custom_font),
                checked = hasFont,
                onCheckedChange = { hasFont = it },
            )
            if (hasFont) {
                TinyClickableSettingItem(
                    title = stringResource(R.string.select_font),
                    description = fontPath.ifBlank { null }?.let { File(it).name },
                    onClick = { showFontSelect = true },
                )
            }

            // === Section 5: Preview ===
            SectionTitle(stringResource(R.string.preview_effect))

            AppTextField(
                value = sampleText,
                onValueChange = { sampleText = it },
                label = stringResource(R.string.sample_text),
                modifier = Modifier.fillMaxWidth(),
            )

            HighlightRulePreview(
                sampleText = sampleText,
                textColor = if (previewNight) {
                    if (hasTextColorNight) textColorNight else textColor.takeIf { hasTextColor }
                } else {
                    textColor.takeIf { hasTextColor }
                },
                bgColor = if (previewNight) {
                    if (hasBgColorNight) bgColorNight else bgColor.takeIf { hasBgColor }
                } else {
                    bgColor.takeIf { hasBgColor }
                },
                borderColor = if (hasBorder) borderColor else null,
                borderWidth = borderWidth,
                borderRadius = borderRadius,
                underlineMode = if (hasUnderline) underlineMode else 0,
                underlineColor = if (previewNight) {
                    if (hasUnderlineColorNight) underlineColorNight else underlineColor.takeIf { hasUnderlineColor }
                } else {
                    underlineColor.takeIf { hasUnderlineColor && hasUnderline }
                },
                underlineWidth = underlineWidth,
                isNightTheme = previewNight,
                underlineOffset = underlineOffset,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
                    .padding(8.dp),
            )
        }
    }

    // Color pickers
    ColorPickerSheet(
        show = showBorderColorPicker, initialColor = borderColor,
        onDismissRequest = { showBorderColorPicker = false },
        onColorSelected = { borderColor = it; showBorderColorPicker = false },
    )
    ColorPickerSheet(
        show = showTextColorPicker,
        initialColor = textColor,
        onDismissRequest = { showTextColorPicker = false },
        onColorSelected = { color ->
            textColor = color
            showTextColorPicker = false
        },
    )
    ColorPickerSheet(
        show = showTextColorNightPicker,
        initialColor = textColorNight,
        onDismissRequest = { showTextColorNightPicker = false },
        onColorSelected = { color ->
            textColorNight = color
            showTextColorNightPicker = false
        },
    )
    ColorPickerSheet(
        show = showBgColorPicker,
        initialColor = bgColor,
        onDismissRequest = { showBgColorPicker = false },
        onColorSelected = { color ->
            bgColor = color
            showBgColorPicker = false
        },
    )
    ColorPickerSheet(
        show = showBgColorNightPicker,
        initialColor = bgColorNight,
        onDismissRequest = { showBgColorNightPicker = false },
        onColorSelected = { color ->
            bgColorNight = color
            showBgColorNightPicker = false
        },
    )
    ColorPickerSheet(
        show = showUnderlineColorPicker,
        initialColor = underlineColor,
        onDismissRequest = { showUnderlineColorPicker = false },
        onColorSelected = { color ->
            underlineColor = color
            showUnderlineColorPicker = false
        },
    )
    ColorPickerSheet(
        show = showUnderlineColorNightPicker,
        initialColor = underlineColorNight,
        onDismissRequest = { showUnderlineColorNightPicker = false },
        onColorSelected = { color ->
            underlineColorNight = color
            showUnderlineColorNightPicker = false
        },
    )

    // Font selector
    val readSettingsRepository: ReadSettingsRepository = org.koin.compose.koinInject()
    val fontSelectScope = rememberCoroutineScope()
    val fontSelectPreferences by readSettingsRepository.preferences.collectAsStateWithLifecycle(
        initialValue = null
    )
    val fontFolderState = remember(fontSelectPreferences) {
        val pref = fontSelectPreferences
        if (pref == null) {
            FontFolderState.Loading
        } else {
            FontFolderState.Loaded(pref.fontFolder.takeIf { it.isNotEmpty() }?.toUri())
        }
    }
    val systemTypefaces = stringArrayResource(R.array.system_typefaces)
    val fontFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            context.contentResolver.takePersistableUriPermission(
                it, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            fontSelectScope.launch {
                readSettingsRepository.setFontFolder(it.toString())
            }
        }
    }
    FontSelectSheet(
        show = showFontSelect,
        title = stringResource(R.string.select_font),
        folderState = fontFolderState,
        selectedFontPath = fontPath,
        onDismissRequest = { showFontSelect = false },
        onSelectFont = { fontPath = it.uri.toString(); showFontSelect = false },
        onSelectSystemTypeface = { fontPath = ""; showFontSelect = false },
        onOpenFolderPicker = { fontFolderLauncher.launch(null) },
        systemTypefaces = systemTypefaces,
    )
}

@Composable
private fun HighlightRulePreview(
    sampleText: String,
    textColor: Int?,
    bgColor: Int?,
    borderColor: Int?,
    borderWidth: Float,
    borderRadius: Float,
    underlineMode: Int,
    underlineColor: Int?,
    underlineWidth: Float,
    underlineOffset: Float,
    isNightTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val defaultTextColor = if (isNightTheme) Color.White else LegadoTheme.colorScheme.onSurface
    val resolvedTextColor = textColor?.let { Color(it) } ?: defaultTextColor
    val resolvedUnderlineColor = underlineColor?.let { Color(it) } ?: resolvedTextColor

    val textStyle = TextStyle(
        fontSize = 16.sp,
        color = resolvedTextColor,
    )

    Canvas(modifier = modifier) {
        val textResult = textMeasurer.measure(
            text = sampleText,
            style = textStyle,
            maxLines = 3,
            constraints = Constraints(maxWidth = size.width.toInt().coerceAtLeast(1)),
        )
        repeat(textResult.lineCount) { line ->
            drawBackgroundBand(ReaderBackgroundBand(
                colorArgb = bgColor,
                bounds = ReaderRect(textResult.getLineLeft(line), textResult.getLineTop(line),
                    textResult.getLineRight(line), textResult.getLineBottom(line)),
                borderColorArgb = borderColor,
                borderWidthPx = if (borderColor != null) borderWidth.dp.toPx() else 0f,
                borderRadiusPx = if (borderColor != null) borderRadius.dp.toPx() else 0f,
            ))
        }
        drawText(textResult)

        if (underlineMode > 0) {
            val strokeWidth = underlineWidth.dp.toPx()
            val yBaseline = textResult.size.height.toFloat() - underlineOffset.dp.toPx()

            when (underlineMode) {
                1 -> {
                    drawLine(
                        color = resolvedUnderlineColor,
                        start = Offset(0f, yBaseline),
                        end = Offset(textResult.size.width.toFloat(), yBaseline),
                        strokeWidth = strokeWidth,
                    )
                }
                2 -> {
                    val dashLength = 8.dp.toPx()
                    val gapLength = 4.dp.toPx()
                    var x = 0f
                    while (x < textResult.size.width) {
                        val endX = minOf(x + dashLength, textResult.size.width.toFloat())
                        drawLine(
                            color = resolvedUnderlineColor,
                            start = Offset(x, yBaseline),
                            end = Offset(endX, yBaseline),
                            strokeWidth = strokeWidth,
                        )
                        x += dashLength + gapLength
                    }
                }
                3 -> {
                    val amplitude = 2.dp.toPx()
                    val period = 12.dp.toPx()
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(0f, yBaseline)
                        var x = 0f
                        while (x < textResult.size.width) {
                            val nextX = minOf(x + period / 2, textResult.size.width.toFloat())
                            val controlY = if ((x / period).toInt() % 2 == 0) {
                                yBaseline - amplitude
                            } else {
                                yBaseline + amplitude
                            }
                            quadraticTo(x, controlY, nextX, yBaseline)
                            x += period / 2
                        }
                    }
                    drawPath(
                        path = path,
                        color = resolvedUnderlineColor,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
                4 -> {
                    val barHeight = 3.dp.toPx()
                    drawLine(
                        color = resolvedUnderlineColor,
                        start = Offset(0f, yBaseline),
                        end = Offset(textResult.size.width.toFloat(), yBaseline),
                        strokeWidth = barHeight,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

