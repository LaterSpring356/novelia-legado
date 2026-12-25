// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.book.read

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CleanHands
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Toc
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import io.novelia.app.R
import io.novelia.app.utils.toastOnUi

/**
 * 阅读菜单动作注册表：顶栏、浮动图标行、底栏与“更多操作”共用同一套动作定义。
 */
internal data class ReadMenuButtonInfo(
    val id: String,
    val icon: ImageVector,
    val label: String,
)

/** 顶栏原有、但不在通用图标池内的动作。 */
internal val ReadBookTopBarOnlyActionIds = listOf(
    "download",
    "refresh",
    "toc_rule",
    "charset",
)

/** 顶栏动作配置可用的完整按钮池：顶栏专属动作在前，共享图标池在后。 */
internal val ReadMenuActionIds =
    (ReadBookTopBarOnlyActionIds + ReadBookButtonIds).distinct()

/** 顶栏首次加载时默认展示的旧版动作。 */
internal val DEFAULT_TITLE_BAR_ACTION_IDS = setOf(
    "download",
    "refresh",
    "toc_rule",
    "charset",
    "more_actions",
)

/** 顶栏最多展示的按钮数，避免挤压书名与章节名。 */
internal const val MAX_TITLE_BAR_ACTIONS = 6

/** 顶栏刷新按钮的长按二级菜单。 */
internal enum class ReadMenuLongPressMenu {
    Refresh,
}

/** 一个可配置阅读菜单动作的运行时定义。 */
internal data class ReadMenuActionDef(
    val id: String,
    val icon: ImageVector,
    val label: String,
    val isActive: Boolean = false,
    val onClick: () -> Unit,
    val onLongClick: (() -> Unit)? = null,
    val longPressMenu: ReadMenuLongPressMenu? = null,
    val applicable: Boolean = true,
)

/** “更多操作”菜单中可由用户排序和开关的本地动作。 */
internal val MoreActionIds = listOf(
    "refresh",
    "download",
    "toc_rule",
    "charset",
    "ai_chat",
    "add_bookmark",
    "edit_content",
    "update_toc",
    "simulated_reading",
    "reverse_content",
    "replace_rule",
    "replace_rule_setting",
    "effective_replaces",
    "same_title_removed",
    "re_segment",
    "del_ruby",
    "del_h",
    "highlight_rule",
    "read_style",
    "image_style",
    "page_anim",
    "bottom_button_config",
    "log",
)

/** 动作在当前书籍上是否适用。 */
internal fun isReadMenuActionApplicable(id: String, state: ReadBookUiState): Boolean = when (id) {
    "download", "refresh" -> !state.isLocalBook
    "toc_rule" -> state.isLocalBook && state.isLocalTxt
    "charset" -> state.isLocalBook
    "del_ruby", "del_h" -> state.isEpub
    "re_segment" -> !state.isNoveliaWebBook
    else -> true
}

/** 顶栏专属动作的图标与文案。 */
internal fun topBarActionButtonInfos(context: Context): List<ReadMenuButtonInfo> = listOf(
    ReadMenuButtonInfo(
        "download",
        Icons.Default.CloudDownload,
        context.getString(R.string.offline_cache),
    ),
    ReadMenuButtonInfo(
        "refresh",
        Icons.Default.Refresh,
        context.getString(R.string.refresh),
    ),
    ReadMenuButtonInfo(
        "toc_rule",
        Icons.Default.Toc,
        context.getString(R.string.txt_toc_rule),
    ),
    ReadMenuButtonInfo(
        "charset",
        Icons.Default.Translate,
        context.getString(R.string.set_charset),
    ),
)

/** 顶栏、浮动图标行、底栏共享按钮池的图标与文案。 */
internal fun readMenuButtonInfos(context: Context): List<ReadMenuButtonInfo> = listOf(
    ReadMenuButtonInfo("search", Icons.Default.Search, context.getString(R.string.search_content)),
    ReadMenuButtonInfo("auto_page", Icons.Default.PlayArrow, context.getString(R.string.auto_next_page)),
    ReadMenuButtonInfo("catalog", Icons.AutoMirrored.Filled.List, context.getString(R.string.chapter_list)),
    ReadMenuButtonInfo("read_aloud", Icons.Default.RecordVoiceOver, context.getString(R.string.read_aloud)),
    ReadMenuButtonInfo("setting", Icons.Default.Settings, context.getString(R.string.setting)),
    ReadMenuButtonInfo("addBookmark", Icons.Default.Bookmark, context.getString(R.string.bookmark)),
    ReadMenuButtonInfo("theme", Icons.Default.Brightness6, context.getString(R.string.day_night_switch)),
    ReadMenuButtonInfo("prev_chapter", Icons.Default.SkipPrevious, context.getString(R.string.previous_chapter)),
    ReadMenuButtonInfo("next_chapter", Icons.Default.SkipNext, context.getString(R.string.next_chapter)),
    ReadMenuButtonInfo("replace", Icons.Default.FindReplace, context.getString(R.string.replace_purify)),
    ReadMenuButtonInfo("replace_badge", Icons.Default.AutoAwesome, context.getString(R.string.replace_purify_badge)),
    ReadMenuButtonInfo("translate", Icons.Default.Translate, context.getString(R.string.translate)),
    ReadMenuButtonInfo("novelia_display", Icons.Default.Language, context.getString(R.string.novelia_web_display)),
    ReadMenuButtonInfo("ai_chat", Icons.Default.AutoAwesome, context.getString(R.string.ai_chat)),
    ReadMenuButtonInfo("more_actions", Icons.Default.MoreVert, context.getString(R.string.more_actions)),
)

