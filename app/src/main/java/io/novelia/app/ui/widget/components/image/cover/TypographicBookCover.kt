// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.ui.widget.components.image.cover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.text.AppText

/**
 * 无封面书籍的文字封面。
 *
 * 文库书籍没有封面资源，不再回落到“随机默认图 + 书名叠印”，而是用书籍信息本身构成封面：
 * 文库/网络标识、书名、作者与底部色线。尺寸由调用方决定，因此可复用于首页轮播和书架顶部展示。
 */
@Composable
fun TypographicBookCover(
    title: String,
    author: String?,
    badge: String,
    modifier: Modifier = Modifier,
    accentColor: Color = LegadoTheme.colorScheme.primary,
) {
    val colors = LegadoTheme.colorScheme
    Box(
        modifier = modifier
            .clip(
                RoundedCornerShape(
                    topStart = 4.dp,
                    topEnd = 10.dp,
                    bottomEnd = 10.dp,
                    bottomStart = 4.dp,
                )
            )
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        colors.surfaceContainerHigh,
                        colors.surfaceContainerLow,
                    )
                )
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(5.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(accentColor, accentColor.copy(alpha = 0.28f))
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 8.dp, bottom = 3.dp)
                .rotate(-7f)
                .alpha(0.075f)
        ) {
            AppText(
                text = "文",
                style = LegadoTheme.typography.headlineLarge,
                color = colors.onSurface,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 14.dp, top = 11.dp, end = 9.dp, bottom = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .background(accentColor, RoundedCornerShape(50))
                )
                AppText(
                    text = badge,
                    style = LegadoTheme.typography.labelSmall,
                    color = accentColor,
                    maxLines = 1,
                )
            }
            AppText(
                text = title.ifBlank { "未命名" },
                modifier = Modifier.fillMaxWidth(),
                style = LegadoTheme.typography.titleSmall,
                color = colors.onSurface,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(accentColor.copy(alpha = 0.75f), Color.Transparent)
                        )
                    )
            )
            AppText(
                text = author?.takeIf { it.isNotBlank() } ?: "Novelia 文库",
                style = LegadoTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
