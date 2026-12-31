// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import io.novelia.app.constant.PreferKey

/** 配置键到备份类别的纯映射，不依赖 Android 运行时，供扫描与测试复用。 */
internal object BackupConfigCategories {

    const val read = "readConfig"
    const val theme = "themeConfig"
    const val cover = "coverConfig"
    const val settings = "settings"

    val configCategoryIds: Set<String> = linkedSetOf(read, theme, cover, settings)

    val readPrefKeys: Array<String> = arrayOf(
        PreferKey.readStyleSelect,
        PreferKey.comicStyleSelect,
        PreferKey.shareLayout,
        PreferKey.hideStatusBar,
        PreferKey.hideNavigationBar,
        PreferKey.autoReadSpeed,
        PreferKey.clickActionTL,
        PreferKey.clickActionTC,
        PreferKey.clickActionTR,
        PreferKey.clickActionML,
        PreferKey.clickActionMC,
        PreferKey.clickActionMR,
        PreferKey.clickActionBL,
        PreferKey.clickActionBC,
        PreferKey.clickActionBR,
        PreferKey.titleBarButtons,
        PreferKey.bottomBarButtons,
        PreferKey.titleBarActions,
        PreferKey.moreActionsConfig,
    )

    val themePrefKeys: Array<String> = arrayOf(
        PreferKey.cPrimary,
        PreferKey.cNPrimary,
        PreferKey.bgImage,
        PreferKey.bgImageBlurring,
        PreferKey.bgImageN,
        PreferKey.bgImageNBlurring,
        PreferKey.themeColor,
        PreferKey.secondaryThemeColor,
        PreferKey.themeColorNight,
        PreferKey.secondaryThemeColorNight,
        PreferKey.paletteStyle,
        PreferKey.materialVersion,
        PreferKey.composeEngine,
        PreferKey.customContrast,
        PreferKey.customMode,
        PreferKey.useMiuixMonet,
        PreferKey.containerOpacity,
        PreferKey.topBarOpacity,
        PreferKey.bottomBarOpacity,
        PreferKey.enableBlur,
        PreferKey.enableProgressiveBlur,
        PreferKey.topBarBlurRadius,
        PreferKey.bottomBarBlurRadius,
        PreferKey.topBarBlurAlpha,
        PreferKey.bottomBarBlurAlpha,
        PreferKey.bottomBarLensRadius,
        PreferKey.useFlexibleTopAppBar,
        PreferKey.cBackground,
        PreferKey.cBBackground,
        PreferKey.cNBackground,
        PreferKey.cNBBackground,
        PreferKey.enableDeepPersonalization,
        PreferKey.primaryTextColor,
        PreferKey.secondaryTextColor,
        PreferKey.themeBackgroundColor,
        PreferKey.labelContainerColor,
        PreferKey.primaryTextColorNight,
        PreferKey.secondaryTextColorNight,
        PreferKey.themeBackgroundColorNight,
        PreferKey.labelContainerColorNight,
    )

    val coverPrefKeys: Array<String> = arrayOf(
        PreferKey.useDefaultCover,
        PreferKey.loadCoverOnlyWifi,
        PreferKey.coverShowName,
        PreferKey.coverShowAuthor,
        PreferKey.coverShowNameN,
        PreferKey.coverShowAuthorN,
    )

    fun configCategoryForKey(key: String): String = when (key) {
        in readPrefKeys -> read
        in themePrefKeys -> theme
        in coverPrefKeys -> cover
        else -> settings
    }
}