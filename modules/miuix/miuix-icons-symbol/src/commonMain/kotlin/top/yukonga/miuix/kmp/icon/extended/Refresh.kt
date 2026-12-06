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

val MiuixIcons.Refresh: ImageVector
    get() = MiuixIcons.Regular.Refresh

val MiuixIcons.Regular.Refresh: ImageVector
    get() {
        if (_refreshRegular != null) return _refreshRegular!!
        _refreshRegular = ImageVector.Builder(
            name = "Refresh.Regular",
            defaultWidth = 24.0f.dp,
            defaultHeight = 24.0f.dp,
            viewportWidth = 1225.2f,
            viewportHeight = 1225.2f,
        ).apply {
            group(scaleY = -1.0f, translationY = 1225.2f) {
                addPath(
                    pathData = listOf(
                        PathNode.MoveTo(1025.1f, 245.1f),
                        PathNode.LineTo(1004.1f, 272.1f),
                        PathNode.QuadTo(998.1f, 280.1f, 998.1f, 287.6f),
                        PathNode.QuadTo(998.1f, 295.1f, 1005.1f, 304.1f),
                        PathNode.QuadTo(1066.1f, 385.1f, 1092.6f, 481.1f),
                        PathNode.QuadTo(1119.1f, 577.1f, 1107.6f, 675.6f),
                        PathNode.QuadTo(1096.1f, 774.1f, 1044.1f, 862.1f),
                        PathNode.QuadTo(988.1f, 958.1f, 899.1f, 1020.6f),
                        PathNode.QuadTo(810.1f, 1083.1f, 702.6f, 1103.1f),
                        PathNode.QuadTo(595.1f, 1123.1f, 485.1f, 1095.1f),
                        PathNode.QuadTo(471.1f, 1091.1f, 466.1f, 1079.6f),
                        PathNode.QuadTo(461.1f, 1068.1f, 467.1f, 1057.1f),
                        PathNode.LineTo(483.1f, 1030.1f),
                        PathNode.QuadTo(489.1f, 1018.1f, 496.1f, 1015.6f),
                        PathNode.QuadTo(503.1f, 1013.1f, 515.1f, 1015.1f),
                        PathNode.QuadTo(605.1f, 1035.1f, 692.6f, 1017.6f),
                        PathNode.QuadTo(780.1f, 1000.1f, 852.6f, 949.1f),
                        PathNode.QuadTo(925.1f, 898.1f, 970.1f, 819.1f),
                        PathNode.QuadTo(1012.1f, 747.1f, 1022.6f, 666.6f),
                        PathNode.QuadTo(1033.1f, 586.1f, 1012.6f, 508.6f),
                        PathNode.QuadTo(992.1f, 431.1f, 945.1f, 367.1f),
                        PathNode.QuadTo(942.1f, 363.1f, 937.6f, 363.1f),
                        PathNode.QuadTo(933.1f, 363.1f, 929.1f, 368.1f),
                        PathNode.LineTo(913.1f, 388.1f),
                        PathNode.QuadTo(907.1f, 395.1f, 898.1f, 397.1f),
                        PathNode.QuadTo(889.1f, 399.1f, 881.1f, 394.1f),
                        PathNode.QuadTo(873.1f, 389.1f, 869.1f, 375.1f),
                        PathNode.LineTo(831.1f, 232.1f),
                        PathNode.QuadTo(828.1f, 220.1f, 834.6f, 211.1f),
                        PathNode.QuadTo(841.1f, 202.1f, 854.1f, 202.1f),
                        PathNode.LineTo(1008.1f, 206.1f),
                        PathNode.QuadTo(1019.1f, 206.1f, 1025.1f, 212.6f),
                        PathNode.QuadTo(1031.1f, 219.1f, 1031.1f, 228.6f),
                        PathNode.QuadTo(1031.1f, 238.1f, 1025.1f, 245.1f),
                        PathNode.Close,
                        PathNode.MoveTo(744.1f, 166.1f),
                        PathNode.LineTo(728.1f, 194.1f),
                        PathNode.QuadTo(720.1f, 212.1f, 693.1f, 207.1f),
                        PathNode.QuadTo(606.1f, 191.1f, 522.1f, 210.1f),
                        PathNode.QuadTo(438.1f, 229.1f, 368.6f, 279.6f),
                        PathNode.QuadTo(299.1f, 330.1f, 255.1f, 406.1f),
                        PathNode.QuadTo(214.1f, 477.1f, 203.1f, 556.6f),
                        PathNode.QuadTo(192.1f, 636.1f, 211.6f, 713.1f),
                        PathNode.QuadTo(231.1f, 790.1f, 277.1f, 854.1f),
                        PathNode.QuadTo(281.1f, 859.1f, 287.6f, 859.1f),
                        PathNode.QuadTo(294.1f, 859.1f, 298.1f, 854.1f),
                        PathNode.LineTo(317.1f, 831.1f),
                        PathNode.QuadTo(327.1f, 820.1f, 340.1f, 823.1f),
                        PathNode.QuadTo(353.1f, 826.1f, 357.1f, 840.1f),
                        PathNode.LineTo(396.1f, 982.1f),
                        PathNode.QuadTo(401.1f, 999.1f, 395.1f, 1009.6f),
                        PathNode.QuadTo(389.1f, 1020.1f, 374.1f, 1019.1f),
                        PathNode.LineTo(219.1f, 1015.1f),
                        PathNode.QuadTo(209.1f, 1015.1f, 203.6f, 1008.6f),
                        PathNode.QuadTo(198.1f, 1002.1f, 197.6f, 993.6f),
                        PathNode.QuadTo(197.1f, 985.1f, 201.1f, 979.1f),
                        PathNode.LineTo(219.1f, 954.1f),
                        PathNode.QuadTo(226.1f, 945.1f, 226.6f, 937.6f),
                        PathNode.QuadTo(227.1f, 930.1f, 222.1f, 923.1f),
                        PathNode.QuadTo(160.1f, 843.1f, 133.1f, 747.1f),
                        PathNode.QuadTo(106.1f, 651.1f, 117.6f, 551.6f),
                        PathNode.QuadTo(129.1f, 452.1f, 181.1f, 363.1f),
                        PathNode.QuadTo(235.1f, 269.1f, 322.1f, 207.6f),
                        PathNode.QuadTo(409.1f, 146.1f, 513.6f, 124.1f),
                        PathNode.QuadTo(618.1f, 102.1f, 724.1f, 126.1f),
                        PathNode.QuadTo(740.1f, 130.1f, 745.6f, 142.6f),
                        PathNode.QuadTo(751.1f, 155.1f, 744.1f, 166.1f),
                        PathNode.Close,
                    ),
                    fill = SolidColor(Color.Black),
                    fillAlpha = 1f,
                    pathFillType = PathFillType.NonZero,
                )
            }
        }.build()
        return _refreshRegular!!
    }

private var _refreshRegular: ImageVector? = null
