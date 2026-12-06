package io.novelia.app.feature.reader.host

/**
 * 图片点击决策（C3 批 3a）：逐分支复刻 ContentTextView.click() 对 ImageColumn 的
 * ReadConfig.clickImgWay 五模式（含 300ms 防抖/双击时序），纯函数便于 JVM 单测。
 * 双击状态机由宿主（screen）持有——canvas 每次命中元素的 tap 都回调 onElementClick，
 * 与 View 在 click() 顶部计算防抖的语义一致；残余差异：canvas 上「未命中元素的空白
 * tap」不喂防抖时间戳（View 会），仅影响「空白 tap 后 300ms 内再点图片」的极端时序。
 */
enum class ImageClickAction {
    /** 预览（模式 "1"）：PhotoDialog/Photo Sheet。 */
    Preview,

    /** 执行图片 click 键值脚本（模式 "2" 有 click / 模式 "4" 双击且有 click / 默认模式）。 */
    RunClickScript,

    /** 无 click 键值时走 oldClickImg 的 URL 选项解析（模式 "2"）；handled 取决于其返回值。 */
    TryOldClick,

    /** 已处理但无动作（模式 "4" 非双击/双击无 click：吞掉首次 tap 等待双击）。 */
    Swallow,

    /** 未处理（模式 "3"、模式 "2" 防抖中/非在线文字书、默认模式防抖/无 click）：点按落到翻页区。 */
    FallThrough,
}

/**
 * @param clickImgWay ReadConfig.clickImgWay（"1"预览 "2"兼容 "3"关闭 "4"双击 其他=默认）
 * @param debounceClick 距上次 tap <300ms（View 同名变量的计算结果）
 * @param doubleClick   View 的 doubleClick 翻转态
 * @param isOnlineTxt   ReadBook.book?.isOnLineTxt == true
 * @param hasClick      图片元素携带 click 键值（非空白）
 */
fun decideImageClick(
    clickImgWay: String,
    debounceClick: Boolean,
    doubleClick: Boolean,
    isOnlineTxt: Boolean,
    hasClick: Boolean,
): ImageClickAction = when (clickImgWay) {
    "1" -> ImageClickAction.Preview
    "2" -> when {
        debounceClick || !isOnlineTxt -> ImageClickAction.FallThrough
        hasClick -> ImageClickAction.RunClickScript
        else -> ImageClickAction.TryOldClick
    }
    "3" -> ImageClickAction.FallThrough
    "4" -> if (doubleClick && hasClick) ImageClickAction.RunClickScript else ImageClickAction.Swallow
    else -> if (!debounceClick && hasClick) ImageClickAction.RunClickScript else ImageClickAction.FallThrough
}
