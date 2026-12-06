package io.novelia.app.feature.reader.platform

import androidx.core.content.ContextCompat
import android.graphics.Paint
import io.novelia.app.R
import io.novelia.app.constant.ReadTipType
import io.novelia.app.constant.AppConst.timeFormat
import io.novelia.app.feature.reader.core.model.ReaderPage
import io.novelia.app.feature.reader.core.settings.ReaderSettingsSnapshot
import io.novelia.app.feature.reader.core.model.ReaderBookmarkBadge
import io.novelia.app.feature.reader.core.model.ReaderBookmarkBadgePosition
import io.novelia.app.feature.reader.core.model.ReaderPageDecoration
import io.novelia.app.feature.reader.core.model.ReaderPageTip
import io.novelia.app.feature.reader.core.model.ReaderTipAlignment
import io.novelia.app.feature.reader.core.model.ReaderTipRow
import io.novelia.app.feature.reader.core.model.ReaderTipVisual
import io.novelia.app.feature.reader.core.model.ReaderTipValueContext
import io.novelia.app.feature.reader.core.model.ReaderTipValueFormatter
import io.novelia.app.feature.reader.core.model.ReaderTipValueType
import io.novelia.app.feature.reader.core.model.ReaderTipRowLayout
import io.novelia.app.feature.reader.platform.ReaderAndroidPaintFactory
import io.novelia.app.feature.reader.core.model.resolveReaderTipColor
import io.novelia.app.utils.dpToPx
import io.novelia.app.utils.spToPx
import splitties.init.appCtx
import java.text.DecimalFormat
import java.util.Date

/** Android settings adapter for the Canvas reader's page header and footer. */
object ReaderPageDecorationResolver {
    fun headerExtentPx(settings: ReaderSettingsSnapshot): Float = if (headerVisible(settings)) {
        tipRowExtentPx(
            fontSizePx = settings.bookConfig.headerFontSize.toFloat().spToPx(),
            fontPath = settings.bookConfig.headerFont,
            paddingTopPx = settings.bookConfig.headerPaddingTop.dpToPx().toFloat(),
            paddingBottomPx = settings.bookConfig.headerPaddingBottom.dpToPx().toFloat(),
            dividerVisible = settings.bookConfig.showHeaderLine,
        )
    } else 0f

    fun footerExtentPx(settings: ReaderSettingsSnapshot, contentPaddingBottomPx: Int = 0): Float = if (footerVisible(settings)) {
        // 本分支现役 View 渲染器（PageView）对页眉/页脚统一用 headerFontSize/headerFont，
        // 设置页也未暴露页脚字号——桥按分支既有行为取头部字段（= 上游 applyHeaderStyle=true）。
        tipRowExtentPx(
            fontSizePx = settings.bookConfig.headerFontSize.toFloat().spToPx(),
            fontPath = settings.bookConfig.headerFont,
            paddingTopPx = settings.bookConfig.footerPaddingTop.dpToPx().toFloat(),
            paddingBottomPx = ReaderTipRowLayout.footerBottomPadding(
                footerPaddingBottomPx = settings.bookConfig.footerPaddingBottom.dpToPx().toFloat(),
                contentPaddingBottomPx = contentPaddingBottomPx.toFloat(),
            ),
            dividerVisible = settings.bookConfig.showFooterLine,
        )
    } else 0f

