// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.widget.components.coui

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.itos.coui.effect.CouiFloatingSurface
import com.itos.coui.effect.LocalCouiContourGlowEnabled
import com.itos.coui.effect.SpotlightPreset
import com.itos.coui.effect.couiFabFeedback
import com.itos.coui.effect.couiFloatingSurface
import com.itos.coui.effect.rememberCouiSpotlight
import com.itos.coui.floatingactionbutton.CouiFabDefaults
import com.itos.coui.floatingactionbutton.Fab
import com.itos.coui.motion.couiPressMotion
import com.itos.coui.motion.couiTouchMotion
import com.itos.coui.motion.rememberCouiPressMotion
import com.itos.coui.motion.rememberCouiTouchMotion
import com.itos.coui.shape.CouiShape
import com.itos.coui.theme.CouiTheme

/**
 * COUI 主题下的浮动操作按钮。
 *
 * 有页面采样源时走原厂 [Fab]：56dp 圆形、有色材质、`CouiFabDefaults` 的投影/焦散预设。
 * 缺少采样源（无顶栏、未启用模糊、渲染器创建失败）时降级为同配色的实色 FAB，
 * 保持相同尺寸、点击区域与无障碍语义，只是没有材质采样。
 */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@Composable
internal fun AppCouiFloatingActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color,
    content: @Composable () -> Unit,
) {
    // 原生 Fab 提供 COUI 的内容色；项目的 M3 Icon/Text 也需要相同的内容色。
    val fabContent: @Composable () -> Unit = {
        CompositionLocalProvider(LocalContentColor provides Color.White, content = content)
    }
    val backdrop = LocalCouiPageBackdrop.current
    // 与标签行共用同一个渲染器工厂，材质不可用时返回 null 而不是抛给页面。
    val renderer = if (backdrop == null) null else rememberCouiCapsuleRenderer()
    if (backdrop != null && renderer != null) {
        val dark = CouiTheme.isDark
        val density = LocalDensity.current.density
        val contourGlow = LocalCouiContourGlowEnabled.current
        val material = remember(containerColor, dark) {
            CouiFabDefaults.material(containerColor, dark)
        }
        val shadow = remember(containerColor, density, contourGlow) {
            CouiFabDefaults.shadow(containerColor, density, contourGlow)
        }
        Fab(
            // 外层 M3 显隐修饰器会缓存内容录制；独立图层让原生几何可自行失效和重录。
            modifier = modifier.graphicsLayer(),
            backdrop = backdrop,
            renderer = renderer,
            onClick = onClick,
            dark = dark,
            shape = CouiFabDefaults.circleShape,
            material = material,
            shadow = shadow,
            contentColor = Color.White,
            content = fabContent,
        )
    } else {
        FloatingActionButton(
            onClick = onClick,
            modifier = modifier,
            shape = CouiFabDefaults.circleShape,
            containerColor = containerColor,
            contentColor = Color.White,
            content = fabContent,
        )
    }
}

/** Dragging the capsule must morph it and must not also invoke the click action on release. */
private fun Modifier.couiExtendedFabDragGuard(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var dragStarted = false
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!dragStarted &&
                (change.position - down.position).getDistance() > viewConfiguration.touchSlop
            ) {
                dragStarted = true
            }
            if (dragStarted && change.pressed && change.position != change.previousPosition) {
                change.consume()
            }
        } while (change.pressed)
    }
}

/**
 * COUI 主题下的扩展 FAB。保留文字主动作，使用与原生 Fab 相同的材质、投影、
 * 点击反馈和页面 backdrop 采样，但采用 56dp 高的圆角胶囊，而不是固定 56dp 圆形。
 */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@Composable
internal fun AppCouiExtendedFloatingActionButton(
    onClick: () -> Unit,
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color,
) {
    val shape = CouiShape(28.dp)
    val backdrop = LocalCouiPageBackdrop.current
    val renderer = if (backdrop == null) null else rememberCouiCapsuleRenderer()
    val dark = CouiTheme.isDark
    val density = LocalDensity.current.density
    val contourGlow = LocalCouiContourGlowEnabled.current
    val material = remember(containerColor, dark) {
        CouiFabDefaults.material(containerColor, dark)
    }
    val shadow = remember(containerColor, density, contourGlow) {
        CouiFabDefaults.shadow(containerColor, density, contourGlow)
    }
    val contentLayer = rememberGraphicsLayer()
    val interactionSource = remember { MutableInteractionSource() }
    val motion = rememberCouiTouchMotion(expanded = true)
    val press = rememberCouiPressMotion()
    val (lightInput, drawLight) = rememberCouiSpotlight(
        interactive = true,
        preset = SpotlightPreset.OpaqueSmall1,
        dark = dark,
    )
    var boundsSize by remember { mutableStateOf(IntSize.Zero) }
    val surfaceContent: @Composable () -> Unit = {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
    if (backdrop != null && renderer != null) {
        Box(
            modifier = modifier
                .height(56.dp)
                .onSizeChanged { boundsSize = it }
                .graphicsLayer {
                    translationX = motion.translationX.value
                    translationY = motion.translationY.value
                    scaleX = motion.scaleX.value + press.scale.value - 1f
                    scaleY = motion.scaleY.value + press.scale.value - 1f
                }
                .couiFloatingSurface(
                    backdrop = backdrop,
                    renderer = renderer,
                    material = material,
                    shadow = shadow,
                    shape = shape,
                    contentLayer = contentLayer,
                    contourGlowEnabled = contourGlow,
                ) {
                    CouiFloatingSurface(
                        Rect(Offset.Zero, Size(boundsSize.width.toFloat(), boundsSize.height.toFloat())),
                        1f,
                        1f,
                        cornerWeight = shape.cornerWeight,
                        cornerRadius = shape.radius.value * density,
                    )
                }
                .couiTouchMotion(motion = motion, expanded = true)
                .couiExtendedFabDragGuard()
                .couiPressMotion(press)
                .then(lightInput)
                .drawWithContent {
                    contentLayer.record { this@drawWithContent.drawContent() }
                }
                .clip(shape)
                .drawBehind { drawLight?.invoke(this) }
                .couiFabFeedback(dark, interactionSource)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            surfaceContent()
        }
    } else {
        FloatingActionButton(
            onClick = onClick,
            modifier = modifier.height(56.dp),
            shape = shape,
            containerColor = containerColor,
            contentColor = Color.White,
            content = surfaceContent,
        )
    }
}
