package io.novelia.app.ui.book.searchContent

import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableString
import android.text.SpannableStringBuilder
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import io.novelia.app.help.config.AppConfig

data class SearchResult(
    val bookUrl: String = "",
    val resultCount: Int = 0,
    val resultCountWithinChapter: Int = 0,
    val resultText: String = "",
    val chapterTitle: String = "",
    val query: String = "",
    val pageSize: Int = 0,
    val chapterIndex: Int = 0,
    val pageIndex: Int = 0,
    val queryIndexInResult: Int = 0,
    val queryIndexInChapter: Int = 0,
    /**
     * 引擎排版空间的章内位置（正文 0 起算，标题不计、图片按 1 占位字符、HTML 按语义
     * 长度）：Compose 渲染器的选区/跳页直接可用。-1 = 未计算（旧结果回落
     * [queryIndexInChapter]）。
     */
    val queryIndexInEngine: Int = -1,
    val isTitleMatch: Boolean = false,
    val matchLength: Int = query.length,
    val isRegex: Boolean = false,
    val progressPercent: Float = 0f
) {

    fun getTitleSpannable(accentColor: Int): SpannableString {
        return if (AppConfig.isEInkMode) {
            SpannableString(chapterTitle).apply {
                setSpan(UnderlineSpan(), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        } else {
            SpannableString(chapterTitle).apply {
                setSpan(ForegroundColorSpan(accentColor), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
    }

    fun getContentSpannable(textColor: Int, accentColor: Int, bgColor: Int): SpannableStringBuilder {
        val spannable = SpannableStringBuilder(resultText)
        if (!AppConfig.isEInkMode) {
            spannable.setSpan(ForegroundColorSpan(textColor), 0, spannable.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        highlightRanges().forEach { (start, end) ->
            if (AppConfig.isEInkMode) {
                spannable.setSpan(UnderlineSpan(), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else {
                spannable.setSpan(StyleSpan(Typeface.BOLD), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                spannable.setSpan(ForegroundColorSpan(accentColor), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                spannable.setSpan(BackgroundColorSpan(bgColor), start, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return spannable
    }

    fun getContentAnnotatedString(textColor: Color, accentColor: Color, bgColor: Color): AnnotatedString =
        buildAnnotatedString {
            append(resultText)
            if (!AppConfig.isEInkMode) addStyle(SpanStyle(color = textColor), 0, length)
            val highlight = if (AppConfig.isEInkMode) {
                SpanStyle(textDecoration = TextDecoration.Underline)
            } else {
                SpanStyle(color = accentColor, background = bgColor, fontWeight = FontWeight.Bold)
            }
            highlightRanges().forEach { (start, end) -> addStyle(highlight, start, end) }
        }

    private fun highlightRanges(): List<Pair<Int, Int>> {
        if (isRegex) {
            val end = (queryIndexInResult + matchLength).coerceAtMost(resultText.length)
            return if (queryIndexInResult in 0 until end) listOf(queryIndexInResult to end) else emptyList()
        }
        if (query.isEmpty()) return emptyList()
        return buildList {
            var start = resultText.indexOf(query)
            while (start >= 0) {
                add(start to start + query.length)
                start = resultText.indexOf(query, start + query.length)
            }
        }
    }
}

