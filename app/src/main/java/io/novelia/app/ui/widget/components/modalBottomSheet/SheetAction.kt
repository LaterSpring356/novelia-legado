// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.widget.components.modalBottomSheet

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

enum class SheetActionStyle {
    TONAL,
    PLAIN,
    OUTLINED,
}

/**
 * 面板顶部的声明式操作。同一份数据由四套主题引擎映射到各自的按钮与菜单，
 * 调用方不再直接拼装引擎相关 Composable。
 */
@Immutable
data class SheetAction(
    val onClick: (() -> Unit)? = null,
    val icon: ImageVector? = null,
    val text: String? = null,
    val enabled: Boolean = true,
    val selected: Boolean = false,
    val contentDescription: String? = null,
    val modifier: Modifier = Modifier,
    val compact: Boolean = false,
    val style: SheetActionStyle = SheetActionStyle.TONAL,
    val menu: ImmutableList<SheetMenuAction> = persistentListOf(),
)

/** 挂在 [SheetAction] 菜单锚点上的命令项。 */
@Immutable
data class SheetMenuAction(
    val id: String,
    val label: String,
    val onClick: () -> Unit,
    val checked: Boolean? = null,
    val enabled: Boolean = true,
    val icon: ImageVector? = null,
)
