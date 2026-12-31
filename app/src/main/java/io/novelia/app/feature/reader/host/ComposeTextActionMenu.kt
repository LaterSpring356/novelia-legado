package io.novelia.app.feature.reader.host

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import io.novelia.app.R
import io.novelia.app.data.entities.Book
import io.novelia.app.feature.reader.core.selection.ReaderSelection
import io.novelia.app.feature.reader.core.selection.ReaderSelectionMenuAnchor
import io.novelia.app.ui.book.read.ReadBookIntent
import io.novelia.app.ui.dict.ColorDictGeometry
import io.novelia.app.ui.dict.ColorDictProtocol
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.utils.isAbsUrl
import io.novelia.app.utils.sendToClip
import io.novelia.app.utils.share
import io.novelia.app.utils.toastOnUi

/**
 * Compose 渲染器（C3/backlog 2.5）的选区菜单：对照 View 栈 `TextActionMenu`
 * （PopupWindow + content_select_action.xml + PROCESS_TEXT 动态项 +
 * textSelectMenuFilter 过滤 + 锚点三分支定位）在 Compose 面重建。
 *
 * v1 保真范围：9 固定动作 + 动态 PROCESS_TEXT 项、横向滚动单行
 * （= expandTextMenu 常开形态）、View 同款锚点三分支定位。
 * 降级清偿（2026-10-05）：「从选处连续朗读」经选区 anchor 直接作起播游标；
 * 长按切换朗读模式随迁。菜单项图标（showSelectMenuIcon）经核对 View 菜单
 * content_select_action.xml 本就未定义图标资源（item.icon 恒 null），文本形态
 * 与 View 行为一致，非缺陷。
 */

internal data class ComposeSelectionMenuState(
    val selection: ReaderSelection,
    val text: String,
    val anchor: ReaderSelectionMenuAnchor,
    /** 选区所在章标题（对照 View createBookmark 的 chapter.title），由 screen 从窗口页传入。 */
    val chapterTitle: String,
)

/** 菜单动作项（internal 供 JVM 单测验证动作表构建/分发）。 */
internal data class MenuAction(
    val title: String,
    val run: () -> Unit,
    /** 长按动作：对照 View 菜单——朗读项长按切换「朗读选中/从选处连续读」模式。 */
    val onLongClick: (() -> Unit)? = null,
)

/**
 * 对照 View TextActionMenu.show 的三分支（500px 阈值）。anchor 坐标是 canvas
 * 局部 px；阅读页内容层全屏，故与窗口 px 近似一致（Popup 按窗口定位）。
 */
