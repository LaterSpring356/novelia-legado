// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package top.yukonga.miuix.kmp.icon.extended

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.icon.MiuixIcons

val MiuixIcons.ChevronBackward: ImageVector
    get() = MiuixIcons.Regular.ChevronBackward

val MiuixIcons.Regular.ChevronBackward: ImageVector
    get() {
        if (_chevronbackwardRegular != null) return _chevronbackwardRegular!!
        _chevronbackwardRegular = ImageVector.Builder(
            name = "ChevronBackward.Regular",
            defaultWidth = 24.0f.dp,
            defaultHeight = 24.0f.dp,
            viewportWidth = 1207.2f,
            viewportHeight = 1207.2f,
        ).apply {
            group(scaleY = -1.0f, translationY = 1207.2f) {
                addPath(
                    pathData = listOf(
                        PathNode.MoveTo(333.6f, 583.6f),
                        PathNode.LineTo(807.6f, 110.6f),
                        PathNode.QuadTo(817.6f, 100.6f, 828.1f, 101.1f),
                        PathNode.QuadTo(838.6f, 101.6f, 852.6f, 115.6f),
                        PathNode.LineTo(870.6f, 133.6f),
                        PathNode.QuadTo(879.6f, 142.6f, 880.6f, 152.6f),
                        PathNode.QuadTo(881.6f, 162.6f, 873.6f, 170.6f),
                        PathNode.LineTo(442.6f, 602.6f),
                        PathNode.LineTo(873.6f, 1033.6f),
                        PathNode.QuadTo(881.6f, 1041.6f, 881.1f, 1052.6f),
                        PathNode.QuadTo(880.6f, 1063.6f, 873.6f, 1071.6f),
                        PathNode.LineTo(844.6f, 1099.6f),
                        PathNode.QuadTo(837.6f, 1106.6f, 827.6f, 1106.1f),
                        PathNode.QuadTo(817.6f, 1105.6f, 809.6f, 1097.6f),
                        PathNode.LineTo(332.6f, 620.6f),
                        PathNode.QuadTo(325.6f, 613.6f, 325.6f, 602.6f),
                        PathNode.QuadTo(325.6f, 591.6f, 333.6f, 583.6f),
                        PathNode.Close,
                    ),
                    fill = SolidColor(Color.Black),
                    fillAlpha = 1f,
                    pathFillType = PathFillType.NonZero,
                )
            }
        }.build()
        return _chevronbackwardRegular!!
    }

private var _chevronbackwardRegular: ImageVector? = null