/** 顶栏动作配置页使用的完整信息列表。 */
internal fun readMenuActionButtonInfos(context: Context): List<ReadMenuButtonInfo> =
    (topBarActionButtonInfos(context) + readMenuButtonInfos(context)).distinctBy { it.id }

/** “更多操作”动作的图标与文案。 */
internal fun moreActionButtonInfos(context: Context): List<ReadMenuButtonInfo> = listOf(
    ReadMenuButtonInfo("refresh", Icons.Default.Refresh, context.getString(R.string.menu_refresh_all)),
    ReadMenuButtonInfo("download", Icons.Default.CloudDownload, context.getString(R.string.offline_cache)),
    ReadMenuButtonInfo("toc_rule", Icons.Default.Toc, context.getString(R.string.txt_toc_rule)),
    ReadMenuButtonInfo("charset", Icons.Default.Translate, context.getString(R.string.set_charset)),
    ReadMenuButtonInfo("ai_chat", Icons.Default.AutoAwesome, context.getString(R.string.ai_chat)),
    ReadMenuButtonInfo("add_bookmark", Icons.Default.Bookmark, context.getString(R.string.bookmark_add)),
    ReadMenuButtonInfo("edit_content", Icons.Default.Edit, context.getString(R.string.edit_content)),
    ReadMenuButtonInfo("update_toc", Icons.Default.Replay, context.getString(R.string.update_toc)),
    ReadMenuButtonInfo("simulated_reading", Icons.Default.AutoStories, context.getString(R.string.simulated_reading)),
    ReadMenuButtonInfo("reverse_content", Icons.Default.SwapVert, context.getString(R.string.reverse_content)),
    ReadMenuButtonInfo("replace_rule", Icons.Default.FindReplace, context.getString(R.string.replace_rule_title)),
    ReadMenuButtonInfo("replace_rule_setting", Icons.Default.Settings, context.getString(R.string.replace_rule_title_setting)),
    ReadMenuButtonInfo("effective_replaces", Icons.Default.Rule, context.getString(R.string.effective_replaces)),
    ReadMenuButtonInfo("same_title_removed", Icons.Default.CleanHands, context.getString(R.string.same_title_removed)),
    ReadMenuButtonInfo("re_segment", Icons.Default.Toc, context.getString(R.string.re_segment)),
    ReadMenuButtonInfo("del_ruby", Icons.Default.CleanHands, context.getString(R.string.del_ruby_tag)),
    ReadMenuButtonInfo("del_h", Icons.Default.CleanHands, context.getString(R.string.del_h_tag)),
    ReadMenuButtonInfo("highlight_rule", Icons.Default.Tune, context.getString(R.string.highlight_rule_config)),
    ReadMenuButtonInfo("read_style", Icons.Default.DisplaySettings, context.getString(R.string.read_config)),
    ReadMenuButtonInfo("image_style", Icons.Default.Image, context.getString(R.string.image_style)),
    ReadMenuButtonInfo("page_anim", Icons.Default.Animation, context.getString(R.string.book_page_anim)),
    ReadMenuButtonInfo("bottom_button_config", Icons.Default.Settings, context.getString(R.string.config_btn)),
    ReadMenuButtonInfo("log", Icons.Default.BugReport, context.getString(R.string.log)),
)

