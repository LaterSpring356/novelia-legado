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

val MiuixIcons.Edit: ImageVector
    get() = MiuixIcons.Regular.Edit

val MiuixIcons.Regular.Edit: ImageVector
    get() {
        if (_editRegular != null) return _editRegular!!
        _editRegular = ImageVector.Builder(
            name = "Edit.Regular",
            defaultWidth = 24.0f.dp,
            defaultHeight = 24.0f.dp,
            viewportWidth = 1156.8f,
            viewportHeight = 1156.8f,
        ).apply {
            group(scaleY = -1.0f, translationY = 1156.8f) {
                addPath(
                    pathData = listOf(
                        PathNode.MoveTo(878.7f, 150.2f),
                        PathNode.QuadTo(930.7f, 176.3f, 956.8f, 228.3f),
                        PathNode.QuadTo(970.2f, 254.6f, 973.5f, 291.5f),
                        PathNode.QuadTo(976.7f, 328.5f, 976.7f, 414.2f),
                        PathNode.VerticalTo(713.7f),
                        PathNode.QuadTo(976.7f, 728.2f, 968.8f, 735.2f),
                        PathNode.QuadTo(960.8f, 742.2f, 950.5f, 741.8f),
                        PathNode.QuadTo(940.2f, 741.3f, 933.7f, 734.7f),
                        PathNode.LineTo(908.8f, 708.9f),
                        PathNode.QuadTo(898.1f, 698.3f, 894.2f, 685.5f),
                        PathNode.QuadTo(890.2f, 672.8f, 890.2f, 654.7f),
                        PathNode.VerticalTo(374.6f),
                        PathNode.QuadTo(890.2f, 325.0f, 888.5f, 304.7f),
                        PathNode.QuadTo(886.8f, 284.3f, 879.7f, 270.0f),
                        PathNode.QuadTo(866.1f, 241.6f, 837.9f, 227.3f),
                        PathNode.QuadTo(822.7f, 220.2f, 802.5f, 218.5f),
                        PathNode.QuadTo(782.3f, 216.7f, 733.4f, 216.7f),
                        PathNode.HorizontalTo(377.4f),
                        PathNode.QuadTo(328.5f, 216.7f, 307.8f, 218.5f),
                        PathNode.QuadTo(287.1f, 220.2f, 272.9f, 227.3f),
                        PathNode.QuadTo(246.0f, 240.9f, 230.1f, 270.0f),
                        PathNode.QuadTo(223.0f, 284.3f, 221.3f, 304.7f),
                        PathNode.QuadTo(219.6f, 325.0f, 219.6f, 374.6f),
                        PathNode.VerticalTo(745.3f),
                        PathNode.QuadTo(219.6f, 794.8f, 221.3f, 815.2f),
                        PathNode.QuadTo(223.0f, 835.6f, 230.1f, 850.8f),
                        PathNode.QuadTo(246.0f, 879.9f, 272.9f, 892.5f),
                        PathNode.QuadTo(287.1f, 899.7f, 307.8f, 901.4f),
                        PathNode.QuadTo(328.5f, 903.1f, 377.4f, 903.1f),
                        PathNode.HorizontalTo(667.5f),
                        PathNode.QuadTo(704.3f, 903.1f, 720.5f, 918.0f),
                        PathNode.LineTo(748.2f, 943.8f),
                        PathNode.QuadTo(758.7f, 954.3f, 758.5f, 964.9f),
                        PathNode.QuadTo(758.4f, 975.5f, 750.0f, 982.5f),
                        PathNode.QuadTo(741.6f, 989.5f, 730.2f, 989.5f),
                        PathNode.HorizontalTo(418.0f),
                        PathNode.QuadTo(332.0f, 989.5f, 294.7f, 986.3f),
                        PathNode.QuadTo(257.4f, 983.1f, 231.1f, 969.6f),
                        PathNode.QuadTo(180.3f, 943.6f, 153.0f, 891.6f),
                        PathNode.QuadTo(139.9f, 865.3f, 137.0f, 828.5f),
                        PathNode.QuadTo(134.1f, 791.7f, 134.1f, 705.6f),
                        PathNode.VerticalTo(414.2f),
                        PathNode.QuadTo(134.1f, 328.5f, 137.0f, 291.5f),
                        PathNode.QuadTo(139.9f, 254.6f, 153.0f, 228.3f),
                        PathNode.QuadTo(180.3f, 176.3f, 231.1f, 150.2f),
                        PathNode.QuadTo(257.4f, 136.8f, 294.7f, 133.5f),
                        PathNode.QuadTo(332.0f, 130.3f, 418.0f, 130.3f),
                        PathNode.HorizontalTo(692.8f),
                        PathNode.QuadTo(778.8f, 130.3f, 815.6f, 133.5f),
                        PathNode.QuadTo(852.4f, 136.8f, 878.7f, 150.2f),
                        PathNode.Close,
                        PathNode.MoveTo(578.2f, 496.5f),
                        PathNode.LineTo(1009.8f, 929.0f),
                        PathNode.QuadTo(1022.5f, 942.1f, 1021.3f, 961.9f),
                        PathNode.QuadTo(1020.0f, 981.7f, 1009.8f, 992.2f),
                        PathNode.LineTo(988.6f, 1013.4f),
                        PathNode.QuadTo(977.2f, 1024.6f, 957.0f, 1025.5f),
                        PathNode.QuadTo(936.8f, 1026.4f, 921.7f, 1011.6f),
                        PathNode.LineTo(492.9f, 581.9f),
                        PathNode.QuadTo(461.3f, 550.9f, 438.0f, 511.0f),
                        PathNode.LineTo(388.2f, 417.6f),
                        PathNode.QuadTo(384.7f, 410.6f, 387.9f, 403.1f),
                        PathNode.QuadTo(391.2f, 395.8f, 398.6f, 392.5f),
                        PathNode.QuadTo(406.0f, 389.2f, 413.0f, 392.7f),
                        PathNode.LineTo(506.4f, 442.5f),
                        PathNode.QuadTo(545.3f, 464.5f, 578.2f, 496.5f),
                        PathNode.Close,
                    ),
                    fill = SolidColor(Color.Black),
                    fillAlpha = 1f,
                    pathFillType = PathFillType.NonZero,
                )
            }
        }.build()
        return _editRegular!!
    }

private var _editRegular: ImageVector? = null
