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

val MiuixIcons.Add: ImageVector
    get() = MiuixIcons.Regular.Add

val MiuixIcons.Regular.Add: ImageVector
    get() {
        if (_addRegular != null) return _addRegular!!
        _addRegular = ImageVector.Builder(
            name = "Add.Regular",
            defaultWidth = 24.0f.dp,
            defaultHeight = 24.0f.dp,
            viewportWidth = 1168.8f,
            viewportHeight = 1168.8f,
        ).apply {
            group(scaleY = -1.0f, translationY = 1168.8f) {
                addPath(
                    pathData = listOf(
                        PathNode.MoveTo(629.9f, 124.4f),
                        PathNode.VerticalTo(1044.4f),
                        PathNode.QuadTo(629.9f, 1056.4f, 622.9f, 1063.9f),
                        PathNode.QuadTo(615.9f, 1071.4f, 600.9f, 1071.4f),
                        PathNode.HorizontalTo(568.9f),
                        PathNode.QuadTo(555.9f, 1071.4f, 548.4f, 1063.4f),
                        PathNode.QuadTo(540.9f, 1055.4f, 540.9f, 1044.4f),
                        PathNode.VerticalTo(124.4f),
                        PathNode.QuadTo(540.9f, 111.4f, 548.9f, 104.4f),
                        PathNode.QuadTo(556.9f, 97.4f, 569.9f, 97.4f),
                        PathNode.HorizontalTo(601.9f),
                        PathNode.QuadTo(614.9f, 97.4f, 622.4f, 104.4f),
                        PathNode.QuadTo(629.9f, 111.4f, 629.9f, 124.4f),
                        PathNode.Close,
                        PathNode.MoveTo(1043.9f, 629.4f),
                        PathNode.HorizontalTo(124.9f),
                        PathNode.QuadTo(112.9f, 629.4f, 105.4f, 622.4f),
                        PathNode.QuadTo(97.9f, 615.4f, 97.9f, 600.4f),
                        PathNode.VerticalTo(566.4f),
                        PathNode.QuadTo(97.9f, 553.4f, 105.9f, 545.9f),
                        PathNode.QuadTo(113.9f, 538.4f, 124.9f, 538.4f),
                        PathNode.HorizontalTo(1043.9f),
                        PathNode.QuadTo(1056.9f, 538.4f, 1063.9f, 546.4f),
                        PathNode.QuadTo(1070.9f, 554.4f, 1070.9f, 567.4f),
                        PathNode.VerticalTo(601.4f),
                        PathNode.QuadTo(1070.9f, 614.4f, 1063.9f, 621.9f),
                        PathNode.QuadTo(1056.9f, 629.4f, 1043.9f, 629.4f),
                        PathNode.Close,
                    ),
                    fill = SolidColor(Color.Black),
                    fillAlpha = 1f,
                    pathFillType = PathFillType.NonZero,
                )
            }
        }.build()
        return _addRegular!!
    }

private var _addRegular: ImageVector? = null
