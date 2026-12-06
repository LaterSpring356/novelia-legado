package io.novelia.app.ui.config.bookshelfConfig

import androidx.compose.runtime.State
import io.novelia.app.constant.EventBus
import io.novelia.app.constant.PreferKey
import io.novelia.app.data.entities.BookGroup
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.ui.config.prefStateDelegate
import io.novelia.app.utils.GSON
import io.novelia.app.utils.fromJsonObject
import io.novelia.app.utils.postEvent

enum class BookshelfHeaderStyle(val storageValue: String) {
    Hidden("hidden"),
    Dimensional("dimensional"),
    Diagonal("diagonal");

    companion object {
        fun fromStorage(value: String?): BookshelfHeaderStyle =
            entries.firstOrNull { it.storageValue == value } ?: Hidden
    }
}

/** 书架 chrome：Tab 列表 vs 文件夹根层 */
enum class BookshelfChromeMode { Tab, Folder }

/**
 * 某一 chrome × 横竖屏下的列表/网格布局。
 * mode: 0=列表, 1=网格
 */
data class BookshelfLayoutPrefs(
    val mode: Int,
    val gridColumns: Int,
    val listColumns: Int,
)

/**
 * 书架配置
 */
object BookshelfConfig {

    /**
     * 书架分组样式: 0: Tab, 1:隐藏Tab, 2:文件夹
     */
    private val _bookGroupStyle = prefStateDelegate(PreferKey.bookGroupStyle, 0) {
        postEvent(EventBus.NOTIFY_MAIN, false)
    }
    var bookGroupStyle by _bookGroupStyle
    val bookGroupStyleState: State<Int> get() = _bookGroupStyle.state

    /** 启动时同步云书架（夹列表 + 当前 kind）；关闭后启动不拉网，手动刷新/切 Tab 仍按 TTL 拉网 */
    var syncCloudShelfOnLaunch by prefStateDelegate(PreferKey.syncCloudShelfOnLaunch, true)

    /**
     * 允许未登录收藏 Novelia 书。默认关闭，避免用户把临时离线收藏误认为云端数据。
     * 开启后仅写本地镜像；登录时仍以云端收藏为唯一来源并覆盖离线收藏。
     */
    var allowOfflineNoveliaFavorites by prefStateDelegate(
        PreferKey.allowOfflineNoveliaFavorites,
        false,
    )

    /**
     * 书架排序方式
     */
    private val _bookshelfSort = prefStateDelegate(PreferKey.bookshelfSort, 0)
    var bookshelfSort by _bookshelfSort
    val bookshelfSortState: State<Int> get() = _bookshelfSort.state

    /**
     * 书架排序顺序
     */
    private val _bookshelfSortOrder = prefStateDelegate(PreferKey.bookshelfSortOrder, 1)
    var bookshelfSortOrder by _bookshelfSortOrder
    val bookshelfSortOrderState: State<Int> get() = _bookshelfSortOrder.state

    /**
     * 是否显示未读标志
     */
    private val _showUnread = prefStateDelegate(PreferKey.showUnread, true)
    var showUnread by _showUnread
    val showUnreadState: State<Boolean> get() = _showUnread.state

    /**
     * 是否显示新未读标志(小圆点)
     */
    private val _showUnreadNew = prefStateDelegate(PreferKey.showUnreadNew, true)
    var showUnreadNew by _showUnreadNew
    val showUnreadNewState: State<Boolean> get() = _showUnreadNew.state

    /**
     * 是否显示更新提示
     */
    private val _showTip = prefStateDelegate(PreferKey.showTip, false)
    var showTip by _showTip
    val showTipState: State<Boolean> get() = _showTip.state

    /**
     * 是否显示分组内书籍数量
     */
    private val _showBookCount = prefStateDelegate(PreferKey.showBookCount, true)
    var showBookCount by _showBookCount
    val showBookCountState: State<Boolean> get() = _showBookCount.state

    /**
     * 是否在列表中显示最后更新时间
     */
    private val _showLastUpdateTime = prefStateDelegate(PreferKey.showLastUpdateTime, false)
    var showLastUpdateTime by _showLastUpdateTime
    val showLastUpdateTimeState: State<Boolean> get() = _showLastUpdateTime.state

    /**
     * 是否在列表中显示书籍简介
     */
    private val _showBookIntro = prefStateDelegate(PreferKey.showBookIntro, false)
    var showBookIntro by _showBookIntro
    val showBookIntroState: State<Boolean> get() = _showBookIntro.state

