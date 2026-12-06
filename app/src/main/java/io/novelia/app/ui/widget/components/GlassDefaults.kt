package io.novelia.app.ui.widget.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.LocalMiuixBarBackdrop
import io.novelia.app.ui.theme.LocalMochiScrollBlurProgress

object GlassDefaults {

    /**
     * 统一的玻璃颜色处理方法
     * @param noBlurColor 未开启模糊时使用的颜色
     * @param blurAlpha 开启模糊时应用的透明度
     */
    @Composable
    fun glassColor(noBlurColor: Color, blurAlpha: Float): Color {
        val active = when (LegadoTheme.composeEngine) {
            ComposeEngine.Material -> ThemeConfig.enableBlur
            // Miuix 的顶/底栏模糊常开，enableBlur 不影响它。
            ComposeEngine.Miuix -> LocalMiuixBarBackdrop.current != null
            ComposeEngine.Mochi -> LocalMochiScrollBlurProgress.current != null
            ComposeEngine.Coui -> false
            ComposeEngine.Oxygen -> false
        }
        return if (active) noBlurColor.copy(alpha = blurAlpha) else noBlurColor
    }

    @Composable
    fun secondaryColorOr(fallback: @Composable () -> Color): Color {
        val secondaryColor = ThemeConfig.customThemeColors(LegadoTheme.isDark).secondary
        return if (ThemeConfig.isDeepPersonalizationActive && secondaryColor != 0) {
            Color(secondaryColor)
        } else {
            fallback()
        }
    }

    val DefaultBlurAlpha = 0.36f
    val ThickBlurAlpha = 0.72f
    val TransparentAlpha = 0f
}