private class SelectionMenuPositionProvider(
    private val anchor: ReaderSelectionMenuAnchor,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: androidx.compose.ui.unit.IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val rawX: Int
        val rawY: Int
        when {
            anchor.startTopY > 500 -> {
                rawX = anchor.startX.toInt()
                rawY = (anchor.startTopY - popupContentSize.height).toInt()
            }
            anchor.endBottomY - anchor.startBottomY > 500 -> {
                rawX = anchor.startX.toInt()
                rawY = anchor.startBottomY.toInt()
            }
            else -> {
                rawX = anchor.endX.toInt()
                rawY = anchor.endBottomY.toInt()
            }
        }
        val x = rawX.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val y = rawY.coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0))
        return IntOffset(x, y)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ComposeTextActionMenu(
    state: ComposeSelectionMenuState,
    book: Book,
    onIntent: (ReadBookIntent) -> Unit,
    onDismiss: () -> Unit,
    expandTextMenu: Boolean,
    textSelectMenuFilter: String,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val externalDictAvailable = remember(context) {
        ColorDictProtocol.queryApps(context, loadIcons = false).isNotEmpty()
    }
    val externalDictGeometry = remember(state.anchor, view) {
        computeExternalDictGeometry(context, view, state.anchor)
    }
    val actions = remember(
        state.text,
        book,
        textSelectMenuFilter,
        externalDictAvailable,
        externalDictGeometry,
    ) {
        buildMenuActions(
            context = context,
            state = state,
            book = book,
            onIntent = onIntent,
            onDismiss = onDismiss,
            textSelectMenuFilter = textSelectMenuFilter,
            externalDictAvailable = externalDictAvailable,
            externalDictGeometry = externalDictGeometry,
        )
    }
    var showAllActions by remember(state.text, expandTextMenu) { mutableStateOf(expandTextMenu) }
    val visibleActions = visibleMenuActions(
        actions = actions,
        expandTextMenu = expandTextMenu,
        showAllActions = showAllActions,
        moreTitle = context.getString(R.string.more_menu),
        backTitle = context.getString(R.string.back),
        onMore = { showAllActions = true },
        onBack = { showAllActions = false },
    )
    Popup(
        popupPositionProvider = SelectionMenuPositionProvider(state.anchor),
        onDismissRequest = onDismiss,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = LegadoTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                visibleActions.forEach { action ->
                    Box(
                        modifier = Modifier
                            .combinedClickable(
                                onClick = action.run,
                                onLongClick = action.onLongClick,
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Text(text = action.title, color = LegadoTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

private const val TextActionMenuCollapsedCount = 6

internal fun visibleMenuActions(
    actions: List<MenuAction>,
    expandTextMenu: Boolean,
    showAllActions: Boolean,
    moreTitle: String,
    backTitle: String,
    onMore: () -> Unit,
    onBack: () -> Unit,
): List<MenuAction> = when {
    expandTextMenu -> actions
    showAllActions -> actions + MenuAction(backTitle, onBack)
    else -> actions.take(TextActionMenuCollapsedCount) + MenuAction(moreTitle, onMore)
}

private fun computeExternalDictGeometry(
    context: Context,
    view: View,
    anchor: ReaderSelectionMenuAnchor,
): ColorDictGeometry? {
    val windowManager = context.getSystemService(WindowManager::class.java) ?: return null
    val fullWidth: Int
    val fullHeight: Int
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val bounds = windowManager.maximumWindowMetrics.bounds
        fullWidth = bounds.width()
        fullHeight = bounds.height()
    } else {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)
        fullWidth = metrics.widthPixels
        fullHeight = metrics.heightPixels
    }
    val insets = ViewCompat.getRootWindowInsets(view)
        ?.getInsets(WindowInsetsCompat.Type.systemBars())
    val insetLeft = insets?.left ?: 0
    val insetTop = insets?.top ?: 0
    val insetRight = insets?.right ?: 0
    val insetBottom = insets?.bottom ?: 0
    val usableWidth = fullWidth - insetLeft - insetRight
    val usableHeight = fullHeight - insetTop - insetBottom
    val wordTop = (anchor.startTopY.toInt() - insetTop).coerceIn(0, usableHeight)
    val wordBottom = (anchor.endBottomY.toInt() - insetTop).coerceIn(wordTop, usableHeight)
    return ColorDictProtocol.computeGeometry(
        usableWidth = usableWidth,
        usableHeight = usableHeight,
        wordTop = wordTop,
        wordBottom = wordBottom,
        topGravity = Gravity.TOP,
        bottomGravity = Gravity.BOTTOM,
    )
}

internal fun buildMenuActions(
    context: Context,
    state: ComposeSelectionMenuState,
    book: Book,
    onIntent: (ReadBookIntent) -> Unit,
    onDismiss: () -> Unit,
    textSelectMenuFilter: String = "",
    externalDictAvailable: Boolean = false,
    externalDictGeometry: ColorDictGeometry? = null,
): List<MenuAction> {
    val text = state.text
    fun action(
        title: String,
        onLongClick: (() -> Unit)? = null,
        run: () -> Unit,
    ) = MenuAction(title, { run(); onDismiss() }, onLongClick)
    val fixed = buildList {
        add(action(context.getString(R.string.replace)) { onIntent(ReadBookIntent.TextActionReplace(text)) })
        add(action(context.getString(android.R.string.copy)) { context.sendToClip(text) })
        add(action(context.getString(R.string.bookmark)) {
            // 对照 View TextPage.createBookmark：bookText 存选中文字（getSelectedText），
            // chapterPos 用选区起点（View 由 TextPos 行列换算，Compose 选区原生携带章内位置）
            onIntent(
                ReadBookIntent.TextActionBookmark(
                    book.createBookMark().apply {
                        chapterIndex = state.selection.chapterIndex
                        chapterPos = state.selection.anchor
                        chapterName = state.chapterTitle
                        bookText = text
                    }
                )
            )
        })
        add(action(
            context.getString(R.string.read_aloud),
            onLongClick = {
                // 对照 View 菜单长按：切换「朗读选中 / 从选处连续读」模式；
                // 偏好读写与提示统一由 ViewModel intent 收口，菜单只负责分发。
                onIntent(ReadBookIntent.ToggleContentSelectSpeakMod)
            },
        ) {
            // mod-1：从选处连续朗读——选区起点（引擎空间）即本章起播游标；
            // mod-0：只读选中文字
            onIntent(ReadBookIntent.TextActionAloud(text, chapterPos = state.selection.anchor))
        })
        add(action(context.getString(R.string.dict)) { onIntent(ReadBookIntent.TextActionDict(text)) })
        if (externalDictAvailable) {
            add(action(context.getString(R.string.external_dict)) {
                onIntent(
                    ReadBookIntent.RequestExternalDict(
                        text = text,
                        gravity = externalDictGeometry?.gravity,
                        height = externalDictGeometry?.height,
                        width = externalDictGeometry?.width,
                    )
                )
            })
        }
        add(action(context.getString(R.string.edit)) { onIntent(ReadBookIntent.OpenContentEdit) })
        add(action(context.getString(R.string.search_content)) {
            onIntent(ReadBookIntent.TextActionSearchContent(text))
        })
        add(action(context.getString(R.string.browser)) {
            runCatching {
                val intent = if (text.isAbsUrl()) {
                    Intent(Intent.ACTION_VIEW).apply { data = Uri.parse(text) }
                } else {
                    Intent(Intent.ACTION_WEB_SEARCH).apply {
                        putExtra(SearchManager.QUERY, text)
                    }
                }
                context.startActivity(intent)
            }.onFailure { context.toastOnUi(it.localizedMessage ?: "ERROR") }
        })
        add(action(context.getString(R.string.share)) { context.share(text) })
    }
    val dynamic = runCatching {
        val probe = Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain")
        val filterSet = textSelectMenuFilter.split(",").filter { it.isNotEmpty() }.toSet()
        context.packageManager.queryIntentActivities(probe, 0)
            .mapNotNull { info ->
                val component = "${info.activityInfo.packageName}/${info.activityInfo.name}"
                if (filterSet.contains(component)) return@mapNotNull null
                MenuAction(
                    title = info.loadLabel(context.packageManager).toString(),
                    run = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_PROCESS_TEXT)
                                .setType("text/plain")
                                .setClassName(
                                    info.activityInfo.packageName,
                                    info.activityInfo.name,
                                )
                                .putExtra(Intent.EXTRA_PROCESS_TEXT, text)
                                .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)
                        )
                    }.onFailure { it.printStackTrace() }
                    }
                )
    }
    }.getOrDefault(emptyList())
    return fixed + dynamic
}
