package io.novelia.app.feature.reader.core.style

import io.novelia.app.data.entities.BookContentProcess
import io.novelia.app.data.entities.HighlightRule
import io.novelia.app.domain.model.BookContentProcessEngine
import io.novelia.app.domain.model.TextProcessAnchor
import io.novelia.app.domain.model.TextProcessStyle
import io.novelia.app.feature.reader.core.model.ReaderTextBackgroundImage
import io.novelia.app.feature.reader.core.model.ReaderUnderline
import io.novelia.app.feature.reader.core.model.withBitmapSize
import io.novelia.app.feature.reader.core.source.ReaderChapterInlineSource
import io.novelia.app.feature.reader.core.source.ReaderChapterSource
import io.novelia.app.feature.reader.core.source.ReaderChapterSourceBlock
import io.novelia.app.feature.reader.core.style.ReaderCharacterStyle
import io.novelia.app.feature.reader.core.style.ReaderStyleRange
import io.novelia.app.feature.reader.core.style.ReaderStyleTarget
import io.novelia.app.feature.reader.platform.ReaderTextBackgroundLoader
import io.novelia.app.help.config.ReadStyleResolver
import io.novelia.app.utils.GSON
import io.novelia.app.utils.dpToPx
import io.novelia.app.utils.fromJsonObject

object ReaderHighlightStyleResolver {
    fun map(
        source: ReaderChapterSource,
        rules: List<HighlightRule>,
        processes: List<BookContentProcess>,
        isNightTheme: Boolean = ReadStyleResolver.isNightTheme(),
        fallbackTextColor: Int = 0,
    ): List<ReaderStyleRange> {
        val result = mutableListOf<ReaderStyleRange>()
        val bodyText = semanticBodyText(source)
        val titleText = source.semanticTitle
        rules.filter(HighlightRule::enabled).forEachIndexed { index, rule ->
            val regex = runCatching { Regex(rule.pattern) }.getOrNull() ?: return@forEachIndexed
            val targets = when (rule.targetScope) {
                HighlightRule.TARGET_TITLE -> listOf(titleText to ReaderStyleTarget.TITLE)
                HighlightRule.TARGET_BODY -> listOf(bodyText to ReaderStyleTarget.BODY)
                else -> listOf(titleText to ReaderStyleTarget.TITLE, bodyText to ReaderStyleTarget.BODY)
            }
            targets.forEach { (text, target) ->
                regex.findAll(text).forEach { match ->
                    result += ReaderStyleRange(
                        start = match.range.first,
                        endExclusive = match.range.last + 1,
                        target = target,
                        style = rule.toReaderStyle(isNightTheme, fallbackTextColor),
                        priority = index,
                    )
                }
            }
        }
        processes.asSequence()
            .filter { it.enabled && it.status == BookContentProcess.STATUS_ACTIVE && it.isUserMarking() }
            .forEachIndexed { index, process ->
                val anchor = GSON.fromJsonObject<TextProcessAnchor>(process.anchorJson).getOrNull()
                    ?: return@forEachIndexed
                val markingStyle = GSON.fromJsonObject<TextProcessStyle>(process.styleJson).getOrNull()
                    ?: return@forEachIndexed
                val range = BookContentProcessEngine.resolveRange(bodyText, anchor) ?: return@forEachIndexed
                result += ReaderStyleRange(
                    start = range.first,
                    endExclusive = range.last + 1,
                    target = ReaderStyleTarget.BODY,
                    style = markingStyle.toReaderStyle(process.id.removePrefix("mark:"), fallbackTextColor),
                    priority = 10_000 + index,
                )
            }
        return result
    }

    private fun semanticBodyText(source: ReaderChapterSource): String {
        val chars = CharArray(source.characterCount) { '\n' }
        source.blocks.forEach { block ->
            when (block) {
                is ReaderChapterSourceBlock.Text -> if (!block.isTitle) {
                    chars.writeText(block.chapterPosition, block.value)
                }
                is ReaderChapterSourceBlock.Image -> chars.setOrNull(block.chapterPosition, '\uFFFC')
                is ReaderChapterSourceBlock.Paragraph -> block.items.forEach { item ->
                    when (item) {
                        is ReaderChapterInlineSource.Text -> chars.writeText(item.chapterPosition, item.value)
                        is ReaderChapterInlineSource.Image -> chars.setOrNull(item.chapterPosition, '\uFFFC')
                        is ReaderChapterInlineSource.BlankLine -> Unit
                    }
                }
                is ReaderChapterSourceBlock.Html, is ReaderChapterSourceBlock.PageBreak -> Unit
            }
        }
        return chars.concatToString()
    }