    /**
     * 是否显示简介
     */
    private val _bookshelfShowIntro = prefStateDelegate(PreferKey.bookshelfShowIntro, true)
    var bookshelfShowIntro by _bookshelfShowIntro
    val bookshelfShowIntroState: State<Boolean> get() = _bookshelfShowIntro.state

    /**
     * 是否显示标签
     */
    private val _bookshelfShowTag = prefStateDelegate(PreferKey.bookshelfShowTag, true)
    var bookshelfShowTag by _bookshelfShowTag
    val bookshelfShowTagState: State<Boolean> get() = _bookshelfShowTag.state

    var bookshelfShowCustomTags by prefStateDelegate(PreferKey.bookshelfShowCustomTags, true)
    var bookshelfShowSourceTags by prefStateDelegate(PreferKey.bookshelfShowSourceTags, true)
    var bookshelfShowWordCount by prefStateDelegate(PreferKey.bookshelfShowWordCount, true)

    /**
     * 是否显示最新章节
     */
    private val _bookshelfShowLatestChapter = prefStateDelegate(PreferKey.bookshelfShowLatestChapter, true)
    var bookshelfShowLatestChapter by _bookshelfShowLatestChapter
    val bookshelfShowLatestChapterState: State<Boolean> get() = _bookshelfShowLatestChapter.state

    /**
     * 列表模式下简介显示行数 (0为显示全部)
     */
    private val _bookshelfIntroMaxLines = prefStateDelegate(PreferKey.bookshelfIntroMaxLines, 0)
    var bookshelfIntroMaxLines by _bookshelfIntroMaxLines
    val bookshelfIntroMaxLinesState: State<Int> get() = _bookshelfIntroMaxLines.state

    /**
     * 是否显示等待更新的书籍数量
     */
    private val _showWaitUpCount = prefStateDelegate(PreferKey.showWaitUpCount, false)
    var showWaitUpCount by _showWaitUpCount
    val showWaitUpCountState: State<Boolean> get() = _showWaitUpCount.state

    /**
     * 是否显示书架快速滚动条
     */
    private val _showBookshelfFastScroller = prefStateDelegate(PreferKey.showBookshelfFastScroller, false)
    var showBookshelfFastScroller by _showBookshelfFastScroller
    val showBookshelfFastScrollerState: State<Boolean> get() = _showBookshelfFastScroller.state

    /**
     * 是否在书架Tab处显示分类展开按钮
     */
    private val _shouldShowExpandButton = prefStateDelegate(PreferKey.shouldShowExpandButton, false)
    var shouldShowExpandButton by _shouldShowExpandButton
    val shouldShowExpandButtonState: State<Boolean> get() = _shouldShowExpandButton.state

    /**
     * 书架同时更新书籍数量限制 (0为无限制)
     */
    private val _bookshelfRefreshingLimit = prefStateDelegate(PreferKey.bookshelfRefreshingLimit, 0)
    var bookshelfRefreshingLimit by _bookshelfRefreshingLimit
    val bookshelfRefreshingLimitState: State<Int> get() = _bookshelfRefreshingLimit.state

    // —— Tab 布局（PreferKey 字符串保持兼容）——

    /** Tab 竖屏布局模式: 0:列表, 1:网格 */
    private val _bookshelfLayoutModePortrait = prefStateDelegate(PreferKey.bookshelfLayoutModePortrait, 1)
    var bookshelfLayoutModePortrait by _bookshelfLayoutModePortrait
    val bookshelfLayoutModePortraitState: State<Int> get() = _bookshelfLayoutModePortrait.state

    /** Tab 竖屏网格列数 */
    private val _bookshelfLayoutGridPortrait = prefStateDelegate(PreferKey.bookshelfLayoutGridPortrait, 3)
    var bookshelfLayoutGridPortrait by _bookshelfLayoutGridPortrait
    val bookshelfLayoutGridPortraitState: State<Int> get() = _bookshelfLayoutGridPortrait.state

    /** Tab 横屏布局模式: 0:列表, 1:网格 */
    private val _bookshelfLayoutModeLandscape = prefStateDelegate(PreferKey.bookshelfLayoutModeLandscape, 1)
    var bookshelfLayoutModeLandscape by _bookshelfLayoutModeLandscape
    val bookshelfLayoutModeLandscapeState: State<Int> get() = _bookshelfLayoutModeLandscape.state

