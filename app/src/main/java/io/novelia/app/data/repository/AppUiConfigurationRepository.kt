package io.novelia.app.data.repository

import androidx.datastore.preferences.core.Preferences
import io.novelia.app.constant.PreferKey
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.domain.model.settings.CoverSettings
import io.novelia.app.domain.model.settings.ThemeSettings
import io.novelia.app.help.config.compatDsBoolean
import io.novelia.app.help.config.compatDsFloat
import io.novelia.app.help.config.compatDsInt
import io.novelia.app.help.config.compatDsString
import splitties.init.appCtx
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * 与上游的差异：未移植 AppLocaleGateway（本分支无应用内语言切换，language 恒为 "auto"），
 * preferencesFlow 直接使用 settings DataStore 的 data 流（本分支无 AppConfigStore 快照层）。
 */
class AppUiConfigurationRepository internal constructor(
    preferencesFlow: Flow<Preferences> = appCtx.dataStore.data,
    processScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    initialSystemDarkTheme: Boolean = false,
) : AppUiConfigurationGateway {

    private val _configuration = MutableStateFlow(
        runBlocking {
            preferencesFlow.first().toAppUiConfiguration(initialSystemDarkTheme)
        }
    )

    override val currentConfiguration: AppUiConfiguration
        get() = _configuration.value

    override val configuration: StateFlow<AppUiConfiguration> = _configuration.asStateFlow()

    init {
        processScope.launch {
            preferencesFlow.collect { preferences ->
                _configuration.update { current ->
                    preferences.toAppUiConfiguration(current.isSystemDarkTheme)
                }
            }
        }
    }

    override fun synchronizeSystemDarkTheme(isDarkTheme: Boolean) {
        // 窗口恢复后会立即读取配置，不能等后台收集偏好时才发布系统模式。
        _configuration.update { current ->
            if (current.isSystemDarkTheme == isDarkTheme) current
            else current.copy(isSystemDarkTheme = isDarkTheme)
        }
    }
}

internal fun Preferences.toAppUiConfiguration(
    isSystemDarkTheme: Boolean,
): AppUiConfiguration =
    AppUiConfiguration(
        appShell = toAppShellSettings(),
        theme = toThemeSettings(),
        cover = toCoverSettings(),
        isSystemDarkTheme = isSystemDarkTheme,
    )

