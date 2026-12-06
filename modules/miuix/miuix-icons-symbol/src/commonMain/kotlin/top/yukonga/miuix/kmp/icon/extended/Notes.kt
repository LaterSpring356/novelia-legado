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

val MiuixIcons.Notes: ImageVector
    get() = MiuixIcons.Regular.Notes

val MiuixIcons.Regular.Notes: ImageVector
    get() {
        if (_notesRegular != null) return _notesRegular!!
        _notesRegular = ImageVector.Builder(
            name = "Notes.Regular",
            defaultWidth = 24.0f.dp,
            defaultHeight = 24.0f.dp,
            viewportWidth = 1220.4f,
            viewportHeight = 1220.4f,
        ).apply {
            group(scaleY = -1.0f, translationY = 1220.4f) {
                addPath(
                    pathData = listOf(
                        PathNode.MoveTo(932.7f, 123.7f),
                        PathNode.QuadTo(986.7f, 151.7f, 1011.7f, 202.7f),
                        PathNode.QuadTo(1026.7f, 231.7f, 1030.2f, 272.7f),
                        PathNode.QuadTo(1033.7f, 313.7f, 1033.7f, 409.7f),
                        PathNode.VerticalTo(964.7f),
                        PathNode.QuadTo(1033.7f, 1012.7f, 1032.2f, 1033.2f),
                        PathNode.QuadTo(1030.7f, 1053.7f, 1023.7f, 1067.7f),
                        PathNode.QuadTo(1010.7f, 1093.7f, 983.7f, 1107.7f),
                        PathNode.QuadTo(969.7f, 1115.7f, 949.2f, 1117.2f),
                        PathNode.QuadTo(928.7f, 1118.7f, 880.7f, 1118.7f),
                        PathNode.HorizontalTo(493.7f),
                        PathNode.QuadTo(398.7f, 1118.7f, 357.7f, 1115.2f),
                        PathNode.QuadTo(316.7f, 1111.7f, 286.7f, 1096.7f),
                        PathNode.QuadTo(233.7f, 1067.7f, 208.7f, 1017.7f),
                        PathNode.QuadTo(193.7f, 988.7f, 190.2f, 947.7f),
                        PathNode.QuadTo(186.7f, 906.7f, 186.7f, 810.7f),
                        PathNode.VerticalTo(255.7f),
                        PathNode.QuadTo(186.7f, 207.7f, 188.2f, 187.2f),
                        PathNode.QuadTo(189.7f, 166.7f, 196.7f, 152.7f),
                        PathNode.QuadTo(209.7f, 126.7f, 236.7f, 112.7f),
                        PathNode.QuadTo(250.7f, 104.7f, 271.2f, 103.2f),
                        PathNode.QuadTo(291.7f, 101.7f, 339.7f, 101.7f),
                        PathNode.HorizontalTo(725.7f),
                        PathNode.QuadTo(821.7f, 101.7f, 862.7f, 105.2f),
                        PathNode.QuadTo(903.7f, 108.7f, 932.7f, 123.7f),
                        PathNode.Close,
                        PathNode.MoveTo(271.7f, 228.7f),
                        PathNode.VerticalTo(855.7f),
                        PathNode.QuadTo(271.7f, 910.7f, 273.7f, 934.7f),
                        PathNode.QuadTo(275.7f, 958.7f, 283.7f, 974.7f),
                        PathNode.QuadTo(299.7f, 1004.7f, 329.7f, 1020.7f),
                        PathNode.QuadTo(346.7f, 1028.7f, 370.2f, 1030.7f),
                        PathNode.QuadTo(393.7f, 1032.7f, 449.7f, 1032.7f),
                        PathNode.HorizontalTo(908.7f),
                        PathNode.QuadTo(933.7f, 1032.7f, 941.2f, 1024.7f),
                        PathNode.QuadTo(948.7f, 1016.7f, 948.7f, 990.7f),
                        PathNode.VerticalTo(363.7f),
                        PathNode.QuadTo(948.7f, 309.7f, 946.7f, 285.7f),
                        PathNode.QuadTo(944.7f, 261.7f, 935.7f, 245.7f),
                        PathNode.QuadTo(921.7f, 216.7f, 889.7f, 199.7f),
                        PathNode.QuadTo(873.7f, 191.7f, 850.2f, 189.7f),
                        PathNode.QuadTo(826.7f, 187.7f, 770.7f, 187.7f),
                        PathNode.HorizontalTo(302.7f),
                        PathNode.QuadTo(285.7f, 187.7f, 278.7f, 196.7f),
                        PathNode.QuadTo(271.7f, 205.7f, 271.7f, 228.7f),
                        PathNode.Close,
                        PathNode.MoveTo(677.7f, 382.7f),
                        PathNode.VerticalTo(407.7f),
                        PathNode.QuadTo(677.7f, 423.7f, 669.2f, 430.2f),
                        PathNode.QuadTo(660.7f, 436.7f, 643.7f, 436.7f),
                        PathNode.HorizontalTo(424.7f),
                        PathNode.QuadTo(406.7f, 436.7f, 398.7f, 430.2f),
                        PathNode.QuadTo(390.7f, 423.7f, 390.7f, 405.7f),
                        PathNode.VerticalTo(382.7f),
                        PathNode.QuadTo(390.7f, 365.7f, 398.7f, 358.7f),
                        PathNode.QuadTo(406.7f, 351.7f, 424.7f, 351.7f),
                        PathNode.HorizontalTo(643.7f),
                        PathNode.QuadTo(661.7f, 351.7f, 669.7f, 358.7f),
                        PathNode.QuadTo(677.7f, 365.7f, 677.7f, 382.7f),
                        PathNode.Close,
                        PathNode.MoveTo(829.7f, 814.7f),
                        PathNode.VerticalTo(839.7f),
                        PathNode.QuadTo(829.7f, 855.7f, 821.7f, 862.2f),
                        PathNode.QuadTo(813.7f, 868.7f, 796.7f, 868.7f),
                        PathNode.HorizontalTo(422.7f),
                        PathNode.QuadTo(406.7f, 868.7f, 398.7f, 861.7f),
                        PathNode.QuadTo(390.7f, 854.7f, 390.7f, 839.7f),
                        PathNode.VerticalTo(814.7f),
                        PathNode.QuadTo(390.7f, 797.7f, 399.2f, 790.7f),
                        PathNode.QuadTo(407.7f, 783.7f, 422.7f, 783.7f),
                        PathNode.HorizontalTo(796.7f),
                        PathNode.QuadTo(813.7f, 783.7f, 821.7f, 790.7f),
                        PathNode.QuadTo(829.7f, 797.7f, 829.7f, 814.7f),
                        PathNode.Close,
                        PathNode.MoveTo(829.7f, 597.7f),
                        PathNode.VerticalTo(622.7f),
                        PathNode.QuadTo(829.7f, 638.7f, 821.7f, 645.2f),
                        PathNode.QuadTo(813.7f, 651.7f, 796.7f, 651.7f),
                        PathNode.HorizontalTo(422.7f),
                        PathNode.QuadTo(406.7f, 651.7f, 398.7f, 644.7f),
                        PathNode.QuadTo(390.7f, 637.7f, 390.7f, 622.7f),
                        PathNode.VerticalTo(597.7f),
                        PathNode.QuadTo(390.7f, 580.7f, 399.2f, 573.7f),
                        PathNode.QuadTo(407.7f, 566.7f, 422.7f, 566.7f),
                        PathNode.HorizontalTo(796.7f),
                        PathNode.QuadTo(813.7f, 566.7f, 821.7f, 573.7f),
                        PathNode.QuadTo(829.7f, 580.7f, 829.7f, 597.7f),
                        PathNode.Close,
                    ),
                    fill = SolidColor(Color.Black),
                    fillAlpha = 1f,
                    pathFillType = PathFillType.NonZero,
                )
            }
        }.build()
        return _notesRegular!!
    }

private var _notesRegular: ImageVector? = null