    /** Tab 横屏网格列数 */
    private val _bookshelfLayoutGridLandscape = prefStateDelegate(PreferKey.bookshelfLayoutGridLandscape, 7)
    var bookshelfLayoutGridLandscape by _bookshelfLayoutGridLandscape
    val bookshelfLayoutGridLandscapeState: State<Int> get() = _bookshelfLayoutGridLandscape.state

    /** Tab 竖屏列表列数 */
    private val _bookshelfLayoutListPortrait = prefStateDelegate(PreferKey.bookshelfLayoutListPortrait, 1)
    var bookshelfLayoutListPortrait by _bookshelfLayoutListPortrait
    val bookshelfLayoutListPortraitState: State<Int> get() = _bookshelfLayoutListPortrait.state

    /** Tab 横屏列表列数 */
    private val _bookshelfLayoutListLandscape = prefStateDelegate(PreferKey.bookshelfLayoutListLandscape, 1)
    var bookshelfLayoutListLandscape by _bookshelfLayoutListLandscape
    val bookshelfLayoutListLandscapeState: State<Int> get() = _bookshelfLayoutListLandscape.state

    // —— Folder 布局 ——

    /** 文件夹竖屏布局模式: 0:列表, 1:网格 */
    private val _bookshelfFolderLayoutModePortrait = prefStateDelegate(PreferKey.bookshelfFolderLayoutModePortrait, 1)
    var bookshelfFolderLayoutModePortrait by _bookshelfFolderLayoutModePortrait
    val bookshelfFolderLayoutModePortraitState: State<Int> get() = _bookshelfFolderLayoutModePortrait.state

    /** 文件夹竖屏网格列数 */
    private val _bookshelfFolderLayoutGridPortrait = prefStateDelegate(PreferKey.bookshelfFolderLayoutGridPortrait, 3)
    var bookshelfFolderLayoutGridPortrait by _bookshelfFolderLayoutGridPortrait
    val bookshelfFolderLayoutGridPortraitState: State<Int> get() = _bookshelfFolderLayoutGridPortrait.state

    /** 文件夹横屏布局模式: 0:列表, 1:网格 */
    private val _bookshelfFolderLayoutModeLandscape = prefStateDelegate(PreferKey.bookshelfFolderLayoutModeLandscape, 1)
    var bookshelfFolderLayoutModeLandscape by _bookshelfFolderLayoutModeLandscape
    val bookshelfFolderLayoutModeLandscapeState: State<Int> get() = _bookshelfFolderLayoutModeLandscape.state

    /** 文件夹横屏网格列数 */
    private val _bookshelfFolderLayoutGridLandscape = prefStateDelegate(PreferKey.bookshelfFolderLayoutGridLandscape, 7)
    var bookshelfFolderLayoutGridLandscape by _bookshelfFolderLayoutGridLandscape
    val bookshelfFolderLayoutGridLandscapeState: State<Int> get() = _bookshelfFolderLayoutGridLandscape.state

    /** 文件夹竖屏列表列数 */
    private val _bookshelfFolderLayoutListPortrait = prefStateDelegate(PreferKey.bookshelfFolderLayoutListPortrait, 1)
    var bookshelfFolderLayoutListPortrait by _bookshelfFolderLayoutListPortrait
    val bookshelfFolderLayoutListPortraitState: State<Int> get() = _bookshelfFolderLayoutListPortrait.state

    /** 文件夹横屏列表列数 */
    private val _bookshelfFolderLayoutListLandscape = prefStateDelegate(PreferKey.bookshelfFolderLayoutListLandscape, 1)
    var bookshelfFolderLayoutListLandscape by _bookshelfFolderLayoutListLandscape
    val bookshelfFolderLayoutListLandscapeState: State<Int> get() = _bookshelfFolderLayoutListLandscape.state

