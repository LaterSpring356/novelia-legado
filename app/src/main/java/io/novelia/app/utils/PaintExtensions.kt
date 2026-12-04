package io.novelia.app.utils

import android.graphics.Paint
import android.os.Build
import android.text.TextPaint

/**
 * 计入行盒的字体 leading 阈值：超过字体高度（descent-ascent）该比例的 leading
 * 视为字体文件声明异常（部分字体如方正新楷体把 leading 声明为约 1em），不计入行高。
 */
private const val MAX_FONT_LEADING_RATIO = 0.15f

/**
 * 正常 leading 是字体建议的行间隙，应计入行高；异常大的值返回 0 排除，
 * 否则行高翻倍且空隙全堆到字形上方。
 */
internal fun resolveValidFontLeading(ascent: Float, descent: Float, leading: Float): Float =
    if (leading > (descent - ascent) * MAX_FONT_LEADING_RATIO) 0f else leading

/** 计入行盒的字体 leading（异常声明已排除，见 [resolveValidFontLeading]）。 */
val Paint.validFontLeading: Float
    get() = fontMetrics.run { resolveValidFontLeading(ascent, descent, leading) }

/** 文本行高：descent - ascent 加上 [validFontLeading]（异常 leading 已排除）。 */
val TextPaint.textHeight: Float
    get() = fontMetrics.run { descent - ascent + validFontLeading }

fun TextPaint.getTextWidthsCompat(text: String, widths: FloatArray) {
    getTextWidths(text, widths)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        val letterSpacing = letterSpacing * textSize
        val letterSpacingHalf = letterSpacing * 0.5f
        for (i in widths.indices) {
            if (widths[i] > 0) {
                widths[i] += letterSpacingHalf
                break
            }
        }
        for (i in text.lastIndex downTo 0) {
            if (widths[i] > 0) {
                widths[i] += letterSpacingHalf
                break
            }
        }
    }
}