    internal fun tipRowExtentPx(
        fontSizePx: Float,
        fontPath: String,
        paddingTopPx: Float,
        paddingBottomPx: Float,
        dividerVisible: Boolean,
    ): Float {
        val metrics = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = fontSizePx
            typeface = ReaderAndroidPaintFactory.loadTypeface(fontPath, 400, false)
        }.fontMetrics
        return ReaderTipRowLayout.extent(
            paddingTopPx = paddingTopPx,
            fontTopPx = metrics.ascent,
            fontBottomPx = metrics.descent,
            paddingBottomPx = paddingBottomPx,
            dividerExtentPx = if (dividerVisible) 0.5f.dpToPx() else 0f,
        )
    }

    fun create(
        settings: ReaderSettingsSnapshot,
        bookName: String,
        chapterCount: Int,
        page: ReaderPage,
        chapterPageCount: Int,
        time: String,
        batteryPercent: Int,
        hasBookmark: Boolean = false,
        contentPaddingLeftPx: Int = 0,
        contentPaddingTopPx: Int = 0,
        contentPaddingRightPx: Int = 0,
        contentPaddingBottomPx: Int = 0,
        wholeBookPageText: String = "",
        wholeBookPageIndex: Int? = null,
        wholeBookPageCount: Int? = null,
    ): ReaderPageDecoration {
        val context = ReaderTipValueContext(
            bookName = bookName,
            chapterTitle = page.chapterTitle,
            time = time.ifBlank { timeFormat.format(Date()) },
            batteryPercent = batteryPercent.coerceIn(0, 100),
            chapterIndex = page.id.chapterIndex,
            chapterCount = chapterCount.coerceAtLeast(1),
            pageIndex = page.id.pageIndex,
            pageCount = chapterPageCount.coerceAtLeast(1),
            readProgress = readProgress(page.id.chapterIndex, page.id.pageIndex, chapterPageCount, chapterCount),
            wholeBookPageText = wholeBookPageText,
            wholeBookPageIndex = wholeBookPageIndex,
            wholeBookPageCount = wholeBookPageCount,
        )
        val dividerColor = when (val configured = settings.bookConfig.tipDividerColor) {
            -1 -> ContextCompat.getColor(appCtx, R.color.divider)
            0 -> settings.textColor
            else -> configured
        }
        return ReaderPageDecoration(
            bookmarkBadge = ReaderBookmarkBadge.create(
                hasBookmark = hasBookmark,
                isScroll = settings.isScroll,
                pageWidthPx = page.widthPx,
                contentTopPx = page.contentTopPx,
                contentRightPaddingPx = settings.bookConfig.paddingRight.dpToPx(),
                density = appCtx.resources.displayMetrics.density,
                sizeDp = settings.bookmarkBadgeSize,
                imageSource = settings.bookmarkBadgeImage,
                imageVersion = settings.bookmarkBadgeImage
                    .takeIf { it.isNotBlank() }
                    ?.let { java.io.File(it).lastModified().toString() }
                    .orEmpty(),
                position = ReaderBookmarkBadgePosition.fromPreference(settings.bookmarkBadgePosition),
                contentLeftPaddingPx = page.contentLeftPx.toInt(),
                offsetXDp = settings.bookmarkBadgeOffsetX,
                offsetYDp = settings.bookmarkBadgeOffsetY,
                pageHeightPx = page.heightPx,
            ),
            header = ReaderTipRow(
                visible = headerVisible(settings),
                tips = tips(
                    context,
                    settings.bookConfig.tipHeaderLeft,
                    settings.bookConfig.customTipHeaderLeft,
                    settings.bookConfig.tipHeaderMiddle,
                    settings.bookConfig.customTipHeaderMiddle,
                    settings.bookConfig.tipHeaderRight,
                    settings.bookConfig.customTipHeaderRight,
                ),
                colorArgb = resolveReaderTipColor(
                    settings.bookConfig.tipHeaderColor,
                    settings.textColor,
                ),
                fontSizePx = settings.bookConfig.headerFontSize.toFloat().spToPx(),
                fontPath = settings.bookConfig.headerFont,
                paddingLeftPx = settings.bookConfig.headerPaddingLeft.dpToPx() + contentPaddingLeftPx.toFloat(),
                paddingTopPx = settings.bookConfig.headerPaddingTop.dpToPx() + contentPaddingTopPx.toFloat(),
                paddingRightPx = settings.bookConfig.headerPaddingRight.dpToPx() + contentPaddingRightPx.toFloat(),
                paddingBottomPx = settings.bookConfig.headerPaddingBottom.dpToPx().toFloat(),
                dividerColorArgb = dividerColor.takeIf { settings.bookConfig.showHeaderLine },
            ),
            footer = ReaderTipRow(
                visible = footerVisible(settings),
                tips = tips(
                    context,
                    settings.bookConfig.tipFooterLeft,
                    settings.bookConfig.customTipFooterLeft,
                    settings.bookConfig.tipFooterMiddle,
                    settings.bookConfig.customTipFooterMiddle,
                    settings.bookConfig.tipFooterRight,
                    settings.bookConfig.customTipFooterRight,
                ),
                colorArgb = resolveReaderTipColor(
                    settings.bookConfig.tipFooterColor,
                    settings.textColor,
                ),
                fontSizePx = settings.bookConfig.headerFontSize.toFloat().spToPx(),
                fontPath = settings.bookConfig.headerFont,
                paddingLeftPx = settings.bookConfig.footerPaddingLeft.dpToPx() + contentPaddingLeftPx.toFloat(),
                paddingTopPx = settings.bookConfig.footerPaddingTop.dpToPx().toFloat(),
                paddingRightPx = settings.bookConfig.footerPaddingRight.dpToPx() + contentPaddingRightPx.toFloat(),
                paddingBottomPx = ReaderTipRowLayout.footerBottomPadding(
                    footerPaddingBottomPx = settings.bookConfig.footerPaddingBottom.dpToPx().toFloat(),
                    contentPaddingBottomPx = contentPaddingBottomPx.toFloat(),
                ),
                dividerColorArgb = dividerColor.takeIf { settings.bookConfig.showFooterLine },
            ),
        )
    }

    private fun tips(
        context: ReaderTipValueContext,
        left: Int,
        leftTemplate: String,
        middle: Int,
        middleTemplate: String,
        right: Int,
        rightTemplate: String,
    ): List<ReaderPageTip> = listOf(
        tip(left, context, leftTemplate, ReaderTipAlignment.START),
        tip(middle, context, middleTemplate, ReaderTipAlignment.CENTER),
        tip(right, context, rightTemplate, ReaderTipAlignment.END),
    ).filter { it.text.isNotEmpty() || it.visual != ReaderTipVisual.TEXT }

    private fun tip(
        config: Int,
        context: ReaderTipValueContext,
        customTemplate: String,
        alignment: ReaderTipAlignment,
    ): ReaderPageTip {
        val visual = when (config) {
            ReadTipType.tipBattery -> ReaderTipVisual.BATTERY_OUTER
            ReadTipType.tipBatteryInside,
            ReadTipType.tipTimeBattery -> ReaderTipVisual.BATTERY_INNER
            ReadTipType.tipBatteryIcon -> ReaderTipVisual.BATTERY_ICON
            ReadTipType.tipBatteryClassic,
            ReadTipType.tipTimeBatteryClassic -> ReaderTipVisual.BATTERY_CLASSIC
            ReadTipType.tipChapterTitleArrow,
            ReadTipType.tipChapterTitleArrowClassic -> ReaderTipVisual.ARROW
            else -> ReaderTipVisual.TEXT
        }
        val text = when (config) {
            ReadTipType.tipBattery,
            ReadTipType.tipBatteryInside,
            ReadTipType.tipBatteryIcon,
            ReadTipType.tipBatteryClassic -> ""
            ReadTipType.tipTimeBattery,
            ReadTipType.tipTimeBatteryClassic -> context.time
            else -> value(config, context, customTemplate)
        }
        return ReaderPageTip(
            text = text,
            alignment = alignment,
            visual = visual,
            batteryPercent = context.batteryPercent,
        )
    }

    private fun value(
        config: Int,
        context: ReaderTipValueContext,
        customTemplate: String,
    ): String = ReaderTipValueFormatter.format(type(config), context, customTemplate)

    private fun type(type: Int): ReaderTipValueType = when (type) {
        ReadTipType.tipNone -> ReaderTipValueType.NONE
        ReadTipType.tipChapterTitle -> ReaderTipValueType.CHAPTER_TITLE
        ReadTipType.tipTime -> ReaderTipValueType.TIME
        ReadTipType.tipBattery,
        ReadTipType.tipBatteryPercentage,
        ReadTipType.tipBatteryInside,
        ReadTipType.tipBatteryIcon,
        ReadTipType.tipBatteryClassic -> ReaderTipValueType.BATTERY
        ReadTipType.tipPage -> ReaderTipValueType.PAGE
        ReadTipType.tipTotalProgress -> ReaderTipValueType.TOTAL_PROGRESS
        ReadTipType.tipPageAndTotal -> ReaderTipValueType.PAGE_AND_TOTAL
        ReadTipType.tipBookName -> ReaderTipValueType.BOOK_NAME
        ReadTipType.tipTimeBattery,
        ReadTipType.tipTimeBatteryPercentage,
        ReadTipType.tipTimeBatteryClassic -> ReaderTipValueType.TIME_BATTERY
        ReadTipType.tipTotalProgress1 -> ReaderTipValueType.CHAPTER_INDEX_AND_TOTAL
        ReadTipType.tipChapterTitleArrow,
        ReadTipType.tipChapterTitleArrowClassic -> ReaderTipValueType.CHAPTER_TITLE_ARROW
        ReadTipType.tipCustom -> ReaderTipValueType.CUSTOM
        ReadTipType.tipWholeBookPage -> ReaderTipValueType.WHOLE_BOOK_PAGE
        ReadTipType.tipWholeBookPageAndProgress -> ReaderTipValueType.WHOLE_BOOK_PAGE_AND_PROGRESS
        else -> ReaderTipValueType.NONE
    }

    private fun readProgress(chapterIndex: Int, pageIndex: Int, pageCount: Int, chapterCount: Int): String {
        val chapterCount = chapterCount.coerceAtLeast(1)
        var progress = DecimalFormat("0.0%").format(
            chapterIndex.toDouble() / chapterCount +
                (pageIndex + 1).toDouble() / chapterCount / pageCount.coerceAtLeast(1),
        )
        if (progress == "100.0%" && (chapterIndex + 1 != chapterCount || pageIndex + 1 != pageCount)) {
            progress = "99.9%"
        }
        return progress
    }

    private fun headerVisible(settings: ReaderSettingsSnapshot): Boolean = when (settings.bookConfig.headerMode) {
        1 -> true
        2 -> false
        else -> settings.hideStatusBar
    }

    private fun footerVisible(settings: ReaderSettingsSnapshot): Boolean = settings.bookConfig.footerMode != 1
}