    /**
     * 统一读口：Tab / Folder × 横竖屏。
     * 走 *State.value，Compose derivedStateOf 内可订阅变更。
     */
    fun layout(chrome: BookshelfChromeMode, landscape: Boolean): BookshelfLayoutPrefs =
        when (chrome) {
            BookshelfChromeMode.Tab -> if (landscape) {
                BookshelfLayoutPrefs(
                    mode = bookshelfLayoutModeLandscapeState.value,
                    gridColumns = bookshelfLayoutGridLandscapeState.value,
                    listColumns = bookshelfLayoutListLandscapeState.value,
                )
            } else {
                BookshelfLayoutPrefs(
                    mode = bookshelfLayoutModePortraitState.value,
                    gridColumns = bookshelfLayoutGridPortraitState.value,
                    listColumns = bookshelfLayoutListPortraitState.value,
                )
            }
            BookshelfChromeMode.Folder -> if (landscape) {
                BookshelfLayoutPrefs(
                    mode = bookshelfFolderLayoutModeLandscapeState.value,
                    gridColumns = bookshelfFolderLayoutGridLandscapeState.value,
                    listColumns = bookshelfFolderLayoutListLandscapeState.value,
                )
            } else {
                BookshelfLayoutPrefs(
                    mode = bookshelfFolderLayoutModePortraitState.value,
                    gridColumns = bookshelfFolderLayoutGridPortraitState.value,
                    listColumns = bookshelfFolderLayoutListPortraitState.value,
                )
            }
        }

    fun setLayoutMode(chrome: BookshelfChromeMode, landscape: Boolean, mode: Int) {
        when (chrome) {
            BookshelfChromeMode.Tab ->
                if (landscape) bookshelfLayoutModeLandscape = mode
                else bookshelfLayoutModePortrait = mode
            BookshelfChromeMode.Folder ->
                if (landscape) bookshelfFolderLayoutModeLandscape = mode
                else bookshelfFolderLayoutModePortrait = mode
        }
    }

    fun setLayoutGridColumns(chrome: BookshelfChromeMode, landscape: Boolean, columns: Int) {
        when (chrome) {
            BookshelfChromeMode.Tab ->
                if (landscape) bookshelfLayoutGridLandscape = columns
                else bookshelfLayoutGridPortrait = columns
            BookshelfChromeMode.Folder ->
                if (landscape) bookshelfFolderLayoutGridLandscape = columns
                else bookshelfFolderLayoutGridPortrait = columns
        }
    }

    fun setLayoutListColumns(chrome: BookshelfChromeMode, landscape: Boolean, columns: Int) {
        when (chrome) {
            BookshelfChromeMode.Tab ->
                if (landscape) bookshelfLayoutListLandscape = columns
                else bookshelfLayoutListPortrait = columns
            BookshelfChromeMode.Folder ->
                if (landscape) bookshelfFolderLayoutListLandscape = columns
                else bookshelfFolderLayoutListPortrait = columns
        }
    }

    /**
     * 网格模式布局样式: 0:标准, 1:紧凑, 2:仅封面
     */
    private val _bookshelfGridLayout = prefStateDelegate(PreferKey.bookshelfGridLayout, 0)
    var bookshelfGridLayout by _bookshelfGridLayout
    val bookshelfGridLayoutState: State<Int> get() = _bookshelfGridLayout.state

    /**
     * 网格沉浸模式：仅紧凑/仅封面样式生效。
     */
    private val _bookshelfGridImmersive = prefStateDelegate(PreferKey.bookshelfGridImmersive, false)
    var bookshelfGridImmersive by _bookshelfGridImmersive
    val bookshelfGridImmersiveState: State<Boolean> get() = _bookshelfGridImmersive.state

    val gridImmersiveActive: Boolean
        get() = bookshelfGridImmersive && bookshelfGridLayout != 0

    /**
     * 紧凑模式
     */
    private val _bookshelfLayoutCompact = prefStateDelegate(PreferKey.bookshelfLayoutCompact, false)
    var bookshelfLayoutCompact by _bookshelfLayoutCompact
    val bookshelfLayoutCompactState: State<Boolean> get() = _bookshelfLayoutCompact.state

    /**
     * 是否显示书架分隔线
     */
    private val _bookshelfShowDivider = prefStateDelegate(PreferKey.bookshelfShowDivider, true)
    var bookshelfShowDivider by _bookshelfShowDivider
    val bookshelfShowDividerState: State<Boolean> get() = _bookshelfShowDivider.state

    /**
     * 书架标题小字体
     */
    private val _bookshelfTitleSmallFont = prefStateDelegate(PreferKey.bookshelfTitleSmallFont, false)
    var bookshelfTitleSmallFont by _bookshelfTitleSmallFont
    val bookshelfTitleSmallFontState: State<Boolean> get() = _bookshelfTitleSmallFont.state

    /**
     * 书架标题居中
     */
    private val _bookshelfTitleCenter = prefStateDelegate(PreferKey.bookshelfTitleCenter, true)
    var bookshelfTitleCenter by _bookshelfTitleCenter
    val bookshelfTitleCenterState: State<Boolean> get() = _bookshelfTitleCenter.state

