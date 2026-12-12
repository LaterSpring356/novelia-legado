// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.widget.components.coui

import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.itos.coui.slider.Slider
import com.itos.coui.switch.Switch

@Composable
internal fun AppCouiSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    includeStateSemantics: Boolean,
) {
    // 嵌入整行设置项（includeStateSemantics = false）时，外层 SettingItem 已提供点击热区，
    // 不再叠加 minimumInteractiveComponentSize，避免撑高单行开关设置项（上游 a00eca0738）。
    Switch(
        modifier = modifier.then(
            if (includeStateSemantics) {
                Modifier.minimumInteractiveComponentSize()
            } else {
                Modifier.clearAndSetSemantics { }
            }
        ),
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
    )
}

@Composable
internal fun AppCouiSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChangeFinished: (() -> Unit)?,
) {
    Slider(
        modifier = modifier,
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        enabled = enabled,
        onValueChangeFinished = { onValueChangeFinished?.invoke() },
    )
}