internal fun Preferences.toAppShellSettings(): AppShellSettings = AppShellSettings(
    themeMode = compatDsString(PreferKey.themeMode) ?: "0",
    fontScale = compatDsInt(PreferKey.fontScale) ?: 10,
    composeEngine = compatDsString(PreferKey.composeEngine) ?: "material",
    showHome = compatDsBoolean(PreferKey.showHome) ?: false,
    showDiscovery = compatDsBoolean(PreferKey.showDiscovery) ?: true,
    showRank = compatDsBoolean(PreferKey.showRank) ?: true,
    showRss = compatDsBoolean(PreferKey.showRss) ?: true,
    showStatusBar = compatDsBoolean(PreferKey.showStatusBar) ?: true,
    swipeAnimation = compatDsBoolean(PreferKey.swipeAnimation) ?: true,
    predictiveBackEnabled = compatDsBoolean(PreferKey.isPredictiveBackEnabled) ?: true,
    showBottomView = compatDsBoolean(PreferKey.showBottomView) ?: true,
    usePagerTopBar = compatDsBoolean(PreferKey.usePagerTopBar) ?: false,
    useFloatingBottomBar = compatDsBoolean(PreferKey.useFloatingBottomBar) ?: false,
    useFloatingBottomBarLiquidGlass = compatDsBoolean(PreferKey.useFloatingBottomBarLiquidGlass) ?: false,
    tabletInterface = compatDsString(PreferKey.tabletInterface) ?: "auto",
    labelVisibilityMode = compatDsString(PreferKey.labelVisibilityMode) ?: "auto",
    defaultHomePage = compatDsString(PreferKey.defaultHomePage) ?: "bookshelf",
    mainNavigationOrder = compatDsString(PreferKey.mainNavigationOrder)
        ?: "home,bookshelf,discover,rank,forum,my",
    navIconHome = compatDsString(PreferKey.navIconHome) ?: "",
    navIconBookshelf = compatDsString(PreferKey.navIconBookshelf) ?: "",
    navIconExplore = compatDsString(PreferKey.navIconExplore) ?: "",
    navIconRank = compatDsString(PreferKey.navIconRank) ?: "",
    navIconForum = compatDsString(PreferKey.navIconForum) ?: "",
    navIconRss = compatDsString(PreferKey.navIconRss) ?: "",
    navIconMy = compatDsString(PreferKey.navIconMy) ?: "",
    navIconHomeSelected = compatDsString(PreferKey.navIconHomeSelected) ?: "",
    navIconBookshelfSelected = compatDsString(PreferKey.navIconBookshelfSelected) ?: "",
    navIconExploreSelected = compatDsString(PreferKey.navIconExploreSelected) ?: "",
    navIconRssSelected = compatDsString(PreferKey.navIconRssSelected) ?: "",
    navIconMySelected = compatDsString(PreferKey.navIconMySelected) ?: "",
    navIconHomeNight = compatDsString(PreferKey.navIconHomeNight) ?: "",
    navIconBookshelfNight = compatDsString(PreferKey.navIconBookshelfNight) ?: "",
    navIconExploreNight = compatDsString(PreferKey.navIconExploreNight) ?: "",
    navIconRankNight = compatDsString(PreferKey.navIconRankNight) ?: "",
    navIconForumNight = compatDsString(PreferKey.navIconForumNight) ?: "",
    navIconRssNight = compatDsString(PreferKey.navIconRssNight) ?: "",
    navIconMyNight = compatDsString(PreferKey.navIconMyNight) ?: "",
    navIconHomeNightSelected = compatDsString(PreferKey.navIconHomeNightSelected) ?: "",
    navIconBookshelfNightSelected = compatDsString(PreferKey.navIconBookshelfNightSelected) ?: "",
    navIconExploreNightSelected = compatDsString(PreferKey.navIconExploreNightSelected) ?: "",
    navIconRssNightSelected = compatDsString(PreferKey.navIconRssNightSelected) ?: "",
    navIconMyNightSelected = compatDsString(PreferKey.navIconMyNightSelected) ?: "",
    launcherIcon = compatDsString(PreferKey.launcherIcon) ?: "launcherw",
)

