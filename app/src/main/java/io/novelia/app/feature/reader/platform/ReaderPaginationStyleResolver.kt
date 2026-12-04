package io.novelia.app.feature.reader.platform

import android.os.Build
import io.novelia.app.data.novelia.NOVELIA_SECONDARY_MARK
import io.novelia.app.feature.reader.core.model.ReaderTextStyle
import io.novelia.app.feature.reader.core.settings.ReaderSettingsSnapshot
import io.novelia.app.feature.reader.core.model.ReaderTextShadow
import io.novelia.app.feature.reader.core.model.ReaderEmphasisUnderline
import io.novelia.app.feature.reader.platform.ReaderAndroidPaintFactory
import io.novelia.app.feature.reader.platform.ReaderAndroidPaginationStyle
import io.novelia.app.feature.reader.core.source.ReaderTitleSegmentation
import io.novelia.app.feature.reader.core.layout.ReaderColumnMode
import io.novelia.app.feature.reader.core.layout.ReaderPageUnderline
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.utils.isPad
import io.novelia.app.utils.dpToPx
import io.novelia.app.utils.spToPx
import io.novelia.app.utils.textHeight

/** Builds the direct renderer's shaping snapshot from persisted reader settings. */
object ReaderPaginationStyleResolver {
    fun create(settings: ReaderSettingsSnapshot): ReaderAndroidPaginationStyle {
        val isEInkMode = ThemeConfig.appTheme == "4"
        val bodyStyle = ReaderTextStyle(
            colorArgb = settings.textColor,
            fontSizePx = settings.bookConfig.textSize.toFloat().spToPx(),
            fontPath = settings.bookConfig.textFont,
            fontWeight = resolveWeight(settings.bookConfig.textBold),
            italic = settings.bookConfig.textItalic,
            shadow = if (settings.bookConfig.textShadow) ReaderTextShadow(
                colorArgb = settings.textShadowColor,
                radiusPx = settings.bookConfig.shadowRadius,
                dxPx = settings.bookConfig.shadowDx,
                dyPx = settings.bookConfig.shadowDy,
            ) else null,
            fontFamily = when (settings.systemTypefaces) {
                1 -> "serif"
                2 -> "monospace"
                else -> "sans-serif"
            },
            linearText = Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q && settings.optimizeRender,
        )
        val titleStyle = bodyStyle.copy(
            colorArgb = settings.bookConfig.titleColor.takeIf { it != 0 } ?: bodyStyle.colorArgb,
            // 旧 View `ChapterProvider.getPaints`：标题字号 = 正文 + 设置增量（titleSize 是
            // 「标题加大小」滑条的增量，不是绝对字号）
            fontSizePx = (settings.bookConfig.textSize + settings.bookConfig.titleSize).toFloat().spToPx(),
            fontPath = settings.bookConfig.titleFont.takeIf(String::isNotBlank) ?: bodyStyle.fontPath,
            fontWeight = resolveWeight(settings.bookConfig.titleBold),
        )
        // 辅字标记标题行（NOVELIA_SECONDARY_MARK）：对照旧 `TextChapterLayout
        // .buildSecondaryLayoutPaint` + `curSecondaryTextColor` —— 字号 = 标题字号 ×
        // secondaryTextSize/textSize，字重/斜体/字体走 secondary 配置，颜色为辅字弱化色。
        // curSecondaryTextColor 内部会先迁移 secondaryTextSize（旧 scale 配置）。
        val secondaryTitleColor = settings.secondaryTitleColor
        // 正文双语辅行样式：字号=辅字号绝对值、辅字字体/字重/斜体、辅字弱化色
        // （对照旧 View secondary 段样式，作用于正文行网格）
        // 辅字字体族：辅字自定义字体 > 辅字系统字体（衬线/等宽）> 回落主字（对齐旧 View
        // buildSecondaryLayoutPaint 的 ChapterProvider.typeface 回落）
        val secondaryFamily = when (settings.systemTypefacesSecondary) {
            1 -> "serif"
            2 -> "monospace"
            else -> bodyStyle.fontFamily
        }
        val secondaryBodyStyle = bodyStyle.copy(
            fontSizePx = settings.bookConfig.secondaryTextSize.toFloat().spToPx(),
            fontPath = settings.bookConfig.secondaryFont.takeIf(String::isNotEmpty)
                ?: bodyStyle.fontPath.takeIf { settings.systemTypefacesSecondary == 0 && it.isNotBlank() }
                ?: "",
            fontFamily = if (settings.bookConfig.secondaryFont.isNotEmpty()) {
                bodyStyle.fontFamily
            } else {
                secondaryFamily
            },
            fontWeight = resolveWeight(settings.bookConfig.secondaryTextBold),
            italic = settings.bookConfig.secondaryTextItalic,
            colorArgb = settings.secondaryTextColor,
        )
        val secondaryTitleStyle = titleStyle.copy(
            fontSizePx = titleStyle.fontSizePx *
                    (if (settings.bookConfig.textSize > 0) {
                        settings.bookConfig.secondaryTextSize.toFloat() / settings.bookConfig.textSize
                    } else 1f),
            fontPath = settings.bookConfig.secondaryFont.takeIf(String::isNotEmpty) ?: titleStyle.fontPath,
            fontWeight = resolveWeight(settings.bookConfig.secondaryTextBold),
            italic = settings.bookConfig.secondaryTextItalic,
            colorArgb = secondaryTitleColor,
        )
        val letterSpacing = settings.bookConfig.letterSpacing
        val bodyPaint = ReaderAndroidPaintFactory.createTextPaint(bodyStyle).apply { this.letterSpacing = letterSpacing }
        val titlePaint = ReaderAndroidPaintFactory.createTextPaint(titleStyle).apply { this.letterSpacing = letterSpacing }
        return ReaderAndroidPaginationStyle(
            columnMode = ReaderColumnMode.fromPreference(settings.doubleHorizontalPage),
            isTablet = settings.isTablet,
            isScroll = settings.isScroll,
            textBottomJustify = settings.textBottomJustify,
            pageUnderline = settings.bookConfig.underline
                .takeIf { it && !settings.isImageBook }
                ?.let {
                    ReaderPageUnderline(
                        colorArgb = settings.underlineColor,
                        widthPx = settings.bookConfig.underlineHeight.toFloat(),
                        offsetPx = (settings.bookConfig.underlinePadding - 10).dpToPx().toFloat(),
                        extendToColumn = settings.bookConfig.underlineExtend,
                        dashed = settings.bookConfig.dottedLine && !isEInkMode,
                        dashOnPx = settings.bookConfig.dottedBase,
                        dashOffPx = settings.bookConfig.dottedRatio,
                    )
                },
            emphasisUnderlineStyle = settings.useUnderline.takeIf { it }?.let {
                ReaderEmphasisUnderline(
                    colorArgb = settings.textColor,
                    widthPx = settings.bookConfig.underlineHeight.toFloat(),
                    bottomOffsetPx = 1.dpToPx().toFloat(),
                )
            },
            bodyStyle = bodyStyle,
            titleStyle = titleStyle,
            bodyPaint = bodyPaint,
            titlePaint = titlePaint,
            paddingLeftPx = settings.bookConfig.paddingLeft.dpToPx(),
            paddingTopPx = settings.bookConfig.paddingTop.dpToPx(),
            paddingRightPx = settings.bookConfig.paddingRight.dpToPx(),
            paddingBottomPx = settings.bookConfig.paddingBottom.dpToPx(),
            bodyTextHeightPx = bodyPaint.textHeight,
            titleTextHeightPx = titlePaint.textHeight,
            bodyBaselineOffsetPx = ReaderAndroidPaintFactory.baselineOffset(bodyPaint),
            titleBaselineOffsetPx = ReaderAndroidPaintFactory.baselineOffset(titlePaint),
            lineSpacingExtra = settings.bookConfig.lineSpacingExtra / 10f,
            titleLineSpacingExtra = settings.bookConfig.titleLineSpacingExtra / 10f,
            paragraphSpacing = settings.bookConfig.paragraphSpacing,
            titleTopSpacingPx = settings.bookConfig.titleTopSpacing.dpToPx().toFloat(),
            titleBottomSpacingPx = settings.bookConfig.titleBottomSpacing.dpToPx().toFloat(),
            titleLineSpacingSub = settings.bookConfig.titleLineSpacingSub / 10f,
            secondaryTitleStyle = secondaryTitleStyle,
            secondaryBodyStyle = secondaryBodyStyle,
            titleSegmentation = ReaderTitleSegmentation(
                type = settings.bookConfig.titleSegType,
                distance = settings.bookConfig.titleSegDistance,
                delimiter = settings.bookConfig.titleSegFlag,
                subtitleScale = settings.bookConfig.titleSegScaling,
                secondaryMark = NOVELIA_SECONDARY_MARK,
                secondaryScale = if (settings.bookConfig.textSize > 0) {
                    settings.bookConfig.secondaryTextSize.toFloat() / settings.bookConfig.textSize
                } else 1f,
            ),
        )
    }

    private fun resolveWeight(configured: Int): Int = when (configured) {
        1 -> 900
        2 -> 300
        in 100..900 -> configured
        else -> 400
    }
}
