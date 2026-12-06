// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.feature.reader.core.settings

import io.novelia.app.help.config.ReadBookConfig

/**
 * Logical read-only snapshot of app-level reader settings.
 *
 * The copied [bookConfig] is never mutated by reader code after construction. Global settings
 * owners are read only once by the app-boundary factory.
 */
data class ReaderSettingsSnapshot(
    val bookConfig: ReadBookConfig.Config,
    val textColor: Int,
    val textAccentColor: Int,
    val textShadowColor: Int,
    val secondaryTextColor: Int,
    val secondaryTitleColor: Int,
    val underlineColor: Int,
    val isEInkMode: Boolean,
    val systemTypefaces: Int,
    val systemTypefacesSecondary: Int,
    val optimizeRender: Boolean,
    val chineseConverterType: Int,
    val doubleHorizontalPage: String,
    val useUnderline: Boolean,
    val adaptSpecialStyle: Boolean,
    val textFullJustify: Boolean,
    val textBottomJustify: Boolean,
    val isMiddleTitle: Boolean,
    val paddingDisplayCutouts: Boolean,
    val hideStatusBar: Boolean,
    val hideNavigationBar: Boolean,
    val bgAlpha: Int,
    val bgMeanColor: Int,
    val pageAnim: Int,
    val isScroll: Boolean,
    val isTablet: Boolean,
    val isImageBook: Boolean,
    val clickImgWay: String,
    val selectText: Boolean,
    val selectVibrator: Boolean,
    val swipeToAddBookmark: Boolean,
    val noAnimScrollPage: Boolean,
    val autoReadSpeed: Int,
    val clickActions: List<Int>,
    val textSelectMenuFilter: String,
    val bookmarkBadgeImage: String,
    val bookmarkBadgeSize: Int,
    val bookmarkBadgePosition: String,
    val bookmarkBadgeOffsetX: Int,
    val bookmarkBadgeOffsetY: Int,
) {

    companion object {
        /** Pure fallback for reader unit tests and defensive construction; app paths use the factory. */
        fun default(): ReaderSettingsSnapshot = ReaderSettingsSnapshot(
            bookConfig = ReadBookConfig.Config(),
            textColor = 0,
            textAccentColor = 0,
            textShadowColor = 0,
            secondaryTextColor = 0,
            secondaryTitleColor = 0,
            underlineColor = 0,
            isEInkMode = false,
            systemTypefaces = 0,
            systemTypefacesSecondary = 0,
            optimizeRender = false,
            chineseConverterType = 0,
            doubleHorizontalPage = "0",
            useUnderline = false,
            adaptSpecialStyle = true,
            textFullJustify = true,
            textBottomJustify = true,
            isMiddleTitle = false,
            paddingDisplayCutouts = false,
            hideStatusBar = false,
            hideNavigationBar = false,
            bgAlpha = 100,
            bgMeanColor = 0,
            pageAnim = 0,
            isScroll = false,
            isTablet = false,
            isImageBook = false,
            clickImgWay = "2",
            selectText = true,
            selectVibrator = false,
            swipeToAddBookmark = false,
            noAnimScrollPage = false,
            autoReadSpeed = 10,
            clickActions = listOf(2, 2, 1, 2, 0, 1, 2, 1, 1),
            textSelectMenuFilter = "",
            bookmarkBadgeImage = "",
            bookmarkBadgeSize = 10,
            bookmarkBadgePosition = "topEnd",
            bookmarkBadgeOffsetX = 0,
            bookmarkBadgeOffsetY = 0,
        )
    }
}
