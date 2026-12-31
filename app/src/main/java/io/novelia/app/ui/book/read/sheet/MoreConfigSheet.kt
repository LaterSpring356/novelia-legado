package io.novelia.app.ui.book.read.sheet

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.R
import io.novelia.app.data.repository.ReadPreferences
import io.novelia.app.data.repository.ReadSettingsRepository
import io.novelia.app.ui.book.read.ConfigUpdate
import io.novelia.app.ui.book.read.ReadBookIntent
import io.novelia.app.ui.dict.ColorDictApp
import io.novelia.app.ui.widget.components.SectionTitle
import io.novelia.app.ui.widget.components.modalBottomSheet.AppModalBottomSheet
import io.novelia.app.ui.widget.components.settingItem.TinyClickableSettingItem
import io.novelia.app.ui.widget.components.settingItem.TinyDropdownSettingItem
import io.novelia.app.ui.widget.components.settingItem.TinySliderSettingItem
import io.novelia.app.ui.widget.components.settingItem.TinySwitchSettingItem
import org.koin.compose.koinInject

@Composable
fun MoreConfigSheet(
    show: Boolean,
    onDismissRequest: () -> Unit,
    onIntent: (ReadBookIntent) -> Unit,
    onOpenClickRegionalConfig: () -> Unit,
    onOpenPageKeyConfig: () -> Unit,
    onOpenTextSelectMenuFilterConfig: () -> Unit,
    externalDictApps: List<ColorDictApp> = emptyList(),
) {
    val readSettingsRepository: ReadSettingsRepository = koinInject()
    val preferences by readSettingsRepository.preferences.collectAsStateWithLifecycle(
        initialValue = ReadPreferences()
    )
    LaunchedEffect(show, preferences.externalDictDirectLaunch) {
        if (show && preferences.externalDictDirectLaunch) {
            onIntent(ReadBookIntent.LoadExternalDictApps)
        }
    }

    AppModalBottomSheet(
        show = show,
        onDismissRequest = onDismissRequest,
        title = stringResource(R.string.more_setting),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            // Screen settings
            SectionTitle(stringResource(R.string.screen_settings))
            ScreenSettings(
                preferences = preferences,
                onScreenOrientationChange = {
                    onIntent(ReadBookIntent.SetOrientation(it))
                },
                onKeepLightChange = {
                    onIntent(ReadBookIntent.KeepLightChanged(it))
                },
                onHideStatusBarChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.HideStatusBar(it)))
                },
                onHideNavigationBarChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.HideNavigationBar(it)))
                },
                onPaddingDisplayCutoutsChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.PaddingDisplayCutouts(it)))
                },
                onReadBodyToLhChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.ReadBodyToLh(it)))
                },
                onTextFullJustifyChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.TextFullJustify(it)))
                },
                onTextBottomJustifyChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.TextBottomJustify(it)))
                },
                onAdaptSpecialStyleChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.AdaptSpecialStyle(it)))
                },
                onUseZhLayoutChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.UseZhLayout(it)))
                },
                onUseUnderlineChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.UseUnderlineGlobal(it)))
                },
            )

            // Page control
            SectionTitle(stringResource(R.string.page_control))
            PageControlSettings(
                preferences = preferences,
                onDoubleHorizontalPageChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.DoubleHorizontalPage(it)))
                },
                onProgressBarBehaviorChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.ProgressBarBehavior(it)))
                },
                onMouseWheelPageChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.MouseWheelPage(it)))
                },
                onVolumeKeyPageChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.VolumeKeyPage(it)))
                },
                onVolumeKeyPageOnPlayChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.VolumeKeyPageOnPlay(it)))
                },
                onKeyPageOnLongPressChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.KeyPageOnLongPress(it)))
                },
            )

            // Bookmark badge
            SectionTitle(stringResource(R.string.bookmark_badge))
            BookmarkBadgeSettings(
                preferences = preferences,
                onChooseImage = {
                    onIntent(ReadBookIntent.OpenBookmarkBadgeImagePicker)
                },
                onResetImage = {
                    onIntent(ReadBookIntent.ClearBookmarkBadgeImage)
                },
                onSizeChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.BookmarkBadgeSize(it)))
                },
                onPositionChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.BookmarkBadgePosition(it)))
                },
                onOffsetXChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.BookmarkBadgeOffsetX(it)))
                },
                onOffsetYChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.BookmarkBadgeOffsetY(it)))
                },
            )

            // Other
            SectionTitle(stringResource(R.string.other))
            OtherSettings(
                preferences = preferences,
                onSliderVibratorChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.SliderVibrator(it)))
                },
                onSelectVibratorChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.SelectVibrator(it)))
                },
                onAutoSuggestDayNightChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.AutoSuggestDayNight(it)))
                },
                onSelectTextChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.SelectText(it)))
                },
                onSwipeToAddBookmarkChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.SwipeToAddBookmark(it)))
                },
                onNoAnimScrollPageChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.NoAnimScrollPage(it)))
                },
                onOptimizeRenderChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.OptimizeRender(it)))
                },
                onClickImgWayChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.ClickImgWay(it)))
                },
                onShowImageLinkChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.ShowImageLink(it)))
                },
                onOpenClickRegionalConfig = onOpenClickRegionalConfig,
                onOpenPageKeyConfig = onOpenPageKeyConfig,
                onOpenTextSelectMenuFilterConfig = onOpenTextSelectMenuFilterConfig,
                onDisableReturnKeyChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.DisableReturnKey(it)))
                },
                onExpandTextMenuChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.ExpandTextMenu(it)))
                },
                onShowSelectMenuIconChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.ShowSelectMenuIcon(it)))
                },
                externalDictApps = externalDictApps,
                onExternalDictDirectLaunchChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.ExternalDictDirectLaunch(it)))
                    if (it) onIntent(ReadBookIntent.LoadExternalDictApps)
                },
                onExternalDictAppChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.ExternalDictApp(it)))
                },
                onShowReadTitleAdditionChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.ShowReadTitleAddition(it)))
                },
                onShowMenuIconChange = {
                    onIntent(ReadBookIntent.UpdateConfig(ConfigUpdate.ShowMenuIcon(it)))
                },
            )
        }
    }
}

