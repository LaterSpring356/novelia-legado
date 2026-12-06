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

val MiuixIcons.More: ImageVector
    get() = MiuixIcons.Regular.More

val MiuixIcons.Regular.More: ImageVector
    get() {
        if (_moreRegular != null) return _moreRegular!!
        _moreRegular = ImageVector.Builder(
            name = "More.Regular",
            defaultWidth = 24.0f.dp,
            defaultHeight = 24.0f.dp,
            viewportWidth = 1042.8f,
            viewportHeight = 1042.8f,
        ).apply {
            group(scaleY = -1.0f, translationY = 1042.8f) {
                addPath(
                    pathData = listOf(
                        PathNode.MoveTo(521.4f, 955.9f),
                        PathNode.QuadTo(492.4f, 955.9f, 471.4f, 934.9f),
                        PathNode.QuadTo(450.4f, 913.9f, 450.4f, 884.9f),
                        PathNode.QuadTo(450.4f, 855.9f, 471.4f, 834.9f),
                        PathNode.QuadTo(492.4f, 813.9f, 521.4f, 813.9f),
                        PathNode.QuadTo(550.4f, 813.9f, 571.4f, 834.9f),
                        PathNode.QuadTo(592.4f, 855.9f, 592.4f, 884.9f),
                        PathNode.QuadTo(592.4f, 913.9f, 571.4f, 934.9f),
                        PathNode.QuadTo(550.4f, 955.9f, 521.4f, 955.9f),
                        PathNode.Close,
                        PathNode.MoveTo(521.4f, 227.9f),
                        PathNode.QuadTo(492.4f, 227.9f, 471.4f, 207.4f),
                        PathNode.QuadTo(450.4f, 186.9f, 450.4f, 156.9f),
                        PathNode.QuadTo(450.4f, 127.9f, 471.4f, 107.4f),
                        PathNode.QuadTo(492.4f, 86.9f, 521.4f, 86.9f),
                        PathNode.QuadTo(550.4f, 86.9f, 571.4f, 107.4f),
                        PathNode.QuadTo(592.4f, 127.9f, 592.4f, 156.9f),
                        PathNode.QuadTo(592.4f, 186.9f, 571.4f, 207.4f),
                        PathNode.QuadTo(550.4f, 227.9f, 521.4f, 227.9f),
                        PathNode.Close,
                        PathNode.MoveTo(521.4f, 591.9f),
                        PathNode.QuadTo(492.4f, 591.9f, 471.4f, 570.9f),
                        PathNode.QuadTo(450.4f, 549.9f, 450.4f, 520.9f),
                        PathNode.QuadTo(450.4f, 491.9f, 471.4f, 470.9f),
                        PathNode.QuadTo(492.4f, 449.9f, 521.4f, 449.9f),
                        PathNode.QuadTo(550.4f, 449.9f, 571.4f, 470.9f),
                        PathNode.QuadTo(592.4f, 491.9f, 592.4f, 520.9f),
                        PathNode.QuadTo(592.4f, 549.9f, 571.4f, 570.9f),
                        PathNode.QuadTo(550.4f, 591.9f, 521.4f, 591.9f),
                        PathNode.Close,
                    ),
                    fill = SolidColor(Color.Black),
                    fillAlpha = 1f,
                    pathFillType = PathFillType.NonZero,
                )
            }
        }.build()
        return _moreRegular!!
    }

private var _moreRegular: ImageVector? = null
