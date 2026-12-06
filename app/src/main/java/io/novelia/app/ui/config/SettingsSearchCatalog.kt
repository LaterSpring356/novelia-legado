// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.config

import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import io.novelia.app.R
import io.novelia.app.ui.main.MainRouteSettingsAi
import io.novelia.app.ui.main.MainRouteSettingsBackup
import io.novelia.app.ui.main.MainRouteSettingsCover
import io.novelia.app.ui.main.MainRouteSettingsDownloadCache
import io.novelia.app.ui.main.MainRouteSettingsLabConfig
import io.novelia.app.ui.main.MainRouteSettingsOther
import io.novelia.app.ui.main.MainRouteSettingsPerformance
import io.novelia.app.ui.main.MainRouteSettingsPrivate
import io.novelia.app.ui.main.MainRouteSettingsRead
import io.novelia.app.ui.main.MainRouteSettingsTagDict
import io.novelia.app.ui.main.MainRouteSettingsTheme
import io.novelia.app.ui.main.MainRouteSettingsThemeManage
import io.novelia.app.ui.main.MainRouteSettingsTranslation

internal data class SettingsSearchEntry(
    @param:StringRes val titleRes: Int,
    @param:StringRes val groupTitleRes: Int,
    val keywords: String,
    val route: NavKey,
)