    /**
     * 书架标题最大行数
     */
    private val _bookshelfTitleMaxLines = prefStateDelegate(PreferKey.bookshelfTitleMaxLines, 2)
    var bookshelfTitleMaxLines by _bookshelfTitleMaxLines
    val bookshelfTitleMaxLinesState: State<Int> get() = _bookshelfTitleMaxLines.state

    /**
     * 书架封面阴影
     */
    private val _bookshelfCoverShadow = prefStateDelegate(PreferKey.bookshelfCoverShadow, false)
    var bookshelfCoverShadow by _bookshelfCoverShadow
    val bookshelfCoverShadowState: State<Boolean> get() = _bookshelfCoverShadow.state

    var homeHeaderStyleValue by prefStateDelegate(
        PreferKey.homeHeaderStyle,
        BookshelfHeaderStyle.Dimensional.storageValue,
    )
    val homeHeaderStyle: BookshelfHeaderStyle
        get() = BookshelfHeaderStyle.fromStorage(homeHeaderStyleValue)

    var bookshelfHeaderStyleValue by prefStateDelegate(
        PreferKey.bookshelfHeaderStyle,
        BookshelfHeaderStyle.Hidden.storageValue,
    )
    val bookshelfHeaderStyle: BookshelfHeaderStyle
        get() = BookshelfHeaderStyle.fromStorage(bookshelfHeaderStyleValue)

    /**
     * 书架卡片背景颜色
     */
    private val _bookshelfCardColor = prefStateDelegate(PreferKey.bookshelfCardColor, 0)
    var bookshelfCardColor by _bookshelfCardColor
    val bookshelfCardColorState: State<Int> get() = _bookshelfCardColor.state

    /**
     * 书架卡片背景颜色 (夜间)
     */
    private val _bookshelfCardColorDark = prefStateDelegate(PreferKey.bookshelfCardColorDark, 0)
    var bookshelfCardColorDark by _bookshelfCardColorDark
    val bookshelfCardColorDarkState: State<Int> get() = _bookshelfCardColorDark.state

    /**
     * 文件夹在列表模式下的样式: 0: 默认, 2: 横排封面
     */
    private val _bookshelfGroupListStyle = prefStateDelegate(PreferKey.bookshelfGroupListStyle, 0)
    var bookshelfGroupListStyle by _bookshelfGroupListStyle
    val bookshelfGroupListStyleState: State<Int> get() = _bookshelfGroupListStyle.state

    /**
     * 书架文件夹在列表模式下横排封面的数量
     */
    private val _bookshelfGroupCoverCount = prefStateDelegate(PreferKey.bookshelfGroupCoverCount, 4)
    var bookshelfGroupCoverCount by _bookshelfGroupCoverCount
    val bookshelfGroupCoverCountState: State<Int> get() = _bookshelfGroupCoverCount.state

    /**
     * 书架列表模式下封面宽度
     */
    private val _bookshelfListCoverWidth = prefStateDelegate(PreferKey.bookshelfListCoverWidth, 84)
    var bookshelfListCoverWidth by _bookshelfListCoverWidth
    val bookshelfListCoverWidthState: State<Int> get() = _bookshelfListCoverWidth.state

    /**
     * 书架网格模式下封面宽度
     */
    private val _bookshelfGridCoverWidth = prefStateDelegate(PreferKey.bookshelfGridCoverWidth, 120)
    var bookshelfGridCoverWidth by _bookshelfGridCoverWidth
    val bookshelfGridCoverWidthState: State<Int> get() = _bookshelfGridCoverWidth.state

    /**
     * 书架网格固定列数；关闭后列数由 [bookshelfGridCoverWidth] 推出。
     */
    private val _bookshelfGridFixedColumns =
        prefStateDelegate(PreferKey.bookshelfGridFixedColumns, true)
    var bookshelfGridFixedColumns by _bookshelfGridFixedColumns
    val bookshelfGridFixedColumnsState: State<Boolean> get() = _bookshelfGridFixedColumns.state

    /**
     * 书架网格固定封面宽度；关闭后封面铺满列宽。
     */
    private val _bookshelfGridFixedCoverWidth =
        prefStateDelegate(PreferKey.bookshelfGridFixedCoverWidth, true)
    var bookshelfGridFixedCoverWidth by _bookshelfGridFixedCoverWidth
    val bookshelfGridFixedCoverWidthState: State<Boolean> get() = _bookshelfGridFixedCoverWidth.state