internal fun Preferences.toThemeSettings(): ThemeSettings = ThemeSettings(
    appTheme = compatDsString(PreferKey.appTheme) ?: "0",
    useMiuixMonet = compatDsBoolean(PreferKey.useMiuixMonet) ?: false,
    isPureBlack = compatDsBoolean(PreferKey.pureBlack) ?: false,
    paletteStyle = compatDsString(PreferKey.paletteStyle) ?: "tonalSpot",
    materialVersion = compatDsString(PreferKey.materialVersion) ?: "material3",
    customContrast = compatDsString(PreferKey.customContrast) ?: "Default",
    customMode = compatDsString(PreferKey.customMode) ?: "tonalSpot",
    appFontPath = compatDsString(PreferKey.appFontPath),
    customPrimary = compatDsInt(PreferKey.cPrimary) ?: 0,
    customNightPrimary = compatDsInt(PreferKey.cNPrimary) ?: 0,
    enableDeepPersonalization = compatDsBoolean(PreferKey.enableDeepPersonalization) ?: false,
    themeColor = compatDsInt(PreferKey.themeColor) ?: 0,
    secondaryThemeColor = compatDsInt(PreferKey.secondaryThemeColor) ?: 0,
    primaryTextColor = compatDsInt(PreferKey.primaryTextColor) ?: 0,
    secondaryTextColor = compatDsInt(PreferKey.secondaryTextColor) ?: 0,
    themeBackgroundColor = compatDsInt(PreferKey.themeBackgroundColor) ?: 0,
    labelContainerColor = compatDsInt(PreferKey.labelContainerColor) ?: 0,
    themeColorNight = compatDsInt(PreferKey.themeColorNight) ?: 0,
    secondaryThemeColorNight = compatDsInt(PreferKey.secondaryThemeColorNight) ?: 0,
    primaryTextColorNight = compatDsInt(PreferKey.primaryTextColorNight) ?: 0,
    secondaryTextColorNight = compatDsInt(PreferKey.secondaryTextColorNight) ?: 0,
    themeBackgroundColorNight = compatDsInt(PreferKey.themeBackgroundColorNight) ?: 0,
    labelContainerColorNight = compatDsInt(PreferKey.labelContainerColorNight) ?: 0,
    containerOpacity = compatDsInt(PreferKey.containerOpacity) ?: 100,
    topBarButtonStyle = compatDsString(PreferKey.topBarButtonStyle) ?: "tonal",
    mergeTopBarActions = compatDsBoolean(PreferKey.mergeTopBarActions) ?: false,
    bookInfoFollowCoverColor = compatDsBoolean(PreferKey.bookInfoFollowCoverColor) ?: true,
    bookInfoNetworkCoverBackground = compatDsString(PreferKey.bookInfoNetworkCoverBackground) ?: "on",
    bookInfoDefaultCoverBackground = compatDsString(PreferKey.bookInfoDefaultCoverBackground) ?: "on",
    mochiTopBarLiquidGlass = compatDsBoolean(PreferKey.mochiTopBarLiquidGlass) ?: true,
    mochiScrollEdgeBlurEnabled =
        compatDsBoolean(PreferKey.mochiScrollEdgeBlurEnabled) ?: true,
    useHyperOs4Components = compatDsBoolean(PreferKey.useHyperOs4Components) ?: false,
    overrideBaseCardCornerRadius =
        compatDsBoolean(PreferKey.baseCardOverrideCornerRadius) ?: false,
    baseCardCornerRadius = compatDsFloat(PreferKey.baseCardCornerRadius) ?: 16f,
    overrideBaseCardBorder = compatDsBoolean(PreferKey.baseCardOverrideBorder) ?: false,
    baseCardBorderWidth = compatDsFloat(PreferKey.baseCardBorderWidth) ?: 1f,
    baseCardBorderColor = compatDsInt(PreferKey.baseCardBorderColor) ?: 0,
    baseCardBorderColorNight = compatDsInt(PreferKey.baseCardBorderColorNight) ?: 0,
    disableSplicedColumnGroupCornerRadius = compatDsBoolean(PreferKey.disableSplicedColumnGroupCornerRadius) ?: false,
    enableContainerBackgroundImage = compatDsBoolean(PreferKey.enableContainerBackgroundImage) ?: false,
    appColumnBackgroundOpacity = compatDsInt(PreferKey.appColumnBackgroundOpacity) ?: 100,
    glassCardBackgroundOpacity = compatDsInt(PreferKey.glassCardBackgroundOpacity) ?: 100,
    largeContainerBackgroundImageLight = compatDsString(PreferKey.largeContainerBackgroundImageLight),
    largeContainerBackgroundImageDark = compatDsString(PreferKey.largeContainerBackgroundImageDark),
    itemBackgroundImageLight = compatDsString(PreferKey.itemBackgroundImageLight),
    itemBackgroundImageDark = compatDsString(PreferKey.itemBackgroundImageDark),
    enableItemDivider = compatDsBoolean(PreferKey.enableItemDivider) ?: false,
    itemDividerWidth = compatDsFloat(PreferKey.itemDividerWidth) ?: 1f,
    itemDividerLength = compatDsFloat(PreferKey.itemDividerLength) ?: 80f,
    itemDividerColor = compatDsInt(PreferKey.itemDividerColor) ?: 0,
    eyeProtectionEnabled = compatDsBoolean(PreferKey.eyeProtectionEnabled) ?: false,
    colorTemperature = compatDsInt(PreferKey.colorTemperature) ?: 50,
    eyeProtectionAutoNight = compatDsBoolean(PreferKey.eyeProtectionAutoNight) ?: false,
    eyeProtectionSchedule = compatDsBoolean(PreferKey.eyeProtectionSchedule) ?: false,
    eyeProtectionStartTime = compatDsString(PreferKey.eyeProtectionStartTime) ?: "22:00",
    eyeProtectionEndTime = compatDsString(PreferKey.eyeProtectionEndTime) ?: "07:00",
    enableCustomTagColors = compatDsBoolean(PreferKey.enableCustomTagColors) ?: false,
    customTagColorsJson = compatDsString(PreferKey.customTagColors),
)

internal fun Preferences.toCoverSettings(): CoverSettings = CoverSettings()