/** 构造顶栏专属动作定义。 */
internal fun buildTopBarActionDefs(
    context: Context,
    state: ReadBookUiState,
    onIntent: (ReadBookIntent) -> Unit,
): Map<String, ReadMenuActionDef> {
    val infoMap = topBarActionButtonInfos(context).associateBy { it.id }
    fun def(
        id: String,
        onLongClick: (() -> Unit)? = null,
        longPressMenu: ReadMenuLongPressMenu? = null,
        onClick: () -> Unit,
    ): ReadMenuActionDef {
        val info = infoMap.getValue(id)
        return ReadMenuActionDef(
            id = info.id,
            icon = info.icon,
            label = info.label,
            onClick = onClick,
            onLongClick = onLongClick,
            longPressMenu = longPressMenu,
            applicable = isReadMenuActionApplicable(info.id, state),
        )
    }
    return listOf(
        def("download") {
            onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.Download))
        },
        def(
            "refresh",
            longPressMenu = ReadMenuLongPressMenu.Refresh,
        ) {
            onIntent(ReadBookIntent.MenuRefreshAfter)
        },
        def("toc_rule") {
            onIntent(ReadBookIntent.MenuTocRegex)
        },
        def("charset") {
            onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.Charset))
        },
    ).associateBy { it.id }
}

/** 构造顶栏、浮动图标行、底栏共享按钮池的动作定义。 */
internal fun buildReadMenuActionDefs(
    context: Context,
    state: ReadBookUiState,
    onIntent: (ReadBookIntent) -> Unit,
): Map<String, ReadMenuActionDef> {
    val infoMap = readMenuButtonInfos(context).associateBy { it.id }
    fun def(
        id: String,
        isActive: Boolean = false,
        onLongClick: (() -> Unit)? = null,
        onClick: () -> Unit,
    ): ReadMenuActionDef {
        val info = infoMap.getValue(id)
        return ReadMenuActionDef(
            id = info.id,
            icon = info.icon,
            label = info.label,
            isActive = isActive,
            onClick = onClick,
            onLongClick = onLongClick,
            applicable = isReadMenuActionApplicable(info.id, state),
        )
    }
    return listOf(
        def("search") {
            onIntent(ReadBookIntent.OpenSearch(null))
        },
        def("auto_page", isActive = state.isAutoPage) {
            if (state.isAutoPage) {
                onIntent(ReadBookIntent.OpenReadMenuRoute(ReadBookMenuRoute.AutoRead))
            } else {
                onIntent(ReadBookIntent.ToggleAutoPage)
                onIntent(ReadBookIntent.HideMenu)
            }
        },
        def("catalog") {
            onIntent(ReadBookIntent.OpenChapterList)
        },
        def(
            "read_aloud",
            isActive = state.isReadAloudRunning,
            onLongClick = {
                onIntent(ReadBookIntent.OpenReadMenuRoute(ReadBookMenuRoute.ReadAloud))
            },
        ) {
            if (state.isReadAloudRunning) {
                onIntent(ReadBookIntent.OpenReadMenuRoute(ReadBookMenuRoute.ReadAloud))
            } else {
                onIntent(ReadBookIntent.ToggleReadAloud)
                onIntent(ReadBookIntent.HideMenu)
            }
        },
        def("setting") {
            onIntent(ReadBookIntent.OpenReadMenuRoute(ReadBookMenuRoute.ReadStyle))
        },
        def("addBookmark") {
            onIntent(ReadBookIntent.AddBookmark)
        },
        def("theme") {
            onIntent(ReadBookIntent.ToggleDayNight)
        },
        def("prev_chapter") {
            onIntent(ReadBookIntent.PrevChapter)
        },
        def("next_chapter") {
            onIntent(ReadBookIntent.NextChapter)
        },
        def("replace") {
            onIntent(ReadBookIntent.ChangeReplaceRule(true))
        },
        def("replace_badge") {
            onIntent(ReadBookIntent.ChangeReplaceRule(true))
        },
        def(
            "translate",
            isActive = state.translationMode,
            onLongClick = if (state.canRetranslateCurrentChapter()) {
                { onIntent(ReadBookIntent.ShowDialog(ReadBookDialog.ConfirmRetranslate)) }
            } else {
                null
            },
        ) {
            if (state.isNoveliaWebBook) {
                onIntent(ReadBookIntent.OpenReadMenuRoute(ReadBookMenuRoute.NoveliaWebReader))
            } else {
                onIntent(ReadBookIntent.ToggleTranslation)
            }
        },
        def("novelia_display") {
            if (state.isNoveliaWebBook) {
                onIntent(ReadBookIntent.OpenReadMenuRoute(ReadBookMenuRoute.NoveliaWebReader))
            } else {
                context.toastOnUi(R.string.novelia_web_display_unavailable)
            }
        },
        def("ai_chat") {
            onIntent(ReadBookIntent.OpenAiChat)
        },
        def("more_actions") {
            onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.MoreActions))
        },
    ).associateBy { it.id }
}