    private fun CharArray.setOrNull(index: Int, value: Char) {
        if (index in indices) this[index] = value
    }

    private fun CharArray.writeText(start: Int, text: String) {
        if (start !in indices || text.isEmpty()) return
        val count = minOf(text.length, size - start)
        for (offset in 0 until count) this[start + offset] = text[offset]
    }

    private fun HighlightRule.toReaderStyle(isNightTheme: Boolean, fallbackTextColor: Int): ReaderCharacterStyle {
        val colors = colorsFor(isNightTheme)
        return ReaderCharacterStyle(
            colorArgb = colors.textColor,
            backgroundArgb = colors.bgColor,
            borderColorArgb = borderColor,
            borderWidthPx = borderWidth.dpToPx(),
            borderRadiusPx = borderRadius.dpToPx(),
        underline = underlineMode.takeIf { it != 0 }?.let {
            ReaderUnderline(
                mode = it,
                // 兜底跟随正文色：旧 `TextLine.drawStyledUnderlines` 的
                // `underlineColor ?: textColor ?: ChapterProvider.renderStyle.textColor`
                // （即 ReadBookConfig.textColor），不是写死的主题绿。
                colorArgb = colors.underlineColor ?: colors.textColor ?: fallbackTextColor,
                widthPx = underlineWidth.dpToPx(),
                offsetPx = underlineOffset.dpToPx(),
                svgPath = underlineSvgPath.orEmpty(),
                dashOnPx = 8f.dpToPx(),
                dashOffPx = 5f.dpToPx(),
                waveAmplitudePx = 3f.dpToPx(),
                waveLengthPx = 12f.dpToPx(),
                doubleLineGapPx = 3f.dpToPx(),
            )
        },
        fontPath = fontPath,
        // 本分支 HighlightRule 尚无字体覆写字段（fontWeight/isItalic/fontSizeOffset，
        // 上游 #2103 字体族未移植）、也无手动九宫格（np*/manualNineSlice，DB 未迁移）：
        // 与上游默认行为一致——不覆写正文样式，九宫格走 ReaderTextBackgroundImage 默认值。
        backgroundImage = bgImage?.takeIf(String::isNotBlank)?.let {
            ReaderTextBackgroundImage(
                source = it,
                fit = bgImageFit,
                scale = bgImageScale,
            ).let { image ->
                val (width, height) = backgroundImageSize(it)
                image.withBitmapSize(width, height)
            }
        },
        )
    }

    private fun TextProcessStyle.toReaderStyle(markingId: String, fallbackTextColor: Int) = ReaderCharacterStyle(
        colorArgb = textColor,
        backgroundArgb = bgColor,
        underline = underlineMode.takeIf { it != 0 }?.let {
            ReaderUnderline(
                mode = it,
                // 兜底跟随正文色：旧 `TextLine.drawStyledUnderlines` 的
                // `underlineColor ?: textColor ?: ChapterProvider.renderStyle.textColor`
                // （即 ReadBookConfig.textColor），不是写死的主题绿。
                colorArgb = underlineColor ?: textColor ?: fallbackTextColor,
                widthPx = underlineWidth.dpToPx(),
                offsetPx = underlineOffset.dpToPx(),
                svgPath = underlineSvgPath.orEmpty(),
                dashOnPx = 8f.dpToPx(),
                dashOffPx = 5f.dpToPx(),
                waveAmplitudePx = 3f.dpToPx(),
                waveLengthPx = 12f.dpToPx(),
                doubleLineGapPx = 3f.dpToPx(),
            )
        },
        markingId = markingId,
    )

    private fun BookContentProcess.isUserMarking(): Boolean =
        kind == BookContentProcess.KIND_USER_UNDERLINE || kind == BookContentProcess.KIND_USER_HIGHLIGHT

    private fun backgroundImageSize(path: String): Pair<Int, Int> =
        ReaderTextBackgroundLoader.dimensions(path)
}