@Composable
private fun ScreenSettings(
    preferences: ReadPreferences,
    onScreenOrientationChange: (String) -> Unit,
    onKeepLightChange: (String) -> Unit,
    onHideStatusBarChange: (Boolean) -> Unit,
    onHideNavigationBarChange: (Boolean) -> Unit,
    onPaddingDisplayCutoutsChange: (Boolean) -> Unit,
    onReadBodyToLhChange: (Boolean) -> Unit,
    onTextFullJustifyChange: (Boolean) -> Unit,
    onTextBottomJustifyChange: (Boolean) -> Unit,
    onAdaptSpecialStyleChange: (Boolean) -> Unit,
    onUseZhLayoutChange: (Boolean) -> Unit,
    onUseUnderlineChange: (Boolean) -> Unit,
) {
    val screenDirectionEntries = stringArrayResource(R.array.screen_direction_title)
    val screenDirectionValues = stringArrayResource(R.array.screen_direction_value)
    val keepLightEntries = stringArrayResource(R.array.screen_time_out)
    val keepLightValues = stringArrayResource(R.array.screen_time_out_value)

    TinyDropdownSettingItem(
        title = stringResource(R.string.screen_direction),
        selectedValue = preferences.screenOrientation,
        displayEntries = screenDirectionEntries,
        entryValues = screenDirectionValues,
        onValueChange = onScreenOrientationChange,
    )
    TinyDropdownSettingItem(
        title = stringResource(R.string.keep_light),
        selectedValue = preferences.keepLight,
        displayEntries = keepLightEntries,
        entryValues = keepLightValues,
        onValueChange = onKeepLightChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.pt_hide_status_bar),
        checked = preferences.hideStatusBar,
        onCheckedChange = onHideStatusBarChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.pt_hide_navigation_bar),
        checked = preferences.hideNavigationBar,
        onCheckedChange = onHideNavigationBarChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.padding_display_cutouts),
        checked = preferences.paddingDisplayCutouts,
        onCheckedChange = onPaddingDisplayCutoutsChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.read_body_to_lh),
        checked = preferences.readBodyToLh,
        onCheckedChange = onReadBodyToLhChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.text_full_justify),
        checked = preferences.textFullJustify,
        onCheckedChange = onTextFullJustifyChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.text_bottom_justify),
        checked = preferences.textBottomJustify,
        onCheckedChange = onTextBottomJustifyChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.adapt_special_style),
        checked = preferences.adaptSpecialStyle,
        onCheckedChange = onAdaptSpecialStyleChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.use_zh_layout),
        checked = preferences.useZhLayout,
        onCheckedChange = onUseZhLayoutChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.use_underline),
        checked = preferences.useUnderline,
        onCheckedChange = onUseUnderlineChange,
    )
}