    /** 网格封面宽度；null 表示铺满当前列宽。 */
    val bookshelfGridCoverWidthOrNull: Int?
        get() = bookshelfGridCoverWidth.takeIf { bookshelfGridFixedCoverWidth }

    /** 两个开关至少开一个，避免列数和封面宽度同时失去基准。 */
    fun setGridFixedColumns(fixed: Boolean) {
        bookshelfGridFixedColumns = fixed
        if (!fixed && !bookshelfGridFixedCoverWidth) {
            bookshelfGridFixedCoverWidth = true
        }
    }

    fun setGridFixedCoverWidth(fixed: Boolean) {
        bookshelfGridFixedCoverWidth = fixed
        if (!fixed && !bookshelfGridFixedColumns) {
            bookshelfGridFixedColumns = true
        }
    }

    /**
     * 书架搜索按钮是否直接跳转搜索页
     */
    private val _bookshelfSearchActionDirectToSearch = prefStateDelegate(
        PreferKey.bookshelfSearchActionDirectToSearch,
        true
    )
    var bookshelfSearchActionDirectToSearch by _bookshelfSearchActionDirectToSearch
    val bookshelfSearchActionDirectToSearchState: State<Boolean> get() = _bookshelfSearchActionDirectToSearch.state

    /**
     * 启动时自动刷新书架
     */
    private val _autoRefreshBook = prefStateDelegate(PreferKey.autoRefresh, false)
    var autoRefreshBook by _autoRefreshBook
    val autoRefreshBookState: State<Boolean> get() = _autoRefreshBook.state

    /**
     * 保存上次停留的分组Id
     */
    private val _saveTabPosition = prefStateDelegate(PreferKey.saveTabPosition, BookGroup.IdAll)
    var saveTabPosition by _saveTabPosition
    val saveTabPositionState: State<Long> get() = _saveTabPosition.state

    /** Novelia 书架种类：0=网络 1=文库 */
    private val _noveliaShelfKind = prefStateDelegate(PreferKey.noveliaShelfKind, 0)
    var noveliaShelfKind by _noveliaShelfKind
    val noveliaShelfKindState: State<Int> get() = _noveliaShelfKind.state

    private val _noveliaWebTabId =
        prefStateDelegate(PreferKey.noveliaWebTabId, BookGroup.IdNoveliaAll)
    var noveliaWebTabId by _noveliaWebTabId

    private val _noveliaWenkuTabId =
        prefStateDelegate(PreferKey.noveliaWenkuTabId, BookGroup.IdNoveliaAll)
    var noveliaWenkuTabId by _noveliaWenkuTabId

    /** favoredId → 合成 folder groupId（JSON），按 kind 分存 */
    private val _noveliaWebFolderGroupIds =
        prefStateDelegate(PreferKey.noveliaWebFolderGroupIds, "")
    private var noveliaWebFolderGroupIds by _noveliaWebFolderGroupIds

    private val _noveliaWenkuFolderGroupIds =
        prefStateDelegate(PreferKey.noveliaWenkuFolderGroupIds, "")
    private var noveliaWenkuFolderGroupIds by _noveliaWenkuFolderGroupIds

    fun folderGroupIds(kind: NoveliaContentKind): Map<String, Long> {
        val raw = when (kind) {
            NoveliaContentKind.Web -> noveliaWebFolderGroupIds
            NoveliaContentKind.Wenku -> noveliaWenkuFolderGroupIds
        }
        return parseFolderGroupIds(raw)
    }

    fun saveFolderGroupIds(kind: NoveliaContentKind, map: Map<String, Long>) {
        val current = folderGroupIds(kind)
        if (current == map) return
        val json = if (map.isEmpty()) "" else GSON.toJson(map)
        when (kind) {
            NoveliaContentKind.Web -> noveliaWebFolderGroupIds = json
            NoveliaContentKind.Wenku -> noveliaWenkuFolderGroupIds = json
        }
    }

    private fun parseFolderGroupIds(raw: String): Map<String, Long> {
        if (raw.isBlank()) return emptyMap()
        // Gson 无 reified 时常把数字落成 Double，这里统一 toLong
        val loose = GSON.fromJsonObject<HashMap<String, Any?>>(raw).getOrNull() ?: return emptyMap()
        if (loose.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, Long>(loose.size)
        for ((k, v) in loose) {
            val id = when (v) {
                is Number -> v.toLong()
                is String -> v.toLongOrNull()
                else -> null
            } ?: continue
            out[k] = id
        }
        return out
    }

}

