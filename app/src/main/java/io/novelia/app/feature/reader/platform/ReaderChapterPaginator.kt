package io.novelia.app.feature.reader.platform

import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.entities.HighlightRule
import io.novelia.app.feature.reader.core.layout.ReaderChapterBlockMeasurer
import io.novelia.app.feature.reader.core.layout.ReaderImageUrlOptionsParser
import io.novelia.app.feature.reader.core.layout.ReaderChapterMeasureResult
import io.novelia.app.feature.reader.core.layout.ReaderChapterMeasureStyle
import io.novelia.app.feature.reader.core.layout.ReaderImageDimensions
import io.novelia.app.feature.reader.core.layout.ReaderImageLayoutMode
import io.novelia.app.feature.reader.core.layout.ReaderPaginationConfig
import io.novelia.app.feature.reader.core.layout.ReaderPaginationSession
import io.novelia.app.feature.reader.core.layout.ReaderTextAlignment
import io.novelia.app.feature.reader.core.layout.ReaderTextShaperFactory
import io.novelia.app.feature.reader.core.model.ReaderPage
import io.novelia.app.feature.reader.core.settings.ReaderSettingsSnapshot
import io.novelia.app.feature.reader.core.style.ReaderHighlightStyleResolver
import io.novelia.app.feature.reader.core.source.ReaderChapterSource
import io.novelia.app.feature.reader.platform.AndroidReaderHtmlSourceResolver
import io.novelia.app.feature.reader.platform.AndroidReaderTextShaper
import io.novelia.app.feature.reader.platform.ReaderAndroidPaginationStyle
import io.novelia.app.feature.reader.platform.ReaderAndroidPaintFactory
import io.novelia.app.feature.reader.platform.ReaderPerfTrace
import io.novelia.app.help.book.BookContent
import io.novelia.app.model.ImageProvider
import io.novelia.app.utils.dpToPx
import kotlinx.coroutines.CancellationException
import splitties.init.appCtx

sealed interface ReaderChapterPaginationResult {
    data class Success(val pages: List<ReaderPage>) : ReaderChapterPaginationResult
    data class Unsupported(val reason: String) : ReaderChapterPaginationResult
}

data class ReaderPaginationBatch(
    val pages: List<ReaderPage>,
    val unsupportedChapters: Map<Int, String>,
    val hasCurrentChapter: Boolean,
)

/** Every chapter-side input that can change measured page geometry or image resolution. */
data class ReaderChapterLayoutIdentity(
    val chapterIndex: Int,
    val chapterUrl: String,
    val chapterBaseUrl: String,
    val displayTitle: String,
    val isVolume: Boolean,
    val contentHash: Int,
    val contentProcessesHash: Int,
    val sourceHash: Int,
    val bookUrl: String,
    val bookOrigin: String,
)

/**
 * Keeps a malformed adjacent chapter from cancelling pagination of the current chapter.
 * Cancellation is control flow and must still stop the whole generation.
 */
suspend fun paginateReaderChapterSafely(
    paginate: suspend () -> ReaderChapterPaginationResult,
): ReaderChapterPaginationResult = try {
    paginate()
} catch (error: CancellationException) {
    throw error
} catch (error: Exception) {
    ReaderChapterPaginationResult.Unsupported(
        "exception:${error::class.simpleName ?: "unknown"}",
    )
}

fun collectReaderPaginationBatch(
    currentChapterIndex: Int,
    results: List<Pair<Int, ReaderChapterPaginationResult>>,
): ReaderPaginationBatch {
    val pages = mutableListOf<ReaderPage>()
    val unsupported = linkedMapOf<Int, String>()
    var hasCurrentChapter = false
    results.forEach { (chapterIndex, result) ->
        when (result) {
            is ReaderChapterPaginationResult.Success -> {
                pages += result.pages
                if (chapterIndex == currentChapterIndex) hasCurrentChapter = true
            }
            is ReaderChapterPaginationResult.Unsupported -> unsupported[chapterIndex] = result.reason
        }
    }
    return ReaderPaginationBatch(
        pages = pages,
        unsupportedChapters = unsupported,
        hasCurrentChapter = hasCurrentChapter,
    )
}

fun ReaderPaginationBatch.failureReasonFor(chapterIndex: Int): String? =
    unsupportedChapters[chapterIndex]

/**
 * Temporary Android configuration adapter. Output pages belong entirely to the new reader core;
 * this bridge can be deleted once reader settings and chapter source have dedicated gateways.
 */