/** 构造顶栏、浮动图标行、底栏共用的完整动作表。 */
internal fun buildAllReadMenuActionDefs(
    context: Context,
    state: ReadBookUiState,
    onIntent: (ReadBookIntent) -> Unit,
): Map<String, ReadMenuActionDef> =
    buildReadMenuActionDefs(context, state, onIntent) +
        buildTopBarActionDefs(context, state, onIntent)

/** 构造“更多操作”中所有本地动作的定义。 */
internal fun buildMoreActionDefs(
    context: Context,
    state: ReadBookUiState,
    onIntent: (ReadBookIntent) -> Unit,
): Map<String, ReadMenuActionDef> {
    val infoMap = moreActionButtonInfos(context).associateBy { it.id }
    fun def(
        id: String,
        isActive: Boolean = false,
        onClick: () -> Unit,
    ): ReadMenuActionDef {
        val info = infoMap.getValue(id)
        return ReadMenuActionDef(
            id = info.id,
            icon = info.icon,
            label = info.label,
            isActive = isActive,
            onClick = onClick,
            applicable = isReadMenuActionApplicable(info.id, state),
        )
    }
    return listOf(
        def("refresh") { onIntent(ReadBookIntent.MenuRefreshAll) },
        def("download") { onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.Download)) },
        def("toc_rule") { onIntent(ReadBookIntent.MenuTocRegex) },
        def("charset") { onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.Charset)) },
        def("ai_chat") { onIntent(ReadBookIntent.OpenAiChat) },
        def("add_bookmark") { onIntent(ReadBookIntent.AddBookmark) },
        def("edit_content") { onIntent(ReadBookIntent.OpenContentEdit) },
        def("update_toc") { onIntent(ReadBookIntent.MenuUpdateToc) },
        def("simulated_reading") { onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.SimulatedReading)) },
        def("reverse_content") { onIntent(ReadBookIntent.MenuReverseContent) },
        def("replace_rule", isActive = state.useReplaceRule) { onIntent(ReadBookIntent.MenuEnableReplace) },
        def("replace_rule_setting") { onIntent(ReadBookIntent.MenuSettingReplace) },
        def("effective_replaces") { onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.EffectiveReplaces)) },
        def("same_title_removed", isActive = state.sameTitleRemoved) { onIntent(ReadBookIntent.MenuSameTitleRemoved) },
        def("re_segment", isActive = state.reSegment) { onIntent(ReadBookIntent.MenuReSegment) },
        def("del_ruby", isActive = state.delRubyTag) { onIntent(ReadBookIntent.MenuDelRubyTag) },
        def("del_h", isActive = state.delHTag) { onIntent(ReadBookIntent.MenuDelHTag) },
        def("highlight_rule") { onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.HighlightRuleConfig)) },
        def("read_style") { onIntent(ReadBookIntent.OpenReadMenuRoute(ReadBookMenuRoute.ReadStyle)) },
        def("image_style") {},
        def("page_anim") { onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.PageAnim)) },
        def("bottom_button_config") { onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.ToolButtonConfig)) },
        def("log") { onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.AppLog)) },
    ).associateBy { it.id }
}

/** 按配置顺序、开关与适用条件挑选动作，可按 [maxCount] 截断。 */
internal fun selectConfiguredReadMenuActions(
    config: List<ReadBookButtonConfigItem>,
    defs: Map<String, ReadMenuActionDef>,
    maxCount: Int? = null,
): List<ReadMenuActionDef> {
    val sequence = config.asSequence()
        .filter { it.enabled }
        .mapNotNull { defs[it.id] }
        .filter { it.applicable }
    return (maxCount?.let(sequence::take) ?: sequence).toList()
}

/** 解析顶栏动作区；空配置或没有可用动作时回退到“更多操作”入口。 */
internal fun loadTitleBarActions(
    context: Context,
    state: ReadBookUiState,
    onIntent: (ReadBookIntent) -> Unit,
): List<ReadMenuActionDef> {
    val defs = buildAllReadMenuActionDefs(
        context = context,
        state = state,
        onIntent = onIntent,
    )
    val moreDef = defs.getValue("more_actions")
    val actions = selectConfiguredReadMenuActions(
        config = state.menuConfig.titleBarActions,
        defs = defs,
        maxCount = MAX_TITLE_BAR_ACTIONS,
    )
    return actions.ifEmpty { listOf(moreDef) }
}

/** 配置列表拖拽重排时复用的纯列表移动逻辑。 */
internal fun <T> moveReadConfigItem(
    items: List<T>,
    fromIndex: Int,
    toIndex: Int,
): List<T> {
    if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) return items
    return items.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
}
