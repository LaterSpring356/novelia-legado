package io.novelia.app.feature.reader.host

import android.app.Activity
import android.content.Context
import android.view.Gravity
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import io.novelia.app.R
import io.novelia.app.feature.reader.core.model.ReaderElement
import io.novelia.app.help.book.isOnLineTxt
import io.novelia.app.lib.dialogs.SelectItem
import io.novelia.app.model.ReadBook
import io.novelia.app.ui.book.read.ReadBookIntent
import io.novelia.app.ui.book.read.ReadBookSheet
import io.novelia.app.ui.widget.PopupAction
import io.novelia.app.ui.widget.dialog.PhotoDialog
import io.novelia.app.utils.showDialogFragment

/**
 * Compose 渲染器的图片点击/长按委托（C3 批 3a/3b）。
 *
 * 点击：300ms 防抖 + 双击翻转态复刻 ContentTextView.click() 顶部时序，决策表走
 * [decideImageClick] 纯函数（JVM 单测覆盖五模式）；旧点击动作由
 * controller.clickImg 回落到图片预览，oldClickImg 不再执行书源脚本。
 * 长按：复用 View 栈 PopupAction 弹层锚定 activity content view，四动作对照
 * onImageLongPress（show→Photo Sheet / refresh / save / menu→showActionMenu）。
 *
 * 残余差异（注释于 [ComposeImageClickTest] 同源决策表）：canvas 仅在命中元素时回调，
 * 空白 tap 不喂防抖时间戳（View 任何 tap 都喂）——仅影响「空白 tap 后 300ms 内点图片」
 * 的极端时序；长按菜单未含 View 的导航栏高度补偿（门控开阅读页沉浸态，差异可忽略）。
 */
class ComposeImageClickDelegate(
    private val context: Context,
    private val onIntent: (ReadBookIntent) -> Unit,
    private val clickImg: (click: String, src: String) -> Unit,
    private val oldClickImg: (src: String) -> Boolean,
    private val showActionMenu: () -> Unit,
    private val clickImgWay: String,
) {
    private var lastClickTime = 0L
    private var doubleClick = false

    /** @return true=已处理（本次 tap 不再落到翻页区）。 */
    fun onImageTap(element: ReaderElement.Image): Boolean {
        val now = System.currentTimeMillis()
        val debounceClick = now - lastClickTime < 300L
        lastClickTime = now
        doubleClick = if (debounceClick) !doubleClick else false
        val click = element.action
        return when (
            decideImageClick(
                clickImgWay = clickImgWay,
                debounceClick = debounceClick,
                doubleClick = doubleClick,
                isOnlineTxt = ReadBook.book?.isOnLineTxt == true,
                hasClick = !click.isNullOrBlank(),
            )
        ) {
            ImageClickAction.Preview -> {
                (context as? AppCompatActivity)?.showDialogFragment(
                    PhotoDialog(element.source, isBook = true),
                )
                true
            }
            ImageClickAction.RunClickScript -> {
                if (click != null) clickImg(click, element.source)
                true
            }
            ImageClickAction.TryOldClick -> oldClickImg(element.source)
            ImageClickAction.Swallow -> true
            ImageClickAction.FallThrough -> false
        }
    }

    /** 长按图片 → 显示/刷新/保存/菜单（对照 View onImageLongPress 四动作）。 */
    fun onImageLongPress(element: ReaderElement.Image, x: Float, y: Float) {
        val root = (context as? Activity)?.findViewById<View>(android.R.id.content) ?: return
        PopupAction(context).apply {
            setItems(
                listOf(
                    SelectItem(context.getString(R.string.show), "show"),
                    SelectItem(context.getString(R.string.refresh), "refresh"),
                    SelectItem("保存到相册", "save"),
                    SelectItem(context.getString(R.string.menu), "menu"),
                ),
            )
            onActionClick = { action ->
                when (action) {
                    "show" -> onIntent(ReadBookIntent.ShowSheet(ReadBookSheet.Photo(element.source)))
                    "refresh" -> onIntent(ReadBookIntent.RefreshImage(element.source))
                    "save" -> onIntent(ReadBookIntent.SaveImage(element.source))
                    "menu" -> showActionMenu()
                }
                dismiss()
            }
            showAtLocation(
                root,
                Gravity.BOTTOM or Gravity.LEFT,
                x.toInt(),
                (root.height - y).toInt().coerceAtLeast(0),
            )
        }
    }
}
