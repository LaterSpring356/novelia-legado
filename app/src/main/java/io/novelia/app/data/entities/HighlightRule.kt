package io.novelia.app.data.entities

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.PrimaryKey
import io.novelia.app.R
import splitties.init.appCtx
import java.util.UUID

@Entity(tableName = "highlightRules")
data class HighlightRule(
    @PrimaryKey
    var id: String = UUID.randomUUID().toString(),
    var name: String = "",
    var pattern: String = "",
    var sampleText: String = "",
    var targetScope: Int = TARGET_ALL,
    var enabled: Boolean = true,
    var position: Int = 0,
    var textColor: Int? = null,
    /** 夜间字色；null = 跟随白天 [textColor]。墨水屏按白天色渲染。 */
    var textColorNight: Int? = null,
    var bgColor: Int? = null,
    /** 夜间背景色；null = 跟随白天 [bgColor]。 */
    var bgColorNight: Int? = null,
    var underlineMode: Int = 0,
    var underlineColor: Int? = null,
    /** 夜间下划线色；null = 跟随白天 [underlineColor]。 */
    var underlineColorNight: Int? = null,
    var underlineWidth: Float = 1f,
    var underlineOffset: Float = 2f,
    var underlineSvgPath: String? = null,
    var bgImage: String? = null,
    var bgImageFit: Int = 0,
    var bgImageScale: Float = 1f,
    var configName: String? = null,
    var fontPath: String? = null,
    var borderColor: Int? = null,
    @ColumnInfo(defaultValue = "1")
    var borderWidth: Float = 1f,
    @ColumnInfo(defaultValue = "4")
    var borderRadius: Float = 4f,
) {

    fun styleSummary(): String {
        val parts = ArrayList<String>(4)
        parts.add(targetScopeLabel())
        textColor?.let {
            parts.add(appCtx.getString(R.string.ui_highlight_text_color, it.toHexColor()))
        }
        bgColor?.let {
            parts.add(appCtx.getString(R.string.ui_highlight_background_color, it.toHexColor()))
        }
        borderColor?.let { parts.add("边框 ${it.toHexColor()}") }
        if (underlineMode != 0) {
            parts.add(
                when (underlineMode) {
                    1 -> appCtx.getString(R.string.ui_highlight_underline_solid)
                    2 -> appCtx.getString(R.string.ui_highlight_underline_dashed)
                    3 -> appCtx.getString(R.string.ui_highlight_underline_wavy)
                    4 -> appCtx.getString(R.string.ui_highlight_underline_double)
                    5 -> appCtx.getString(R.string.ui_highlight_custom_svg)
                    else -> appCtx.getString(R.string.ui_highlight_underline)
                } + underlineColor?.let { " ${it.toHexColor()}" }.orEmpty()
            )
        }
        if (!bgImage.isNullOrBlank()) {
            parts.add(
                when (bgImageFit) {
                    1 -> appCtx.getString(R.string.ui_highlight_background_stretch)
                    2 -> appCtx.getString(R.string.ui_highlight_background_crop)
                    else -> appCtx.getString(R.string.ui_highlight_background_tile)
                }
            )
        }
        if (!fontPath.isNullOrBlank()) {
            parts.add(appCtx.getString(R.string.ui_highlight_custom_font))
        }
        if (parts.isEmpty()) {
            parts.add(appCtx.getString(R.string.ui_highlight_no_style))
        }
        return parts.joinToString(" / ")
    }

    fun targetScopeLabel(): String {
        return when (targetScope) {
            TARGET_TITLE -> appCtx.getString(R.string.ui_highlight_target_title)
            TARGET_BODY -> appCtx.getString(R.string.ui_highlight_target_body)
            else -> appCtx.getString(R.string.ui_highlight_target_all)
        }
    }

    fun displayPattern(): String {
        return pattern.ifBlank { ".*" }
    }

    fun normalizedSampleText(): String {
        return sampleText.ifBlank {
            runCatching { appCtx.getString(R.string.ui_sample_dialogue_default) }
                .getOrDefault("He paused before speaking.")
        }
    }

    fun colorsFor(isNightTheme: Boolean): HighlightRuleColors {
        return HighlightRuleColors(
            textColor = if (isNightTheme) textColorNight ?: textColor else textColor,
            bgColor = if (isNightTheme) bgColorNight ?: bgColor else bgColor,
            underlineColor = if (isNightTheme) underlineColorNight ?: underlineColor else underlineColor,
        )
    }

    fun copyWithNewId(): HighlightRule {
        return copy(id = UUID.randomUUID().toString())
    }

    companion object {
        const val TARGET_ALL = 0
        const val TARGET_TITLE = 1
        const val TARGET_BODY = 2

        fun Int.toHexColor(): String = String.format("#%08X", this)
    }
}


/** 已按当前阅读模式解析的高亮颜色；夜间空值已回落到白天。 */
data class HighlightRuleColors(
    val textColor: Int?,
    val bgColor: Int?,
    val underlineColor: Int?,
)