object ReaderChapterPaginator {
    suspend fun paginate(
        book: Book,
        chapter: BookChapter,
        displayTitle: String,
        content: BookContent,
        source: ReaderChapterSource,
        revision: Long,
        viewportWidthPx: Int,
        viewportHeightPx: Int,
        contentPaddingLeftPx: Int = 0,
        contentPaddingTopPx: Int = 0,
        contentPaddingRightPx: Int = 0,
        contentPaddingBottomPx: Int = 0,
        paginationStyle: ReaderAndroidPaginationStyle,
        settings: ReaderSettingsSnapshot,
        highlightRules: List<HighlightRule>,
        /** 每页成型即回调（对照旧 View `TextChapterLayout` 的 `channel.trySend`）；为空表示只要整章批次。 */
        onPage: ((ReaderPage) -> Unit)? = null,
    ): ReaderChapterPaginationResult {
        if (viewportWidthPx <= 0 || viewportHeightPx <= 0) {
            return ReaderChapterPaginationResult.Unsupported("viewport")
        }
        val imageLayoutMode = when (book.getImageStyle()?.uppercase()) {
            Book.imgStyleText -> ReaderImageLayoutMode.INLINE
            Book.imgStyleFull -> ReaderImageLayoutMode.FULL_WIDTH
            Book.imgStyleSingle -> ReaderImageLayoutMode.SINGLE_PAGE
            else -> ReaderImageLayoutMode.AUTO
        }
        val singleImage = imageLayoutMode == ReaderImageLayoutMode.SINGLE_PAGE
        val layoutSource = source.withTitleVisibility(
            settings.bookConfig.titleMode != 2 || chapter.isVolume || content.textList.isEmpty(),
            paginationStyle.titleSegmentation,
        )
        val styleRanges = ReaderHighlightStyleResolver.map(
            source = layoutSource,
            rules = highlightRules,
            // 本分支 BookContent 无 effectiveContentProcesses（用户划线/内容处理引擎
            // 属 backlog 2.2 未移植），桥层按空处理=仅 HighlightRule 样式范围。
            processes = emptyList(),
            fallbackTextColor = settings.textColor,
        )
        val bodyPaint = paginationStyle.bodyPaint
        val titlePaint = paginationStyle.titlePaint
        val bodyStyle = paginationStyle.bodyStyle
        val titleStyle = paginationStyle.titleStyle
        val measurer = ReaderChapterBlockMeasurer(
            bodyShaper = AndroidReaderTextShaper(bodyPaint),
            titleShaper = AndroidReaderTextShaper(titlePaint),
            imageDimensionsResolver = { imageSource ->
                try {
                    ImageProvider.getImageSizeOrNull(book, imageSource)?.let {
                        ReaderImageDimensions(it.width.toFloat(), it.height.toFloat())
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    null
                }
            },
            textShaperFactory = ReaderTextShaperFactory { textStyle ->
                AndroidReaderTextShaper(ReaderAndroidPaintFactory.createTextPaint(textStyle))
            },
            htmlSourceResolver = AndroidReaderHtmlSourceResolver(
                baseTextSizePx = bodyPaint.textSize,
                density = appCtx.resources.displayMetrics.density,
            ),
            imageOptionsResolver = ReaderImageUrlOptionsParser,
        )
        // 分页会话先于测量建立：块一到就推进排版游标，页成型即经 [onPage] 流出
        // （旧 View `TextChapterLayout` 也是边排版边 `channel.trySend`）。
        val paginationConfig = ReaderPaginationConfig(
            chapterIndex = chapter.index,
            // 页眉/书签等 chrome 用主标题行：剥掉 NOVELIA_SECONDARY_MARK 与辅行（旧
            // TextPage.title 直接带标记进 chrome，这里按 NoveliaChapterTitles.primaryLine 约定收口）
            chapterTitle = io.novelia.app.data.novelia.NoveliaChapterTitles.primaryLine(displayTitle),
            columnCount = paginationStyle.columnCount(viewportWidthPx, viewportHeightPx),
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
            paddingLeftPx = (paginationStyle.paddingLeftPx + contentPaddingLeftPx).toFloat(),
            paddingTopPx = (paginationStyle.paddingTopPx + contentPaddingTopPx).toFloat() +
                    ReaderPageDecorationResolver.headerExtentPx(settings),
            paddingRightPx = (paginationStyle.paddingRightPx + contentPaddingRightPx).toFloat(),
            paddingBottomPx = paginationStyle.paddingBottomPx.toFloat() +
                    ReaderPageDecorationResolver.footerExtentPx(settings, contentPaddingBottomPx),
            lineHeightPx = paginationStyle.bodyTextHeightPx,
            baselineOffsetPx = paginationStyle.bodyBaselineOffsetPx,
            lineSpacingMultiplier = paginationStyle.lineSpacingExtra,
            continuousScroll = paginationStyle.isScroll,
            singleImageStyle = singleImage,
            chapterEndPaddingPx = CHAPTER_END_PADDING_DP.dpToPx(),
            inlineImagesPreserveScrollLine = imageLayoutMode == ReaderImageLayoutMode.INLINE,
            textBottomJustify = paginationStyle.textBottomJustify,
            // 旧 `setTypeHtml` 的 `setLineSpacing(paragraphSpacing.toFloat(), ...)`：用原始设置值。
            htmlLineSpacingAddPx = paginationStyle.paragraphSpacing.toFloat(),
            pageUnderline = paginationStyle.pageUnderline,
            emphasisUnderlineStyle = paginationStyle.emphasisUnderlineStyle,
            paragraphSpacingPx = paginationStyle.bodyTextHeightPx * paginationStyle.paragraphSpacing / 10f,
            titleTopSpacingPx = paginationStyle.titleTopSpacingPx,
            titleBottomSpacingPx = paginationStyle.titleBottomSpacingPx,
            // 旧 `TextChapterLayout.kt:977-1010` 的居中只发生在"空正文"（`emptyContent`）与
            // `imgStyleSingle` 两种情形；**卷章有正文时旧版不居中**（走 `durY + titleTopSpacing`），
            // 所以这里不并入 `chapter.isVolume`。
            titlePageCenterVertical = content.textList.isEmpty() || singleImage,
            titleParagraphSpacingPx = paginationStyle.titleTextHeightPx * paginationStyle.paragraphSpacing / 10f,
            titleSegmentSpacingPx = paginationStyle.titleTextHeightPx * paginationStyle.titleLineSpacingSub,
            // 旧 `getTextChapter` 主辅标题相邻时 `gapHeight * 0.15f`（紧贴，像一行副标题）
            markedTitleSpacingPx = paginationStyle.titleTextHeightPx * 0.15f,
            letterSpacingPx = bodyPaint.letterSpacing * bodyPaint.textSize,
            revision = revision,
        )
        val paginationSession = ReaderPaginationSession(paginationConfig)
        paginationSession.onPage = onPage
        val measured = ReaderPerfTrace.section("pagination.measure") {
            measurer.measure(
            layoutSource,
            ReaderChapterMeasureStyle(
                bodyStyle = bodyStyle,
                titleStyle = titleStyle,
                bodyIndentCharacters = settings.bookConfig.paragraphIndent.length,
                bodyIndentText = settings.bookConfig.paragraphIndent,
                bodyAlignment = if (settings.textFullJustify) ReaderTextAlignment.JUSTIFY else ReaderTextAlignment.START,
                // 旧 TextChapterLayout 让 `imgStyleSingle` 的章标题同样居中（水平，见
                // `addCharsToLineNatural` 的 startX；垂直见 setTypeText 的 durY 分支）。
                titleAlignment = if (settings.isMiddleTitle || chapter.isVolume ||
                    content.textList.isEmpty() || singleImage
                ) ReaderTextAlignment.CENTER else ReaderTextAlignment.START,
                imagePageBreakBefore = singleImage,
                imagePageBreakAfter = singleImage,
                titlePageBreakAfter = singleImage && content.textList.isNotEmpty(),
                imageLayoutMode = imageLayoutMode,
                imageAvailableWidthPx = (
                    viewportWidthPx / paginationStyle.columnCount(viewportWidthPx, viewportHeightPx) -
                        paginationStyle.paddingLeftPx - paginationStyle.paddingRightPx -
                        contentPaddingLeftPx - contentPaddingRightPx
                    ).coerceAtLeast(0).toFloat(),
                bodyLineHeightPx = paginationStyle.bodyTextHeightPx,
                bodyBaselineOffsetPx = paginationStyle.bodyBaselineOffsetPx,
                titleLineHeightPx = paginationStyle.titleTextHeightPx,
                titleBaselineOffsetPx = paginationStyle.titleBaselineOffsetPx,
                bodyLineSpacingMultiplier = paginationStyle.lineSpacingExtra,
                titleLineSpacingMultiplier = paginationStyle.titleLineSpacingExtra,
                letterSpacingEm = bodyPaint.letterSpacing,
                styleRanges = styleRanges,
                secondaryTitleStyle = paginationStyle.secondaryTitleStyle,
                secondaryBodyStyle = paginationStyle.secondaryBodyStyle,
            ),
                onBlock = { block -> paginationSession.accept(block) },
            )
        }
        if (measured is ReaderChapterMeasureResult.Unsupported) {
            // 测量失败说明这一章的页不可信：已流出的部分页由调用方按 Unsupported 丢弃。
            return ReaderChapterPaginationResult.Unsupported(measured.reason)
        }
        // 测量与分页现在交错进行，"pagination.pages" 只剩收尾（章末页）的开销，两者之和不变。
        val pages = ReaderPerfTrace.section("pagination.pages") { paginationSession.finish() }
        return ReaderChapterPaginationResult.Success(pages)
    }
}

/** 旧 `TextChapterLayout.setTypeText` 收尾时给章末页加的留白（20dp）。 */
private const val CHAPTER_END_PADDING_DP = 20f

