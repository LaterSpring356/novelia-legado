// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.read

import io.novelia.app.data.entities.Book
import io.novelia.app.feature.reader.core.settings.ReaderSettingsSnapshot
import io.novelia.app.help.book.isImage
import io.novelia.app.help.config.AppConfig
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.model.ReadBook
import io.novelia.app.ui.config.readConfig.ReadConfig
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.utils.isPad
import splitties.init.appCtx

/** App-boundary factory; reader core/host receive only its immutable result. */
object ReaderSettingsSnapshotFactory {
    fun create(book: Book? = ReadBook.book): ReaderSettingsSnapshot {
        val config = ReadBookConfig.durConfig.copy()
        val textColor = ReadBookConfig.textColor
        val titleBase = if (ReadBookConfig.titleColor != 0) {
            ReadBookConfig.titleColor
        } else {
            textColor
        }
        return ReaderSettingsSnapshot(
            bookConfig = config,
            textColor = textColor,
            textAccentColor = ReadBookConfig.textAccentColor,
            textShadowColor = ReadBookConfig.textShadowColor,
            secondaryTextColor = ReadBookConfig.curSecondaryTextColor(textColor),
            secondaryTitleColor = ReadBookConfig.curSecondaryTextColor(titleBase),
            underlineColor = config.curUnderlineColor(),
            isEInkMode = ThemeConfig.appTheme == "4",
            systemTypefaces = AppConfig.systemTypefaces,
            systemTypefacesSecondary = ReadConfig.systemTypefacesSecondary,
            optimizeRender = AppConfig.optimizeRender,
            chineseConverterType = AppConfig.chineseConverterType,
            doubleHorizontalPage = ReadConfig.doubleHorizontalPage,
            useUnderline = ReadConfig.useUnderline,
            adaptSpecialStyle = ReadConfig.adaptSpecialStyle,
            textFullJustify = ReadBookConfig.textFullJustify,
            textBottomJustify = ReadBookConfig.textBottomJustify,
            isMiddleTitle = ReadBookConfig.isMiddleTitle,
            paddingDisplayCutouts = ReadConfig.paddingDisplayCutouts,
            hideStatusBar = ReadBookConfig.hideStatusBar,
            hideNavigationBar = ReadBookConfig.hideNavigationBar,
            bgAlpha = ReadBookConfig.bgAlpha,
            bgMeanColor = ReadBookConfig.bgMeanColor,
            pageAnim = ReadBook.pageAnim(),
            isScroll = ReadBook.pageAnim() == 3,
            isTablet = appCtx.isPad,
            isImageBook = book?.isImage == true,
            clickImgWay = ReadConfig.clickImgWay,
            selectText = ReadConfig.selectText,
            selectVibrator = ReadConfig.selectVibrator,
            swipeToAddBookmark = ReadConfig.swipeToAddBookmark,
            noAnimScrollPage = ReadConfig.noAnimScrollPage,
            autoReadSpeed = ReadBookConfig.autoReadSpeed,
            clickActions = listOf(
                ReadConfig.clickActionTL, ReadConfig.clickActionTC, ReadConfig.clickActionTR,
                ReadConfig.clickActionML, ReadConfig.clickActionMC, ReadConfig.clickActionMR,
                ReadConfig.clickActionBL, ReadConfig.clickActionBC, ReadConfig.clickActionBR,
            ),
            textSelectMenuFilter = ReadConfig.textSelectMenuFilter,
            bookmarkBadgeImage = ReadConfig.bookmarkBadgeImage,
            bookmarkBadgeSize = ReadConfig.bookmarkBadgeSize,
            bookmarkBadgePosition = ReadConfig.bookmarkBadgePosition,
            bookmarkBadgeOffsetX = ReadConfig.bookmarkBadgeOffsetX,
            bookmarkBadgeOffsetY = ReadConfig.bookmarkBadgeOffsetY,
        )
    }
}
