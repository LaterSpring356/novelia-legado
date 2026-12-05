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

val MiuixIcons.Search: ImageVector
    get() = MiuixIcons.Regular.Search

val MiuixIcons.Regular.Search: ImageVector
    get() {
        if (_searchRegular != null) return _searchRegular!!
        _searchRegular = ImageVector.Builder(
            name = "Search.Regular",
            defaultWidth = 24.0f.dp,
            defaultHeight = 24.0f.dp,
            viewportWidth = 1204.8f,
            viewportHeight = 1204.8f,
        ).apply {
            group(scaleY = -1.0f, translationY = 1204.8f) {
                addPath(
                    pathData = listOf(
                        PathNode.MoveTo(726.9f, 366.4f),
                        PathNode.QuadTo(746.9f, 378.4f, 754.9f, 377.9f),
                        PathNode.QuadTo(762.9f, 377.4f, 776.9f, 363.4f),
                        PathNode.LineTo(1027.9f, 112.4f),
                        PathNode.QuadTo(1038.9f, 101.4f, 1049.4f, 100.9f),
                        PathNode.QuadTo(1059.9f, 100.4f, 1071.9f, 112.4f),
                        PathNode.LineTo(1088.9f, 129.4f),
                        PathNode.QuadTo(1100.9f, 141.4f, 1100.9f, 150.9f),
                        PathNode.QuadTo(1100.9f, 160.4f, 1088.9f, 172.4f),
                        PathNode.LineTo(834.9f, 427.4f),
                        PathNode.QuadTo(822.9f, 439.4f, 823.4f, 446.9f),
                        PathNode.QuadTo(823.9f, 454.4f, 836.9f, 473.4f),
                        PathNode.QuadTo(870.9f, 522.4f, 889.4f, 580.9f),
                        PathNode.QuadTo(907.9f, 639.4f, 907.9f, 702.4f),
                        PathNode.QuadTo(907.9f, 811.4f, 853.9f, 903.9f),
                        PathNode.QuadTo(799.9f, 996.4f, 707.4f, 1050.4f),
                        PathNode.QuadTo(614.9f, 1104.4f, 505.9f, 1104.4f),
                        PathNode.QuadTo(396.9f, 1104.4f, 304.4f, 1050.4f),
                        PathNode.QuadTo(211.9f, 996.4f, 157.9f, 903.9f),
                        PathNode.QuadTo(103.9f, 811.4f, 103.9f, 702.4f),
                        PathNode.QuadTo(103.9f, 593.4f, 157.9f, 500.9f),
                        PathNode.QuadTo(211.9f, 408.4f, 304.4f, 354.4f),
                        PathNode.QuadTo(396.9f, 300.4f, 505.9f, 300.4f),
                        PathNode.QuadTo(565.9f, 300.4f, 622.4f, 317.4f),
                        PathNode.QuadTo(678.9f, 334.4f, 726.9f, 366.4f),
                        PathNode.Close,
                        PathNode.MoveTo(188.9f, 702.4f),
                        PathNode.QuadTo(188.9f, 788.4f, 231.4f, 861.4f),
                        PathNode.QuadTo(273.9f, 934.4f, 346.9f, 976.9f),
                        PathNode.QuadTo(419.9f, 1019.4f, 505.9f, 1019.4f),
                        PathNode.QuadTo(591.9f, 1019.4f, 664.4f, 976.9f),
                        PathNode.QuadTo(736.9f, 934.4f, 779.4f, 861.4f),
                        PathNode.QuadTo(821.9f, 788.4f, 821.9f, 702.4f),
                        PathNode.QuadTo(821.9f, 616.4f, 779.4f, 543.4f),
                        PathNode.QuadTo(736.9f, 470.4f, 664.4f, 427.9f),
                        PathNode.QuadTo(591.9f, 385.4f, 505.9f, 385.4f),
                        PathNode.QuadTo(419.9f, 385.4f, 346.9f, 427.9f),
                        PathNode.QuadTo(273.9f, 470.4f, 231.4f, 543.4f),
                        PathNode.QuadTo(188.9f, 616.4f, 188.9f, 702.4f),
                        PathNode.Close,
                    ),
                    fill = SolidColor(Color.Black),
                    fillAlpha = 1f,
                    pathFillType = PathFillType.NonZero,
                )
            }
        }.build()
        return _searchRegular!!
    }

private var _searchRegular: ImageVector? = null
