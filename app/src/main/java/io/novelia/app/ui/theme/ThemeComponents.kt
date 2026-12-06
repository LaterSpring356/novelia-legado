package io.novelia.app.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.defaultTextStyles

@Composable
fun rememberCustomFont(fontPath: String?): FontFamily? {
    val context = LocalContext.current.applicationContext
    val cachedFont = remember(fontPath) {
        fontPath?.let { synchronized(customFontCache) { customFontCache.get(it) } }
    }
    return produceState(cachedFont, fontPath, context) {
        if (value == null) {
            value = fontPath?.takeIf(String::isNotBlank)?.let { path ->
                withContext(Dispatchers.IO) {
                    loadCustomFont(context, path)?.also { fontFamily ->
                        synchronized(customFontCache) { customFontCache.put(path, fontFamily) }
                    }
                }
            }
        }
    }.value
}

private val customFontCache = LruCache<String, FontFamily>(4)

private fun loadCustomFont(context: Context, fontPath: String): FontFamily? =
    runCatching {
        val uri = Uri.parse(fontPath)
        val typeface = if (uri.scheme == "content") {
            context.contentResolver.openFileDescriptor(uri, "r")?.use {
                Typeface.Builder(it.fileDescriptor).build()
            }
        } else {
            Typeface.createFromFile(uri.path)
        }
        typeface?.let(::FontFamily)
    }.getOrNull()

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiuixThemeWrapper(
    themeColors: LegadoThemeMode,
    customFontFamily: FontFamily?,
    content: @Composable () -> Unit
) {
    val useMiuixMonet = ThemeConfig.useMiuixMonet
    val paletteStyleValue = ThemeConfig.paletteStyle
    val materialVersion = ThemeConfig.materialVersion
    val darkTheme = themeColors.isDark

    // AppTheme 已把系统模式解析为明确的亮/暗值；不要把 System/MonetSystem 传给 Miuix：
    // MainActivity 处理 uiMode 变化时不重建 Activity，Miuix 不能再读第二份可能过期的系统模式。
    val miuixColorSchemeMode = remember(darkTheme, useMiuixMonet) {
        when {
            useMiuixMonet && darkTheme -> ColorSchemeMode.MonetDark
            useMiuixMonet -> ColorSchemeMode.MonetLight
            darkTheme -> ColorSchemeMode.Dark
            else -> ColorSchemeMode.Light
        }
    }
    val miuixPaletteStyle = remember(paletteStyleValue) {
        ThemeResolver.resolveMiuixPaletteStyle(paletteStyleValue)
    }
    val miuixColorSpec = remember(materialVersion, paletteStyleValue) {
        ThemeResolver.resolveMiuixColorSpec(materialVersion, paletteStyleValue)
    }

    val keyColor = if (useMiuixMonet &&
        themeColors.useDynamicColor &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ) {
        Color(0xFF6750A4) // 默认颜色，因为 colorResource 只能在 Composable 中
    } else {
        themeColors.seedColor
    }

    val controller = remember(
        miuixColorSchemeMode,
        useMiuixMonet,
        keyColor,
        miuixPaletteStyle,
        miuixColorSpec,
        darkTheme
    ) {
        if (useMiuixMonet) {
            ThemeController(
                colorSchemeMode = miuixColorSchemeMode,
                keyColor = keyColor,
                paletteStyle = miuixPaletteStyle,
                colorSpec = miuixColorSpec,
                isDark = darkTheme
            )
        } else {
            ThemeController(
                colorSchemeMode = miuixColorSchemeMode,
                isDark = darkTheme
            )
        }
    }

    // 把应用自定义字体注入 Miuix 原生 textStyles，原生 Miuix 组件也跟随字体设置
    val miuixTextStyles = remember(customFontFamily) {
        defaultTextStyles()
            .withFont(customFontFamily)
            .withMaterialLineHeights()
    }

    MiuixTheme(
        controller = controller,
        textStyles = miuixTextStyles,
    ) {
        val miuixStyles = MiuixTheme.textStyles
        val legadoTypography = remember(miuixStyles, customFontFamily) {
            miuixStylesToM3Typography(miuixStyles)
                .toLegadoTypography()
                .withFont(customFontFamily)
        }
        val materialTypography = remember(legadoTypography) {
            legadoTypography.toMaterialTypography()
        }

        val miuixColorScheme = MiuixTheme.colorScheme
        val customColors = ThemeConfig.customThemeColors(darkTheme)
        val isDeepPersonalizationActive = ThemeConfig.isDeepPersonalizationActive
        // MiuixTheme 的 Colors 是单实例原地更新状态字段；按实例 remember 会缓存过期映射，
        // 导致亮暗切换后 Legado 映射层（及其上的 MaterialTheme）不跟随刷新。
        val mappedColorScheme = run {
            val customBgColor = if (isDeepPersonalizationActive && customColors.background != 0) {
                Color(customColors.background)
            } else {
                miuixColorScheme.background
            }
            val customFontColor = if (isDeepPersonalizationActive && customColors.primaryText != 0) {
                Color(customColors.primaryText)
            } else {
                miuixColorScheme.onSurface
            }

            LegadoColorScheme(
                primary = miuixColorScheme.primary,
                onPrimary = miuixColorScheme.onPrimary,
                primaryContainer = miuixColorScheme.primaryContainer,
                onPrimaryContainer = miuixColorScheme.onPrimaryContainer,
                inversePrimary = miuixColorScheme.primaryVariant,

                secondary = miuixColorScheme.secondary,
                onSecondary = miuixColorScheme.onSecondary,
                secondaryContainer = miuixColorScheme.secondaryContainer,
                onSecondaryContainer = miuixColorScheme.onSecondaryContainer,

                tertiary = miuixColorScheme.primary,
                onTertiary = miuixColorScheme.onPrimary,
                tertiaryContainer = miuixColorScheme.primaryContainer,
                onTertiaryContainer = miuixColorScheme.primaryVariant,

                background = customBgColor,
                onBackground = customFontColor,

                surface = miuixColorScheme.surface,
                onSurface = customFontColor,
                surfaceVariant = miuixColorScheme.surfaceVariant,
                onSurfaceVariant = customFontColor,
                surfaceTint = miuixColorScheme.primary,
                inverseSurface = miuixColorScheme.onSurface,
                inverseOnSurface = miuixColorScheme.surface,

                error = miuixColorScheme.error,
                onError = miuixColorScheme.onError,
                errorContainer = miuixColorScheme.errorContainer,
                onErrorContainer = miuixColorScheme.onErrorContainer,

                outline = miuixColorScheme.outline,
                outlineVariant = miuixColorScheme.secondary.copy(alpha = 0.32f),
                scrim = miuixColorScheme.windowDimming,

                surfaceBright = miuixColorScheme.surface,
                surfaceDim = miuixColorScheme.background,
                surfaceContainer = miuixColorScheme.surfaceContainer,
                surfaceContainerHigh = miuixColorScheme.surfaceContainerHigh,
                surfaceContainerHighest = miuixColorScheme.surfaceContainerHighest,
                surfaceContainerLow = miuixColorScheme.surfaceContainer,
                surfaceContainerLowest = miuixColorScheme.background,

                primaryFixed = miuixColorScheme.primaryContainer,
                primaryFixedDim = miuixColorScheme.primary,
                onPrimaryFixed = miuixColorScheme.onPrimaryContainer,
                onPrimaryFixedVariant = miuixColorScheme.onPrimary,
                secondaryFixed = miuixColorScheme.secondaryContainer,
                secondaryFixedDim = miuixColorScheme.secondary,
                onSecondaryFixed = miuixColorScheme.onSecondaryContainer,
                onSecondaryFixedVariant = miuixColorScheme.onSecondary,
                tertiaryFixed = miuixColorScheme.tertiaryContainer,
                tertiaryFixedDim = miuixColorScheme.tertiaryContainerVariant,
                onTertiaryFixed = miuixColorScheme.onTertiaryContainer,
                onTertiaryFixedVariant = miuixColorScheme.onTertiaryContainer,

                cardContainer = miuixColorScheme.surfaceContainer,
                onCardContainer = miuixColorScheme.onSurface,
                onSheetContent = miuixColorScheme.surface.copy(alpha = 0.5f),
                cardPrimaryContainer = miuixColorScheme.primary.copy(alpha = 0.1f)
                    .compositeOver(miuixColorScheme.surface)
            )
        }

        val materialColorScheme = mappedColorScheme.toMaterialColorScheme()

        // Miuix 引擎下同样提供 MaterialTheme，保证 MaterialTheme.colorScheme 的读取方
        // （WideNavigationRail、对话框、菜单等）跟随 Miuix 色板而非默认兜底色。
        MaterialExpressiveTheme(
            colorScheme = materialColorScheme,
            typography = materialTypography,
            motionScheme = MotionScheme.expressive(),
            shapes = Shapes()
        ) {
            CompositionLocalProvider(
                LocalLegadoTypography provides legadoTypography,
                LocalLegadoColorScheme provides mappedColorScheme
            ) {
                AppBackground(darkTheme = darkTheme) { content() }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MaterialThemeWrapper(
    themeColors: LegadoThemeMode,
    customFontFamily: FontFamily?,
    content: @Composable () -> Unit
) {
    val darkTheme = themeColors.isDark
    val colorScheme = themeColors.colorScheme
    
    val materialTypography = remember(customFontFamily) {
        val base = Typography()
        if (customFontFamily != null) {
            base.copy(
                headlineLarge = base.headlineLarge.copy(fontFamily = customFontFamily),
                headlineMedium = base.headlineMedium.copy(fontFamily = customFontFamily),
                headlineSmall = base.headlineSmall.copy(fontFamily = customFontFamily),
                titleLarge = base.titleLarge.copy(fontFamily = customFontFamily),
                titleMedium = base.titleMedium.copy(fontFamily = customFontFamily),
                titleSmall = base.titleSmall.copy(fontFamily = customFontFamily),
                bodyLarge = base.bodyLarge.copy(fontFamily = customFontFamily),
                bodyMedium = base.bodyMedium.copy(fontFamily = customFontFamily),
                bodySmall = base.bodySmall.copy(fontFamily = customFontFamily),
                labelLarge = base.labelLarge.copy(fontFamily = customFontFamily),
                labelMedium = base.labelMedium.copy(fontFamily = customFontFamily),
                labelSmall = base.labelSmall.copy(fontFamily = customFontFamily)
            )
        } else {
            base
        }
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        typography = materialTypography,
        motionScheme = MotionScheme.expressive(),
        shapes = Shapes()
    ) {
        val legadoTypography = remember(materialTypography, customFontFamily) {
            materialTypography.toLegadoTypography().withFont(customFontFamily)
        }
        val semanticColors = remember(colorScheme) {
            colorScheme.toLegadoColorScheme(
                customBgColor = colorScheme.background,
                customFontColor = colorScheme.onSurface,
                customTopBarColor = colorScheme.surface,
                customNavBarColor = colorScheme.surface
            )
        }

        CompositionLocalProvider(
            LocalLegadoTypography provides legadoTypography,
            LocalLegadoColorScheme provides semanticColors
        ) {
            AppBackground(darkTheme = darkTheme) { content() }
        }
    }
}

