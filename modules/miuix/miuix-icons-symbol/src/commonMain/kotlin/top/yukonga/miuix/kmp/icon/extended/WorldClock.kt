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

val MiuixIcons.WorldClock: ImageVector
    get() = MiuixIcons.Regular.WorldClock

val MiuixIcons.Regular.WorldClock: ImageVector
    get() {
        if (_worldclockRegular != null) return _worldclockRegular!!
        _worldclockRegular = ImageVector.Builder(
            name = "WorldClock.Regular",
            defaultWidth = 24.0f.dp,
            defaultHeight = 24.0f.dp,
            viewportWidth = 1197.6f,
            viewportHeight = 1197.6f,
        ).apply {
            group(scaleY = -1.0f, translationY = 1197.6f) {
                addPath(
                    pathData = listOf(
                        PathNode.MoveTo(1097.8f, 598.8f),
                        PathNode.QuadTo(1097.8f, 733.8f, 1030.8f, 848.8f),
                        PathNode.QuadTo(963.8f, 963.8f, 849.3f, 1030.8f),
                        PathNode.QuadTo(734.8f, 1097.8f, 598.8f, 1097.8f),
                        PathNode.QuadTo(462.8f, 1097.8f, 348.3f, 1030.8f),
                        PathNode.QuadTo(233.8f, 963.8f, 166.8f, 848.8f),
                        PathNode.QuadTo(99.8f, 733.8f, 99.8f, 598.8f),
                        PathNode.QuadTo(99.8f, 462.8f, 166.8f, 348.3f),
                        PathNode.QuadTo(233.8f, 233.8f, 348.3f, 166.8f),
                        PathNode.QuadTo(462.8f, 99.8f, 598.8f, 99.8f),
                        PathNode.QuadTo(734.8f, 99.8f, 849.3f, 166.8f),
                        PathNode.QuadTo(963.8f, 233.8f, 1030.8f, 348.3f),
                        PathNode.QuadTo(1097.8f, 462.8f, 1097.8f, 598.8f),
                        PathNode.Close,
                        PathNode.MoveTo(565.8f, 599.8f),
                        PathNode.VerticalTo(930.8f),
                        PathNode.QuadTo(565.8f, 942.8f, 571.3f, 947.8f),
                        PathNode.QuadTo(576.8f, 952.8f, 589.8f, 952.8f),
                        PathNode.HorizontalTo(607.8f),
                        PathNode.QuadTo(620.8f, 952.8f, 626.3f, 947.8f),
                        PathNode.QuadTo(631.8f, 942.8f, 631.8f, 930.8f),
                        PathNode.VerticalTo(632.8f),
                        PathNode.HorizontalTo(859.8f),
                        PathNode.QuadTo(870.8f, 632.8f, 876.3f, 626.8f),
                        PathNode.QuadTo(881.8f, 620.8f, 881.8f, 611.8f),
                        PathNode.VerticalTo(586.8f),
                        PathNode.QuadTo(881.8f, 577.8f, 876.3f, 571.8f),
                        PathNode.QuadTo(870.8f, 565.8f, 859.8f, 565.8f),
                        PathNode.HorizontalTo(588.8f),
                        PathNode.QuadTo(574.8f, 565.8f, 570.3f, 573.8f),
                        PathNode.QuadTo(565.8f, 581.8f, 565.8f, 599.8f),
                        PathNode.Close,
                    ),
                    fill = SolidColor(Color.Black),
                    fillAlpha = 1f,
                    pathFillType = PathFillType.NonZero,
                )
            }
        }.build()
        return _worldclockRegular!!
    }

private var _worldclockRegular: ImageVector? = null
