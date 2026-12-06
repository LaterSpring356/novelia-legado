// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.widget.components.coui

import androidx.compose.runtime.staticCompositionLocalOf
import com.itos.coui.backdrop.CouiBackdrop

/**
 * 由 `AppScaffold` 只在独立栏位提供的页面内容采样源：FAB 与页面级 `overlay`。
 *
 * 该采样源绑定在正文根节点上，因此栏位里的内容不会进入采样结果。COUI 玻璃材质会把源图层
 * 画进自己的 patch；采样源一旦包含消费者自身，Hwui 在 prepareTree 阶段可能递归直到
 * RenderThread 栈溢出。正文槽位读不到这个 Local，不能拿它给自己的浮层取样。
 *
 * 顶栏 / 标签行仍走 [LocalAppCouiTopBarHost]：它们位于顶栏槽内，与内容根不是同一层级。
 * 页面未创建采样源（未启用原生采样或平台不支持）时为 null，调用方须降级为实色。
 */
internal val LocalCouiPageBackdrop = staticCompositionLocalOf<CouiBackdrop?> { null }

