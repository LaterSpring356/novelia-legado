package io.novelia.app.feature.reader.host

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 批 3a 图片点击决策（纯 JVM）：逐分支对照 ContentTextView.click() 的
 * clickImgWay 五模式 + 300ms 防抖/双击时序。
 */
class ComposeImageClickTest {

    // 模式 "1"：预览，无视时序/键值
    @Test
    fun previewModeAlwaysPreviews() {
        assertEquals(
            ImageClickAction.Preview,
            decideImageClick("1", debounceClick = false, doubleClick = false, isOnlineTxt = false, hasClick = false),
        )
        assertEquals(
            ImageClickAction.Preview,
            decideImageClick("1", debounceClick = true, doubleClick = true, isOnlineTxt = true, hasClick = true),
        )
    }

    // 模式 "2" 兼容：非防抖 + 在线文字书 → 有 click 跑脚本，无 click 走 oldClick 解析
    @Test
    fun compatModeRoutesByClickPresence() {
        assertEquals(
            ImageClickAction.RunClickScript,
            decideImageClick("2", debounceClick = false, doubleClick = false, isOnlineTxt = true, hasClick = true),
        )
        assertEquals(
            ImageClickAction.TryOldClick,
            decideImageClick("2", debounceClick = false, doubleClick = false, isOnlineTxt = true, hasClick = false),
        )
    }

    @Test
    fun compatModeFallsThroughOnDebounceOrNonOnlineTxt() {
        // 防抖中（双击的第二次 tap）→ 不处理
        assertEquals(
            ImageClickAction.FallThrough,
            decideImageClick("2", debounceClick = true, doubleClick = true, isOnlineTxt = true, hasClick = true),
        )
        // 非在线文字书 → 不处理
        assertEquals(
            ImageClickAction.FallThrough,
            decideImageClick("2", debounceClick = false, doubleClick = false, isOnlineTxt = false, hasClick = true),
        )
    }

    // 模式 "3"：关闭 → 一律落到翻页
    @Test
    fun offModeAlwaysFallsThrough() {
        assertEquals(
            ImageClickAction.FallThrough,
            decideImageClick("3", debounceClick = false, doubleClick = false, isOnlineTxt = true, hasClick = true),
        )
    }

    // 模式 "4" 双击：仅双击+有 click 跑脚本，其余吞掉（含双击但无 click）
    @Test
    fun doubleClickModeRequiresDoubleClickAndClick() {
        assertEquals(
            ImageClickAction.RunClickScript,
            decideImageClick("4", debounceClick = true, doubleClick = true, isOnlineTxt = true, hasClick = true),
        )
        // 首次 tap（非双击）→ 吞掉等待双击
        assertEquals(
            ImageClickAction.Swallow,
            decideImageClick("4", debounceClick = false, doubleClick = false, isOnlineTxt = true, hasClick = true),
        )
        // 双击但无 click → 吞掉（对照 View：else handled=true）
        assertEquals(
            ImageClickAction.Swallow,
            decideImageClick("4", debounceClick = true, doubleClick = true, isOnlineTxt = true, hasClick = false),
        )
    }

    // 默认模式（其他值）：非防抖 + 有 click → 跑脚本，否则落到翻页
    @Test
    fun defaultModeRunsScriptOnFreshClick() {
        assertEquals(
            ImageClickAction.RunClickScript,
            decideImageClick("0", debounceClick = false, doubleClick = false, isOnlineTxt = true, hasClick = true),
        )
        assertEquals(
            ImageClickAction.FallThrough,
            decideImageClick("0", debounceClick = false, doubleClick = false, isOnlineTxt = true, hasClick = false),
        )
        assertEquals(
            ImageClickAction.FallThrough,
            decideImageClick("0", debounceClick = true, doubleClick = false, isOnlineTxt = true, hasClick = true),
        )
    }
}