@Composable
private fun PageControlSettings(
    preferences: ReadPreferences,
    onDoubleHorizontalPageChange: (String) -> Unit,
    onProgressBarBehaviorChange: (String) -> Unit,
    onMouseWheelPageChange: (Boolean) -> Unit,
    onVolumeKeyPageChange: (Boolean) -> Unit,
    onVolumeKeyPageOnPlayChange: (Boolean) -> Unit,
    onKeyPageOnLongPressChange: (Boolean) -> Unit,
) {
    val doublePageEntries = stringArrayResource(R.array.double_page_title)
    val doublePageValues = stringArrayResource(R.array.double_page_value)
    val progressBarEntries = stringArrayResource(R.array.progress_bar_behavior_title)
    val progressBarValues = stringArrayResource(R.array.progress_bar_behavior_value)

    TinyDropdownSettingItem(
        title = stringResource(R.string.double_page_horizontal),
        selectedValue = preferences.doubleHorizontalPage,
        displayEntries = doublePageEntries,
        entryValues = doublePageValues,
        onValueChange = onDoubleHorizontalPageChange,
    )
    TinyDropdownSettingItem(
        title = stringResource(R.string.progress_bar_behavior),
        selectedValue = preferences.progressBarBehavior,
        displayEntries = progressBarEntries,
        entryValues = progressBarValues,
        onValueChange = onProgressBarBehaviorChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.mouse_wheel_page),
        checked = preferences.mouseWheelPage,
        onCheckedChange = onMouseWheelPageChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.volume_key_page),
        checked = preferences.volumeKeyPage,
        onCheckedChange = onVolumeKeyPageChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.volume_key_page_on_play),
        checked = preferences.volumeKeyPageOnPlay,
        onCheckedChange = onVolumeKeyPageOnPlayChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.key_page_on_long_press),
        checked = preferences.keyPageOnLongPress,
        onCheckedChange = onKeyPageOnLongPressChange,
    )
}

@Composable
private fun BookmarkBadgeSettings(
    preferences: ReadPreferences,
    onChooseImage: () -> Unit,
    onResetImage: () -> Unit,
    onSizeChange: (Int) -> Unit,
    onPositionChange: (String) -> Unit,
    onOffsetXChange: (Int) -> Unit,
    onOffsetYChange: (Int) -> Unit,
) {
    val positionDisplayEntries = arrayOf(
        stringResource(R.string.bookmark_badge_position_top_start),
        stringResource(R.string.bookmark_badge_position_top_end),
        stringResource(R.string.bookmark_badge_position_custom),
    )
    val positionValues = arrayOf("topStart", "topEnd", "custom")

    TinyClickableSettingItem(
        title = stringResource(R.string.bookmark_badge_custom),
        description = preferences.bookmarkBadgeImage
            .takeIf(String::isNotBlank)
            ?.substringAfterLast('/'),
        onClick = onChooseImage,
    )
    if (preferences.bookmarkBadgeImage.isNotBlank()) {
        TinyClickableSettingItem(
            title = stringResource(R.string.bookmark_badge_reset),
            onClick = onResetImage,
        )
    }
    TinySliderSettingItem(
        title = stringResource(R.string.bookmark_badge_size),
        value = preferences.bookmarkBadgeSize.toFloat(),
        valueRange = 0f..24f,
        steps = 23,
        onValueChange = { onSizeChange(it.toInt()) },
    )
    TinyDropdownSettingItem(
        title = stringResource(R.string.bookmark_badge_position),
        selectedValue = preferences.bookmarkBadgePosition,
        displayEntries = positionDisplayEntries,
        entryValues = positionValues,
        onValueChange = onPositionChange,
    )
    if (preferences.bookmarkBadgePosition == "custom") {
        val originDescription = stringResource(R.string.bookmark_badge_offset_origin)
        TinySliderSettingItem(
            title = stringResource(R.string.bookmark_badge_offset_x),
            description = originDescription,
            value = preferences.bookmarkBadgeOffsetX.toFloat(),
            valueRange = -80f..80f,
            steps = 159,
            onValueChange = { onOffsetXChange(it.toInt()) },
        )
        TinySliderSettingItem(
            title = stringResource(R.string.bookmark_badge_offset_y),
            description = originDescription,
            value = preferences.bookmarkBadgeOffsetY.toFloat(),
            valueRange = -80f..80f,
            steps = 159,
            onValueChange = { onOffsetYChange(it.toInt()) },
        )
    }
}