internal object SettingsSearchCatalog {
    val entries: List<SettingsSearchEntry> = listOf(
        entry(R.string.theme_setting, R.string.setting, "appearance colors theme", MainRouteSettingsTheme),
        entry(R.string.other_setting, R.string.setting, "misc general", MainRouteSettingsOther),
        entry(
            R.string.performance_preload,
            R.string.setting,
            "performance preload prefetch responsive saver metered",
            MainRouteSettingsPerformance,
        ),
        entry(R.string.privacy, R.string.setting, "privacy password lock", MainRouteSettingsPrivate),
        entry(R.string.read_config, R.string.setting, "reader reading interface", MainRouteSettingsRead),
        entry(R.string.cover_config, R.string.setting, "book cover", MainRouteSettingsCover),
        entry(R.string.download_cache_config, R.string.setting, "download cache storage", MainRouteSettingsDownloadCache),
        entry(R.string.backup_restore, R.string.setting, "backup restore sync", MainRouteSettingsBackup),
        entry(R.string.ai_config, R.string.setting, "ai model provider prompt", MainRouteSettingsAi),
        entry(R.string.translation_config, R.string.setting, "translate translation", MainRouteSettingsTranslation),
        entry(R.string.tag_dict_setting, R.string.setting, "tag dictionary novelia", MainRouteSettingsTagDict()),
        entry(R.string.lab_setting, R.string.setting, "lab experimental e-ink", MainRouteSettingsLabConfig),

        entry(R.string.theme_mode, R.string.theme_setting, "light dark system follow", MainRouteSettingsTheme),
        entry(R.string.dynamic_colors, R.string.theme_setting, "monet android wallpaper dynamic", MainRouteSettingsTheme),
        entry(R.string.miuix_monet, R.string.theme_setting, "miuix monet palette seed", MainRouteSettingsTheme),
        entry(R.string.font_setting, R.string.theme_setting, "font typeface custom", MainRouteSettingsTheme),
        entry(R.string.font_scale, R.string.theme_setting, "font size scale", MainRouteSettingsTheme),
        entry(R.string.pure_black, R.string.theme_setting, "amoled black dark", MainRouteSettingsTheme),
        entry(R.string.custom_theme, R.string.theme_setting, "custom colors palette", MainRouteSettingsTheme),
        entry(R.string.theme_pack, R.string.theme_setting, "theme manage import export pack", MainRouteSettingsThemeManage),
        entry(R.string.change_icon, R.string.theme_setting, "launcher icon desktop", MainRouteSettingsTheme),
        entry(R.string.predictive_back, R.string.theme_setting, "gesture back predictive", MainRouteSettingsTheme),
        entry(R.string.background_image, R.string.theme_setting, "background blur image", MainRouteSettingsTheme),
        entry(
            R.string.main_navigation_settings,
            R.string.theme_setting,
            "home navigation bottom bar top bar sidebar default page order visibility",
            MainRouteSettingsTheme,
        ),
        entry(R.string.default_home_page, R.string.theme_setting, "default start page home", MainRouteSettingsTheme),
        entry(R.string.nav_label_mode, R.string.theme_setting, "navigation label selected always", MainRouteSettingsTheme),
        entry(R.string.show_home, R.string.theme_setting, "home tab navigation visible", MainRouteSettingsTheme),
        entry(R.string.show_discovery, R.string.theme_setting, "discovery tab navigation visible", MainRouteSettingsTheme),
        entry(R.string.show_rank, R.string.theme_setting, "ranking tab navigation visible", MainRouteSettingsTheme),
        entry(R.string.show_forum, R.string.theme_setting, "forum tab navigation visible", MainRouteSettingsTheme),
        entry(R.string.theme_config_nav_icons, R.string.theme_setting, "navigation icon custom", MainRouteSettingsTheme),
        entry(R.string.show_status, R.string.theme_setting, "status bar top visible", MainRouteSettingsTheme),
        entry(R.string.show_bottom_nav, R.string.theme_setting, "bottom navigation show hide", MainRouteSettingsTheme),

        entry(R.string.compose_engine, R.string.theme_setting, "theme engine material miuix mochi coui", MainRouteSettingsTheme),
        entry(R.string.hyper_os4_components, R.string.theme_setting, "hyperos 4 glass miuix", MainRouteSettingsTheme),
        entry(R.string.top_bar_button_style, R.string.theme_setting, "top bar button plain tonal outlined glass liquid", MainRouteSettingsTheme),
        entry(R.string.merge_top_bar_actions, R.string.theme_setting, "merge top bar actions capsule", MainRouteSettingsTheme),
        entry(R.string.top_bar_button_liquid_glass, R.string.theme_setting, "mochi top bar button liquid glass", MainRouteSettingsTheme),
        entry(R.string.is_blur_enable, R.string.theme_setting, "blur scroll edge controls", MainRouteSettingsTheme),
        entry(R.string.is_blur_progressive_enable, R.string.theme_setting, "progressive blur fade", MainRouteSettingsTheme),
        entry(R.string.floating_bottom_bar, R.string.theme_setting, "floating navigation capsule bottom bar", MainRouteSettingsTheme),
        entry(R.string.floating_bottom_bar_liquid_glass, R.string.theme_setting, "liquid glass bottom bar navigation", MainRouteSettingsTheme),
        entry(R.string.screen_direction, R.string.read_config, "orientation landscape portrait", MainRouteSettingsRead),
        entry(R.string.keep_light, R.string.read_config, "screen awake keep on", MainRouteSettingsRead),
        entry(R.string.pt_hide_status_bar, R.string.read_config, "status bar hide", MainRouteSettingsRead),
        entry(R.string.pt_hide_navigation_bar, R.string.read_config, "navigation bar hide", MainRouteSettingsRead),
        entry(R.string.padding_display_cutouts, R.string.read_config, "cutout notch display", MainRouteSettingsRead),
        entry(R.string.title_bar_mode, R.string.read_config, "title bar menu", MainRouteSettingsRead),
        entry(R.string.menu_alpha, R.string.read_config, "menu opacity transparency", MainRouteSettingsRead),
        entry(R.string.read_body_to_lh, R.string.read_config, "cutout extend body", MainRouteSettingsRead),
        entry(R.string.text_full_justify, R.string.read_config, "text justified alignment", MainRouteSettingsRead),
        entry(R.string.text_bottom_justify, R.string.read_config, "text align bottom", MainRouteSettingsRead),
    )

    private fun entry(
        @StringRes titleRes: Int,
        @StringRes groupTitleRes: Int,
        keywords: String,
        route: NavKey,
    ) = SettingsSearchEntry(titleRes, groupTitleRes, keywords, route)
}
