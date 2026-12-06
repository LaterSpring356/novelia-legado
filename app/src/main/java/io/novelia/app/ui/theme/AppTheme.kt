package io.novelia.app.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.itos.coui.menu.ProvideCouiMenuBackdrop
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.domain.model.settings.customColors
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import ui.feice.mochi.basic.mochiSheetBackdrop
import org.koin.core.context.GlobalContext

internal fun useBuiltInPaletteFor(engine: ComposeEngine, mode: AppThemeMode): Boolean =
    engine == ComposeEngine.Oxygen ||
        engine == ComposeEngine.Coui && mode == AppThemeMode.Dynamic

/**
 * configuration 缺省时从 Gateway 响应式收集——兼容存量无参调用点
 * （BookInfoEdit/TxtTocRule/DictRule/ReplaceRule 等独立 Activity）。
 */
@Composable
fun AppTheme(
    configuration: AppUiConfiguration? = null,
    darkTheme: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val gateway = remember { GlobalContext.get().get<AppUiConfigurationGateway>() }
    val currentContent by rememberUpdatedState(content)
    val themedContent = remember { movableContentOf { currentContent() } }
    val resolvedConfiguration = configuration
        ?: gateway.configuration.collectAsStateWithLifecycle().value
    val effectiveDarkTheme = darkTheme ?: resolvedConfiguration.isDarkTheme
    CompositionLocalProvider(LocalAppUiConfiguration provides resolvedConfiguration) {
        AppThemeActual(resolvedConfiguration, effectiveDarkTheme, themedContent)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppThemeActual(
    configuration: AppUiConfiguration,
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val appShellSettings = configuration.appShell
    val themeSettings = configuration.theme
    val context = LocalContext.current

    // 1. 获取基础配置
    val appThemeMode = ThemeResolver.resolveThemeMode(themeSettings.appTheme)
    val effectiveDarkTheme = darkTheme
    val isPureBlack = themeSettings.isPureBlack
    val paletteStyleValue = themeSettings.paletteStyle
    val materialVersion = themeSettings.materialVersion
    val customContrast = themeSettings.customContrast
    val composeEngine = ThemeResolver.resolveComposeEngine(appShellSettings.composeEngine)
    val useBuiltInPalette = useBuiltInPaletteFor(composeEngine, appThemeMode)
    val customPrimary = themeSettings.customPrimary
    val customNightPrimary = themeSettings.customNightPrimary
    val appFontPath = themeSettings.appFontPath

    // 2. 深度个性化配置
    val enableDeepPersonalization = themeSettings.enableDeepPersonalization
    val customColors = themeSettings.customColors(effectiveDarkTheme)

    // 3. 加载自定义字体
    val customFontFamily = rememberCustomFont(appFontPath)

    // 4. 解析配色方案 (Material 3 ColorScheme)
    val colorScheme = remember(
        context, appThemeMode, effectiveDarkTheme, isPureBlack, customPrimary, customNightPrimary,
        enableDeepPersonalization, customColors,
        paletteStyleValue, materialVersion, customContrast, composeEngine, useBuiltInPalette,
    ) {
        if (!useBuiltInPalette && appThemeMode == AppThemeMode.Custom &&
            enableDeepPersonalization &&
            customColors.hasCustomColor
        ) {
            val userPalette = UserColorPalette(
                primaryColor = if (customColors.primary != 0) Color(customColors.primary) else Color(0xFF6750A4),
                secondaryColor = if (customColors.secondary != 0) Color(customColors.secondary) else Color(0xFF625B71),
                backgroundColor = if (customColors.background != 0) Color(customColors.background) else Color(0xFFFEF7FF),
                primaryFontColor = if (customColors.primaryText != 0) Color(customColors.primaryText) else Color(0xFF1C1B1F),
                secondaryFontColor = if (customColors.secondaryText != 0) Color(customColors.secondaryText) else Color(0xFF49454F),
                labelContainerColor = if (customColors.labelContainer != 0) Color(customColors.labelContainer) else Color(0xFFF7F2FA)
            )
            generateColorScheme(userPalette, effectiveDarkTheme)
        } else {
            val customSeedColor = if (effectiveDarkTheme) customNightPrimary else customPrimary
            ThemeEngine.getColorScheme(
                context = context,
                mode = appThemeMode,
                darkTheme = effectiveDarkTheme,
                isAmoled = isPureBlack,
                paletteStyle = paletteStyleValue,
                materialVersion = materialVersion,
                customSeedColor = customSeedColor,
                customContrast = customContrast,
                composeEngine = composeEngine,
                useBuiltInPalette = useBuiltInPalette,
            )
        }
    }

    // 5. 确定种子颜色
    val themeSeedColor = remember(
        appThemeMode, colorScheme.primary, effectiveDarkTheme, customPrimary, customNightPrimary, useBuiltInPalette
    ) {
        if (!useBuiltInPalette && appThemeMode == AppThemeMode.Custom) {
            val seed = if (effectiveDarkTheme) customNightPrimary else customPrimary
            if (seed != 0) Color(seed) else colorScheme.primary
        } else {
            colorScheme.primary
        }
    }

    // 6. 构造 Legado 主题模式数据
    // themeMode 用 effectiveDarkTheme 归一化（System 已在上面解析成明确的深浅色），
    // 这样"跟随系统"和"深色"在系统深色下产生相等的 LegadoThemeMode，
    // staticCompositionLocalOf 不会触发全树重组
    val themeColors = remember(
        colorScheme, effectiveDarkTheme, themeSeedColor, paletteStyleValue, composeEngine,
        appThemeMode, useBuiltInPalette
    ) {
        val paletteStyle = ThemeResolver.resolvePaletteStyle(paletteStyleValue)
        val colorSchemeMode =
            if (effectiveDarkTheme) ColorSchemeMode.Dark else ColorSchemeMode.Light
        LegadoThemeMode(
            colorScheme = colorScheme,
            isDark = effectiveDarkTheme,
            seedColor = themeSeedColor,
            paletteStyle = paletteStyle,
            themeMode = colorSchemeMode,
            useDynamicColor = appThemeMode == AppThemeMode.Dynamic && !useBuiltInPalette,
            composeEngine = composeEngine
        )
    }

    // 7. 提供主题数据并根据引擎渲染
    ProvideAppDensity {
        CompositionLocalProvider(
            LocalLegadoThemeColors provides themeColors,
        ) {
            when (themeColors.composeEngine) {
                ComposeEngine.Miuix -> MiuixThemeWrapper(
                    themeColors = themeColors,
                    customFontFamily = customFontFamily,
                    content = content
                )
                ComposeEngine.Mochi -> {
                    val parentRegistry = LocalMochiBackdropRegistry.current
                    val registry = parentRegistry ?: remember { MochiBackdropRegistry() }
                    CompositionLocalProvider(LocalMochiBackdropRegistry provides registry) {
                        val themedContent: @Composable () -> Unit = {
                            MaterialThemeWrapper(
                                themeColors = themeColors,
                                customFontFamily = customFontFamily,
                                content = {
                                    ProvideMochiTheme(
                                        colorScheme = themeColors.colorScheme,
                                        isDark = themeColors.isDark,
                                        content = content,
                                    )
                                }
                            )
                        }
                        if (parentRegistry == null) {
                            val backdrop = registry.currentSheet?.let { Modifier.mochiSheetBackdrop(it) }
                            Box(backdrop ?: Modifier, propagateMinConstraints = true) {
                                themedContent()
                            }
                        } else {
                            themedContent()
                        }
                    }
                }
                ComposeEngine.Oxygen, ComposeEngine.Material, ComposeEngine.Coui -> MaterialThemeWrapper(
                    themeColors = themeColors,
                    customFontFamily = customFontFamily,
                ) {
                    if (themeColors.composeEngine == ComposeEngine.Oxygen) {
                        ProvideOxygenTheme(useDefaultColors = useBuiltInPalette, content = content)
                    } else if (themeColors.composeEngine == ComposeEngine.Coui &&
                        ThemeResolver.isCouiSupported()
                    ) {
                        ProvideCouiTheme(isDark = themeColors.isDark) {
                            ProvideCouiMenuBackdrop { backdropModifier ->
                                Box(backdropModifier, propagateMinConstraints = true) {
                                    content()
                                }
                            }
                        }
                    } else {
                        content()
                    }
                }
            }
        }
    }
}
