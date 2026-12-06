package io.novelia.app.ui.main.novelia.discover

import androidx.compose.runtime.State
import io.novelia.app.constant.PreferKey
import io.novelia.app.ui.config.bookshelfConfig.BookshelfLayoutPrefs
import io.novelia.app.ui.config.prefStateDelegate

/**
 * 发现页布局。与 [io.novelia.app.ui.config.bookshelfConfig.BookshelfConfig] 分开存储。
 */
object DiscoverLayoutConfig {

    private val _layoutModePortrait = prefStateDelegate(PreferKey.discoverLayoutModePortrait, 1)
    var layoutModePortrait by _layoutModePortrait
    val layoutModePortraitState: State<Int> get() = _layoutModePortrait.state

    private val _layoutGridPortrait = prefStateDelegate(PreferKey.discoverLayoutGridPortrait, 3)
    var layoutGridPortrait by _layoutGridPortrait
    val layoutGridPortraitState: State<Int> get() = _layoutGridPortrait.state

    private val _layoutModeLandscape = prefStateDelegate(PreferKey.discoverLayoutModeLandscape, 1)
    var layoutModeLandscape by _layoutModeLandscape
    val layoutModeLandscapeState: State<Int> get() = _layoutModeLandscape.state

    private val _layoutGridLandscape = prefStateDelegate(PreferKey.discoverLayoutGridLandscape, 7)
    var layoutGridLandscape by _layoutGridLandscape
    val layoutGridLandscapeState: State<Int> get() = _layoutGridLandscape.state

    private val _layoutListPortrait = prefStateDelegate(PreferKey.discoverLayoutListPortrait, 1)
    var layoutListPortrait by _layoutListPortrait
    val layoutListPortraitState: State<Int> get() = _layoutListPortrait.state

    private val _layoutListLandscape = prefStateDelegate(PreferKey.discoverLayoutListLandscape, 1)
    var layoutListLandscape by _layoutListLandscape
    val layoutListLandscapeState: State<Int> get() = _layoutListLandscape.state

    private val _titleSmallFont = prefStateDelegate(PreferKey.discoverTitleSmallFont, false)
    var titleSmallFont by _titleSmallFont
    val titleSmallFontState: State<Boolean> get() = _titleSmallFont.state

    private val _titleMaxLines = prefStateDelegate(PreferKey.discoverTitleMaxLines, 2)
    var titleMaxLines by _titleMaxLines
    val titleMaxLinesState: State<Int> get() = _titleMaxLines.state

    private val _coverShadow = prefStateDelegate(PreferKey.discoverCoverShadow, false)
    var coverShadow by _coverShadow
    val coverShadowState: State<Boolean> get() = _coverShadow.state

    private val _showDivider = prefStateDelegate(PreferKey.discoverShowDivider, true)
    var showDivider by _showDivider
    val showDividerState: State<Boolean> get() = _showDivider.state

    private val _listCoverWidth = prefStateDelegate(PreferKey.discoverListCoverWidth, 84)
    var listCoverWidth by _listCoverWidth
    val listCoverWidthState: State<Int> get() = _listCoverWidth.state

    private val _gridCoverWidth = prefStateDelegate(PreferKey.discoverGridCoverWidth, 120)
    var gridCoverWidth by _gridCoverWidth
    val gridCoverWidthState: State<Int> get() = _gridCoverWidth.state

    private val _fastScroller = prefStateDelegate(PreferKey.discoverFastScroller, false)
    var fastScroller by _fastScroller
    val fastScrollerState: State<Boolean> get() = _fastScroller.state

    fun layout(landscape: Boolean): BookshelfLayoutPrefs =
        if (landscape) {
            BookshelfLayoutPrefs(
                mode = layoutModeLandscapeState.value,
                gridColumns = layoutGridLandscapeState.value,
                listColumns = layoutListLandscapeState.value,
            )
        } else {
            BookshelfLayoutPrefs(
                mode = layoutModePortraitState.value,
                gridColumns = layoutGridPortraitState.value,
                listColumns = layoutListPortraitState.value,
            )
        }

    fun setLayoutMode(landscape: Boolean, mode: Int) {
        if (landscape) layoutModeLandscape = mode else layoutModePortrait = mode
    }

    fun setLayoutGridColumns(landscape: Boolean, columns: Int) {
        if (landscape) layoutGridLandscape = columns else layoutGridPortrait = columns
    }

    fun setLayoutListColumns(landscape: Boolean, columns: Int) {
        if (landscape) layoutListLandscape = columns else layoutListPortrait = columns
    }
}