@Composable
private fun OtherSettings(
    preferences: ReadPreferences,
    onSliderVibratorChange: (Boolean) -> Unit,
    onSelectVibratorChange: (Boolean) -> Unit,

    onAutoSuggestDayNightChange: (Boolean) -> Unit,
    onSelectTextChange: (Boolean) -> Unit,
    onSwipeToAddBookmarkChange: (Boolean) -> Unit,
    onNoAnimScrollPageChange: (Boolean) -> Unit,
    onOptimizeRenderChange: (Boolean) -> Unit,
    onClickImgWayChange: (String) -> Unit,
    onShowImageLinkChange: (Boolean) -> Unit,
    onOpenClickRegionalConfig: () -> Unit,
    onDisableReturnKeyChange: (Boolean) -> Unit,
    onOpenPageKeyConfig: () -> Unit,
    onOpenTextSelectMenuFilterConfig: () -> Unit,
    onExpandTextMenuChange: (Boolean) -> Unit,
    onShowSelectMenuIconChange: (Boolean) -> Unit,
    externalDictApps: List<ColorDictApp>,
    onExternalDictDirectLaunchChange: (Boolean) -> Unit,
    onExternalDictAppChange: (String) -> Unit,
    onShowReadTitleAdditionChange: (Boolean) -> Unit,
    onShowMenuIconChange: (Boolean) -> Unit,
) {
    val clickImageWayEntries = stringArrayResource(R.array.click_image_way_title)
    val clickImageWayValues = stringArrayResource(R.array.click_image_way_value)
    val externalDictAutoLabel = stringResource(R.string.external_dict_auto_default)

    TinySwitchSettingItem(
        title = stringResource(R.string.enable_slider_vibrator),
        checked = preferences.sliderVibrator,
        onCheckedChange = onSliderVibratorChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.enable_select_vibrator),
        checked = preferences.selectVibrator,
        onCheckedChange = onSelectVibratorChange,
    )

    TinySwitchSettingItem(
        title = stringResource(R.string.auto_switch_theme_reminder_title),
        description = stringResource(R.string.auto_switch_theme_reminder_desc),
        checked = preferences.autoSuggestDayNight,
        onCheckedChange = onAutoSuggestDayNightChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.selectText),
        checked = preferences.selectText,
        onCheckedChange = onSelectTextChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.swipe_to_add_bookmark),
        checked = preferences.swipeToAddBookmark,
        onCheckedChange = onSwipeToAddBookmarkChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.no_anim_scroll_page),
        checked = preferences.noAnimScrollPage,
        onCheckedChange = onNoAnimScrollPageChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.enable_optimize_render),
        checked = preferences.optimizeRender,
        onCheckedChange = onOptimizeRenderChange,
    )
    TinyDropdownSettingItem(
        title = stringResource(R.string.click_image_way),
        selectedValue = preferences.clickImgWay,
        displayEntries = clickImageWayEntries,
        entryValues = clickImageWayValues,
        onValueChange = onClickImgWayChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.show_image_link),
        description = stringResource(R.string.show_image_link_desc),
        checked = preferences.showImageLink,
        onCheckedChange = onShowImageLinkChange,
    )
    TinyClickableSettingItem(
        title = stringResource(R.string.click_regional_config),
        onClick = onOpenClickRegionalConfig,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.disable_return_key),
        checked = preferences.disableReturnKey,
        onCheckedChange = onDisableReturnKeyChange,
    )
    TinyClickableSettingItem(
        title = stringResource(R.string.custom_page_key),
        onClick = onOpenPageKeyConfig,
    )
    TinyClickableSettingItem(
        title = stringResource(R.string.text_select_menu_filter),
        onClick = onOpenTextSelectMenuFilterConfig,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.expand_text_menu),
        checked = preferences.expandTextMenu,
        onCheckedChange = onExpandTextMenuChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.show_select_menu_icon),
        checked = preferences.showSelectMenuIcon,
        onCheckedChange = onShowSelectMenuIconChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.external_dict_direct_launch),
        description = stringResource(R.string.external_dict_direct_launch_desc),
        checked = preferences.externalDictDirectLaunch,
        onCheckedChange = onExternalDictDirectLaunchChange,
    )
    if (preferences.externalDictDirectLaunch) {
        val entryValues = remember(externalDictApps) {
            arrayOf("") + externalDictApps.map { it.componentKey }.toTypedArray()
        }
        val entryLabels = remember(externalDictApps, externalDictAutoLabel) {
            arrayOf(externalDictAutoLabel) + externalDictApps.map { it.label }.toTypedArray()
        }
        val selectedDictApp = preferences.externalDictApp
            .takeIf { value -> externalDictApps.any { it.componentKey == value } }
            .orEmpty()
        TinyDropdownSettingItem(
            title = stringResource(R.string.external_dict_default_app),
            selectedValue = selectedDictApp,
            displayEntries = entryLabels,
            entryValues = entryValues,
            onValueChange = onExternalDictAppChange,
        )
    }
    TinySwitchSettingItem(
        title = stringResource(R.string.show_read_title_addition),
        checked = preferences.showReadTitleAddition,
        onCheckedChange = onShowReadTitleAdditionChange,
    )
    TinySwitchSettingItem(
        title = stringResource(R.string.show_menu_icon),
        checked = preferences.showMenuIcon,
        onCheckedChange = onShowMenuIconChange,
    )
}

